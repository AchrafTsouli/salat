package com.tsouli.salat.scheduling

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.database.SalatDb
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.feature.*
import dagger.hilt.android.AndroidEntryPoint
import java.time.*
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

private const val TEST = 900
private const val PLAY = 901
private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

fun Context.open(id: Int, action: String = "open", route: String = "") = PendingIntent.getActivity(
    this,
    id,
    Intent(this, MainActivity::class.java)
        .setAction(action)
        .apply { if (route.isNotEmpty()) putExtra("route", route) }
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
    FLAGS
)

internal fun Context.liveNotifIntent(): PendingIntent = event(LivePrayerNotif.ALARM_ID, 0, "live_notif")

private fun Context.event(id: Int, i: Int = 0, kind: String = "prayer", date: String = "") = PendingIntent.getBroadcast(
    this,
    id,
    Intent(this, AlarmReceiver::class.java)
        .setAction("salat.$id")
        .putExtra("id", id)
        .putExtra("i", i)
        .putExtra("kind", kind)
        .putExtra("date", date),
    FLAGS
)

/** Adhan recordings bundled in res/raw (credited in About). */
data class Adhan(val key: String, val res: Int, val ar: String, val credit: String)

val adhans = listOf(
    Adhan("makkah", R.raw.adhan_makkah, "مكة المكرمة · المسجد الحرام", "Internet Archive · Mp3CollectionAdzan"),
    Adhan("fajr_afasy", R.raw.adhan_fajr_afasy, "أذان الفجر · مشاري راشد العفاسي", "Internet Archive · adhan.notifications"),
    Adhan("afasy", R.raw.adhan_afasy, "مشاري راشد العفاسي", "Internet Archive · Mp3CollectionAdzan"),
    Adhan("madinah", R.raw.adhan_madinah, "المدينة المنورة · المسجد النبوي", "Internet Archive · Mp3CollectionAdzan"),
    Adhan("aqsa", R.raw.adhan_aqsa, "المسجد الأقصى المبارك", "Internet Archive · Mp3CollectionAdzan"),
    Adhan("qatami", R.raw.adhan_qatami, "ناصر القطامي", "Internet Archive · adhan.notifications"),
    Adhan("imadi", R.raw.adhan_imadi, "أحمد العمادي", "Internet Archive · adhan.notifications"),
)

/** Returns the raw resource ID if [source] resolves to a bundled adhan, or null for system/file URIs. */
fun adhanRawRes(source: String, i: Int): Int? = when {
    source == "system" -> null
    source.startsWith("raw:") -> (adhans.find { it.key == source.removePrefix("raw:") }
        ?: if (i == 0) adhans[1] else adhans[0]).res
    source.isEmpty() -> if (i == 0) R.raw.adhan_fajr_afasy else R.raw.adhan_makkah
    else -> null
}

/** "" = default bundled adhan (Fajr one for Fajr), "system" = phone alarm tone, "raw:key" = bundled, else a file URI. */
fun Context.adhanUri(source: String, i: Int): Uri {
    fun raw(res: Int) = Uri.parse("android.resource://$packageName/$res")
    return adhanRawRes(source, i)?.let(::raw) ?: when {
        source == "system" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        else -> Uri.parse(source)
    }
}

private val prayerLabels = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
fun prayerLabel(i: Int): String = prayerLabels.getOrElse(i) { prayerLabels[0] }

fun Preferences.alarmsEnabled(): Boolean {
    val explicit = this[stringPreferencesKey("enabled")]
    if (explicit != null) return explicit == "true"
    return prayers.any { value("mode$it", "mute") != "mute" }
}

fun Context.canRing() = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

fun Context.testOnce(): Boolean {
    if (!canRing() || !getSystemService(NotificationManager::class.java).areNotificationsEnabled()) return false
    return runCatching {
        getSystemService(AlarmManager::class.java).setAlarmClock(
            AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 6000, open(TEST)),
            event(TEST, 3, "test")
        )
    }.isSuccess
}

fun Context.stopAudio() {
    getSystemService(AlarmManager::class.java).cancel(event(TEST))
    stopService(Intent(this, AdhanService::class.java))
}

private fun channelLabel(id: String) = when (id) {
    "Adhan" -> "صلاة · الأذان"
    "Priere" -> "صلاة · قم إلى الصلاة"
    "Salat" -> "صلاة · الصلاة القادمة"
    "Rappels" -> "صلاة · التذكيرات"
    "Silence" -> "صلاة · الوضع الصامت"
    else -> "صلاة · $id"
}

