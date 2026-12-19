package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.work.*
import com.tsouli.salat.R
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.feature.hijri
import com.tsouli.salat.feature.hm
import com.tsouli.salat.feature.schedule
import com.tsouli.salat.scheduling.*
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Option B 4x1 Live Prayer Widget:
 * Native XML RemoteViews (razor-sharp corners, forced RTL, zero bitmap stretching).
 * Mirrors the live notification without action buttons + sleek bottom progress bar.
 * - Normal: themed glass/OLED/paper/sky card + emerald badge & bar
 * - Near Adhan (<= 30 min): full crimson red card (#D32F2F) + crisp white text/badge/bar
 * - Iqama / After Adhan: warm gold badge & bar (Iqama countdown or + elapsed)
 * - Tap anywhere -> opens مواقيت الصلاة (route = "prayer")
 */
class NextReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateNextWidgets(context, appWidgetManager, appWidgetIds)
                val p = context.preferences.data.first()
                LivePrayerNotif.update(context, p)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ensureWidgetPeriodicWork(context)
    }

    override fun onDisabled(context: Context) {
        maybeCancelWidgetPeriodicWork(context)
        super.onDisabled(context)
    }
}

internal fun ensureWidgetPeriodicWork(context: Context) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "widget",
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<Refresh>(15, TimeUnit.MINUTES).build()
    )
}

internal fun maybeCancelWidgetPeriodicWork(context: Context) {
    val mgr = AppWidgetManager.getInstance(context)
    val anyActive = mgr.getAppWidgetIds(ComponentName(context, NextReceiver::class.java)).isNotEmpty() ||
        mgr.getAppWidgetIds(ComponentName(context, TodayReceiver::class.java)).isNotEmpty() ||
        mgr.getAppWidgetIds(ComponentName(context, VerseReceiver::class.java)).isNotEmpty()
    if (!anyActive) {
        WorkManager.getInstance(context).cancelUniqueWork("widget")
    }
}

internal suspend fun updateNextWidgets(
    context: Context,
    mgr: AppWidgetManager = AppWidgetManager.getInstance(context),
    ids: IntArray = mgr.getAppWidgetIds(ComponentName(context, NextReceiver::class.java))
) {
    if (ids.isEmpty()) return
    val p = context.preferences.data.first()
    val schedule = p.schedule()
    val now = Instant.now()
    val state = resolveLiveNotifState(
        schedule = schedule,
        now = now,
        iqamaMinutesFor = { idx -> p.iqamaMinutes(idx) }
    )
    val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    val shift = p.value("shift", "0").toIntOrNull() ?: 0
    val styleId = resolveWidgetStyleId(p)

    val isNear = state.mode == LiveNotifMode.NEAR_ADHAN
    val isGold = state.mode == LiveNotifMode.IQAMA_COUNTDOWN || state.mode == LiveNotifMode.AFTER_ADHAN
    val isLight = !isNear && styleId == "paper"

    val bgRes = when {
        isNear -> R.drawable.bg_widget_red
        styleId == "oled_gold" -> R.drawable.bg_widget_oled
        styleId == "paper" -> R.drawable.bg_widget_paper
        styleId == "sky" -> R.drawable.bg_widget_sky
        else -> R.drawable.bg_widget_glass_dark
    }
    val iconBoxRes = when {
        isNear -> R.drawable.bg_widget_icon_red
        isGold || styleId == "oled_gold" -> R.drawable.bg_widget_icon_gold
        else -> R.drawable.bg_widget_icon_emerald
    }
    val badgeRes = when {
        isNear -> R.drawable.bg_widget_badge_red
        isGold || styleId == "oled_gold" -> R.drawable.bg_widget_badge_gold
        else -> R.drawable.bg_widget_badge_emerald
    }

    val textPrimary = if (isLight) 0xFF1B2A24.toInt() else Color.WHITE
    val textMeta = when {
        isNear -> 0xEBFFFFFF.toInt()
        isLight -> 0xFF5B6D65.toInt()
        styleId == "oled_gold" -> 0xFFC2B59B.toInt()
        else -> 0xFFC2DDD7.toInt()
    }
    val accentTint = when {
        isNear -> Color.WHITE
        isGold || styleId == "oled_gold" -> if (isLight) 0xFF8A6400.toInt() else 0xFFF6D365.toInt()
        isLight -> 0xFF0B5D4E.toInt()
        else -> 0xFF7EF2D4.toInt()
    }

    val metaLine = "${today.hijri(shift)} · ${schedule.place.arabic}"
    val prayerLine = if (state.mode == LiveNotifMode.IQAMA_COUNTDOWN) {
        "إقامة ${prayerLabel(state.prayerIndex)}، ${state.prayerTime.hm()}"
    } else {
        "${prayerLabel(state.prayerIndex)}، ${state.prayerTime.hm()}"
    }
    val sign = liveNotifSign(state.countDown)
    val elapsedNow = SystemClock.elapsedRealtime()
    val chronoBase = if (state.countDown) elapsedNow + state.offsetMillis else elapsedNow - state.offsetMillis
    val progress = state.progressPercent(now)

    val openPrayer = context.open(931, "open", "prayer")

    val views = RemoteViews(context.packageName, R.layout.widget_next_4x1).apply {
        setInt(R.id.widget_root, "setBackgroundResource", bgRes)
        setInt(R.id.widget_icon_box, "setBackgroundResource", iconBoxRes)
        setInt(R.id.widget_icon, "setColorFilter", accentTint)
        setInt(R.id.widget_badge, "setBackgroundResource", badgeRes)

        setTextViewText(R.id.widget_meta, metaLine)
        setTextColor(R.id.widget_meta, textMeta)

        setTextViewText(R.id.widget_prayer, prayerLine)
        setTextColor(R.id.widget_prayer, textPrimary)

        setTextViewText(R.id.widget_sign, sign)
        setTextColor(R.id.widget_sign, accentTint)
        setTextColor(R.id.widget_chrono, accentTint)
        setChronometer(R.id.widget_chrono, chronoBase, null, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setChronometerCountDown(R.id.widget_chrono, state.countDown)
        }

        val showRed = isNear
        val showGold = !isNear && (isGold || styleId == "oled_gold")
        val showEmerald = !showRed && !showGold
        setViewVisibility(R.id.widget_progress_emerald, if (showEmerald) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_progress_red, if (showRed) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_progress_gold, if (showGold) View.VISIBLE else View.GONE)
        setProgressBar(R.id.widget_progress_emerald, 100, progress, false)
        setProgressBar(R.id.widget_progress_red, 100, progress, false)
        setProgressBar(R.id.widget_progress_gold, 100, progress, false)

        setOnClickPendingIntent(R.id.widget_root, openPrayer)
    }

    for (appWidgetId in ids) {
        mgr.updateAppWidget(appWidgetId, views)
    }
}

class Refresh(private val ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        refreshWidget(ctx)
        return Result.success()
    }
}

suspend fun refreshWidget(ctx: Context) {
    updateNextWidgets(ctx)
    refreshExtraWidgets(ctx)
    refreshTasbih(ctx)
}
