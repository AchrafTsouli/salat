package com.tsouli.salat.scheduling

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.tsouli.salat.*
import com.tsouli.salat.feature.*
import com.tsouli.salat.core.database.SalatDb
import com.tsouli.salat.core.datastore.*
import com.tsouli.engine.*
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*

private const val TEST=900
private const val PLAY=901
private const val FLAGS=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
fun Context.open(id:Int,action:String="open",route:String="")=PendingIntent.getActivity(this,id,Intent(this,MainActivity::class.java)
    .setAction(action).apply{if(route.isNotEmpty())putExtra("route",route)}.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),FLAGS)
private fun Context.event(id:Int,i:Int=0,kind:String="prayer",date:String="")=PendingIntent.getBroadcast(this,id,
    Intent(this,AlarmReceiver::class.java).setAction("salat.$id").putExtra("id",id).putExtra("i",i)
        .putExtra("kind",kind).putExtra("date",date),FLAGS)
/** Adhan recordings bundled in res/raw (Wikimedia Commons, free licences; credited in About). */
data class Adhan(val key:String,val res:Int,val fr:String,val ar:String,val en:String,val credit:String)
val adhans=listOf(
    Adhan("makkah1",R.raw.adhan_makkah1,"Makkah · Masjid al-Haram","مكة · المسجد الحرام","Makkah · Masjid al-Haram","Seyfula Islam · CC BY 3.0"),
    Adhan("makkah2",R.raw.adhan_makkah2,"Makkah · Maghrib","مكة · أذان المغرب","Makkah · Maghrib","3omar Faruq · CC BY 3.0"),
    Adhan("casablanca",R.raw.adhan_casablanca,"Casablanca · Mosquée Hassan II","الدار البيضاء · مسجد الحسن الثاني","Casablanca · Hassan II Mosque","Fraguando · CC BY-SA 4.0"),
    Adhan("fakhri",R.raw.adhan_fakhri,"Sabah Fakhri (Alep)","صباح فخري (حلب)","Sabah Fakhri (Aleppo)","Domaine public"),
    Adhan("azeez",R.raw.adhan_azeez,"Aaqib Azeez (court)","عاقب عزيز (قصير)","Aaqib Azeez (short)","Atcovi · CC0"),
    Adhan("call",R.raw.adhan_call,"Mahfoudou","محفوظو","Mahfoudou","Mahfoudou · CC BY-SA 4.0"),
    Adhan("fajr_malmo",R.raw.adhan_fajr_malmo,"Adhan du Fajr (Malmö)","أذان الفجر (مالمو)","Fajr adhan (Malmö)","Islamic Center Malmö · CC BY 3.0"),
)
/** "" = default bundled adhan (Fajr one for Fajr), "system" = phone alarm tone, "raw:key" = bundled, else a file URI. */
fun Context.adhanUri(source:String,i:Int):Uri {
    fun raw(res:Int)=Uri.parse("android.resource://$packageName/$res")
    return when {
        source=="system"->RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        source.startsWith("raw:")->raw((adhans.find{it.key==source.removePrefix("raw:")}?:adhans[0]).res)
        source.isEmpty()->raw(if(i==0)R.raw.adhan_fajr_malmo else R.raw.adhan_makkah1)
        else->Uri.parse(source)
    }
}
fun Context.canRing()=Build.VERSION.SDK_INT<31||getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
fun Context.testOnce():Boolean {
    if(!canRing()||!getSystemService(NotificationManager::class.java).areNotificationsEnabled())return false
    return runCatching{
        getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis()+6000,open(TEST)),event(TEST,3,"test"))
    }.isSuccess
}
fun Context.stopAudio(){
    getSystemService(AlarmManager::class.java).cancel(event(TEST))
    stopService(Intent(this,AdhanService::class.java))
}
fun Context.alertChannel(id:String,priority:Int=NotificationManager.IMPORTANCE_HIGH){
    val ch=NotificationChannel(id,"Salat · $id",priority)
    if(id=="Adhan")ch.setSound(null,null)
    getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
}
fun Preferences.localized(fr:String,ar:String,en:String)=when(value("language")){"ar"->ar;"en"->en;else->fr}
fun Preferences.prayerLabel(i:Int)=localized("Fajr Chourouq Dohr Asr Maghrib Icha","الفجر الشروق الظهر العصر المغرب العشاء","Fajr Sunrise Dhuhr Asr Maghrib Isha").split(' ')[i]
fun Context.notice(id:Int,title:String,body:String,persistent:Boolean=false,route:String="") {
    val group=if(persistent)"Salat" else "Rappels"
    alertChannel(group,if(persistent)NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT)
    val manager=getSystemService(NotificationManager::class.java)
    if(manager.areNotificationsEnabled())manager.notify(id,NotificationCompat.Builder(this,group)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(body)
        .setOnlyAlertOnce(true).setContentIntent(open(id,"open",route)).setOngoing(persistent).setAutoCancel(!persistent).build())
}

