package com.tsouli.salat.feature.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tsouli.salat.core.designsystem.colors
import com.tsouli.salat.core.designsystem.extras
import com.tsouli.salat.core.designsystem.fonts

private val poseCaptions = mapOf(
    "wudu_hands" to "غسل الكفين ثلاثاً",
    "wudu_mouth" to "المضمضة والاستنشاق",
    "wudu_face" to "غسل الوجه كاملاً",
    "wudu_arms" to "غسل اليدين إلى المرفقين",
    "wudu_head" to "مسح الرأس بالماء",
    "wudu_feet" to "غسل الرجلين إلى الكعبين",
    "tayammum_strike" to "ضربة واحدة على الصعيد الطاهر",
    "tayammum_wipe" to "مسح الوجه والكفين",
    "salat_qiyam" to "القيام واستقبال القبلة",
    "salat_takbir" to "رفع اليدين حذو المنكبين للتكبير",
    "salat_recite" to "وضع اليدين والقيام للقراءة",
    "salat_ruku" to "الركوع باعتدال واستقامة الظهر",
    "salat_sujud" to "السجود على الأعضاء السبعة",
    "salat_juloos" to "الجلوس للتشهد باطمئنان",
    "salat_taslim" to "التسليم عن اليمين ثم عن اليسار"
)

