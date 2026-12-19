package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.ui.unit.*
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.tsouli.engine.prayers
import com.tsouli.salat.MainActivity
import com.tsouli.salat.R
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.core.designsystem.Sky
import com.tsouli.salat.feature.*
import com.tsouli.salat.scheduling.*
import java.time.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Native XML Today's 5-Prayer Bar Widget:
 * Razor-sharp RTL layout, synced with resolveLiveNotifState (-30m red card, Iqama/+30m gold),
 * tapping anywhere opens مواقيت الصلاة (route = "prayer").
 */
class TodayReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateTodayWidgets(context, appWidgetManager, appWidgetIds)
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

internal suspend fun updateTodayWidgets(
    context: Context,
    mgr: AppWidgetManager = AppWidgetManager.getInstance(context),
    ids: IntArray = mgr.getAppWidgetIds(ComponentName(context, TodayReceiver::class.java))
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
    val times = schedule.times(today)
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
    val badgeRes = when {
        isNear -> R.drawable.bg_widget_badge_red
        isGold || styleId == "oled_gold" -> R.drawable.bg_widget_badge_gold
        else -> R.drawable.bg_widget_badge_emerald
    }

    val textPrimary = if (isLight) 0xFF1B2A24.toInt() else Color.WHITE
    val textMeta = when {
        isNear -> 0xEBFFFFFF.toInt()
        isLight -> 0xFF5B6D65.toInt()
        else -> 0xFFC2DDD7.toInt()
    }
    val badgeFg = when {
        isNear -> Color.WHITE
        isGold || styleId == "oled_gold" -> if (isLight) 0xFF8A6400.toInt() else 0xFFF6D365.toInt()
        isLight -> 0xFF0B5D4E.toInt()
        else -> 0xFF7EF2D4.toInt()
    }

    val sign = liveNotifSign(state.countDown)
    val elapsedNow = SystemClock.elapsedRealtime()
    val chronoBase = if (state.countDown) elapsedNow + state.offsetMillis else elapsedNow - state.offsetMillis
    val metaPrefix = if (state.mode == LiveNotifMode.IQAMA_COUNTDOWN) {
        "إقامة ${prayerLabel(state.prayerIndex)} · "
    } else ""
    val metaLine = "$metaPrefix${today.hijri(shift)} · ${schedule.place.arabic}"

    val pillIds = intArrayOf(R.id.pill_0, R.id.pill_1, R.id.pill_2, R.id.pill_3, R.id.pill_4)
    val lblIds = intArrayOf(R.id.pill_lbl_0, R.id.pill_lbl_1, R.id.pill_lbl_2, R.id.pill_lbl_3, R.id.pill_lbl_4)
    val tmIds = intArrayOf(R.id.pill_tm_0, R.id.pill_tm_1, R.id.pill_tm_2, R.id.pill_tm_3, R.id.pill_tm_4)

    val openPrayer = context.open(932, "open", "prayer")

    val views = RemoteViews(context.packageName, R.layout.widget_today_bar).apply {
        setInt(R.id.today_root, "setBackgroundResource", bgRes)
        setInt(R.id.today_badge, "setBackgroundResource", badgeRes)
        setTextViewText(R.id.today_meta, metaLine)
        setTextColor(R.id.today_meta, textMeta)
        setTextViewText(R.id.today_sign, sign)
        setTextColor(R.id.today_sign, badgeFg)
        setTextColor(R.id.today_chrono, badgeFg)
        setChronometer(R.id.today_chrono, chronoBase, null, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setChronometerCountDown(R.id.today_chrono, state.countDown)
        }

        prayers.forEachIndexed { idx, pIdx ->
            val active = pIdx == state.prayerIndex
            val pillBg = when {
                active && isNear -> R.drawable.bg_widget_badge_red
                active && (isGold || styleId == "oled_gold") -> R.drawable.bg_widget_badge_gold
                active -> R.drawable.bg_widget_pill_active
                else -> R.drawable.bg_widget_pill_idle
            }
            setInt(pillIds[idx], "setBackgroundResource", pillBg)
            setTextViewText(lblIds[idx], shortPrayerName(pIdx))
            setTextViewText(tmIds[idx], times[pIdx].hm())
            setTextColor(lblIds[idx], if (active) Color.WHITE else textMeta)
            setTextColor(tmIds[idx], if (active) Color.WHITE else textPrimary)
        }

        setOnClickPendingIntent(R.id.today_root, openPrayer)
    }

    for (appWidgetId in ids) {
        mgr.updateAppWidget(appWidgetId, views)
    }
}

// Responsive Daily Verse Widget (4x1 compact strip <-> 4x2 full card), Warsh/Hafs aware
class VerseWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 55.dp), DpSize(240.dp, 110.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val riwaya = p.riwaya()
        val today = LocalDate.now()
        val maxId = if (riwaya == "warsh") 6214L else 6236L
        val verseId = Math.floorMod(today.toEpochDay(), maxId).toInt() + 1
        val (ref, text) = loadVerseForWidget(context, verseId, riwaya)
        val spec = resolveWidgetSpec(context, p, Sky.FAJR)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("route", "read$verseId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            val compact = LocalSize.current.height < 95.dp
            val bgBmp = renderWidgetBackground(
                spec = spec,
                sky = Sky.FAJR,
                widthPx = 680,
                heightPx = if (compact) 150 else 300,
                cornerRadiusPx = if (compact) 48f else 54f
            )
            val primaryText = ColorProvider(spec.textPrimary)
            val mutedText = ColorProvider(spec.textMuted)
            val badgeBg = ColorProvider(spec.badgeBg)
            val badgeFg = ColorProvider(spec.badgeFg)

            Box(
                GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity(openIntent))
            ) {
                Image(
                    provider = ImageProvider(bgBmp),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
                Column(
                    GlanceModifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "آية اليوم · $ref",
                            GlanceModifier.defaultWeight(),
                            style = TextStyle(color = mutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        Box(
                            GlanceModifier
                                .background(badgeBg)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("المصحف", style = TextStyle(color = badgeFg, fontSize = 10.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                    Spacer(GlanceModifier.height(if (compact) 4.dp else 8.dp))
                    Text(
                        text,
                        style = TextStyle(
                            color = primaryText,
                            fontSize = if (compact) 14.sp else 17.sp,
                            textAlign = TextAlign.End
                        ),
                        maxLines = if (compact) 1 else 3
                    )
                }
            }
        }
    }
}

private fun loadVerseForWidget(ctx: Context, verseId: Int, riwaya: String): Pair<String, String> {
    val (asset, file) = if (riwaya == "warsh") "warsh.sqlite" to "warsh-2.sqlite" else "quran.sqlite" to HAFS_DB
    return ctx.openAssetDb(asset, file).use { db ->
        db.rawQuery("SELECT s, n, text FROM ayah WHERE id = ?", arrayOf(verseId.toString())).use { c ->
            if (c.moveToFirst()) "${c.getInt(0)}:${c.getInt(1)}" to c.getString(2) else "1:1" to ""
        }
    }
}

class VerseReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = VerseWidget()
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ensureWidgetPeriodicWork(context)
    }
    override fun onDisabled(context: Context) {
        maybeCancelWidgetPeriodicWork(context)
        super.onDisabled(context)
    }
}

suspend fun refreshExtraWidgets(ctx: Context) {
    updateTodayWidgets(ctx)
    val mgr = AppWidgetManager.getInstance(ctx)
    if (mgr.getAppWidgetIds(ComponentName(ctx, VerseReceiver::class.java)).isNotEmpty()) VerseWidget().updateAll(ctx)
}
