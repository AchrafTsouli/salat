package com.tsouli.salat.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.PathParser
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.R
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.core.designsystem.Sky
import java.time.Duration
import java.time.Instant

data class WidgetSpec(
    val styleId: String,
    val opacity: Float,
    val bgColor: Int,
    val bgEndColor: Int,
    val borderColor: Int,
    val pillBg: Color,
    val activePillBg: Color,
    val activePillFg: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val badgeBg: Color,
    val badgeFg: Color,
    val drawSkyArt: Boolean = false,
    val compactPillOnly: Boolean = false
)

fun resolveWidgetStyleId(p: Preferences): String {
    val chosen = p.value("widgetStyle", "follow")
    if (chosen != "follow") return chosen
    return when (p.value("theme", "auto")) {
        "oled_gold", "oled" -> "oled_gold"
        "sky" -> "sky"
        "paper", "light" -> "paper"
        "dynamic" -> "dynamic"
        "deep_night" -> "pill"
        else -> "glass"
    }
}

fun resolveWidgetSpec(ctx: Context, p: Preferences, sky: Sky = Sky.ASR): WidgetSpec {
    val styleId = resolveWidgetStyleId(p)
    val opacity = ((p.value("widgetOpacity", "85").toFloatOrNull() ?: 85f).coerceIn(35f, 100f)) / 100f

    fun withAlpha(rgb: Int, factor: Float = 1f): Int {
        val a = (255f * (opacity * factor).coerceIn(0.20f, 1f)).toInt()
        return (a shl 24) or (rgb and 0x00FFFFFF)
    }

    return when (styleId) {
        "oled_gold" -> WidgetSpec(
            styleId = styleId,
            opacity = opacity,
            bgColor = withAlpha(0x000000),
            bgEndColor = withAlpha(0x0A0804),
            borderColor = 0xAA_D4AF37.toInt(),
            pillBg = Color(0x16FFFFFF),
            activePillBg = Color(0x38D4AF37),
            activePillFg = Color(0xFFFDE68A),
            textPrimary = Color.White,
            textMuted = Color(0xFFBAB09C),
            badgeBg = Color(0x30D4AF37),
            badgeFg = Color(0xFFF6D365)
        )

        "sky" -> WidgetSpec(
            styleId = styleId,
            opacity = opacity,
            bgColor = withAlpha(sky.start.toInt()),
            bgEndColor = withAlpha(sky.end.toInt()),
            borderColor = 0x48FFFFFF,
            pillBg = Color(0x34000000),
            activePillBg = Color(0x46FFFFFF),
            activePillFg = Color.White,
            textPrimary = Color.White,
            textMuted = Color(0xFFE0ECEA),
            badgeBg = Color(0x34FFFFFF),
            badgeFg = Color(0xFFFFF5D6),
            drawSkyArt = true
        )

        "paper" -> WidgetSpec(
            styleId = styleId,
            opacity = opacity,
            bgColor = withAlpha(0xFAF6EC),
            bgEndColor = withAlpha(0xF2E9D5),
            borderColor = 0x99BE9858.toInt(),
            pillBg = Color(0x14105C4E),
            activePillBg = Color(0xFF105C4E),
            activePillFg = Color.White,
            textPrimary = Color(0xFF1B2A24),
            textMuted = Color(0xFF5B6D65),
            badgeBg = Color(0x33BE9858),
            badgeFg = Color(0xFF7A5418)
        )

        "pill" -> WidgetSpec(
            styleId = styleId,
            opacity = opacity,
            bgColor = withAlpha(0x0C1A1C, 0.92f),
            bgEndColor = withAlpha(0x11272B, 0.92f),
            borderColor = 0x33FFFFFF,
            pillBg = Color(0x00000000),
            activePillBg = Color(0xFF0E7C6B),
            activePillFg = Color.White,
            textPrimary = Color(0xFFF4FAF8),
            textMuted = Color(0xFFB5CDC8),
            badgeBg = Color(0x440E7C6B),
            badgeFg = Color(0xFF8AF0D2),
            compactPillOnly = true
        )

        "dynamic" -> {
            val isDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            if (Build.VERSION.SDK_INT >= 31) {
                val bgBase = ContextCompat.getColor(ctx, if (isDark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50)
                val accent = ContextCompat.getColor(ctx, if (isDark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
                val onAccent = ContextCompat.getColor(ctx, if (isDark) android.R.color.system_accent1_900 else android.R.color.system_neutral1_0)
                val text = ContextCompat.getColor(ctx, if (isDark) android.R.color.system_neutral1_50 else android.R.color.system_neutral1_900)
                val muted = ContextCompat.getColor(ctx, if (isDark) android.R.color.system_neutral2_200 else android.R.color.system_neutral2_600)
                WidgetSpec(
                    styleId = styleId,
                    opacity = opacity,
                    bgColor = withAlpha(bgBase),
                    bgEndColor = withAlpha(bgBase),
                    borderColor = (0x55 shl 24) or (accent and 0x00FFFFFF),
                    pillBg = Color((if (isDark) 0x1AFFFFFF else 0x14000000).toInt()),
                    activePillBg = Color(accent),
                    activePillFg = Color(onAccent),
                    textPrimary = Color(text),
                    textMuted = Color(muted),
                    badgeBg = Color((0x30 shl 24) or (accent and 0x00FFFFFF)),
                    badgeFg = Color(if (isDark) accent else text)
                )
            } else {
                WidgetSpec(
                    styleId = styleId,
                    opacity = opacity,
                    bgColor = withAlpha(0x223038, 0.92f),
                    bgEndColor = withAlpha(0x1B272E, 0.92f),
                    borderColor = 0x559AD4E0,
                    pillBg = Color(0x1F9AD4E0),
                    activePillBg = Color(0xFF9AD4E0),
                    activePillFg = Color(0xFF0C262D),
                    textPrimary = Color(0xFFEDF7FA),
                    textMuted = Color(0xFFA9C7CF),
                    badgeBg = Color(0x339AD4E0),
                    badgeFg = Color(0xFFB8ECF7)
                )
            }
        }

        else -> WidgetSpec(
            // "glass" — One UI / iOS frosted dark emerald glass
            styleId = "glass",
            opacity = opacity,
            bgColor = withAlpha(0x0E1D20, 0.80f),
            bgEndColor = withAlpha(0x152B2F, 0.80f),
            borderColor = 0x3DFFFFFF,
            pillBg = Color(0x1AFFFFFF),
            activePillBg = Color(0xE614A88A.toInt()),
            activePillFg = Color.White,
            textPrimary = Color(0xFFF4FAF8),
            textMuted = Color(0xFFC2DDD7),
            badgeBg = Color(0x3814A88A),
            badgeFg = Color(0xFF7EF2D4)
        )
    }
}

fun renderWidgetBackground(
    spec: WidgetSpec,
    sky: Sky,
    widthPx: Int = 640,
    heightPx: Int = 300,
    cornerRadiusPx: Float = 54f
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val inset = 2.5f
    val rect = RectF(inset, inset, widthPx - inset, heightPx - inset)
    val clipPath = Path().apply { addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW) }

    c.save()
    c.clipPath(clipPath)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(
        0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
        spec.bgColor, spec.bgEndColor,
        Shader.TileMode.CLAMP
    )
    c.drawRect(rect, paint)
    paint.shader = null

    if (spec.drawSkyArt) {
        drawSkyMosqueOverlay(c, sky, widthPx.toFloat(), heightPx.toFloat())
    }
    c.restore()

    // Crisp anti-aliased border
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = spec.borderColor
    }
    c.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, stroke)
    return bmp
}

