package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.datastore.preferences.core.Preferences
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.*
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

// 2.6 Prayer Tracking (Weekly Grid + 1-tap Suivi -> Qada link)
@Composable fun PrayerTrackingScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val today = LocalDate.now()
    var weekStart by remember { mutableStateOf(today.with(DayOfWeek.MONDAY)) }
    val weekEnd = weekStart.plusDays(6)
    val days = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }
    val logs by remember(weekStart) { vm.db.logs().range(weekStart.toString(), weekEnd.toString()) }.collectAsState(emptyList())
    val qadaRows by remember { vm.db.qada().allFlow() }.collectAsState(emptyList())
    val logMap = remember(logs) { logs.associateBy { it.date to it.prayer } }
    val locale = Locale.forLanguageTag(Language.current)
    val fmt = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val scope = rememberCoroutineScope()
    var missedPromptPrayer by remember { mutableStateOf<Int?>(null) }

    val validCount = days.sumOf { d -> prayers.count { pr -> logMap[d.toString() to pr]?.status in setOf("done","group","late") } }
    val perfectWeek = validCount == 35
    val emptyDays = days.filter { d -> !d.isAfter(today) && prayers.none { pr -> logMap[d.toString() to pr] != null } }

    fun nextStatus(cur:String?):String? = when(cur) {
        null -> "done"
        "done" -> "group"
        "group" -> "late"
        "late" -> "missed"
        else -> null
    }

    Page {
        SegmentedBar(
            labels = listOf(tr("Suivi","المتابعة","Track"), tr("Stats","الإحصاء","Stats"), tr("Qada","القضاء","Qada"), tr("Voyage","السفر","Travel")),
            selectedIndex = 0,
            onSelect = { idx ->
                when(idx) {
                    1 -> go("prayerStats")
                    2 -> go("qada")
                    3 -> go("travel")
                }
            }
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ weekStart = weekStart.minusWeeks(1) }) {
                Icon(Icons.Outlined.ChevronLeft, tr("Semaine précédente","الأسبوع السابق","Previous week"))
            }
            Text(
                "${weekStart.format(fmt)} – ${weekEnd.format(fmt)}",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = fonts.titleMedium.tnum()
            )
            IconButton({ weekStart = weekStart.plusWeeks(1) }) {
                Icon(Icons.Outlined.ChevronRight, tr("Semaine suivante","الأسبوع التالي","Next week"))
            }
        }

        // Smart Suivi -> Qada quick action when a prayer is marked missed
        missedPromptPrayer?.let { pr ->
            Surface(shape = RoundedCornerShape(16.dp), color = extras.warmBg, border = BorderStroke(1.dp, extras.gold.copy(alpha = 0.45f))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr("${name(pr)} manquée : ajouter au Qada ?","فاتت ${name(pr)}: إضافتها للقضاء؟","${name(pr)} missed: add to Qada?"),
                        Modifier.weight(1f),
                        style = fonts.bodySmall,
                        color = extras.warmFg
                    )
                    TextButton({
                        scope.launch {
                            val cur = qadaRows.firstOrNull { it.prayer == pr }?.count ?: 0
                            vm.db.qada().save(QadaCounter(pr, cur + 1))
                            missedPromptPrayer = null
                        }
                    }) { Text("+1 Qada", color = extras.warmFg) }
                }
            }
        }

        if (perfectWeek) {
            Pill(tr("Semaine parfaite · 35 / 35","أسبوع مكتمل · 35 / 35","Perfect week · 35 / 35"))
        } else if (emptyDays.isNotEmpty()) {
            Pill(tr("${emptyDays.size} jour(s) à compléter","${emptyDays.size} أيام غير مسجلة","${emptyDays.size} day(s) to log"), true)
        }

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(42.dp))
                prayers.forEach { pr ->
                    Text(
                        name(pr).take(4),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = fonts.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            days.forEach { d ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (d == today) colors.primaryContainer.copy(alpha = 0.4f) else Color.Transparent)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.width(42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(3), style = fonts.labelSmall, color = colors.onSurfaceVariant)
                        Text(d.dayOfMonth.toString(), style = fonts.titleSmall.tnum())
                    }
                    prayers.forEach { pr ->
                        val entry = logMap[d.toString() to pr]
                        val (icon, tint) = when (entry?.status) {
                            "done" -> Icons.Outlined.Check to colors.primary
                            "group" -> Icons.Outlined.Groups to colors.primary
                            "late" -> Icons.Outlined.Schedule to extras.warmFg
                            "missed" -> Icons.Outlined.Close to colors.error
                            else -> Icons.Outlined.RadioButtonUnchecked to colors.outlineVariant
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = nextStatus(entry?.status)
                                    scope.launch {
                                        if (next == null && entry != null) vm.db.logs().remove(entry)
                                        else if (next != null) vm.db.logs().save(PrayerLog(d.toString(), pr, next))
                                    }
                                    if (next == "missed") missedPromptPrayer = pr
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, entry?.status ?: "none", tint = tint)
                        }
                    }
                }
            }
        }

        Panel {
            Text(tr("Touchez une case pour changer l’état :","المس أي خانة لتغيير الحالة:","Tap a cell to cycle status:"), style = fonts.bodySmall, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = colors.primary)
                    Text(tr("Faite","مكتملة","Done"), style = fonts.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Groups, null, Modifier.size(16.dp), tint = colors.primary)
                    Text(tr("Groupe","جماعة","Group"), style = fonts.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = extras.warmFg)
                    Text(tr("Retard","متأخرة","Late"), style = fonts.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Close, null, Modifier.size(16.dp), tint = colors.error)
                    Text(tr("Manquée","فائتة","Missed"), style = fonts.labelSmall)
                }
            }
        }
    }
}

