package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.ui.unit.*
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.work.*
import com.tsouli.engine.prayers
import com.tsouli.salat.MainActivity
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.core.designsystem.Sky
import com.tsouli.salat.feature.hijri
import com.tsouli.salat.feature.hm
import com.tsouli.salat.feature.schedule
import com.tsouli.salat.scheduling.*
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class NextWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 50.dp), DpSize(240.dp, 55.dp), DpSize(240.dp, 110.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val schedule = p.schedule()
        val now = Instant.now()
        val next = schedule.period(now).filter { it.first in prayers }.first { it.second.toInstant() > now }
        val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
        val shift = p.value("shift", "0").toIntOrNull() ?: 0
        val sky = when (next.first) {
            0 -> Sky.FAJR
            2 -> Sky.DOHR
            3 -> Sky.ASR
            4 -> Sky.MAGHRIB
            else -> Sky.ISHA
        }
        val spec = resolveWidgetSpec(context, p, sky)
        val chronoRv = buildWidgetChronometer(context, next.second.toInstant(), spec.badgeFg)

        provideContent {
            val size = LocalSize.current
            val wide = size.width >= 210.dp
            val tall = size.height >= 95.dp
            val radiusPx = if (!tall) 72f else 54f
            val bgBmp = renderWidgetBackground(
                spec = spec,
                sky = sky,
                widthPx = if (wide) 640 else 360,
                heightPx = if (tall) 280 else 150,
                cornerRadiusPx = radiusPx
            )
            val primaryText = ColorProvider(spec.textPrimary)
            val mutedText = ColorProvider(spec.textMuted)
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
                if (wide && !tall) {
                    // Sleek 4x1 horizontal strip: Prayer + Time + City + Live Chronometer pill
                    Row(
                        GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(GlanceModifier.defaultWeight()) {
                            Text(
                                "${prayerLabel(next.first)} · ${next.second.hm()}",
                                style = TextStyle(color = primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            Text(
                                "${today.hijri(shift)} · ${schedule.place.arabic}",
                                style = TextStyle(color = mutedText, fontSize = 11.sp),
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
                } else if (wide && tall) {
                    // Full 4x2 Hero Next Prayer Card
                    Column(
                        GlanceModifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${today.hijri(shift)} · ${schedule.place.arabic}",
                                GlanceModifier.defaultWeight(),
                                style = TextStyle(color = mutedText, fontSize = 12.sp),
                                maxLines = 1
                            )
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
                        Spacer(GlanceModifier.height(6.dp))
                        Text(
                            "الصلاة القادمة",
                            style = TextStyle(color = mutedText, fontSize = 12.sp)
                        )
                        Text(
                            "${prayerLabel(next.first)}  ${next.second.hm()}",
                            style = TextStyle(color = primaryText, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                } else {
                    // Compact 2x1 tile
                    Column(
                        GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "${prayerLabel(next.first)} ${next.second.hm()}",
                            style = TextStyle(color = primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        Box(
                            GlanceModifier.background(badgeBg).cornerRadius(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidRemoteViews(chronoRv)
                        }
                    }
                }
            }
        }
    }
}

class NextReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NextWidget()
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "widget", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Refresh>(15, TimeUnit.MINUTES).build()
        )
    }
    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("widget")
        super.onDisabled(context)
    }
}

class Refresh(private val ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        NextWidget().updateAll(ctx)
        refreshExtraWidgets(ctx)
        refreshTasbih(ctx)
        return Result.success()
    }
}

suspend fun refreshWidget(ctx: Context) {
    if (AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, NextReceiver::class.java)).isNotEmpty()) {
        NextWidget().updateAll(ctx)
    }
    refreshExtraWidgets(ctx)
    refreshTasbih(ctx)
}