private fun drawSkyMosqueOverlay(c: Canvas, sky: Sky, w: Float, h: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val gold = 0x66FFDC9C
    val domeTint = 0x26FFFFFF
    if (sky == Sky.ISHA || sky == Sky.FAJR) {
        paint.color = 0x88FFDC9C.toInt()
        repeat(24) {
            c.drawCircle(24f + (it * 53 % (w * 0.55f).toInt()), 16f + (it * 31 % (h * 0.45f).toInt()), 1.4f + (it % 3) * 0.7f, paint)
        }
    }
    // Soft moon/sun glow on left side (RTL visual balance)
    val sunX = w * 0.16f
    val sunY = h * 0.28f
    paint.color = 0x22FFDC9C
    c.drawCircle(sunX, sunY, h * 0.24f, paint)
    paint.color = gold
    c.drawCircle(sunX, sunY, h * 0.14f, paint)

    // Subtle mosque silhouette bottom-left
    val scale = h / 190f
    c.save()
    c.translate(-120f * scale, 12f * scale)
    c.scale(scale, scale)
    paint.color = domeTint
    val dome = PathParser.createPathFromPathData("M210 170v-23h30v-11h10c-4-22 17-24 25-38 8 14 29 16 25 38h9v10h39v34Z")
    c.drawPath(dome, paint)
    for ((mx, my) in listOf(322f to 19f, 228f to 44f)) {
        c.save()
        c.translate(mx, my)
        c.drawPath(PathParser.createPathFromPathData("M0 133V52l-3-5h4V35l4-13 4 13v12h4l-3 5v81Z"), paint)
        c.restore()
    }
    c.restore()
}

fun buildWidgetChronometer(ctx: Context, target: Instant, textColor: Color): RemoteViews {
    val remainingMs = Duration.between(Instant.now(), target).toMillis().coerceAtLeast(0L)
    val base = SystemClock.elapsedRealtime() + remainingMs
    return RemoteViews(ctx.packageName, R.layout.widget_chrono_pill).apply {
        setTextColor(R.id.widget_chrono_sign, textColor.toArgb())
        setTextColor(R.id.widget_chrono, textColor.toArgb())
        setChronometer(R.id.widget_chrono, base, null, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setChronometerCountDown(R.id.widget_chrono, true)
        }
    }
}
