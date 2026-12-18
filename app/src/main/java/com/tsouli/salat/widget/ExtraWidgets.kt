package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.core.designsystem.Sky
import com.tsouli.salat.feature.*
import com.tsouli.salat.scheduling.*
import java.time.*
import kotlinx.coroutines.flow.first

// Responsive Today's Prayer Times Widget (4x1 compact pill bar <-> 4x2 flagship card)
class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 55.dp), DpSize(240.dp, 110.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val schedule = p.schedule()
        val now = Instant.now()
        val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
        val shift = p.value("shift", "0").toIntOrNull() ?: 0
        val times = schedule.times(today)
        val next = schedule.period(now).filter { it.first in prayers }.first { it.second.toInstant() > now }
        val sky = when (next.first) {
            0 -> Sky.FAJR
            2 -> Sky.DOHR
            3 -> Sky.ASR
            4 -> Sky.MAGHRIB
            else -> Sky.ISHA
        }
        val spec = resolveWidgetSpec(context, p, sky)
        val chronoRv = buildWidgetChronometer(context, next.second.toInstant(), spec.badgeFg)
        val fiveIndices = prayers // 0=Fajr, 2=Dhuhr, 3=Asr, 4=Maghrib, 5=Isha

        provideContent {
            val compact = LocalSize.current.height < 95.dp || spec.compactPillOnly
            val bgBmp = renderWidgetBackground(
                spec = spec,
                sky = sky,
                widthPx = 680,
                heightPx = if (compact) 150 else 310,
                cornerRadiusPx = if (compact) 74f else 56f
            )
            val primaryText = ColorProvider(spec.textPrimary)
            val mutedText = ColorProvider(spec.textMuted)
            val pillBg = ColorProvider(spec.pillBg)
            val activeBg = ColorProvider(spec.activePillBg)
            val activeFg = ColorProvider(spec.activePillFg)
            val badgeBg = ColorProvider(spec.badgeBg)

            Box(
                GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity<MainActivity>())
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
                        .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!compact) {
                        Row(
                            GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(GlanceModifier.defaultWeight()) {
                                Text(
                                    "${today.hijri(shift)} · ${schedule.place.arabic}",
                                    style = TextStyle(color = mutedText, fontSize = 11.sp),
                                    maxLines = 1
                                )
                                Text(
                                    "القادمة: ${prayerLabel(next.first)} ${next.second.hm()}",
                                    style = TextStyle(color = primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                            Box(
                                GlanceModifier
                                    .background(badgeBg)
                                    .cornerRadius(16.dp)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AndroidRemoteViews(chronoRv)
                            }
                        }
                        Spacer(GlanceModifier.height(10.dp))
                    }
                    Row(
                        GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        fiveIndices.forEachIndexed { idx, pIdx ->
                            val active = pIdx == next.first
                            if (idx > 0) Spacer(GlanceModifier.width(5.dp))
                            Column(
                                GlanceModifier
                                    .defaultWeight()
                                    .background(if (active) activeBg else pillBg)
                                    .cornerRadius(if (compact) 22.dp else 16.dp)
                                    .padding(vertical = if (compact) 6.dp else 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    shortPrayerName(pIdx),
                                    style = TextStyle(
                                        color = if (active) activeFg else mutedText,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1
                                )
                                Spacer(GlanceModifier.height(2.dp))
                                Text(
                                    times[pIdx].hm(),
                                    style = TextStyle(
                                        color = if (active) activeFg else primaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class TodayReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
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
}

suspend fun refreshExtraWidgets(ctx: Context) {
    val mgr = AppWidgetManager.getInstance(ctx)
    if (mgr.getAppWidgetIds(ComponentName(ctx, TodayReceiver::class.java)).isNotEmpty()) TodayWidget().updateAll(ctx)
    if (mgr.getAppWidgetIds(ComponentName(ctx, VerseReceiver::class.java)).isNotEmpty()) VerseWidget().updateAll(ctx)
}
