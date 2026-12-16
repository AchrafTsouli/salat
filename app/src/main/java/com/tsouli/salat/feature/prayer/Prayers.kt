package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*
import android.content.Intent
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*


fun Preferences.schedule():Schedule {
    val city=cities.find{it.code.toString()==value("city")}?:cities.first()
    val place=if(value("city")=="gps") Place(0,value("gpsLabel","GPS"),value("gpsLabel","GPS"),value("lat").toDouble(),value("lon").toDouble(),value("zone","Africa/Casablanca")) else city
    return Schedule(place,List(6){value("adj$it","0").toInt()},value("method",if(place.zone=="Africa/Casablanca")"MA" else "MWL"),value("hanafi")=="true")
}
fun ZonedDateTime.hm()="\u2066"+format(DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT))+"\u2069"
@Composable fun name(i:Int)=tr("Fajr Chourouq Dohr Asr Maghrib Icha","الفجر الشروق الظهر العصر المغرب العشاء","Fajr Sunrise Dhuhr Asr Maghrib Isha").split(" ")[i]
@Composable fun LocalDate.pretty()=format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy",Locale.forLanguageTag(Language.current)))
@Composable fun LocalDate.hijri(shift:Int=0):String {
    val l=lunar(shift)
    val months=tr("Mouharram/Safar/Rabi I/Rabi II/Joumada I/Joumada II/Rajab/Chaabane/Ramadan/Chawwal/Dhou al-Qiʿda/Dhou al-Hijja",
        "محرم/صفر/ربيع الأول/ربيع الآخر/جمادى الأولى/جمادى الآخرة/رجب/شعبان/رمضان/شوال/ذو القعدة/ذو الحجة",
        "Muharram/Safar/Rabi I/Rabi II/Jumada I/Jumada II/Rajab/Shaban/Ramadan/Shawwal/Dhul Qadah/Dhul Hijjah")
    return "${l.day} ${months.split('/')[l.month-1]} ${l.year}"
}
val sunIcons=listOf(Icons.Outlined.NightsStay,Icons.Outlined.WbTwilight,Icons.Outlined.WbSunny,Icons.Outlined.Cloud,Icons.Outlined.WbTwilight,Icons.Outlined.DarkMode)
fun countdown(seconds:Long)="\u2066"+String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60)+"\u2069"
@Composable fun clock():Instant {
    var tick by remember{mutableStateOf(Instant.now())}
    LaunchedEffect(Unit){while(true){tick=Instant.now();delay(1000)}}
    return tick
}
@Composable fun AlertName(mode:String)=when(mode) {
    "sound"->tr("Adhan","أذان","Adhan")
    "notify"->tr("Notification","إشعار","Notification")
    else->tr("Muet","صامت","Mute")
}
@Composable fun CityLine(place:Place,go:(String)->Unit) {
    TextButton({go("place")}) {
        Icon(Icons.Outlined.LocationOn,null);Text(if(Language.current=="ar")place.arabic else place.name)
        Icon(Icons.Outlined.KeyboardArrowDown,null)
    }
}
@Composable fun Home(vm:PreferencesModel,p:Preferences,go:(String)->Unit) {
    val schedule=remember(p){p.schedule()}
    val now=clock()
    val day=now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    val times=remember(schedule,day){schedule.times(day)}
    val period=remember(schedule,day){schedule.period(now)}
    val next=period.first { it.second.toInstant()>now }
    val prev=period.last { it.second.toInstant()<=now }
    val left=Duration.between(now,next.second).seconds.coerceAtLeast(0)
    val shift=p.value("shift","0").toInt()
    val ramadan=day.lunar(shift).month==9
    val imsak=times.imsak()
    val target=if(ramadan && now<imsak.toInstant()) imsak else if(ramadan&&now<times[4].toInstant()) times[4] else next.second
    val logs by remember(day){vm.db.logs().range(day.toString(),day.toString())}.collectAsState(emptyList())
    val scope=rememberCoroutineScope()
    Page {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            CityLine(schedule.place,go)
            IconButton({go("status")}) { Icon(Icons.Outlined.Notifications,tr("État du système","حالة النظام","System status")) }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(day.pretty(),style=fonts.bodySmall,color=colors.onSurfaceVariant)
            Text(day.hijri(shift),style=fonts.bodySmall,color=colors.onSurfaceVariant)
        }
        Hero(Sky.entries[prayers.indexOf(next.first)]) {
            Text(when {
                target==imsak->tr("Fin du Suhour","الإمساك","End of Suhoor")
                ramadan && target==times[4]->tr("Rupture du jeûne","الإفطار","Iftar")
                else->tr("Prochaine prière","الصلاة القادمة","Next prayer")
            },style=fonts.labelMedium)
            if(target==next.second && !(ramadan && target==times[4]))Text(name(next.first),style=fonts.titleLarge)
            Text(target.hm(),style=fonts.headlineLarge.copy(fontSize=40.sp))
            Text(countdown(Duration.between(now,target).seconds),style=fonts.titleMedium)
            LinearProgressIndicator({1f-left.toFloat()/Duration.between(prev.second,next.second).seconds.coerceAtLeast(1)},Modifier.fillMaxWidth(),color=Color.White,trackColor=Color.White.copy(alpha=.25f))
        }
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(tr("Mes prières","صلواتي","My prayers"),Modifier.weight(1f),style=fonts.titleLarge)
                Pill("\u2066${logs.count{it.status!="missed"}} / 5\u2069")
            }
            Row {
                prayers.forEach { i->
                    val entry=logs.find{it.prayer==i}
                    Column(Modifier.weight(1f).clickable {
                        scope.launch { if(entry!=null) vm.db.logs().remove(entry)
                            else vm.db.logs().save(PrayerLog(day.toString(),i,"done")) }
                    },horizontalAlignment=Alignment.CenterHorizontally) {
                        Checkbox(entry!=null&&entry.status!="missed",null)
                        Text(name(i),style=fonts.bodySmall)
                    }
                }
            }
        }
        Text(tr("Accès rapide","اختصارات","Quick access"),style=fonts.titleMedium)
        val am=times.morning(now)
        Row {
            listOf("quran",if(am)"dhikr27" else "dhikr-2","tasbih","qibla").forEachIndexed { i,route ->
                Column(Modifier.weight(1f).clickable{go(route)},horizontalAlignment=Alignment.CenterHorizontally) {
                    Surface(shape=MaterialTheme.shapes.medium,color=if(i%2==0)colors.primaryContainer else colors.secondaryContainer) {
                        Icon(listOf(Icons.Outlined.MenuBook,if(am)Icons.Outlined.WbSunny else Icons.Outlined.DarkMode,Icons.Outlined.Fingerprint,Icons.Outlined.Explore)[i],null,Modifier.padding(12.dp),tint=if(i%2==0)colors.onPrimaryContainer else colors.onSecondaryContainer)
                    }
                    Text(listOf(tr("Reprendre","متابعة القراءة","Resume"),if(am)tr("Adhkar du matin","أذكار الصباح","Morning adhkar") else tr("Adhkar du soir","أذكار المساء","Evening adhkar"),tr("Tasbih","التسبيح","Tasbih"),tr("Qibla","القبلة","Qibla"))[i],style=fonts.bodySmall,textAlign=TextAlign.Center)
                }
            }
        }
        val riwaya = p.riwaya()
        val daily by produceState<Verse?>(null, day, riwaya) {
            value = withContext(Dispatchers.IO) {
                val list = vm.book.versesAll(riwaya)
                list[Math.floorMod(day.toEpochDay(), list.size.toLong()).toInt()]
            }
        }
        daily?.let { v ->
            Panel(Modifier.clickable { go("page${v.page}") }) {
                PairLine(tr("Verset du jour","آية اليوم","Daily verse"), "${v.ref} · p. ${v.page}")
                QuranText(v.text, 24, riwaya = riwaya)
                Source(riwaya)
            }
        }
        if(day.dayOfWeek==DayOfWeek.FRIDAY) Pill(tr("Vendredi · Al-Kahf","الجمعة · الكهف","Friday · Al-Kahf"),true)
        islamicEventsOn(day, shift).forEach { ev ->
            Panel(Modifier.clickable{go("dayDetail-$day")}) {
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint=colors.primary)
                    Text(tr(ev.fr, ev.ar, ev.en), Modifier.weight(1f), style=fonts.titleSmall)
                    Pill(day.hijri(shift), true)
                }
            }
        }
    }
}
@Composable fun Days(vm:PreferencesModel,p:Preferences,go:(String)->Unit) {
    val now=clock()
    val schedule=remember(p){p.schedule()}
    val today=now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    var date by remember(today){mutableStateOf(today)}
    val times=remember(schedule,date){schedule.times(date)}
    val logs by remember(date){vm.db.logs().range(date.toString(),date.toString())}.collectAsState(emptyList())
    val scope=rememberCoroutineScope()
    val current=if(date==today)prayers.lastOrNull{times[it].toInstant()<=now} else null
    Page {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(true,{date=today},{Text(tr("Jour","اليوم","Day"))})
            FilterChip(false,{go("week")},{Text(tr("Semaine","الأسبوع","Week"))})
            FilterChip(false,{go("month")},{Text(tr("Mois","الشهر","Month"))})
            FilterChip(false,{go("prayerTracking")},{Text(tr("Suivi","المتابعة","Tracking"))})
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            IconButton({date=date.minusDays(1)}){Icon(Icons.Outlined.ChevronLeft,tr("Hier","أمس","Yesterday"))}
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                Text(date.pretty(),style=fonts.titleSmall)
                Text(date.hijri(p.value("shift","0").toInt()),style=fonts.bodySmall)
            }
            IconButton({date=date.plusDays(1)}){Icon(Icons.Outlined.ChevronRight,tr("Demain","غداً","Tomorrow"))}
        }
        Panel {
            times.forEachIndexed { i,time->
                val mode=p.value("mode$i","mute")
                val entry=logs.find{it.prayer==i}
                val info=name(i)+" · "+AlertName(mode)
                Row(Modifier.fillMaxWidth().background(if(i==current)colors.primaryContainer else Color.Transparent,MaterialTheme.shapes.medium).padding(start=6.dp).heightIn(min=50.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(sunIcons[i],null,tint=colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(name(i),Modifier.weight(1f),style=fonts.titleSmall)
                    Text(time.hm(),style=fonts.titleMedium)
                    if(i==1) Spacer(Modifier.width(96.dp)) else {
                        IconButton({go("detail$i")}){Icon(when(mode){"sound"->Icons.Outlined.VolumeUp;"notify"->Icons.Outlined.Notifications;else->Icons.Outlined.VolumeOff},info)}
                        Checkbox(entry!=null&&entry.status!="missed",{val d=date.toString();scope.launch{
                            if(entry==null)vm.db.logs().save(PrayerLog(d,i,"done")) else vm.db.logs().remove(entry)
                        }})
                    }
                }
            }
        }
        CityLine(schedule.place,go)
        Panel {
            val dawn=schedule.times(date.plusDays(1))[0]
            val night=Duration.between(times[4],dawn).seconds
            PairLine(tr("Imsak","الإمساك","Imsak"),times.imsak().hm())
            PairLine(tr("Duha (indicatif)","الضحى (تقريبي)","Duha (estimated)"),times[1].plusMinutes(20).hm())
            PairLine(tr("Milieu de la nuit","منتصف الليل","Midnight"),times[4].plusSeconds(night/2).hm())
            PairLine(tr("Dernier tiers","الثلث الأخير","Last third"),times[4].plusSeconds(night*2/3).hm())
        }
    }
}