// 2.7 Prayer Statistics + 30-day Regularity Heatmap
@Composable fun PrayerStatsScreen(vm:PreferencesModel) {
    val today = LocalDate.now()
    var monthMode by remember { mutableStateOf(false) }
    val allLogs by remember { vm.db.logs().allFlow() }.collectAsState(emptyList())
    val locale = Locale.forLanguageTag(Language.current)

    val spanDays = if (monthMode) 30 else 7
    val start = today.minusDays((spanDays - 1).toLong())
    val windowLogs = remember(allLogs, start) {
        allLogs.filter { it.date >= start.toString() && it.date <= today.toString() }
    }
    val doneOnTime = windowLogs.count { it.status == "done" }
    val inGroup = windowLogs.count { it.status == "group" }
    val late = windowLogs.count { it.status == "late" }
    val missed = windowLogs.count { it.status == "missed" }
    val totalCompleted = doneOnTime + inGroup + late
    val maxPossible = spanDays * 5
    val rate = ((totalCompleted * 100.0) / maxPossible).roundToInt()

    val logsByDate = remember(allLogs) { allLogs.groupBy { it.date } }
    val streak = remember(logsByDate, today) {
        var s = 0
        var cursor = today
        val todayCount = logsByDate[today.toString()]?.count { it.status != "missed" } ?: 0
        if (todayCount < 5) cursor = today.minusDays(1)
        while (true) {
            val c = logsByDate[cursor.toString()]?.count { it.status != "missed" } ?: 0
            if (c >= 5) { s++; cursor = cursor.minusDays(1) } else break
        }
        s
    }

    val last30Counts = remember(logsByDate, today) {
        (0L..29L).map { i ->
            val d = today.minusDays(29 - i).toString()
            logsByDate[d]?.count { it.status != "missed" } ?: 0
        }
    }

    Page {
        SegmentedBar(
            labels = listOf(tr("Semaine (7 j)","الأسبوع (7 ي)","Week (7 d)"), tr("Mois (30 j)","الشهر (30 ي)","Month (30 d)")),
            selectedIndex = if(monthMode) 1 else 0,
            onSelect = { monthMode = it == 1 }
        )

        if (allLogs.isEmpty()) {
            Notice(
                tr("Aucune donnée","لا توجد بيانات","No data yet"),
                tr("Validez une prière pour voir votre progression et votre série.","سجّل صلاة لرؤية تقدمك وسلسلتك.","Check off a prayer to see your progress and streak.")
            )
            return@Page
        }

        Hero(Sky.ASR) {
            Text(tr("Prières accomplies","صلوات مكتملة","Prayers completed"), style = fonts.labelMedium)
            Text("\u2066$totalCompleted / $maxPossible\u2069", style = fonts.headlineLarge.copy(fontSize = 38.sp).tnum())
            Pill(amount(rate, "%"))
        }

        val last7 = remember(today) { (0L..6L).map { today.minusDays(6 - it) } }
        Text(tr("7 derniers jours","آخر 7 أيام","Last 7 days"), style = fonts.titleMedium)
        Panel {
            Row(
                Modifier.fillMaxWidth().height(135.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                last7.forEach { d ->
                    val c = logsByDate[d.toString()]?.count { it.status != "missed" } ?: 0
                    val ratio = (c / 5f).coerceIn(0.08f, 1f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$c/5", style = fonts.labelSmall.tnum(), color = colors.onSurfaceVariant)
                        Box(
                            Modifier
                                .width(22.dp)
                                .height((84 * ratio).dp)
                                .background(
                                    if (c == 5) colors.primary else colors.primaryContainer,
                                    RoundedCornerShape(7.dp)
                                )
                        )
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style = fonts.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }

        ActivityHeatmap(
            title = tr("Régularité · 30 derniers jours","الانتظام · آخر 30 يوماً","Consistency · Last 30 days"),
            values = last30Counts,
            maxPerDay = 5
        )

        Panel {
            Item(
                Icons.Outlined.LocalFireDepartment,
                tr("Série en cours","الأيام المتتالية","Current streak"),
                tr("Jours complets (5/5) sans prière manquée","أيام كاملة دون صلاة فائتة","Complete 5/5 days in a row")
            ) {
                Pill(amount(streak, "j", "ي", "d"), streak > 0)
            }
            PairLine(tr("À l’heure","في وقتها","On time"), amount(doneOnTime))
            PairLine(tr("En groupe","في جماعة","In congregation"), amount(inGroup))
            PairLine(tr("En retard","متأخرة","Late"), amount(late))
            PairLine(tr("Manquées","فائتة","Missed"), amount(missed))
        }
    }
}

// 2.8 Qada (Make-up prayers counter)
@Composable fun QadaScreen(vm:PreferencesModel) {
    val rows by remember { vm.db.qada().allFlow() }.collectAsState(emptyList())
    val byPrayer = remember(rows) { rows.associate { it.prayer to it.count } }
    val total = prayers.sumOf { byPrayer[it] ?: 0 }
    val scope = rememberCoroutineScope()

    fun update(pr:Int, delta:Int) {
        val next = ((byPrayer[pr] ?: 0) + delta).coerceAtLeast(0)
        scope.launch { vm.db.qada().save(QadaCounter(pr, next)) }
    }

    Page {
        if (total == 0) {
            Panel {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(48.dp), tint = colors.primary)
                    Text(tr("Tout est à jour","اكتمل القضاء","All caught up"), style = fonts.headlineMedium)
                    Text(
                        tr("Aucune prière à rattraper pour le moment.","لا توجد صلوات للقضاء حالياً.","No make-up prayers remaining."),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Hero(Sky.FAJR) {
                Text(tr("Prières à rattraper","صلوات للقضاء","Make-up prayers"), style = fonts.labelMedium)
                Text(amount(total), style = fonts.headlineLarge.copy(fontSize = 42.sp).tnum())
            }
        }

        Panel {
            prayers.forEach { pr ->
                val count = byPrayer[pr] ?: 0
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(sunIcons[pr], null, tint = colors.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(name(pr), Modifier.weight(1f), style = fonts.titleMedium)
                    IconButton({ update(pr, -1) }, enabled = count > 0) {
                        Icon(Icons.Outlined.Remove, tr("Retirer","إنقاص","Decrease"))
                    }
                    Text(amount(count), Modifier.widthIn(min = 32.dp), textAlign = TextAlign.Center, style = fonts.titleMedium.tnum(), color = colors.primary)
                    IconButton({ update(pr, +1) }) {
                        Icon(Icons.Outlined.Add, tr("Ajouter","زيادة","Increase"))
                    }
                }
            }
        }
    }
}

// 2.9 Travel Mode (Qasr / Jam' beyond 80 km from Home)
@Composable fun TravelModeScreen(vm:PreferencesModel, p:Preferences) {
    val currentPlace = p.schedule().place
    val homeCode = p.value("home_city", cities.first().code.toString())
    val homePlace = cities.find { it.code.toString() == homeCode } ?: cities.first()
    val distanceKm = remember(homePlace, currentPlace) {
        homePlace.direction(currentPlace.lat, currentPlace.lon).km
    }
    val autoTravel = distanceKm >= 80.0
    val manualTravel = p.value("travel_mode") == "true"
    val active = autoTravel || manualTravel

    Page {
        Hero(Sky.DOHR) {
            Icon(Icons.Outlined.Flight, null, Modifier.size(34.dp))
            Text(amount(distanceKm.roundToInt(), "km", "كم"), style = fonts.headlineLarge.copy(fontSize = 38.sp).tnum())
            Text(
                tr("Depuis ","من ","From ") + (if (Language.current == "ar") homePlace.arabic else homePlace.name),
                style = fonts.bodyMedium
            )
            Pill(
                if (active) tr("Mode voyage actif (≥ 80 km)","وضع السفر نشط","Travel mode active")
                else tr("Au domicile (< 80 km)","في الإقامة (< 80 كم)","At home (< 80 km)"),
                active
            )
        }

        Panel {
            Toggle(vm, p, "travel_mode", tr("Activer manuellement le mode voyage","تفعيل وضع السفر يدوياً","Manually enable travel mode"))
            Text(
                tr("S’active automatiquement au-delà de 80 km de votre domicile.","يتفعّل تلقائياً عند تجاوز 80 كم من منزلك.","Activates automatically beyond 80 km from home."),
                style = fonts.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        Panel {
            Text(tr("Options de voyage","أحكام السفر","Travel options"), style = fonts.titleMedium)
            Toggle(vm, p, "travel_qasr", tr("Qasr · Raccourcir (Dohr, Asr, Icha : 2 rakaʿat)","قصر الصلاة (الظهر والعصر والعشاء ركعتان)","Qasr · Shorten (Dhuhr, Asr, Isha to 2 rak'at)"), default = true)
            Toggle(vm, p, "travel_jam", tr("Jamʿ · Regrouper (Dohr + Asr, Maghrib + Icha)","جمع الصلاة (الظهر والعصر، المغرب والعشاء)","Jam' · Combine (Dhuhr+Asr, Maghrib+Isha)"), default = false)
        }

        Panel {
            Text(tr("Ville de domicile","مدينة الإقامة","Home city"), style = fonts.titleMedium)
            cities.forEach { c ->
                Item(
                    Icons.Outlined.Home,
                    if (Language.current == "ar") c.arabic else c.name,
                    click = { vm.save("home_city", c.code) }
                ) {
                    if (c.code == homePlace.code) Icon(Icons.Outlined.Check, null, tint = colors.primary)
                }
            }
        }
    }
}
