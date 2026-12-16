package com.tsouli.salat.feature

import android.content.*
import android.os.*
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*
import androidx.work.*
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.scheduling.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.util.Locale
import java.net.URL
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint

data class Voice(val name:String,val ar:String,val folder:String,val riwaya:String="hafs")
val voices=listOf(
    Voice("Yassin Al-Jazaery","ياسين الجزائري","warsh/warsh_yassin_al_jazaery_64kbps","warsh"),
    Voice("Ibrahim Al-Dosary","إبراهيم الدوسري","warsh/warsh_ibrahim_aldosary_128kbps","warsh"),
    Voice("Abdul Basit (Warsh)","عبد الباسط عبد الصمد (ورش)","warsh/warsh_Abdul_Basit_128kbps","warsh"),
    Voice("Al-Husary","محمود الحصري","Husary_128kbps","hafs"),
    Voice("Al-Minshawi","محمد صديق المنشاوي","Minshawy_Murattal_128kbps","hafs"),
    Voice("Abdul Basit (Hafs)","عبد الباسط عبد الصمد (حفص)","Abdul_Basit_Murattal_64kbps","hafs"),
    Voice("Mishary Alafasy","مشاري العفاسي","Alafasy_128kbps","hafs"),
    Voice("Saad Al-Ghamdi","سعد الغامدي","Ghamadi_40kbps","hafs")
)
private fun Verse.fileName()=String.format(Locale.ROOT,"%03d%03d.mp3",s,n)
fun Context.dir(voice:Int,s:Int)=File(filesDir,"recitation/${voices[voice].folder.replace('/','_')}/$s")
fun Verse.url(voice:Int)="https://everyayah.com/data/${voices[voice].folder}/${fileName()}"
fun Verse.local(ctx:Context,voice:Int)=File(ctx.dir(voice,s),fileName())

