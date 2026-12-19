package com.tsouli.salat.feature

import android.hardware.*
import android.os.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.designsystem.*
import kotlin.math.*

@Composable fun Compass(p: Preferences, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val place = p.schedule().place
    val direction = place.direction()
    val sensors = ctx.getSystemService(SensorManager::class.java)
    val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    var azimuth by remember { mutableStateOf<Double?>(null) }
    var accuracy by remember { mutableIntStateOf(-1) }
    val declination = remember(place) { GeomagneticField(place.lat.toFloat(), place.lon.toFloat(), 0f, System.currentTimeMillis()).declination }
    DisposableEffect(place, sensor) {
        var smoothSin = 0.0
        var smoothCos = 0.0
        var initialized = false
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(s: Sensor?, a: Int) { accuracy = a }
            override fun onSensorChanged(e: SensorEvent) {
                val matrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(matrix, e.values)
                val data = FloatArray(3)
                SensorManager.getOrientation(matrix, data)
                val rawRad = Math.toRadians(Math.toDegrees(data[0].toDouble()) + declination)
                if (!initialized) {
                    smoothSin = sin(rawRad)
                    smoothCos = cos(rawRad)
                    initialized = true
                } else {
                    // Circular low-pass filter: eliminates jitter and 0°/360° wraparound snaps
                    val alpha = 0.18
                    smoothSin += alpha * (sin(rawRad) - smoothSin)
                    smoothCos += alpha * (cos(rawRad) - smoothCos)
                }
                azimuth = Math.toDegrees(atan2(smoothSin, smoothCos))
                accuracy = e.accuracy
            }
        }
        if (sensor != null) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors.unregisterListener(listener) }
    }
    val rotation = ((direction.degrees - (azimuth ?: 0.0) + 540) % 360) - 180
    val reliable = accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM && azimuth != null
    val aligned = reliable && abs(rotation) < 3
    var buzzed by remember { mutableStateOf(false) }
    LaunchedEffect(aligned, abs(rotation) > 8) {
        if (aligned && !buzzed) {
            ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE))
            buzzed = true
        } else if (abs(rotation) > 8) buzzed = false
    }
    val ink = colors.primary
    val paper = colors.surface
    val line = colors.outlineVariant
    val muted = colors.onSurfaceVariant
    val gold = extras.gold
    val warmBg = extras.warmBg
    val cardinals = listOf("ش", "ق", "ج", "غ")

    Page {
        Box(Modifier.fillMaxWidth(), Alignment.Center) { CityLine(place, go) }
        Text(
            when {
                sensor == null -> "المستشعر غير متاح"
                !reliable -> "عاير البوصلة"
                aligned -> "أنت في اتجاه القبلة"
                else -> (if (rotation > 0) "إلى اليمين" else "إلى اليسار") + " " + amount(abs(rotation).roundToInt(), "°")
            },
            Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = fonts.headlineMedium.tnum()
        )
        if (aligned) Box(Modifier.fillMaxWidth(), Alignment.Center) { Pill("متوافق · اهتزاز") }

        if (sensor != null) Canvas(Modifier.fillMaxWidth().padding(18.dp).aspectRatio(1f)) {
            val r = size.minDimension / 2
            if (aligned) drawCircle(ink.copy(alpha = 0.16f), r)
            drawCircle(paper, r - 6.dp.toPx())
            drawCircle(if (aligned) ink else line, r - 6.dp.toPx(), style = Stroke(if (aligned) 4.dp.toPx() else 2.5.dp.toPx()))
            drawCircle(line.copy(alpha = 0.55f), r * 0.72f, style = Stroke(1.dp.toPx()))
            rotate(-(azimuth ?: 0.0).toFloat()) {
                repeat(72) { i ->
                    rotate(i * 5f) {
                        drawLine(if (i % 3 == 0) ink else line, center - Offset(0f, r * .90f), center - Offset(0f, r * (if (i % 3 == 0) .81f else .85f)), 2.dp.toPx())
                    }
                }
                cardinals.forEachIndexed { idx, lbl ->
                    rotate(idx * 90f) {
                        drawContext.canvas.nativeCanvas.drawText(
                            lbl,
                            center.x,
                            center.y - r * 0.62f,
                            android.graphics.Paint(1).apply {
                                color = (if (idx == 0) ink else muted).toArgb()
                                textSize = 15.sp.toPx()
                                isFakeBoldText = idx == 0
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                        )
                    }
                }
            }
            if (reliable) rotate(rotation.toFloat()) {
                val pointer = Path().apply {
                    moveTo(center.x, center.y - .56f * r)
                    lineTo(center.x + r * .11f, center.y + r * .06f)
                    lineTo(center.x, center.y)
                    lineTo(center.x - r * .11f, center.y + r * .06f)
                    close()
                }
                drawPath(pointer, ink)
                rotate(180f) { drawPath(pointer, line) }
                drawCircle(gold, r * .055f)
                val kaabaCenter = center - Offset(0f, r * 0.78f)
                drawCircle(warmBg, r * 0.13f, kaabaCenter)
                drawCircle(gold, r * 0.13f, kaabaCenter, style = Stroke(2.dp.toPx()))
                val kSize = r * 0.13f
                val pos = kaabaCenter - Offset(kSize / 2f, kSize / 2f)
                drawRect(Color(0xff14201f), pos, androidx.compose.ui.geometry.Size(kSize, kSize))
                drawRect(Color(0xffffda92), pos, androidx.compose.ui.geometry.Size(kSize, kSize), style = Stroke(1.2.dp.toPx()))
                drawLine(Color(0xffffda92), pos + Offset(0f, kSize * 0.34f), pos + Offset(kSize, kSize * 0.34f), 3.dp.toPx())
            }
        }
        Panel {
            PairLine("الاتجاه", amount(direction.degrees, "°"))
            PairLine("المسافة", amount(direction.km.roundToInt(), "كم"))
        }
        if (sensor != null) Action("المعايرة", soft = true) { go("calibrate") }
    }
}

@Composable fun Calibration() {
    val loop = rememberInfiniteTransition(label = "eight")
    val t by loop.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "motion")
    val ink = colors.primary
    Page {
        Text("حرّك الهاتف على شكل رقم 8 في الهواء لمعايرة البوصلة.")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.5f)) {
            fun point(u: Float) = center + Offset(sin(u) * size.width * .4f, sin(2 * u) * size.height * .3f)
            repeat(120) { drawCircle(ink, 2.dp.toPx(), point(it * 2f * PI.toFloat() / 120)) }
            drawRoundRect(ink, point(t) - Offset(12.dp.toPx(), 22.dp.toPx()), androidx.compose.ui.geometry.Size(24.dp.toPx(), 44.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
        }
    }
}
