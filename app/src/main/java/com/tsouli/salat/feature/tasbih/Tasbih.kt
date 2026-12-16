package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.*
import androidx.datastore.core.DataStore
import java.time.*
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*

data class TasbihState(
    val custom:Boolean,
    val step:Int,
    val count:Int,
    val targets:List<Int>,
    val freeTarget:Int
) {
    val currentTarget:Int get() = if(custom) targets.getOrElse(step){ freeTarget } else listOf(33,33,34).getOrElse(step){33}
    val reached:Boolean get() = count >= currentTarget
}

fun Preferences.tasbihState():TasbihState = TasbihState(
    custom = value("tasbih_mode","preset") == "custom",
    step = (value("tasbih_step","0").toIntOrNull() ?: 0).coerceIn(0,2),
    count = (value("tasbih_count","0").toIntOrNull() ?: 0).coerceAtLeast(0),
    targets = listOf(
        (value("tasbih_t0","33").toIntOrNull() ?: 33).coerceIn(1,999),
        (value("tasbih_t1","33").toIntOrNull() ?: 33).coerceIn(1,999),
        (value("tasbih_t2","34").toIntOrNull() ?: 34).coerceIn(1,999)
    ),
    freeTarget = (value("tasbih_free","99").toIntOrNull() ?: 99).coerceIn(1,9999)
)

object TasbihOps {
    suspend fun increment(ctx:Context, store:DataStore<Preferences>, db:SalatDb):Pair<Int,Boolean> {
        var reachedNow = false
        var newCount = 0
        store.edit { prefs ->
            val st = prefs.tasbihState()
            val target = st.currentTarget
            if(st.count >= target) {
                // Advance to next step in sequence and start at 1
                val nextStep = (st.step + 1) % 3
                prefs[stringPreferencesKey("tasbih_step")] = nextStep.toString()
                prefs[stringPreferencesKey("tasbih_count")] = "1"
                newCount = 1
            } else {
                newCount = st.count + 1
                prefs[stringPreferencesKey("tasbih_count")] = newCount.toString()
                reachedNow = (newCount == target)
            }
        }
        val today = LocalDate.now().toString()
        val prev = db.tasbih().getDay(today)?.count ?: 0
        db.tasbih().save(TasbihSession(today, prev + 1))
        runCatching {
            val vib = ctx.getSystemService(Vibrator::class.java)
            if(reachedNow) {
                vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 70, 90), -1))
            } else {
                vib?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        com.tsouli.salat.widget.refreshTasbih(ctx)
        return newCount to reachedNow
    }

    suspend fun reset(ctx:Context, store:DataStore<Preferences>) {
        store.edit { prefs ->
            prefs[stringPreferencesKey("tasbih_step")] = "0"
            prefs[stringPreferencesKey("tasbih_count")] = "0"
        }
        com.tsouli.salat.widget.refreshTasbih(ctx)
    }
}

