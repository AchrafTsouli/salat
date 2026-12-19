package com.tsouli.salat.feature

import android.content.*
import android.os.*
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*
import androidx.work.*
import com.tsouli.salat.scheduling.*
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class Voice(val ar: String, val folder: String, val riwaya: String = "hafs", val numbering: String = "hafs")

val voices = listOf(
    Voice("ياسين الجزائري", "warsh/warsh_yassin_al_jazaery_64kbps", "warsh", "hafs"),
    Voice("إبراهيم الدوسري", "warsh/warsh_ibrahim_aldosary_128kbps", "warsh", "hafs"),
    Voice("عبد الباسط عبد الصمد (ورش)", "warsh/warsh_Abdul_Basit_128kbps", "warsh", "warsh"),
    Voice("محمود الحصري", "Husary_128kbps", "hafs", "hafs"),
    Voice("محمد صديق المنشاوي", "Minshawy_Murattal_128kbps", "hafs", "hafs"),
    Voice("عبد الباسط عبد الصمد (حفص)", "Abdul_Basit_Murattal_64kbps", "hafs", "hafs"),
    Voice("مشاري العفاسي", "Alafasy_128kbps", "hafs", "hafs"),
    Voice("سعد الغامدي", "Ghamadi_40kbps", "hafs", "hafs")
)

private fun ayahFileName(s: Int, n: Int) = String.format(Locale.ROOT, "%03d%03d.mp3", s, n)
fun Context.dir(voice: Int, s: Int) = File(filesDir, "recitation/${voices[voice].folder.replace('/', '_')}/$s")
fun ayahAudioUrl(voice: Int, s: Int, hafsN: Int) = "https://everyayah.com/data/${voices[voice].folder}/${ayahFileName(s, hafsN)}"
fun ayahAudioLocal(ctx: Context, voice: Int, s: Int, hafsN: Int) = File(ctx.dir(voice, s), ayahFileName(s, hafsN))

class CacheSurah(val ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val voice = inputData.getInt("voice", 0)
        val s = inputData.getInt("s", 1)
        val count = inputData.getInt("count", 0)
        if (voice !in voices.indices || s !in 1..114 || count !in 1..286) return@withContext Result.failure()
        ctx.dir(voice, s).mkdirs()
        try {
            for (n in 1..count) {
                ensureActive()
                val name = ayahFileName(s, n)
                val dest = File(ctx.dir(voice, s), name)
                if (!dest.exists()) {
                    val tmp = File(dest.parent, "$name.part")
                    val conn = URL("https://everyayah.com/data/${voices[voice].folder}/$name").openConnection() as javax.net.ssl.HttpsURLConnection
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    conn.instanceFollowRedirects = false
                    try {
                        check(conn.responseCode == 200)
                        val len = conn.contentLengthLong
                        conn.inputStream.use { src -> tmp.outputStream().use { src.copyTo(it) } }
                        check(tmp.length() > 200 && (len <= 0 || len == tmp.length()))
                        tmp.inputStream().use {
                            val a = it.read()
                            val b = it.read()
                            check((a == 73 && b == 68) || (a == 255 && b >= 224))
                        }
                        check(tmp.renameTo(dest))
                    } finally {
                        conn.disconnect()
                        tmp.delete()
                    }
                }
                setProgress(workDataOf("n" to n))
            }
            Result.success()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure()
        }
    }
}

data class Playback(
    val id: Int = 0,
    val activeIds: Set<Int> = emptySet(),
    val surah: Int = 0,
    val ayah: Int = 0,
    val riwaya: String = "warsh",
    val playing: Boolean = false,
    val loading: Boolean = false,
    val error: Boolean = false,
    val speed: Float = 1f,
    val voice: Int = 0,
    val sleepUntilMs: Long = 0L,
    val sleepAtEndOfSurah: Boolean = false
)

object Audio {
    val state = MutableStateFlow(Playback())
    fun command(
        ctx: Context,
        action: String,
        id: Int = 0,
        voice: Int = 0,
        end: Int = 0,
        times: Int = 1,
        pause: Int = 0,
        riwaya: String = "warsh",
        sleepMinutes: Int = -1,
        speedVal: Float = 0f
    ) {
        ctx.startService(
            Intent(ctx, Recitation::class.java).setAction(action)
                .putExtra("id", id)
                .putExtra("voice", voice)
                .putExtra("end", end)
                .putExtra("times", times)
                .putExtra("pause", pause)
                .putExtra("riwaya", riwaya)
                .putExtra("sleepMinutes", sleepMinutes)
                .putExtra("speedVal", speedVal)
        )
    }
}

@AndroidEntryPoint class Recitation : MediaSessionService() {
    @Inject lateinit var book: Book
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaSession
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var gap: Job? = null
    private var loading: Job? = null
    private var sleepJob: Job? = null
    private var sleepUntilMs: Long = 0L
    private var sleepAtEndOfSurah: Boolean = false
    private var voice = 0
    private var seconds = 0
    private var noticeId = 0
    private var activeRiwaya = "warsh"