class CacheSurah(val ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result=withContext(Dispatchers.IO){
        val voice=inputData.getInt("voice",0)
        val s=inputData.getInt("s",1)
        val count=inputData.getInt("count",0)
        if(voice !in voices.indices||s !in 1..114||count !in 1..286)return@withContext Result.failure()
        ctx.dir(voice,s).mkdirs()
        try {
            for(n in 1..count){
                ensureActive()
                val name=String.format(Locale.ROOT,"%03d%03d.mp3",s,n)
                val dest=File(ctx.dir(voice,s),name)
                if(!dest.exists()){
                    val tmp=File(dest.parent,"$name.part")
                    val conn=URL("https://everyayah.com/data/${voices[voice].folder}/$name").openConnection() as javax.net.ssl.HttpsURLConnection
                    conn.connectTimeout=15000;conn.readTimeout=30000
                    conn.instanceFollowRedirects=false
                    try{
                        check(conn.responseCode==200)
                        val len=conn.contentLengthLong
                        conn.inputStream.use{src->tmp.outputStream().use{src.copyTo(it)}}
                        check(tmp.length()>200 && (len<=0||len==tmp.length()))
                        tmp.inputStream().use{val a=it.read();val b=it.read();check((a==73&&b==68)||(a==255&&b>=224))}
                        check(tmp.renameTo(dest))
                    }finally{conn.disconnect();tmp.delete()}
                }
                setProgress(workDataOf("n" to n))
            }
            Result.success()
        }catch(e:Exception){if(e is CancellationException)throw e;Result.failure()}
    }
}
data class Playback(val id:Int=0,val surah:Int=0,val ayah:Int=0,val playing:Boolean=false,val loading:Boolean=false,val error:Boolean=false,val speed:Float=1f,val voice:Int=0)
object Audio {
    val state=MutableStateFlow(Playback())
    fun command(ctx:Context,action:String,id:Int=0,voice:Int=0,end:Int=0,times:Int=1,pause:Int=0,riwaya:String="warsh") {
        ctx.startService(Intent(ctx,Recitation::class.java).setAction(action)
            .putExtra("id",id).putExtra("voice",voice).putExtra("end",end)
            .putExtra("times",times).putExtra("pause",pause).putExtra("riwaya",riwaya))
    }
}
@AndroidEntryPoint class Recitation:MediaSessionService() {
    @Inject lateinit var book:Book
    private lateinit var player:ExoPlayer
    private lateinit var session:MediaSession
    private val scope=CoroutineScope(Dispatchers.Main+SupervisorJob())
    private var gap:Job?=null
    private var loading:Job?=null
    private var voice=0
    private var seconds=0
    private var noticeId=0
    private var activeRiwaya="warsh"
    override fun onCreate(){
        super.onCreate()
        player=ExoPlayer.Builder(this).build()
        player.volume=.4f
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),true)
        player.setHandleAudioBecomingNoisy(true)
        session=MediaSession.Builder(this,player).build()
        player.addListener(object:Player.Listener{
            override fun onEvents(p:Player,events:Player.Events){
                val id=p.currentMediaItem?.mediaId?.toIntOrNull()?:return
                val list=book.versesAll(activeRiwaya)
                val v=list.getOrNull(id-1) ?: return
                Audio.state.value=Playback(id,v.s,v.n,p.isPlaying,p.playbackState==Player.STATE_BUFFERING,p.playerError!=null,p.playbackParameters.speed,voice)
                if(id!=noticeId&&v.sajda){
                    noticeId=id
                    scope.launch{
                        val prefs=preferences.data.first()
                        notice(945,prefs.localized("Sajda","سجدة","Sajda"),v.ref)
                    }
                }
            }
            override fun onMediaItemTransition(item:MediaItem?,reason:Int){
                if(reason==Player.MEDIA_ITEM_TRANSITION_REASON_AUTO&&seconds>0){
                    player.pause()
                    gap=scope.launch{delay(seconds*1000L);player.play()}
                }
            }
        })
    }
    override fun onGetSession(controllerInfo:MediaSession.ControllerInfo):MediaSession=session
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent==null)return super.onStartCommand(intent,flags,startId)
        gap?.cancel()
        when(intent.action){
            "play"->{
                activeRiwaya=intent.getStringExtra("riwaya")?:"warsh"
                val allList=book.versesAll(activeRiwaya)
                val surahList=book.surahs(activeRiwaya)
                val id=intent.getIntExtra("id",1).coerceIn(1,allList.size)
                voice=intent.getIntExtra("voice",0).coerceIn(voices.indices)
                val last=intent.getIntExtra("end",0)
                val times=intent.getIntExtra("times",1).coerceIn(1,20)
                seconds=intent.getIntExtra("pause",0)
                loading?.cancel()
                loading=scope.launch{
                    val items=withContext(Dispatchers.IO){
                        val group=surahList[allList[id-1].s-1]
                        val upto=if(last<id)group.start+group.count-1 else last.coerceAtMost(allList.size)
                        val section=allList.subList(id-1,upto).map{v->
                            val file=v.local(this@Recitation,voice)
                            MediaItem.Builder().setMediaId(v.id.toString())
                                .setUri(if(file.exists())android.net.Uri.fromFile(file).toString() else v.url(voice))
                                .setMediaMetadata(MediaMetadata.Builder().setArtist(voices[voice].name).setTitle(surahList[v.s-1].name+" · "+v.ref).build()).build()
                        }
                        List(times){section}.flatten()
                    }
                    player.setMediaItems(items);player.prepare();player.play()
                }
            }
            "toggle"->if(player.playWhenReady)player.pause() else {
                if(player.playbackState==Player.STATE_ENDED)player.seekTo(0,0)
                if(player.playerError!=null)player.prepare()
                player.play()
            }
            "next"->player.seekToNextMediaItem()
            "prev"->player.seekToPreviousMediaItem()
            "speed"->player.setPlaybackSpeed(if(player.playbackParameters.speed>=1.5f).75f else player.playbackParameters.speed+.25f)
            "close"->{loading?.cancel();player.stop();player.clearMediaItems();Audio.state.value=Playback();stopSelf()}
            else->return super.onStartCommand(intent,flags,startId)
        }
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        scope.cancel();session.release();player.release();Audio.state.value=Playback()
        super.onDestroy()
    }
}