fun Context.alertChannel(id: String, priority: Int = NotificationManager.IMPORTANCE_HIGH) {
    val ch = NotificationChannel(id, channelLabel(id), priority)
    if (id == "Adhan") ch.setSound(null, null)
    getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
}

fun Context.notice(id: Int, title: String, body: String, persistent: Boolean = false, route: String = "") {
    val group = if (persistent) "Salat" else "Rappels"
    alertChannel(group, if (persistent) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT)
    val manager = getSystemService(NotificationManager::class.java)
    if (manager.areNotificationsEnabled()) manager.notify(
        id,
        NotificationCompat.Builder(this, group)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setOnlyAlertOnce(true)
            .setGroup("salat_reminders")
            .setContentIntent(open(id, "open", route))
            .setOngoing(persistent)
            .setAutoCancel(!persistent)
            .build()
    )
}

/**
 * "Go pray": after the adhan, the app keeps calling (full screen) every few minutes until the
 * prayer is marked as prayed, at most goPrayMax times. Ids: 960+i alarm/notification,
 * 970+i "prayed" action, 980+i "later" action.
 */
object GoPray {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("gopray", Context.MODE_PRIVATE)
    fun schedule(ctx: Context, p: Preferences, i: Int, date: String, first: Boolean = false) {
        if (i !in prayers) return
        val key = "$date-$i"
        if (first) prefs(ctx).edit().clear().apply()
        val count = prefs(ctx).getInt(key, 0)
        if (count >= (p.value("goPrayMax", "3").toIntOrNull()?.coerceIn(1, 6) ?: 3)) return
        val delay = (p.value("goPrayDelay", "10").toLongOrNull() ?: 10L).coerceIn(3, 30)
        runCatching {
            ctx.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + delay * 60000,
                ctx.event(960 + i, i, "nudge", date)
            )
        }
    }

    fun bump(ctx: Context, i: Int, date: String) =
        prefs(ctx).edit().putInt("$date-$i", prefs(ctx).getInt("$date-$i", 0) + 1).apply()

    fun clear(ctx: Context, i: Int) {
        ctx.getSystemService(AlarmManager::class.java).cancel(ctx.event(960 + i))
        ctx.getSystemService(NotificationManager::class.java).cancel(960 + i)
        prefs(ctx).edit().clear().apply()
    }

    /** Full-screen call to go and pray, with "Prayed" / "Later" buttons. */
    fun notify(ctx: Context, i: Int, date: String, text: String) {
        ctx.alertChannel("Priere", NotificationManager.IMPORTANCE_HIGH)
        val open = ctx.open(960 + i, "gopray", "gopray$i")
        val n = NotificationCompat.Builder(ctx, "Priere")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup("salat_gopray")
            .setContentTitle(prayerLabel(i))
            .setContentText(text)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .addAction(0, "صليت", ctx.event(970 + i, i, "mark", date))
            .addAction(0, "لاحقاً", ctx.event(980 + i, i, "later", date))
            .build()
        if (ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            ctx.getSystemService(NotificationManager::class.java).notify(960 + i, n)
        }
    }
}

