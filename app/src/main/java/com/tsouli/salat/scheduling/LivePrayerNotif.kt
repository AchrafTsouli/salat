package com.tsouli.salat.scheduling

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.Schedule
import com.tsouli.engine.prayers
import com.tsouli.salat.R
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.feature.hijri
import com.tsouli.salat.feature.hm
import com.tsouli.salat.feature.schedule
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

enum class LiveNotifMode { NORMAL, NEAR_ADHAN, AFTER_ADHAN }

data class LiveNotifState(
    val mode: LiveNotifMode,
    val prayerIndex: Int,
    val prayerTime: ZonedDateTime,
    val countDown: Boolean,
    val offsetMillis: Long,
    val nextTransitionAt: Instant
)

/** Sign shown before the chronometer: `-` while counting down before Adhan, `+` while counting up after Adhan. */
internal fun liveNotifSign(countDown: Boolean): String = if (countDown) "-" else "+"

/**
 * Resolves the exact live prayer notification state at [now]:
 * - [LiveNotifMode.AFTER_ADHAN]: for [afterMinutes] (30 min) after an obligatory prayer starts,
 *   displays `+ elapsed` counting UP for that prayer, then transitions to the next prayer.
 * - [LiveNotifMode.NEAR_ADHAN]: within [nearMinutes] (15 min) before the next prayer,
 *   displays `- remaining` counting DOWN on a full red notification card.
 * - [LiveNotifMode.NORMAL]: otherwise displays `- remaining` counting DOWN in normal color.
 */
internal fun resolveLiveNotifState(
    schedule: Schedule,
    now: Instant,
    nearMinutes: Long = 15L,
    afterMinutes: Long = 30L
): LiveNotifState {
    val events = schedule.period(now).filter { it.first in prayers }
    val prev = events.lastOrNull { !it.second.toInstant().isAfter(now) }
    val next = events.first { it.second.toInstant().isAfter(now) }

    if (prev != null) {
        val elapsed = Duration.between(prev.second.toInstant(), now)
        val afterLimit = Duration.ofMinutes(afterMinutes)
        if (!elapsed.isNegative && elapsed < afterLimit) {
            return LiveNotifState(
                mode = LiveNotifMode.AFTER_ADHAN,
                prayerIndex = prev.first,
                prayerTime = prev.second,
                countDown = false,
                offsetMillis = elapsed.toMillis(),
                nextTransitionAt = prev.second.toInstant().plus(afterLimit)
            )
        }
    }

    val remaining = Duration.between(now, next.second.toInstant()).coerceAtLeast(Duration.ZERO)
    val nearThreshold = Duration.ofMinutes(nearMinutes)
    return if (remaining <= nearThreshold) {
        LiveNotifState(
            mode = LiveNotifMode.NEAR_ADHAN,
            prayerIndex = next.first,
            prayerTime = next.second,
            countDown = true,
            offsetMillis = remaining.toMillis(),
            nextTransitionAt = next.second.toInstant()
        )
    } else {
        LiveNotifState(
            mode = LiveNotifMode.NORMAL,
            prayerIndex = next.first,
            prayerTime = next.second,
            countDown = true,
            offsetMillis = remaining.toMillis(),
            nextTransitionAt = next.second.toInstant().minus(nearThreshold)
        )
    }
}

/**
 * Lightweight foreground service used during the 15-minute [LiveNotifMode.NEAR_ADHAN] window so
 * Android / Samsung One UI honors [NotificationCompat.Builder.setColorized] and paints the entire
 * notification card solid red edge-to-edge.
 */