/**
 * "Go pray": after the adhan, the app keeps calling (full screen) every few minutes until the
 * prayer is marked as prayed, at most goPrayMax times. Ids: 960+i alarm/notification,
 * 970+i "prayed" action, 980+i "later" action.
 */
object GoPray {
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("gopray",Context.MODE_PRIVATE)
    fun schedule(ctx:Context,p:Preferences,i:Int,date:String,first:Boolean=false) {
        if(i !in prayers)return
        val key="$date-$i"
        if(first)prefs(ctx).edit().clear().apply()
        val count=prefs(ctx).getInt(key,0)
        if(count>=p.value("goPrayMax","3").toIntOrNull()?.coerceIn(1,6)?:3)return
        val delay=(p.value("goPrayDelay","10").toLongOrNull()?:10L).coerceIn(3,30)
        runCatching{ctx.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis()+delay*60000,ctx.event(960+i,i,"nudge",date))}
    }
    fun bump(ctx:Context,i:Int,date:String)=prefs(ctx).edit().putInt("$date-$i",prefs(ctx).getInt("$date-$i",0)+1).apply()
    fun clear(ctx:Context,i:Int) {
        ctx.getSystemService(AlarmManager::class.java).cancel(ctx.event(960+i))
        ctx.getSystemService(NotificationManager::class.java).cancel(960+i)
        prefs(ctx).edit().clear().apply()
    }
    /** Full-screen call to go and pray, with "Prayed" / "Later" buttons. */
    fun notify(ctx:Context,p:Preferences,i:Int,date:String,text:String) {
        ctx.alertChannel("Priere",NotificationManager.IMPORTANCE_HIGH)
        val open=ctx.open(960+i,"gopray","gopray$i")
        val n=NotificationCompat.Builder(ctx,"Priere").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentTitle(p.prayerLabel(i)).setContentText(text).setContentIntent(open).setFullScreenIntent(open,true)
            .setAutoCancel(true).setDefaults(NotificationCompat.DEFAULT_ALL)
            .addAction(0,p.localized("J’ai prié","صليت","I prayed"),ctx.event(970+i,i,"mark",date))
            .addAction(0,p.localized("Plus tard","لاحقاً","Later"),ctx.event(980+i,i,"later",date)).build()
        if(ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled())ctx.getSystemService(NotificationManager::class.java).notify(960+i,n)
    }
}

object Planner {
    @Synchronized fun sync(ctx:Context,p:Preferences) {
        val alarm=ctx.getSystemService(AlarmManager::class.java)
        val now=Instant.now()
        val schedule=p.schedule()
        val events=schedule.period(now)
        val next=events.first{it.second.toInstant()>now}
        if(p.value("persistent")=="true")ctx.notice(903,p.prayerLabel(next.first),next.second.hm(),true)
        else ctx.getSystemService(NotificationManager::class.java).cancel(903)
        val enabled=p.value("enabled")=="true" && ctx.canRing()
        val used=mutableSetOf<Int>()
        if(enabled)for((i,time) in events){
            fun plan(kind:String,index:Int,offset:Long,which:Int=i) {
                val at=time.plusMinutes(offset).toInstant()
                if(at<=now||at>now.plusSeconds(86400))return
                val id=100+index*10+which
                if(!used.add(id))return
                val info=AlarmManager.AlarmClockInfo(at.toEpochMilli(),ctx.open(id))
                runCatching {alarm.setAlarmClock(info,ctx.event(id,which,kind,time.toLocalDate().toString()))}
            }
            if(p.value("mode$i","mute")!="mute"||p.value("silence")=="true"||p.value("persistent")=="true") plan("prayer",0,0)
            if(p.value("before$i")=="true")plan("before",1,-p.value("lead$i","10").toLong())
            if(p.value("after$i")=="true")plan("after",2,20)
            if((i==0||i==3)&&p.value("adhkar$i")=="true")plan("adhkar",4,15)
            if(i==2&&time.dayOfWeek==DayOfWeek.FRIDAY&&p.value("friday")=="true")plan("friday",3,-60)
            val sh=p.value("shift","0").toIntOrNull()?:0
            val isRam=time.toLocalDate().lunar(sh).month==9
            if(isRam&&i==0&&p.value("suhourReminder")=="true")plan("suhour",5,-40)
            if(isRam&&i==4&&p.value("iftarReminder")=="true")plan("iftar",5,-10)
            if(i==5&&p.value("fastReminder")=="true"&&recommendedFasts(time.toLocalDate().plusDays(1),sh).any{it!=FastKind.RAMADAN})plan("fast",5,0)
            if(i==5&&p.value("khatmReminder")=="true")plan("khatm",6,30)
        }
        for(index in 0..6)for(i in prayers){
            val id=100+index*10+i
            if(id !in used) alarm.cancel(ctx.event(id))
        }
    }
}