object Planner {
    @Synchronized fun sync(ctx: Context, p: Preferences) {
        val alarm = ctx.getSystemService(AlarmManager::class.java)
        val now = Instant.now()
        val schedule = p.schedule()
        val events = schedule.period(now)
        LivePrayerNotif.update(ctx, p, now)
        TravelSync.syncSchedule(ctx, p.value("autoTravel", "true") == "true")
        val enabled = p.alarmsEnabled() && ctx.canRing()
        val used = mutableSetOf<Int>()
        if (enabled) for ((i, time) in events) {
            fun plan(kind: String, index: Int, offset: Long, which: Int = i) {
                val at = time.plusMinutes(offset).toInstant()
                if (at <= now || at > now.plusSeconds(86400)) return
                val id = 100 + index * 10 + which
                if (!used.add(id)) return
                val info = AlarmManager.AlarmClockInfo(at.toEpochMilli(), ctx.open(id))
                runCatching { alarm.setAlarmClock(info, ctx.event(id, which, kind, time.toLocalDate().toString())) }
            }
            if (p.value("mode$i", "mute") != "mute" || p.value("silence") == "true" || p.value("persistent") == "true") plan("prayer", 0, 0)
            if (p.value("before$i") == "true") plan("before", 1, -(p.value("lead$i", "10").toLongOrNull() ?: 10L))
            if (p.value("after$i") == "true") plan("after", 2, 20)
            if ((i == 0 || i == 3) && p.value("adhkar$i") == "true") plan("adhkar", 4, 15)
            if (i == 2 && time.dayOfWeek == DayOfWeek.FRIDAY && p.value("friday") == "true") plan("friday", 3, -60)
            val sh = p.value("shift", "0").toIntOrNull() ?: 0
            val isRam = time.toLocalDate().lunar(sh).month == 9
            if (isRam && i == 0 && p.value("suhourReminder") == "true") plan("suhour", 5, -40)
            if (isRam && i == 4 && p.value("iftarReminder") == "true") plan("iftar", 5, -10)
            if (i == 5 && p.value("fastReminder") == "true" && recommendedFasts(time.toLocalDate().plusDays(1), sh).any { it != FastKind.RAMADAN }) plan("fast", 5, 0)
            if (i == 5 && p.value("khatmReminder") == "true") plan("khatm", 6, 30)
            val iqamaMins = p.iqamaMinutes(i)
            if (iqamaMins >= 5L && p.value("iqamaNotify", "true") == "true") plan("iqama", 7, iqamaMins - 3L)
        }
        for (index in 0..7) for (i in prayers) {
            val id = 100 + index * 10 + i
            if (id !in used) alarm.cancel(ctx.event(id))
        }
    }
}

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var store: DataStore<Preferences>
    @Inject lateinit var db: SalatDb
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        // Hold a partial wakelock across the async coroutine so the CPU never sleeps
        // between AlarmReceiver returning and AdhanService acquiring its own wakelock.
        val rxWake = runCatching {
            ctx.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "salat:alarm_rx")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(30_000L)
                }
        }.getOrNull()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val p = store.data.first()
                val kind = intent.getStringExtra("kind")
                val i = intent.getIntExtra("i", 0)
                val id = intent.getIntExtra("id", 0)
                val date = intent.getStringExtra("date").orEmpty()
                val test = id == TEST && kind == "test"
                if (test) ctx.getSystemService(AlarmManager::class.java).cancel(ctx.event(TEST))
                if (kind == "restore" || kind == "unmute") Silence.restore(ctx)
                if (kind == "live_notif") {
                    LivePrayerNotif.update(ctx, p)
                    com.tsouli.salat.widget.refreshWidget(ctx)
                    return@launch
                }
                if (test || p.alarmsEnabled() || kind == "mark" || kind == "later") {
                    val label = prayerLabel(i)
                    when (kind) {
                        "test", "prayer" -> {
                            val doSilence = !test && p.value("silence") == "true"
                            if (test || p.value("mode$i") == "sound") {
                                val service = Intent(ctx, AdhanService::class.java)
                                    .putExtra("test", test)
                                    .putExtra("i", i)
                                    .putExtra("silenceAfter", doSilence)
                                runCatching { ContextCompat.startForegroundService(ctx, service) }
                                    .onFailure {
                                        ctx.notice(904, "صلاة", label)
                                        if (doSilence) Silence.begin(ctx, p, i)
                                    }
                            } else {
                                if (p.value("mode$i") == "notify") ctx.notice(id, "صلاة", label)
                                if (doSilence) Silence.begin(ctx, p, i)
                            }
                            if (!test && p.value("goPray") == "true") GoPray.schedule(ctx, p, i, date, first = true)
                        }
                        "nudge" -> if (db.logs().range(date, date).first().none { it.prayer == i && it.status != "missed" }) {
                            GoPray.bump(ctx, i, date)
                            GoPray.notify(ctx, i, date, "اترك ما بيدك وقم إلى الصلاة")
                            GoPray.schedule(ctx, p, i, date)
                        }
                        "mark" -> {
                            db.logs().save(com.tsouli.salat.core.database.PrayerLog(date, i, "done"))
                            GoPray.clear(ctx, i)
                            ctx.getSystemService(NotificationManager::class.java).cancel(120 + i)
                        }
                        "later" -> ctx.getSystemService(NotificationManager::class.java).cancel(960 + i)
                        "before" -> ctx.notice(id, label, "بعد ${p.value("lead$i", "10")} دقيقة")
                        "after" -> if (db.logs().range(date, date).first().none { it.prayer == i }) GoPray.notify(ctx, i, date, "هل صليت؟")
                        "adhkar" -> ctx.notice(id, "صلاة", if (i == 0) "أذكار الصباح" else "أذكار المساء", route = if (i == 0) "dhikr27" else "dhikr-2")
                        "friday" -> ctx.notice(id, "الجمعة", "سورة الكهف والصلاة على النبي")
                        "suhour" -> ctx.notice(id, "السحور", "الإمساك بعد 30 دقيقة", route = "ramadan")
                        "iftar" -> ctx.notice(id, "الإفطار", "الإفطار بعد 10 دقائق", route = "ramadan")
                        "fast" -> ctx.notice(id, "صيام مستحب غداً", "تذكير بصيام الغد", route = "calendar")
                        "khatm" -> ctx.notice(id, "ورد اليوم", "تابع خطة الختم اليومية", route = "khatm")
                        "iqama" -> ctx.notice(id, "إقامة $label", "الإقامة بعد 3 دقائق", route = "prayer")
                    }
                }
                if (!test) {
                    Planner.sync(ctx, p)
                    com.tsouli.salat.widget.refreshWidget(ctx)
                }
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) Silence.restore(ctx)
            } finally {
                runCatching { if (rxWake?.isHeld == true) rxWake.release() }
                pending.finish()
            }
        }
    }
}