class LivePrayerService : Service() {
    companion object {
        const val ACTION_START_RED = "com.tsouli.salat.LIVE_RED"
        const val ACTION_DETACH = "com.tsouli.salat.LIVE_DETACH"
        const val ACTION_REMOVE = "com.tsouli.salat.LIVE_REMOVE"
        @Volatile var active: Boolean = false
        @Volatile var pendingNotification: Notification? = null
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DETACH -> {
                active = false
                pendingNotification = null
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REMOVE -> {
                active = false
                pendingNotification = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        val notif = pendingNotification
        if (notif == null) {
            active = false
            stopSelf()
            return START_NOT_STICKY
        }
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        runCatching {
            ServiceCompat.startForeground(this, LivePrayerNotif.NOTIF_ID, notif, type)
            active = true
        }.onFailure {
            active = false
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        active = false
        super.onDestroy()
    }
}

object LivePrayerNotif {
    private const val LEGACY_CHANNEL_ID = "SalatLive"
    const val CHANNEL_ID = "SalatLive2"
    const val NOTIF_ID = 903
    const val ALARM_ID = 905
    private const val COLOR_NEAR_RED = 0xFFD32F2F.toInt()
    private const val COLOR_NORMAL_TEAL = 0xFF0E7C6B.toInt()
    private const val COLOR_WHITE_META = 0xEBFFFFFF.toInt()

    private fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
        val ch = NotificationChannel(CHANNEL_ID, "صلاة · المؤقت المباشر", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    fun cancel(ctx: Context) {
        if (LivePrayerService.active) {
            runCatching {
                ctx.startService(Intent(ctx, LivePrayerService::class.java).setAction(LivePrayerService.ACTION_REMOVE))
            }
        }
        LivePrayerService.pendingNotification = null
        ctx.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        ctx.getSystemService(AlarmManager::class.java).cancel(ctx.liveNotifIntent())
    }

    private fun buildNotification(
        ctx: Context,
        state: LiveNotifState,
        metaLine: String,
        prayerLine: String,
        chronoBase: Long,
        useFallbackRedBg: Boolean
    ): Notification {
        val isNear = state.mode == LiveNotifMode.NEAR_ADHAN
        val sign = liveNotifSign(state.countDown)

        val views = RemoteViews(ctx.packageName, R.layout.notif_prayer_live).apply {
            setTextViewText(R.id.notif_meta, metaLine)
            setTextViewText(R.id.notif_prayer, prayerLine)
            setTextViewText(R.id.notif_sign, sign)
            setChronometer(R.id.notif_chrono, chronoBase, null, true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setChronometerCountDown(R.id.notif_chrono, state.countDown)
            }
            if (isNear) {
                if (useFallbackRedBg) {
                    setInt(R.id.notif_root, "setBackgroundResource", R.drawable.bg_notif_red)
                }
                setTextColor(R.id.notif_prayer, Color.WHITE)
                setTextColor(R.id.notif_sign, Color.WHITE)
                setTextColor(R.id.notif_chrono, Color.WHITE)
                setTextColor(R.id.notif_meta, COLOR_WHITE_META)
            }
        }

        val extras = android.os.Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
        }

        return NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_mosque)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setContentTitle(prayerLine)
            .setContentText(metaLine)
            .setColor(if (isNear) COLOR_NEAR_RED else COLOR_NORMAL_TEAL)
            .setColorized(isNear)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setGroup("salat_live_standalone")
            .setSortKey("000")
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addExtras(extras)
            .setContentIntent(ctx.open(NOTIF_ID, "open", "home"))
            .addAction(0, "افتح صلاة", ctx.open(NOTIF_ID + 10, "open", "home"))
            .addAction(0, "تحديث الموقع", ctx.open(NOTIF_ID + 11, "open", "place"))
            .build()
    }

    fun update(ctx: Context, p: Preferences, now: Instant = Instant.now()) {
        if (p.value("persistent") != "true") {
            cancel(ctx)
            return
        }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        ensureChannel(ctx)

        val schedule = p.schedule()
        val state = resolveLiveNotifState(schedule, now)
        val zone = schedule.place.zoneAt(LocalDate.now())
        val today = now.atZone(zone).toLocalDate()
        val shift = p.value("shift", "0").toIntOrNull() ?: 0
        val metaLine = "${today.hijri(shift)}  |  ${schedule.place.arabic}"
        val prayerLine = "${prayerLabel(state.prayerIndex)}، ${state.prayerTime.hm()}"

        val elapsedNow = SystemClock.elapsedRealtime()
        val chronoBase = if (state.countDown) elapsedNow + state.offsetMillis else elapsedNow - state.offsetMillis

        if (state.mode == LiveNotifMode.NEAR_ADHAN) {
            val fgsNotif = buildNotification(ctx, state, metaLine, prayerLine, chronoBase, useFallbackRedBg = false)
            LivePrayerService.pendingNotification = fgsNotif
            val started = runCatching {
                ContextCompat.startForegroundService(
                    ctx,
                    Intent(ctx, LivePrayerService::class.java).setAction(LivePrayerService.ACTION_START_RED)
                )
            }.isSuccess
            if (!started) {
                LivePrayerService.pendingNotification = null
                val fallback = buildNotification(ctx, state, metaLine, prayerLine, chronoBase, useFallbackRedBg = true)
                nm.notify(NOTIF_ID, fallback)
            }
        } else {
            if (LivePrayerService.active) {
                runCatching {
                    ctx.startService(Intent(ctx, LivePrayerService::class.java).setAction(LivePrayerService.ACTION_DETACH))
                }
            }
            val notif = buildNotification(ctx, state, metaLine, prayerLine, chronoBase, useFallbackRedBg = false)
            nm.notify(NOTIF_ID, notif)
        }

        // Schedule exact next state transition (T-15min -> red card, T -> +countup, T+30min -> next prayer)
        val triggerAt = state.nextTransitionAt.toEpochMilli().coerceAtLeast(System.currentTimeMillis() + 5000L)
        val am = ctx.getSystemService(AlarmManager::class.java)
        runCatching {
            if (ctx.canRing()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, ctx.liveNotifIntent())
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, ctx.liveNotifIntent())
            }
        }
    }
}