    private fun publishState() {
        val rawId = player.currentMediaItem?.mediaId
        if (rawId == null) {
            Audio.state.value = Audio.state.value.copy(
                speed = player.playbackParameters.speed,
                sleepUntilMs = sleepUntilMs,
                sleepAtEndOfSurah = sleepAtEndOfSurah
            )
            return
        }
        val ids = rawId.split(',').mapNotNull { it.toIntOrNull() }
        val primaryId = ids.firstOrNull() ?: return
        val list = book.versesAll(activeRiwaya)
        val v = list.getOrNull(primaryId - 1) ?: return
        Audio.state.value = Playback(
            id = primaryId,
            activeIds = ids.toSet(),
            surah = v.s,
            ayah = v.n,
            riwaya = activeRiwaya,
            playing = player.isPlaying,
            loading = player.playbackState == Player.STATE_BUFFERING,
            error = player.playerError != null,
            speed = player.playbackParameters.speed,
            voice = voice,
            sleepUntilMs = sleepUntilMs,
            sleepAtEndOfSurah = sleepAtEndOfSurah
        )
        if (primaryId != noticeId && v.sajda) {
            noticeId = primaryId
            notice(945, "سجدة", v.ref)
        }
    }

    private fun clearSleep() {
        sleepJob?.cancel()
        sleepJob = null
        sleepUntilMs = 0L
        sleepAtEndOfSurah = false
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build()
        player.volume = 1f
        player.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            true
        )
        player.setHandleAudioBecomingNoisy(true)
        session = MediaSession.Builder(this, player).build()
        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                if (sleepAtEndOfSurah && p.playbackState == Player.STATE_ENDED) {
                    clearSleep()
                }
                publishState()
            }

            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && seconds > 0) {
                    player.pause()
                    gap = scope.launch { delay(seconds * 1000L); player.play() }
                }
            }
        })
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return super.onStartCommand(intent, flags, startId)
        gap?.cancel()
        when (intent.action) {
            "play" -> {
                activeRiwaya = intent.getStringExtra("riwaya") ?: "warsh"
                val allList = book.versesAll(activeRiwaya)
                val surahList = book.surahs(activeRiwaya)
                val id = intent.getIntExtra("id", 1).coerceIn(1, allList.size)
                voice = intent.getIntExtra("voice", 0).coerceIn(voices.indices)
                val last = intent.getIntExtra("end", 0)
                val times = intent.getIntExtra("times", 1).coerceIn(1, 20)
                seconds = intent.getIntExtra("pause", 0)
                loading?.cancel()
                loading = scope.launch {
                    val items = withContext(Dispatchers.IO) {
                        val group = surahList[allList[id - 1].s - 1]
                        val upto = if (last < id) group.start + group.count - 1 else last.coerceAtMost(allList.size)
                        val verses = allList.subList(id - 1, upto)
                        // Map each displayed verse to its exact EveryAyah audio file(s) according to this reciter's
                        // actual numbering (e.g. warsh_Abdul_Basit uses Warsh 6214, while Yassin/Dosary/Hafs use Hafs 6236).
                        val audioNumbering = voices[voice].numbering
                        data class Track(val s: Int, val audioN: Int, val verseIds: MutableList<Int>, val firstVerse: Verse)
                        val tracks = ArrayList<Track>(verses.size)
                        for (v in verses) {
                            val audioNums = book.audioNumbersFor(activeRiwaya, audioNumbering, v)
                            for (an in audioNums) {
                                val prev = tracks.lastOrNull()
                                if (prev != null && prev.s == v.s && prev.audioN == an) {
                                    if (v.id !in prev.verseIds) prev.verseIds.add(v.id)
                                } else {
                                    tracks.add(Track(v.s, an, mutableListOf(v.id), v))
                                }
                            }
                        }
                        val section = tracks.map { t ->
                            val file = ayahAudioLocal(this@Recitation, voice, t.s, t.audioN)
                            MediaItem.Builder()
                                .setMediaId(t.verseIds.joinToString(","))
                                .setUri(if (file.exists()) android.net.Uri.fromFile(file).toString() else ayahAudioUrl(voice, t.s, t.audioN))
                                .setMediaMetadata(
                                    MediaMetadata.Builder()
                                        .setArtist(voices[voice].ar)
                                        .setTitle(surahList[t.s - 1].name + " · " + t.firstVerse.ref)
                                        .build()
                                )
                                .build()
                        }
                        List(times) { section }.flatten()
                    }
                    player.setMediaItems(items)
                    player.prepare()
                    player.play()
                }
            }
            "toggle" -> if (player.playWhenReady) player.pause() else {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0, 0)
                if (player.playerError != null) player.prepare()
                player.play()
            }
            "next" -> player.seekToNextMediaItem()
            "prev" -> player.seekToPreviousMediaItem()
            "speed" -> {
                val custom = intent.getFloatExtra("speedVal", 0f)
                val next = if (custom > 0f) custom.coerceIn(0.75f, 1.5f)
                else if (player.playbackParameters.speed >= 1.5f) .75f else player.playbackParameters.speed + .25f
                player.setPlaybackSpeed(next)
                publishState()
            }
            "sleep" -> {
                val mins = intent.getIntExtra("sleepMinutes", 0)
                clearSleep()
                when {
                    mins == -2 -> {
                        sleepAtEndOfSurah = true
                    }
                    mins > 0 -> {
                        val ms = mins * 60_000L
                        sleepUntilMs = System.currentTimeMillis() + ms
                        sleepJob = scope.launch {
                            delay(ms)
                            player.pause()
                            clearSleep()
                            publishState()
                        }
                    }
                }
                publishState()
            }
            "close" -> {
                clearSleep()
                loading?.cancel()
                player.stop()
                player.clearMediaItems()
                Audio.state.value = Playback()
                stopSelf()
            }
            else -> return super.onStartCommand(intent, flags, startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        session.release()
        player.release()
        Audio.state.value = Playback()
        super.onDestroy()
    }
}