object Silence {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("silence", Context.MODE_PRIVATE)
    fun until(ctx: Context) = prefs(ctx).getLong("until", 0L)
    fun begin(ctx: Context, p: Preferences, i: Int) {
        val audio = ctx.getSystemService(AudioManager::class.java)
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || !ctx.canRing()) return
        val friday = i == 2 && LocalDate.now().dayOfWeek == DayOfWeek.FRIDAY
        val mins = if (friday) (p.value("fridayDuration", "40").toLongOrNull() ?: 40L).coerceIn(10, 90)
        else (p.value("duration", "20").toLongOrNull() ?: 20L).coerceIn(5, 60)
        val until = System.currentTimeMillis() + mins * 60000
        runCatching {
            ctx.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, until, ctx.event(910, 0, "restore"))
            prefs(ctx).edit().putLong("until", until).commit()
            audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            ctx.alertChannel("Silence", NotificationManager.IMPORTANCE_LOW)
            ctx.getSystemService(NotificationManager::class.java).notify(
                910,
                NotificationCompat.Builder(ctx, "Silence")
                    .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
                    .setContentTitle("الوضع الصامت")
                    .setGroup("salat_silence")
                    .addAction(0, "إعادة الصوت", ctx.event(911, 0, "unmute"))
                    .setOngoing(true)
                    .build()
            )
        }.onFailure { restore(ctx) }
    }

    fun restore(ctx: Context) {
        if (until(ctx) == 0L) return
        val am = ctx.getSystemService(AudioManager::class.java)
        if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) runCatching { am.ringerMode = AudioManager.RINGER_MODE_NORMAL }
        prefs(ctx).edit().clear().apply()
        ctx.getSystemService(NotificationManager::class.java).cancel(910)
        ctx.getSystemService(AlarmManager::class.java).cancel(ctx.event(910))
    }
}

data class Playing(val i: Int, val test: Boolean)

@AndroidEntryPoint
class AdhanService : Service() {
    companion object {
        val playing = MutableStateFlow<Playing?>(null)
    }

    @Inject lateinit var store: DataStore<Preferences>
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var playJob: Job? = null
    private var player: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusReq: AudioFocusRequest? = null
    private var mediaSession: MediaSession? = null
    private var pendingSilencePrayer: Int = -1
    private var cachedPrefs: Preferences? = null

