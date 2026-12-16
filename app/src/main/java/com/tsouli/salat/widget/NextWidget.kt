package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.core.graphics.PathParser
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.work.*
import com.tsouli.salat.MainActivity
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.core.designsystem.Sky
import com.tsouli.salat.feature.hm
import com.tsouli.salat.feature.schedule
import com.tsouli.salat.scheduling.*
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

private fun renderMosqueSkyBitmap(sky: Sky, rtl: Boolean): Bitmap {
    val w = 360
    val h = 190
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    if (rtl) {
        c.scale(-1f, 1f, w / 2f, h / 2f)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val startColor = sky.start.toInt()
    val endColor = sky.end.toInt()
    paint.shader = LinearGradient(
        0f, 0f, w.toFloat(), 0f,
        intArrayOf(startColor, startColor, endColor),
        floatArrayOf(0f, 0.44f, 1f),
        Shader.TileMode.CLAMP
    )
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null

    val gold = 0xffffdc9c.toInt()
    if (sky == Sky.ISHA || sky == Sky.FAJR) {
        paint.color = gold
        repeat(36) {
            c.drawCircle(160f + (it * 37 % 198), 12f + (it * 29 % 83), 0.55f + (it % 3) * 0.38f, paint)
        }
    }
    val sunX = 275f
    val sunY = sky.sun
    for (r in listOf(55f, 43f, 31f)) {
        paint.color = if (r == 31f) gold else (0x20ffdc9c)
        c.drawCircle(sunX, sunY, r, paint)
    }
    if (sky == Sky.ISHA) {
        paint.color = 0xff303e67.toInt()
        c.drawCircle(sunX + 10f, sunY - 9f, 29f, paint)
    }

    fun drawSvgPath(color: Int, d: String, dx: Float = 0f, dy: Float = 0f) {
        paint.color = color
        val path = PathParser.createPathFromPathData(d)
        if (dx != 0f || dy != 0f) {
            c.save()
            c.translate(dx, dy)
            c.drawPath(path, paint)
            c.restore()
        } else {
            c.drawPath(path, paint)
        }
    }

    drawSvgPath(0xff357d77.toInt(), "M0 190Q85 170 144 148T247 127L360 79V190Z")
    val teal = 0xff094747.toInt()
    for ((x, y) in listOf(322f to 19f, 228f to 44f)) {
        drawSvgPath(teal, "M0 133V52l-3-5h4V35l4-13 4 13v12h4l-3 5v81Z", x, y)
        drawSvgPath(gold, "M4 39h2v7H4zm0 21h2v12H4z", x, y)
    }
    drawSvgPath(teal, "M210 170v-23h30v-11h10c-4-22 17-24 25-38 8 14 29 16 25 38h9v10h39v34Z")
    paint.color = teal
    paint.strokeWidth = 1.6f
    c.drawLine(275f, 104f, 275f, 89f, paint)
    drawSvgPath(teal, "M275 84a5 5 0 1 0 6 5 5 5 0 0 1-6-5")
    repeat(7) {
        val wx = 251 + it * 7.4
        drawSvgPath(gold, "M$wx 159v-12q2-7 4 0v12Z")
    }
    drawSvgPath(0xff083f40.toInt(), "M0 178Q72 182 127 167T254 162Q315 170 360 140V190H0z")
    return bmp
}

class NextWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 55.dp), DpSize(240.dp, 110.dp)))
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val schedule = p.schedule()
        val now = Instant.now()
        val next = schedule.period(now).first { it.second.toInstant() > now }
        val sky = when (next.first) {
            0 -> Sky.FAJR
            2 -> Sky.DOHR
            3 -> Sky.ASR
            4 -> Sky.MAGHRIB
            else -> Sky.ISHA
        }
        val rtl = p.value("language") == "ar"
        val bgBitmap = renderMosqueSkyBitmap(sky, rtl)

        provideContent {
            val large = LocalSize.current.width >= 240.dp
            val white = ColorProvider(Color.White)
            Box(
                GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity<MainActivity>())
            ) {
                Image(
                    provider = ImageProvider(bgBitmap),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Column(
                    GlanceModifier.fillMaxSize().padding(if (large) 16.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (large) {
                        Text(
                            p.localized("Prochaine prière", "الصلاة القادمة", "Next prayer"),
                            style = TextStyle(color = white, fontSize = 13.sp)
                        )
                    }
                    Text(
                        p.prayerLabel(next.first) + "  " + next.second.hm(),
                        style = TextStyle(color = white, fontSize = if (large) 24.sp else 16.sp, fontWeight = FontWeight.Bold)
                    )
                    if (large) {
                        Text(
                            if (rtl) schedule.place.arabic else schedule.place.name,
                            style = TextStyle(color = white, fontSize = 12.sp)
                        )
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
        return Result.success()
    }
}

suspend fun refreshWidget(ctx: Context) {
    if (AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, NextReceiver::class.java)).isNotEmpty()) {
        NextWidget().updateAll(ctx)
    }
    refreshExtraWidgets(ctx)
}
