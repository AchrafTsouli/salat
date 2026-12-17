package com.tsouli.salat.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.*

@Composable fun PrayerTrackingScreen(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val schedule = remember(p) { p.schedule() }
    val now = Instant.now()
    val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    val todayTimes = remember(schedule, today) { schedule.times(today) }
    var weekStart by remember { mutableStateOf(today.with(DayOfWeek.MONDAY)) }
    val weekEnd = weekStart.plusDays(6)
    val days = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }
    val logs by remember(weekStart) { vm.db.logs().range(weekStart.toString(), weekEnd.toString()) }.collectAsState(emptyList())
    val qadaRows by remember { vm.db.qada().allFlow() }.collectAsState(emptyList())
    val logMap = remember(logs) { logs.associateBy { it.date to it.prayer } }
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM", ArabicLocale) }
    val scope = rememberCoroutineScope()
    var missedPromptPrayer by remember { mutableStateOf<Int?>(null) }

    val validCount = days.sumOf { d -> prayers.count { pr -> logMap[d.toString() to pr]?.status in setOf("done", "group", "late") } }
    val perfectWeek = validCount == 35
    val emptyDays = days.filter { d -> !d.isAfter(today) && prayers.none { pr -> logMap[d.toString() to pr] != null } }

    fun nextStatus(cur: String?): String? = when (cur) {
        null -> "done"
        "done" -> "group"
        "group" -> "late"
        "late" -> "missed"
        else -> null
    }

    Page {
        SegmentedBar(
            labels = listOf("المتابعة", "الإحصاء", "القضاء", "السفر"),
            selectedIndex = 0,
            onSelect = { idx ->
                when (idx) {
                    1 -> go("prayerStats")
                    2 -> go("qada")
                    3 -> go("travel")
                }
            }
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ weekStart = weekStart.minusWeeks(1) }) {
                Icon(Icons.Outlined.ChevronRight, "الأسبوع السابق")
            }
            Text(
                "${weekStart.format(fmt)} – ${weekEnd.format(fmt)}",
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = fonts.titleMedium.tnum()
            )
            IconButton({ weekStart = weekStart.plusWeeks(1) }) {
                Icon(Icons.Outlined.ChevronLeft, "الأسبوع التالي")
            }
        }

        missedPromptPrayer?.let { pr ->
            Surface(shape = RoundedCornerShape(16.dp), color = extras.warmBg, border = BorderStroke(1.dp, extras.gold.copy(alpha = 0.45f))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "فاتت ${name(pr)}: إضافتها للقضاء؟",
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
                    }) { Text("+1 قضاء", color = extras.warmFg) }
                }
            }
        }

        if (perfectWeek) {
            Pill("أسبوع مكتمل · 35 / 35")
        } else if (emptyDays.isNotEmpty()) {
            Pill("${emptyDays.size} أيام غير مسجلة", true)
        }

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(42.dp))
                prayers.forEach { pr ->
                    Text(
                        shortPrayerName(pr),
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
                        Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, ArabicLocale), style = fonts.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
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
                                    val isFuture = d.isAfter(today) || (d == today && todayTimes[pr].toInstant() > now)
                                    if (isFuture && entry == null) {
                                        android.widget.Toast.makeText(ctx, "لم يحن وقت هذه الصلاة بعد", android.widget.Toast.LENGTH_SHORT).show()
                                        return@clickable
                                    }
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
            Text("المس أي خانة لتغيير الحالة:", style = fonts.bodySmall, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = colors.primary)
                    Text("في وقتها", style = fonts.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Groups, null, Modifier.size(16.dp), tint = colors.primary)
                    Text("جماعة", style = fonts.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = extras.warmFg)
                    Text("متأخرة", style = fonts.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Close, null, Modifier.size(16.dp), tint = colors.error)
                    Text("فائتة", style = fonts.labelSmall)
                }
            }
        }
    }
}

