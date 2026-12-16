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

data class Voice(val name:String,val ar:String,val folder:String)
val voices=listOf(
    Voice("Al-Husary","محمود الحصري","Husary_128kbps"),
    Voice("Al-Minshawi","محمد صديق المنشاوي","Minshawy_Murattal_128kbps"),
    Voice("Abdul Basit","عبد الباسط عبد الصمد","Abdul_Basit_Murattal_64kbps"),
    Voice("Mishary Alafasy","مشاري العفاسي","Alafasy_128kbps"),
    Voice("Saad Al-Ghamdi","سعد الغامدي","Ghamadi_40kbps")
)
private fun Verse.fileName()=String.format(Locale.ROOT,"%03d%03d.mp3",s,n)
fun Context.dir(voice:Int,s:Int)=File(filesDir,"recitation/$voice/$s")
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
data class Playback(val id:Int=0,val playing:Boolean=false,val loading:Boolean=false,val error:Boolean=false,val speed:Float=1f,val voice:Int=0)
object Audio {
    val state=MutableStateFlow(Playback())
    fun command(ctx:Context,action:String,id:Int=0,voice:Int=0,end:Int=0,times:Int=1,pause:Int=0) {
        ctx.startService(Intent(ctx,Recitation::class.java).setAction(action)
            .putExtra("id",id).putExtra("voice",voice).putExtra("end",end)
            .putExtra("times",times).putExtra("pause",pause))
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
                Audio.state.value=Playback(id,p.isPlaying,p.playbackState==Player.STATE_BUFFERING,p.playerError!=null,p.playbackParameters.speed,voice)
                if(id!=noticeId&&book.all[id-1].sajda){
                    noticeId=id
                    scope.launch{
                        val prefs=preferences.data.first()
                        notice(945,prefs.localized("Sajda","سجدة","Sajda"),book.all[id-1].ref)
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
                val id=intent.getIntExtra("id",1).coerceIn(1,6236)
                voice=intent.getIntExtra("voice",0).coerceIn(voices.indices)
                val last=intent.getIntExtra("end",0)
                val times=intent.getIntExtra("times",1).coerceIn(1,20)
                seconds=intent.getIntExtra("pause",0)
                loading?.cancel()
                loading=scope.launch{
                    val items=withContext(Dispatchers.IO){
                        val group=book.index[book.all[id-1].s-1]
                        val upto=if(last<id)group.start+group.count-1 else last.coerceAtMost(6236)
                        val section=book.all.subList(id-1,upto).map{v->
                            val file=v.local(this@Recitation,voice)
                            MediaItem.Builder().setMediaId(v.id.toString())
                                .setUri(if(file.exists())android.net.Uri.fromFile(file).toString() else v.url(voice))
                                .setMediaMetadata(MediaMetadata.Builder().setArtist(voices[voice].name).setTitle(book.index[v.s-1].name+" · "+v.ref).build()).build()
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
