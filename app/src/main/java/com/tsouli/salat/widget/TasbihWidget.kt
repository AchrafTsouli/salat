package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.*
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.tsouli.salat.MainActivity
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.designsystem.Sky
import com.tsouli.salat.feature.*
import kotlinx.coroutines.flow.first

class TasbihWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 55.dp), DpSize(110.dp, 110.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val state = p.tasbihState()
        val labels = HisnData.sequence(context)
        val dhikr = labels.getOrElse(state.step) { "" }
        val spec = resolveWidgetSpec(context, p, Sky.ISHA)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("route", "tasbih")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            val compact = LocalSize.current.height < 90.dp
            val bgBmp = renderWidgetBackground(
                spec = spec,
                sky = Sky.ISHA,
                widthPx = 360,
                heightPx = if (compact) 160 else 340,
                cornerRadiusPx = 56f
            )
            val primaryText = ColorProvider(spec.textPrimary)
            val mutedText = ColorProvider(spec.textMuted)
            val accentBg = ColorProvider(spec.activePillBg)
            val accentFg = ColorProvider(spec.activePillFg)
            val softBg = ColorProvider(spec.pillBg)

            Box(GlanceModifier.fillMaxSize()) {
                Image(
                    provider = ImageProvider(bgBmp),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
                if (compact) {
                    Row(
                        GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            GlanceModifier.defaultWeight().clickable(actionStartActivity(openIntent))
                        ) {
                            Text(
                                if (dhikr.isNotEmpty()) dhikr else "التسبيح",
                                style = TextStyle(color = mutedText, fontSize = 11.sp),
                                maxLines = 1
                            )
                            Text(
                                "${state.count} / ${state.currentTarget}",
                                style = TextStyle(color = primaryText, fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        Box(
                            GlanceModifier
                                .background(accentBg)
                                .cornerRadius(18.dp)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .clickable(actionRunCallback<TasbihIncrementAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", style = TextStyle(color = accentFg, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                } else {
                    Column(
                        GlanceModifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            GlanceModifier.fillMaxWidth().clickable(actionStartActivity(openIntent)),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("التسبيح", style = TextStyle(color = mutedText, fontSize = 11.sp))
                            if (dhikr.isNotEmpty()) {
                                Text(
                                    dhikr,
                                    style = TextStyle(color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                            Spacer(GlanceModifier.height(4.dp))
                            Text(
                                "${state.count} / ${state.currentTarget}",
                                style = TextStyle(color = primaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(GlanceModifier.height(10.dp))
                        Row(
                            GlanceModifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                GlanceModifier
                                    .background(softBg)
                                    .cornerRadius(16.dp)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .clickable(actionRunCallback<TasbihResetAction>()),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("↺", style = TextStyle(color = primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                            }
                            Spacer(GlanceModifier.width(10.dp))
                            Box(
                                GlanceModifier
                                    .background(accentBg)
                                    .cornerRadius(16.dp)
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                                    .clickable(actionRunCallback<TasbihIncrementAction>()),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+", style = TextStyle(color = accentFg, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }
    }
}

class TasbihIncrementAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        TasbihOps.increment(context, context.preferences, context.salatDb())
    }
}

class TasbihResetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        TasbihOps.reset(context, context.preferences)
    }
}

class TasbihReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TasbihWidget()
}

suspend fun refreshTasbih(ctx: Context) {
    if (AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, TasbihReceiver::class.java)).isNotEmpty()) {
        TasbihWidget().updateAll(ctx)
    }
}