@Composable
fun GuidePoseIllustration(pose: String) {
    val primary = colors.primary
    val accent = extras.gold
    val subtle = colors.onSurfaceVariant.copy(alpha = 0.28f)
    val bg = colors.primaryContainer.copy(alpha = 0.28f)
    val water = Color(0xff2c9ab7)
    val caption = poseCaptions[pose] ?: return

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(Modifier.fillMaxWidth().height(108.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val floorY = h * 0.86f
            val limb = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val thin = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Subtle prayer mat / ground baseline for postures
            if (pose.startsWith("salat_") || pose == "tayammum_strike") {
                drawLine(subtle, Offset(cx - 70.dp.toPx(), floorY), Offset(cx + 70.dp.toPx(), floorY), 2.5.dp.toPx(), StrokeCap.Round)
            }

            when (pose) {
                "salat_qiyam" -> {
                    // Standing figure facing Qibla arrow
                    val headR = 11.dp.toPx()
                    val headY = h * 0.22f
                    drawCircle(primary, headR, Offset(cx, headY))
                    drawLine(primary, Offset(cx, headY + headR + 3.dp.toPx()), Offset(cx, floorY - 30.dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, Offset(cx, floorY - 30.dp.toPx()), Offset(cx - 5.dp.toPx(), floorY - 2.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, Offset(cx, floorY - 30.dp.toPx()), Offset(cx + 5.dp.toPx(), floorY - 2.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
                    // Qibla directional arrow to the right
                    drawArrow(accent, Offset(cx + 28.dp.toPx(), h * 0.44f), Offset(cx + 58.dp.toPx(), h * 0.44f), thin)
                }

                "salat_takbir" -> {
                    // Standing figure with both hands raised to shoulder height + upward motion arrows
                    val headR = 11.dp.toPx()
                    val headY = h * 0.22f
                    val shY = headY + headR + 7.dp.toPx()
                    drawCircle(primary, headR, Offset(cx, headY))
                    drawLine(primary, Offset(cx, shY), Offset(cx, floorY - 28.dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, Offset(cx - 4.dp.toPx(), floorY - 28.dp.toPx()), Offset(cx - 6.dp.toPx(), floorY - 2.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, Offset(cx + 4.dp.toPx(), floorY - 28.dp.toPx()), Offset(cx + 6.dp.toPx(), floorY - 2.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
                    // Raised arms
                    val leftArm = Path().apply {
                        moveTo(cx - 4.dp.toPx(), shY + 2.dp.toPx())
                        lineTo(cx - 22.dp.toPx(), shY + 12.dp.toPx())
                        lineTo(cx - 24.dp.toPx(), headY + 4.dp.toPx())
                    }
                    val rightArm = Path().apply {
                        moveTo(cx + 4.dp.toPx(), shY + 2.dp.toPx())
                        lineTo(cx + 22.dp.toPx(), shY + 12.dp.toPx())
                        lineTo(cx + 24.dp.toPx(), headY + 4.dp.toPx())
                    }
                    drawPath(leftArm, primary, style = limb)
                    drawPath(rightArm, primary, style = limb)
                    // Upward gold arrows
                    drawArrow(accent, Offset(cx - 36.dp.toPx(), shY + 14.dp.toPx()), Offset(cx - 36.dp.toPx(), headY + 2.dp.toPx()), thin)
                    drawArrow(accent, Offset(cx + 36.dp.toPx(), shY + 14.dp.toPx()), Offset(cx + 36.dp.toPx(), headY + 2.dp.toPx()), thin)
                }

                "salat_recite" -> {
                    // Standing figure with hands folded gently on chest
                    val headR = 11.dp.toPx()
                    val headY = h * 0.22f
                    val shY = headY + headR + 7.dp.toPx()
                    drawCircle(primary, headR, Offset(cx, headY))
                    drawLine(primary, Offset(cx, shY), Offset(cx, floorY - 28.dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, Offset(cx - 4.dp.toPx(), floorY - 28.dp.toPx()), Offset(cx - 5.dp.toPx(), floorY - 2.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, Offset(cx + 4.dp.toPx(), floorY - 28.dp.toPx()), Offset(cx + 5.dp.toPx(), floorY - 2.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
                    // Folded arms across chest
                    val arms = Path().apply {
                        moveTo(cx - 6.dp.toPx(), shY + 2.dp.toPx())
                        lineTo(cx - 17.dp.toPx(), shY + 16.dp.toPx())
                        lineTo(cx + 12.dp.toPx(), shY + 14.dp.toPx())
                        lineTo(cx + 17.dp.toPx(), shY + 16.dp.toPx())
                        lineTo(cx + 6.dp.toPx(), shY + 2.dp.toPx())
                    }
                    drawPath(arms, primary, style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawCircle(accent, 4.dp.toPx(), Offset(cx, shY + 15.dp.toPx()))
                }

                "salat_ruku" -> {
                    // Side profile 90° straight-back Ruku' with hands on knees
                    val hip = Offset(cx - 18.dp.toPx(), floorY - 38.dp.toPx())
                    val shoulder = Offset(cx + 22.dp.toPx(), floorY - 38.dp.toPx())
                    val head = Offset(cx + 36.dp.toPx(), floorY - 38.dp.toPx())
                    val knee = Offset(cx - 14.dp.toPx(), floorY - 19.dp.toPx())
                    val foot = Offset(cx - 18.dp.toPx(), floorY - 2.dp.toPx())
                    // Legs
                    drawLine(primary, hip, foot, 7.5.dp.toPx(), StrokeCap.Round)
                    // Straight horizontal back
                    drawLine(primary, hip, shoulder, 8.dp.toPx(), StrokeCap.Round)
                    // Head aligned with back
                    drawCircle(primary, 10.dp.toPx(), head)
                    // Arms reaching knees
                    drawLine(primary, shoulder, knee, 6.dp.toPx(), StrokeCap.Round)
                    // Gold horizontal alignment guide above back
                    drawLine(accent, Offset(hip.x, hip.y - 12.dp.toPx()), Offset(shoulder.x, shoulder.y - 12.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                }

                "salat_sujud" -> {
                    // Side profile Sujud: forehead, hands, knees, and toes touching floor
                    val toes = Offset(cx - 42.dp.toPx(), floorY - 3.dp.toPx())
                    val knee = Offset(cx - 20.dp.toPx(), floorY - 4.dp.toPx())
                    val hip = Offset(cx - 14.dp.toPx(), floorY - 32.dp.toPx())
                    val shoulder = Offset(cx + 18.dp.toPx(), floorY - 18.dp.toPx())
                    val head = Offset(cx + 34.dp.toPx(), floorY - 9.dp.toPx())
                    val palm = Offset(cx + 22.dp.toPx(), floorY - 3.dp.toPx())
                    val body = Path().apply {
                        moveTo(toes.x, toes.y)
                        lineTo(knee.x, knee.y)
                        lineTo(hip.x, hip.y)
                        lineTo(shoulder.x, shoulder.y)
                    }
                    drawPath(body, primary, style = limb)
                    drawLine(primary, shoulder, palm, 5.5.dp.toPx(), StrokeCap.Round)
                    drawCircle(primary, 9.5.dp.toPx(), head)
                    // Highlight contact points in gold
                    listOf(toes, knee, palm, Offset(head.x + 3.dp.toPx(), floorY - 2.dp.toPx())).forEach { pt ->
                        drawCircle(accent, 3.2.dp.toPx(), pt)
                    }
                }

                "salat_juloos" -> {
                    // Side profile seated Tashahhud posture
                    val hip = Offset(cx - 12.dp.toPx(), floorY - 10.dp.toPx())
                    val knee = Offset(cx + 22.dp.toPx(), floorY - 6.dp.toPx())
                    val foot = Offset(cx - 26.dp.toPx(), floorY - 4.dp.toPx())
                    val shoulder = Offset(cx - 10.dp.toPx(), floorY - 46.dp.toPx())
                    val head = Offset(cx - 8.dp.toPx(), floorY - 62.dp.toPx())
                    // Legs folded neatly
                    drawLine(primary, foot, hip, 7.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, hip, knee, 7.dp.toPx(), StrokeCap.Round)
                    // Upright torso & head
                    drawLine(primary, hip, shoulder, 8.dp.toPx(), StrokeCap.Round)
                    drawCircle(primary, 10.dp.toPx(), head)
                    // Arm resting on thigh with gently pointing index finger
                    drawLine(primary, shoulder, Offset(cx + 14.dp.toPx(), floorY - 16.dp.toPx()), 5.5.dp.toPx(), StrokeCap.Round)
                    drawLine(accent, Offset(cx + 14.dp.toPx(), floorY - 16.dp.toPx()), Offset(cx + 25.dp.toPx(), floorY - 22.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                }

                "salat_taslim" -> {
                    // Front view seated shoulders + head with right & left Taslim arrows
                    val headY = h * 0.34f
                    drawCircle(primary, 12.dp.toPx(), Offset(cx, headY))
                    val torso = Path().apply {
                        moveTo(cx - 24.dp.toPx(), floorY - 8.dp.toPx())
                        quadraticTo(cx - 22.dp.toPx(), headY + 18.dp.toPx(), cx, headY + 16.dp.toPx())
                        quadraticTo(cx + 22.dp.toPx(), headY + 18.dp.toPx(), cx + 24.dp.toPx(), floorY - 8.dp.toPx())
                    }
                    drawPath(torso, primary, style = limb)
                    // Right arrow (1st) and Left arrow (2nd)
                    drawArrow(accent, Offset(cx + 18.dp.toPx(), headY), Offset(cx + 48.dp.toPx(), headY), thin)
                    drawArrow(accent.copy(alpha = 0.7f), Offset(cx - 18.dp.toPx(), headY), Offset(cx - 48.dp.toPx(), headY), thin)
                }

                "wudu_hands" -> {
                    // Two palms + water droplets
                    drawRoundRect(primary, Offset(cx - 28.dp.toPx(), h * 0.42f), Size(20.dp.toPx(), 32.dp.toPx()), CornerRadius(9.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawRoundRect(primary, Offset(cx + 8.dp.toPx(), h * 0.42f), Size(20.dp.toPx(), 32.dp.toPx()), CornerRadius(9.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawDroplet(water, Offset(cx - 14.dp.toPx(), h * 0.22f), 6.dp.toPx())
                    drawDroplet(water, Offset(cx, h * 0.18f), 7.dp.toPx())
                    drawDroplet(water, Offset(cx + 14.dp.toPx(), h * 0.22f), 6.dp.toPx())
                }

                "wudu_mouth" -> {
                    // Head outline + curved water splash toward mouth/nose
                    drawCircle(primary, 24.dp.toPx(), Offset(cx - 8.dp.toPx(), h * 0.50f), style = Stroke(3.dp.toPx()))
                    drawArrow(water, Offset(cx + 38.dp.toPx(), h * 0.65f), Offset(cx + 14.dp.toPx(), h * 0.54f), thin)
                    drawDroplet(water, Offset(cx + 28.dp.toPx(), h * 0.36f), 6.dp.toPx())
                    drawDroplet(water, Offset(cx + 42.dp.toPx(), h * 0.48f), 5.dp.toPx())
                }

                "wudu_face" -> {
                    // Face oval + water washing arrows around face
                    drawOval(primary, Offset(cx - 22.dp.toPx(), h * 0.18f), Size(44.dp.toPx(), 56.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawDroplet(water, Offset(cx, h * 0.40f), 6.dp.toPx())
                    drawArrow(accent, Offset(cx - 34.dp.toPx(), h * 0.28f), Offset(cx - 34.dp.toPx(), h * 0.68f), thin)
                    drawArrow(accent, Offset(cx + 34.dp.toPx(), h * 0.28f), Offset(cx + 34.dp.toPx(), h * 0.68f), thin)
                }

                "wudu_arms" -> {
                    // Forearm from fingertips to elbow + wash direction arrow
                    val hand = Offset(cx + 46.dp.toPx(), h * 0.56f)
                    val elbow = Offset(cx - 26.dp.toPx(), h * 0.56f)
                    val upper = Offset(cx - 46.dp.toPx(), h * 0.32f)
                    drawLine(primary, upper, elbow, 7.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, elbow, hand, 8.dp.toPx(), StrokeCap.Round)
                    drawCircle(accent, 5.dp.toPx(), elbow)
                    drawArrow(water, Offset(cx + 42.dp.toPx(), h * 0.36f), Offset(cx - 22.dp.toPx(), h * 0.36f), thin)
                    drawDroplet(water, Offset(cx + 10.dp.toPx(), h * 0.22f), 5.5.dp.toPx())
                }

                "wudu_head" -> {
                    // Head profile + front-to-back wiping arc arrow
                    drawCircle(primary, 22.dp.toPx(), Offset(cx, h * 0.58f), style = Stroke(3.dp.toPx()))
                    val arc = Path().apply {
                        moveTo(cx + 28.dp.toPx(), h * 0.42f)
                        quadraticTo(cx, h * 0.10f, cx - 28.dp.toPx(), h * 0.42f)
                    }
                    drawPath(arc, water, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    drawArrow(accent, Offset(cx + 16.dp.toPx(), h * 0.24f), Offset(cx - 16.dp.toPx(), h * 0.24f), thin)
                }

                "wudu_feet" -> {
                    // Ankle + foot outline + water droplets up to ankle bone
                    val legTop = Offset(cx - 16.dp.toPx(), h * 0.22f)
                    val ankle = Offset(cx - 16.dp.toPx(), h * 0.66f)
                    val toe = Offset(cx + 30.dp.toPx(), h * 0.72f)
                    drawLine(primary, legTop, ankle, 8.dp.toPx(), StrokeCap.Round)
                    drawLine(primary, ankle, toe, 8.dp.toPx(), StrokeCap.Round)
                    drawCircle(accent, 4.5.dp.toPx(), Offset(ankle.x + 2.dp.toPx(), ankle.y - 4.dp.toPx()))
                    drawDroplet(water, Offset(cx + 6.dp.toPx(), h * 0.34f), 6.dp.toPx())
                    drawDroplet(water, Offset(cx + 22.dp.toPx(), h * 0.44f), 5.5.dp.toPx())
                }

                "tayammum_strike" -> {
                    // Two palms moving downward onto earth surface
                    drawRoundRect(primary, Offset(cx - 32.dp.toPx(), h * 0.44f), Size(24.dp.toPx(), 18.dp.toPx()), CornerRadius(6.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawRoundRect(primary, Offset(cx + 8.dp.toPx(), h * 0.44f), Size(24.dp.toPx(), 18.dp.toPx()), CornerRadius(6.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawArrow(accent, Offset(cx - 20.dp.toPx(), h * 0.16f), Offset(cx - 20.dp.toPx(), h * 0.38f), thin)
                    drawArrow(accent, Offset(cx + 20.dp.toPx(), h * 0.16f), Offset(cx + 20.dp.toPx(), h * 0.38f), thin)
                }

                "tayammum_wipe" -> {
                    // Face oval + palm wiping across
                    drawOval(primary, Offset(cx - 26.dp.toPx(), h * 0.20f), Size(34.dp.toPx(), 46.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawRoundRect(primary, Offset(cx + 16.dp.toPx(), h * 0.36f), Size(22.dp.toPx(), 30.dp.toPx()), CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx()))
                    drawArrow(accent, Offset(cx - 9.dp.toPx(), h * 0.72f), Offset(cx + 27.dp.toPx(), h * 0.72f), thin)
                }
            }
        }
        Text(caption, style = fonts.labelSmall, color = colors.onSurfaceVariant)
    }
}

private fun DrawScope.drawArrow(color: Color, from: Offset, to: Offset, stroke: Stroke) {
    drawLine(color, from, to, stroke.width, StrokeCap.Round)
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val headLen = 7.dp.toPx()
    val p1 = Offset(to.x - headLen * (ux * 0.8f - uy * 0.55f), to.y - headLen * (uy * 0.8f + ux * 0.55f))
    val p2 = Offset(to.x - headLen * (ux * 0.8f + uy * 0.55f), to.y - headLen * (uy * 0.8f - ux * 0.55f))
    drawLine(color, to, p1, stroke.width, StrokeCap.Round)
    drawLine(color, to, p2, stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawDroplet(color: Color, center: Offset, r: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - r * 1.4f)
        quadraticTo(center.x + r * 1.2f, center.y + r * 0.2f, center.x, center.y + r)
        quadraticTo(center.x - r * 1.2f, center.y + r * 0.2f, center.x, center.y - r * 1.4f)
        close()
    }
    drawPath(path, color)
}