@AndroidEntryPoint
class AlarmReceiver:BroadcastReceiver() {
    @Inject lateinit var store:DataStore<Preferences>
    @Inject lateinit var db:SalatDb
    override fun onReceive(context:Context,intent:Intent) {
        val ctx=context.applicationContext
        val pending=goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try{
                val p=store.data.first()
                val kind=intent.getStringExtra("kind")
                val i=intent.getIntExtra("i",0)
                val id=intent.getIntExtra("id",0)
                val date=intent.getStringExtra("date").orEmpty()
                val test=id==TEST&&kind=="test"
                if(test) ctx.getSystemService(AlarmManager::class.java).cancel(ctx.event(TEST))
                if(kind=="restore"||kind=="unmute")Silence.restore(ctx)
                if(test||p.value("enabled")=="true"||kind=="mark"||kind=="later") {
                    val label=p.prayerLabel(i)
                    when(kind) {
                        "test","prayer"->{
                            if(test||p.value("mode$i")=="sound") {
                                val service=Intent(ctx,AdhanService::class.java).putExtra("test",test).putExtra("i",i)
                                runCatching{ContextCompat.startForegroundService(ctx,service)}
                                    .onFailure{ctx.notice(904,"Salat",label)}
                            } else if(p.value("mode$i")=="notify")ctx.notice(id,"Salat",label)
                            if(!test&&p.value("silence")=="true")Silence.begin(ctx,p,i)
                            if(!test&&p.value("goPray")=="true")GoPray.schedule(ctx,p,i,date,first=true)
                        }
                        "nudge"->if(db.logs().range(date,date).first().none{it.prayer==i&&it.status!="missed"}){
                            GoPray.bump(ctx,i,date)
                            GoPray.notify(ctx,p,i,date,p.localized("Laisse ce que tu fais et va prier","اترك ما بيدك وقم إلى الصلاة","Leave what you are doing and go pray"))
                            GoPray.schedule(ctx,p,i,date)
                        }
                        "mark"->{db.logs().save(com.tsouli.salat.core.database.PrayerLog(date,i,"done"));GoPray.clear(ctx,i);ctx.getSystemService(NotificationManager::class.java).cancel(120+i)}
                        "later"->ctx.getSystemService(NotificationManager::class.java).cancel(960+i)
                        "before"->ctx.notice(id,label,p.localized("Dans","بعد","In")+" "+p.value("lead$i","10")+p.localized(" min"," دقيقة"," min"))
                        "after"->if(db.logs().range(date,date).first().none{it.prayer==i}) GoPray.notify(ctx,p,i,date,p.localized("Avez-vous prié ?","هل صليت؟","Have you prayed?"))
                        "adhkar"->ctx.notice(id,"Salat",if(i==0)p.localized("Adhkar du matin","أذكار الصباح","Morning adhkar") else p.localized("Adhkar du soir","أذكار المساء","Evening adhkar"),route=if(i==0)"dhikr27" else "dhikr-2")
                        "friday"->ctx.notice(id,p.localized("Vendredi","الجمعة","Friday"),p.localized("Al-Kahf et salawat","الكهف والصلاة على النبي","Al-Kahf and salawat"))
                        "suhour"->ctx.notice(id,p.localized("Suhour","السحور","Suhoor"),p.localized("Imsak dans 30 min","الإمساك بعد 30 دقيقة","Imsak in 30 min"),route="ramadan")
                        "iftar"->ctx.notice(id,p.localized("Iftar","الإفطار","Iftar"),p.localized("Rupture du jeûne dans 10 min","الإفطار بعد 10 دقائق","Iftar in 10 min"),route="ramadan")
                        "fast"->ctx.notice(id,p.localized("Jeûne conseillé demain","صيام مستحب غداً","Recommended fast tomorrow"),p.localized("Pensez à l’intention du jeûne","تذكير بصيام الغد","Remember tomorrow’s voluntary fast"),route="calendar")
                        "khatm"->ctx.notice(id,p.localized("Lecture du jour","ورد اليوم","Daily Khatm"),p.localized("Poursuivez votre plan de khatm","تابع خطة الختم اليومية","Continue your daily Khatm reading"),route="khatm")
                    }
                }
                if(!test){Planner.sync(ctx,p);com.tsouli.salat.widget.refreshWidget(ctx)}
                if(intent.action==Intent.ACTION_BOOT_COMPLETED)Silence.restore(ctx)
            }finally{pending.finish()}
        }
    }
}
object Silence {
    private fun prefs(ctx:Context)=ctx.getSharedPreferences("silence",Context.MODE_PRIVATE)
    fun until(ctx:Context)=prefs(ctx).getLong("until",0L)
    fun begin(ctx:Context,p:Preferences,i:Int) {
        val audio=ctx.getSystemService(AudioManager::class.java)
        if(audio.ringerMode!=AudioManager.RINGER_MODE_NORMAL||!ctx.canRing())return
        val friday=i==2&&LocalDate.now().dayOfWeek==DayOfWeek.FRIDAY
        val mins=if(friday)p.value("fridayDuration","40").toLong().coerceIn(10,90) else p.value("duration","20").toLong().coerceIn(5,60)
        val until=System.currentTimeMillis()+mins*60000
        runCatching {
            ctx.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,until,ctx.event(910,0,"restore"))
            prefs(ctx).edit().putLong("until",until).commit()
            audio.ringerMode=AudioManager.RINGER_MODE_VIBRATE
            ctx.alertChannel("Silence",NotificationManager.IMPORTANCE_LOW)
            ctx.getSystemService(NotificationManager::class.java).notify(910,NotificationCompat.Builder(ctx,"Silence")
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode).setContentTitle(p.localized("Silence en cours","الوضع الصامت","Silent mode"))
                .addAction(0,p.localized("Remettre le son","إعادة الصوت","Restore sound"),ctx.event(911,0,"unmute")).setOngoing(true).build())
        }.onFailure{restore(ctx)}
    }
    fun restore(ctx:Context){
        if(until(ctx)==0L)return
        val am=ctx.getSystemService(AudioManager::class.java)
        if(am.ringerMode==AudioManager.RINGER_MODE_VIBRATE)runCatching{am.ringerMode=AudioManager.RINGER_MODE_NORMAL}
        prefs(ctx).edit().clear().apply()
        ctx.getSystemService(NotificationManager::class.java).cancel(910)
        ctx.getSystemService(AlarmManager::class.java).cancel(ctx.event(910))
    }
}

