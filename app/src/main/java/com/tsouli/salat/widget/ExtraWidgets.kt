package com.tsouli.salat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.tsouli.salat.MainActivity
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.feature.*
import com.tsouli.salat.scheduling.*
import java.io.File
import java.time.*
import kotlinx.coroutines.flow.first

// 11.2 Today's Prayer Times Widget (4x2)
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val schedule = p.schedule()
        val now = Instant.now()
        val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
        val times = schedule.times(today)
        val next = schedule.period(now).first { it.second.toInstant() > now }
        val cityLabel = if (p.value("language") == "ar") schedule.place.arabic else schedule.place.name

        provideContent {
            val bg = ColorProvider(Color(0xFF0C2223))
            val card = ColorProvider(Color(0xFF163031))
            val hi = ColorProvider(Color(0xFF056859))
            val white = ColorProvider(Color.White)
            val muted = ColorProvider(Color(0xFFC4D6CF))

            Column(
                GlanceModifier
                    .fillMaxSize()
                    .background(bg)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(GlanceModifier.fillMaxWidth()) {
                    Text(cityLabel, GlanceModifier.defaultWeight(), style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    Text(today.toString(), style = TextStyle(color = muted, fontSize = 11.sp))
                }
                Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    times.forEachIndexed { i, t ->
                        val active = i == next.first
                        Column(
                            GlanceModifier
                                .defaultWeight()
                                .background(if (active) hi else card)
                                .padding(vertical = 8.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                p.prayerLabel(i).take(4),
                                style = TextStyle(color = if (active) white else muted, fontSize = 10.sp)
                            )
                            Text(
                                t.hm(),
                                style = TextStyle(color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            )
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

// 11.3 Daily Verse Widget (4x2) — authentic verse directly from Tanzil quran.sqlite
class VerseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.preferences.data.first()
        val today = LocalDate.now()
        val verseId = Math.floorMod(today.toEpochDay(), 6236L).toInt() + 1
        val (ref, text) = loadVerseForWidget(context, verseId)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("route", "read$verseId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            val bg = ColorProvider(Color(0xFF0C2223))
            val white = ColorProvider(Color.White)
            val accent = ColorProvider(Color(0xFF8AE2C2))
            val muted = ColorProvider(Color(0xFFC4D6CF))

            Column(
                GlanceModifier
                    .fillMaxSize()
                    .background(bg)
                    .clickable(actionStartActivity(openIntent))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(GlanceModifier.fillMaxWidth()) {
                    Text(
                        p.localized("Verset du jour", "آية اليوم", "Daily verse"),
                        GlanceModifier.defaultWeight(),
                        style = TextStyle(color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(ref, style = TextStyle(color = muted, fontSize = 11.sp))
                }
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text,
                    style = TextStyle(color = white, fontSize = 16.sp, textAlign = TextAlign.End),
                    maxLines = 3
                )
                Spacer(GlanceModifier.height(4.dp))
                Text("© Tanzil Project · tanzil.net", style = TextStyle(color = muted, fontSize = 10.sp))
            }
        }
    }
}

private fun loadVerseForWidget(ctx: Context, verseId: Int): Pair<String, String> {
    val f = File(ctx.noBackupFilesDir, "tanzil-1.sqlite")
    if (!f.exists()) {
        val tmp = File(f.parent, "tanzil.tmp")
        ctx.assets.open("quran.sqlite").use { src -> tmp.outputStream().use { src.copyTo(it) } }
        tmp.renameTo(f)
    }
    return SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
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