    private fun startFg(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, PLAY, notification, type)
    }

    private fun setMediaDataSource(mp: MediaPlayer, source: String, i: Int) {
        val rawRes = adhanRawRes(source, i)
        if (rawRes != null) {
            resources.openRawResourceFd(rawRes).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
        } else {
            mp.setDataSource(this, adhanUri(source, i))
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            stopSelf()
            return START_NOT_STICKY
        }
        // Acquire CPU wakelock immediately so the device cannot sleep before playback starts.
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "salat:adhan")
                ?.apply { setReferenceCounted(false) }
        }
        runCatching { wakeLock?.acquire(12 * 60 * 1000L) }

        val i = intent?.getIntExtra("i", 0) ?: 0
        val test = intent?.getBooleanExtra("test", false) == true
        pendingSilencePrayer = if (!test && intent?.getBooleanExtra("silenceAfter", false) == true) i else -1
        alertChannel("Adhan")
        val stop = PendingIntent.getService(this, PLAY, Intent(this, AdhanService::class.java).setAction("stop"), FLAGS)
        val open = open(PLAY, "ring")
        val initialTitle = if (test) "أذان · تجربة" else prayerLabel(i)
        val builder = NotificationCompat.Builder(this, "Adhan")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setGroup("salat_adhan_standalone")
            .setSmallIcon(R.drawable.ic_notif_mosque)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle(initialTitle)
            .addAction(0, "إيقاف", stop)
        startFg(builder.build())
        playing.value = Playing(i, test)

        // Keep an active MediaSession so Android/One UI treats AdhanService as live media playback
        // and never throttles or suspends audio when the screen sleeps.
        runCatching {
            if (mediaSession == null) {
                mediaSession = MediaSession(this, "SalatAdhan").apply {
                    isActive = true
                }
            }
            mediaSession?.setPlaybackState(
                PlaybackState.Builder()
                    .setState(PlaybackState.STATE_PLAYING, 0L, 1f)
                    .build()
            )
        }

        // Bring the full-screen Adhan page to the front even when the user is inside another app.
        runCatching {
            val launch = Intent(this, MainActivity::class.java)
                .setAction("ring")
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            startActivity(launch)
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        runCatching {
            val am = getSystemService(AudioManager::class.java)
            focusReq?.let { am?.abandonAudioFocusRequest(it) }
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener {
                    // Never pause or stop Adhan on transient focus changes; keep playing until the end.
                }
                .build()
            focusReq = req
            am?.requestAudioFocus(req)
        }

        playJob?.cancel()
        playJob = scope.launch {
            val p = withContext(Dispatchers.IO) { store.data.first() }
            cachedPrefs = p
            val source = p.value("sound$i")
            val savedVol = (p.value("volume$i", "80").toFloatOrNull() ?: 80f).coerceIn(5f, 100f) / 100f
            val vol = if (test) savedVol.coerceAtLeast(0.55f) else savedVol
            val fade = !test && p.value("fade$i") == "true"
            runCatching {
                player?.release()
                player = MediaPlayer().also { mp ->
                    var retriedDefault = false
                    mp.isLooping = false
                    mp.setWakeMode(this@AdhanService, PowerManager.PARTIAL_WAKE_LOCK)
                    mp.setAudioAttributes(attrs)
                    setMediaDataSource(mp, source, i)
                    mp.setOnCompletionListener {
                        Log.i("AdhanService", "Adhan completed naturally (prayer=$i, test=$test)")
                        stopSelf()
                    }
                    // A deleted phone file or decode error falls back to the bundled adhan instead of silence.
                    mp.setOnErrorListener { _, what, extra ->
                        Log.w("AdhanService", "MediaPlayer error what=$what extra=$extra source=$source")
                        if (!retriedDefault && source.isNotEmpty()) {
                            retriedDefault = true
                            runCatching {
                                mp.reset()
                                mp.isLooping = false
                                mp.setWakeMode(this@AdhanService, PowerManager.PARTIAL_WAKE_LOCK)
                                mp.setAudioAttributes(attrs)
                                setMediaDataSource(mp, "", i)
                                mp.prepareAsync()
                            }.onFailure { stopSelf() }
                        } else stopSelf()
                        true
                    }
                    mp.setOnPreparedListener {
                        val start = if (fade) vol * 0.25f else vol
                        it.setVolume(start, start)
                        it.start()
                        if (fade) scope.launch {
                            repeat(8) { step ->
                                delay(500)
                                val gain = vol * (0.25f + 0.75f * (step + 1) / 8f)
                                runCatching { mp.setVolume(gain, gain) }
                            }
                        }
                    }
                    mp.prepareAsync()
                }
            }.onFailure {
                Log.e("AdhanService", "Failed to start Adhan playback", it)
                stopSelf()
            }
            // Play all the way to onCompletion (10 min safety cap only — never cut off early).
            delay(600000L)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { player?.release() }
        player = null
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        runCatching { focusReq?.let { getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(it) } }
        focusReq = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
        val silencePrayer = pendingSilencePrayer
        val prefs = cachedPrefs
        pendingSilencePrayer = -1
        cachedPrefs = null
        playing.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (silencePrayer >= 0 && prefs != null) {
            Silence.begin(applicationContext, prefs, silencePrayer)
        }
        super.onDestroy()
    }
}