data class Playing(val i:Int,val test:Boolean)
@AndroidEntryPoint
class AdhanService:Service() {
    companion object { val playing=MutableStateFlow<Playing?>(null) }
    @Inject lateinit var store:DataStore<Preferences>
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private var player:MediaPlayer?=null
    // The adhan used to stop on ACTION_SCREEN_OFF, so it was cut as soon as the screen timed out.
    // It now plays to the end; Stop (notification), Back or a volume key on the adhan screen end it.
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        val i=intent?.getIntExtra("i",0)?:0
        val test=intent?.getBooleanExtra("test",false)==true
        alertChannel("Adhan")
        val stop=PendingIntent.getService(this,PLAY,Intent(this,AdhanService::class.java).setAction("stop"),FLAGS)
        val open=open(PLAY,"ring")
        val builder=NotificationCompat.Builder(this,"Adhan").setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setOngoing(true).setContentIntent(open)
            .setFullScreenIntent(open,true).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentTitle(if(test)"Salat · Test" else "Salat")
        startForeground(PLAY,builder.build())
        playing.value=Playing(i,test)
        scope.launch{
            val p=store.data.first()
            val title=if(test)"Salat · Test" else p.prayerLabel(i)
            startForeground(PLAY,builder.setContentTitle(title).addAction(0,p.localized("Arrêter","إيقاف","Stop"),stop).build())
            val source=p.value("sound$i")
            val uri=adhanUri(source,i)
            val vol=if(test).10f else p.value("volume$i","60").toFloat()/100
            val fade=!test&&p.value("fade$i")=="true"
            runCatching{
                player?.release()
                player=MediaPlayer().also{mp->
                    mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                    mp.setDataSource(this@AdhanService,uri)
                    mp.setOnCompletionListener{stopSelf()}
                    // A deleted phone file falls back to the bundled adhan instead of silence.
                    mp.setOnErrorListener{_,_,_->if(source.isNotEmpty()&&!test){runCatching{mp.reset();mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());mp.setDataSource(this@AdhanService,adhanUri("",i));mp.prepareAsync()}.onFailure{stopSelf()}}else stopSelf();true}
                    mp.setOnPreparedListener{
                        val start=if(fade)0f else vol
                        it.setVolume(start,start);it.start()
                        if(fade)scope.launch{repeat(20){step->delay(500);val gain=vol*(step+1)/20;mp.setVolume(gain,gain)}}
                    }
                    mp.prepareAsync()
                }
            }.onFailure{stopSelf()}
            delay(if(test)4500L else 480000L)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        scope.cancel();player?.release();playing.value=null
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()
    }
}