// 5.1 Tasbih full-screen counter
@Composable fun TasbihScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val ctx = LocalContext.current
    val labels = remember { HisnData.sequence(ctx) }
    val state = p.tasbihState()
    val today = LocalDate.now().toString()
    val todayLog by remember(today){ vm.db.tasbih().range(today, today) }.collectAsState(emptyList())
    val todayTotal = todayLog.firstOrNull()?.count ?: 0
    val scope = rememberCoroutineScope()
    val dhikrLabel = labels.getOrElse(state.step) { labels.firstOrNull().orEmpty() }

    fun tap() {
        scope.launch { TasbihOps.increment(ctx, ctx.preferences, vm.db) }
    }

    // Intercept hardware volume buttons while Tasbih screen is active
    DisposableEffect(Unit) {
        TasbihVolumeBus.active = true
        onDispose { TasbihVolumeBus.active = false }
    }
    LaunchedEffect(Unit) {
        TasbihVolumeBus.taps.collect { tap() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { tap() }
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("\u2066${state.step + 1} / ${labels.size.coerceAtLeast(1)}\u2069")
                    if(state.reached) Pill(tr("Objectif atteint","اكتمل الهدف","Target reached"), true)
                }
                if (labels.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        labels.forEachIndexed { idx, lbl ->
                            val current = idx == state.step
                            Surface(
                                shape = CircleShape,
                                color = if (current) colors.primaryContainer else extras.track,
                                contentColor = if (current) colors.onPrimaryContainer else colors.onSurfaceVariant
                            ) {
                                Text(
                                    lbl,
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = fonts.labelSmall.copy(textDirection = TextDirection.Rtl),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Text(
                    dhikrLabel,
                    style = fonts.headlineLarge.copy(fontSize = 34.sp, lineHeight = 52.sp, textDirection = TextDirection.Rtl),
                    textAlign = TextAlign.Center,
                    color = colors.primary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Counter(state.count, state.currentTarget) { tap() }
                Text(
                    tr("Touchez l’écran ou les boutons Volume pour compter","المس الشاشة أو أزرار الصوت للعدّ","Tap anywhere or use Volume keys to count"),
                    style = fonts.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { scope.launch { TasbihOps.reset(ctx, ctx.preferences) } },
                        modifier = Modifier.size(52.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = extras.track, contentColor = colors.onSurface)
                    ) {
                        Icon(Icons.Outlined.Refresh, tr("Réinitialiser","إعادة الضبط","Reset"))
                    }
                    FilledIconButton(
                        onClick = { tap() },
                        modifier = Modifier.size(68.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                    ) {
                        Icon(Icons.Outlined.Add, tr("Compter","عدّ","Count"), Modifier.size(32.dp))
                    }
                    FilledTonalIconButton(
                        onClick = { go("tasbihHistory") },
                        modifier = Modifier.size(52.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = extras.track, contentColor = colors.onSurface)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.List, tr("Séquences et historique","التسلسلات والسجل","Sequences & history"))
                    }
                }
                Panel(Modifier.clickable { go("tasbihHistory") }) {
                    val seqDesc = if(state.custom) state.targets.joinToString(" / ") else "33 / 33 / 34"
                    Item(
                        Icons.Outlined.Repeat,
                        tr("Séquence","التسلسل","Sequence"),
                        "\u2066$seqDesc\u2069 · ${tr("Aujourd’hui","اليوم","Today")}: ${amount(todayTotal)}",
                        click = { go("tasbihHistory") }
                    )
                }
            }
        }
    }
}

// 5.2 Sequences & History
@Composable fun TasbihHistory(vm:PreferencesModel, p:Preferences) {
    val ctx = LocalContext.current
    val labels = remember { HisnData.sequence(ctx) }
    val state = p.tasbihState()
    val today = LocalDate.now()
    val start = today.minusDays(6)
    val history by remember(today){ vm.db.tasbih().range(start.toString(), today.toString()) }.collectAsState(emptyList())
    val byDate = remember(history){ history.associateBy { it.date } }
    val days = remember(today){ (0L..6L).map { start.plusDays(it) } }
    val weekTotal = days.sumOf { byDate[it.toString()]?.count ?: 0 }
    val todayTotal = byDate[today.toString()]?.count ?: 0
    val maxDay = days.maxOf { byDate[it.toString()]?.count ?: 0 }.coerceAtLeast(1)
    val langLocale = Locale.forLanguageTag(Language.current)
    val scope = rememberCoroutineScope()

    Page {
        SegmentedBar(
            labels = listOf("33 · 33 · 34", tr("Personnalisé","مخصص","Custom")),
            selectedIndex = if (state.custom) 1 else 0,
            onSelect = { idx ->
                vm.update(mapOf("tasbih_mode" to if (idx == 1) "custom" else "preset", "tasbih_step" to "0", "tasbih_count" to "0"))
            }
        )

        Panel {
            labels.forEachIndexed { idx, label ->
                val targetVal = if(state.custom) state.targets[idx] else listOf(33,33,34)[idx]
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), style = fonts.titleMedium.copy(textDirection = TextDirection.Rtl))
                    if(state.custom) {
                        IconButton({ vm.save("tasbih_t$idx", (targetVal - 5).coerceAtLeast(1)) }) {
                            Icon(Icons.Outlined.Remove, tr("Diminuer","إنقاص","Decrease"))
                        }
                        Text(amount(targetVal), style = fonts.titleSmall)
                        IconButton({ vm.save("tasbih_t$idx", (targetVal + 5).coerceAtMost(999)) }) {
                            Icon(Icons.Outlined.Add, tr("Augmenter","زيادة","Increase"))
                        }
                    } else {
                        Pill(amount(targetVal))
                    }
                }
            }
        }

        Text(tr("Historique · 7 jours","السجل · 7 أيام","History · 7 days"), style = fonts.titleMedium)
        Panel {
            Row(
                Modifier.fillMaxWidth().height(140.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { d ->
                    val c = byDate[d.toString()]?.count ?: 0
                    val ratio = (c.toFloat() / maxDay.toFloat()).coerceIn(0.06f, 1f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if(c > 0) amount(c) else "", style = fonts.labelSmall, color = colors.onSurfaceVariant)
                        Box(
                            Modifier
                                .width(22.dp)
                                .height((90 * ratio).dp)
                                .background(
                                    if(d == today) colors.primary else colors.primaryContainer,
                                    RoundedCornerShape(7.dp)
                                )
                        )
                        Text(
                            d.dayOfWeek.getDisplayName(TextStyle.NARROW, langLocale),
                            style = fonts.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
            PairLine(tr("Aujourd’hui","اليوم","Today"), amount(todayTotal))
            PairLine(tr("Cette semaine","هذا الأسبوع","This week"), amount(weekTotal))
        }

        if(weekTotal > 0) {
            Action(tr("Effacer l’historique","مسح السجل","Clear history"), danger = true) {
                scope.launch { vm.db.tasbih().clearAll() }
            }
        }
    }
}
