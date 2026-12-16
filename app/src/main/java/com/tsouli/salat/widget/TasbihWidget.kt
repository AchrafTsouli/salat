package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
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
import com.tsouli.salat.feature.*
import com.tsouli.salat.scheduling.localized
import kotlinx.coroutines.flow.first

class TasbihWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val state = p.tasbihState()
        val labels = HisnData.sequence(context)
        val dhikr = labels.getOrElse(state.step) { "" }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("route", "tasbih")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            val bg = ColorProvider(Color(0xFF0C2223))
            val accent = ColorProvider(Color(0xFF056859))
            val soft = ColorProvider(Color(0xFF204A45))
            val white = ColorProvider(Color.White)
            val muted = ColorProvider(Color(0xFFC4D6CF))

            Column(
                GlanceModifier
                    .fillMaxSize()
                    .background(bg)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    GlanceModifier.fillMaxWidth().clickable(actionStartActivity(openIntent)),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        p.localized("Tasbih", "تسبيح", "Tasbih"),
                        style = TextStyle(color = muted, fontSize = 12.sp)
                    )
                    if(dhikr.isNotEmpty()) {
                        Text(
                            dhikr,
                            style = TextStyle(color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Text(
                        "${state.count} / ${state.currentTarget}",
                        style = TextStyle(color = white, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                Row(
                    GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        GlanceModifier
                            .background(soft)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickable(actionRunCallback<TasbihResetAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("↺", style = TextStyle(color = white, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    }
                    Spacer(GlanceModifier.width(12.dp))
                    Box(
                        GlanceModifier
                            .background(accent)
                            .padding(horizontal = 22.dp, vertical = 6.dp)
                            .clickable(actionRunCallback<TasbihIncrementAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", style = TextStyle(color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold))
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