@Composable fun PrayerStatsScreen(vm: PreferencesModel) {
    val today = LocalDate.now()
    var monthMode by remember { mutableStateOf(false) }
    val allLogs by remember { vm.db.logs().allFlow() }.collectAsState(emptyList())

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
            labels = listOf("الأسبوع (7 ي)", "الشهر (30 ي)"),
            selectedIndex = if (monthMode) 1 else 0,
            onSelect = { monthMode = it == 1 }
        )

        if (allLogs.isEmpty()) {
            Notice("لا توجد بيانات", "سجّل صلاة لرؤية تقدمك وسلسلتك.")
            return@Page
        }

        Hero(Sky.ASR) {
            Text("صلوات مكتملة", style = fonts.labelMedium)
            Text("\u2066$totalCompleted / $maxPossible\u2069", style = fonts.headlineLarge.copy(fontSize = 38.sp).tnum())
            Pill(amount(rate, "%"))
        }

        val last7 = remember(today) { (0L..6L).map { today.minusDays(6 - it) } }
        Text("آخر 7 أيام", style = fonts.titleMedium)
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
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, ArabicLocale), style = fonts.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }

        ActivityHeatmap(
            title = "الانتظام · آخر 30 يوماً",
            values = last30Counts,
            maxPerDay = 5
        )

        Panel {
            Item(
                Icons.Outlined.LocalFireDepartment,
                "الأيام المتتالية",
                "أيام كاملة (5/5) دون صلاة فائتة"
            ) {
                Pill(amount(streak, "ي"), streak > 0)
            }
            PairLine("في وقتها", amount(doneOnTime))
            PairLine("في جماعة", amount(inGroup))
            PairLine("متأخرة", amount(late))
            PairLine("فائتة", amount(missed))
        }
    }
}

@Composable fun QadaScreen(vm: PreferencesModel) {
    val rows by remember { vm.db.qada().allFlow() }.collectAsState(emptyList())
    val byPrayer = remember(rows) { rows.associate { it.prayer to it.count } }
    val total = prayers.sumOf { byPrayer[it] ?: 0 }
    val scope = rememberCoroutineScope()

    fun update(pr: Int, delta: Int) {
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
                    Text("اكتمل القضاء", style = fonts.headlineMedium)
                    Text(
                        "لا توجد صلوات للقضاء حالياً.",
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Hero(Sky.FAJR) {
                Text("صلوات للقضاء", style = fonts.labelMedium)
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
                        Icon(Icons.Outlined.Remove, "إنقاص")
                    }
                    Text(amount(count), Modifier.widthIn(min = 32.dp), textAlign = TextAlign.Center, style = fonts.titleMedium.tnum(), color = colors.primary)
                    IconButton({ update(pr, +1) }) {
                        Icon(Icons.Outlined.Add, "زيادة")
                    }
                }
            }
        }
    }
}

@Composable fun TravelModeScreen(vm: PreferencesModel, p: Preferences) {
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
            Text(amount(distanceKm.roundToInt(), "كم"), style = fonts.headlineLarge.copy(fontSize = 38.sp).tnum())
            Text("من ${homePlace.arabic}", style = fonts.bodyMedium)
            Pill(if (active) "وضع السفر نشط (≥ 80 كم)" else "في الإقامة (< 80 كم)", active)
        }

        Panel {
            Toggle(vm, p, "travel_mode", "تفعيل وضع السفر يدوياً")
            Text(
                "يتفعّل تلقائياً عند تجاوز 80 كم من مدينة إقامتك.",
                style = fonts.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        Panel {
            Text("أحكام السفر", style = fonts.titleMedium)
            Toggle(vm, p, "travel_qasr", "قصر الصلاة (الظهر والعصر والعشاء ركعتان)", default = true)
            Toggle(vm, p, "travel_jam", "جمع الصلاة (الظهر والعصر، المغرب والعشاء)", default = false)
        }

        Panel {
            Text("مدينة الإقامة", style = fonts.titleMedium)
            cities.forEach { c ->
                Item(
                    Icons.Outlined.Home,
                    c.arabic,
                    click = { vm.save("home_city", c.code) }
                ) {
                    if (c.code == homePlace.code) Icon(Icons.Outlined.Check, null, tint = colors.primary)
                }
            }
        }
    }
}
