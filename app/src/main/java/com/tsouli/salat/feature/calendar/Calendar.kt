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

@Composable fun hijriMonthName(month:Int):String {
    val months=tr(
        "Mouharram/Safar/Rabi I/Rabi II/Joumada I/Joumada II/Rajab/Chaabane/Ramadan/Chawwal/Dhou al-Qiʿda/Dhou al-Hijja",
        "محرم/صفر/ربيع الأول/ربيع الآخر/جمادى الأولى/جمادى الآخرة/رجب/شعبان/رمضان/شوال/ذو القعدة/ذو الحجة",
        "Muharram/Safar/Rabi I/Rabi II/Jumada I/Jumada II/Rajab/Shaban/Ramadan/Shawwal/Dhul Qadah/Dhul Hijjah"
    ).split('/')
    return months[(month - 1).coerceIn(0, 11)]
}

@Composable fun fastKindLabel(kind:FastKind):String = when(kind) {
    FastKind.MON_THU -> tr("Lundi / Jeudi","الاثنين والخميس","Monday / Thursday")
    FastKind.WHITE_DAYS -> tr("Jours blancs (13-14-15)","الأيام البيض","White days (13-15)")
    FastKind.SHAWWAL -> tr("6 jours de Chawwal","ست من شوال","6 days of Shawwal")
    FastKind.ARAFAT -> tr("Jour de Arafat","يوم عرفة","Day of Arafat")
    FastKind.ASHURA -> tr("Achoura / Tasuʿa","عاشوراء وتاسوعاء","Ashura / Tasu'a")
    FastKind.RAMADAN -> tr("Jeûne du Ramadan","صيام رمضان","Ramadan fast")
}

// 7.1 Monthly Calendar (Gregorian + Hijri side-by-side)
@Composable fun CalendarScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val today = LocalDate.now()
    val shift = (p.value("shift","0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    var monthStart by remember { mutableStateOf(today.withDayOfMonth(1)) }
    val monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth())
    val fasts by remember(monthStart){ vm.db.fasts().range(monthStart.toString(), monthEnd.toString()) }.collectAsState(emptyList())
    val fastedDates = remember(fasts){ fasts.filter { it.status == "fasted" }.map { it.date }.toSet() }
    val locale = Locale.forLanguageTag(Language.current)
    val monthTitle = monthStart.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        .replaceFirstChar { it.titlecase(locale) }
    val firstLunar = monthStart.lunar(shift)
    val lastLunar = monthEnd.lunar(shift)
    val hijriSpan = if (firstLunar.month == lastLunar.month) {
        "${hijriMonthName(firstLunar.month)} ${firstLunar.year}"
    } else {
        "${hijriMonthName(firstLunar.month)} – ${hijriMonthName(lastLunar.month)} ${lastLunar.year}"
    }

    val leadingBlanks = (monthStart.dayOfWeek.value - 1) // Mon=0..Sun=6
    val totalDays = monthStart.lengthOfMonth()
    val lang = Language.current
    fun pick(fr:String, ar:String, en:String) = when(lang){ "ar"->ar; "en"->en; else->fr }
    val monthEvents = remember(monthStart, shift, lang) {
        (0 until totalDays).flatMap { i ->
            val d = monthStart.plusDays(i.toLong())
            val isl = islamicEventsOn(d, shift).map { Triple(d, pick(it.fr, it.ar, it.en), false) }
            val nat = moroccanHolidaysOn(d).map { Triple(d, pick(it.fr, it.ar, it.en), true) }
            isl + nat
        }
    }

    Page {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ monthStart = monthStart.minusMonths(1) }) {
                Icon(Icons.Outlined.ChevronLeft, tr("Mois précédent","الشهر السابق","Previous month"))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(monthTitle, style = fonts.titleLarge)
                Text(hijriSpan, style = fonts.bodySmall, color = colors.onSurfaceVariant)
            }
            IconButton({ monthStart = monthStart.plusMonths(1) }) {
                Icon(Icons.Outlined.ChevronRight, tr("Mois suivant","الشهر التالي","Next month"))
            }
        }

        // Hijri adjustment ±1 or ±2 days (F2)
        Panel {
            PairLine(
                tr("Ajustement hégirien","تعديل التاريخ الهجري","Hijri adjustment"),
                if(shift > 0) "+${amount(shift,"j","ي","d")}" else amount(shift,"j","ي","d")
            )
            val shifts = listOf(-2, -1, 0, 1, 2)
            SegmentedBar(
                labels = shifts.map { s -> if (s > 0) "+$s" else "$s" },
                selectedIndex = shifts.indexOf(shift).coerceAtLeast(0),
                onSelect = { vm.save("shift", shifts[it]) }
            )
        }

        // Calendar grid
        Panel {
            val dayHeaders = (1..7).map { DayOfWeek.of(it).getDisplayName(TextStyle.NARROW, locale) }
            Row(Modifier.fillMaxWidth()) {
                dayHeaders.forEach { h ->
                    Text(h, Modifier.weight(1f), textAlign = TextAlign.Center, style = fonts.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            val totalCells = leadingBlanks + totalDays
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c - leadingBlanks
                        if (idx !in 0 until totalDays) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val d = monthStart.plusDays(idx.toLong())
                            val l = d.lunar(shift)
                            val isToday = d == today
                            val hasIslEvent = islamicEventsOn(d, shift).isNotEmpty()
                            val hasNatEvent = moroccanHolidaysOn(d).isNotEmpty()
                            val hasFast = recommendedFasts(d, shift).isNotEmpty()
                            val loggedFast = d.toString() in fastedDates
                            val bg = when {
                                isToday -> colors.primary
                                hasIslEvent -> extras.warmBg
                                else -> Color.Transparent
                            }
                            val fg = when {
                                isToday -> colors.onPrimary
                                hasIslEvent -> extras.warmFg
                                else -> colors.onSurface
                            }
                            val subFg = when {
                                isToday -> colors.onPrimary.copy(alpha = 0.85f)
                                hasIslEvent -> extras.warmFg.copy(alpha = 0.85f)
                                else -> colors.onSurfaceVariant
                            }
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .clickable { go("dayDetail-$d") }
                                    .padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(d.dayOfMonth.toString(), style = fonts.titleSmall.tnum(), color = fg)
                                Text(l.day.toString(), style = fonts.labelSmall.tnum(), color = subFg)
                                val marker = when {
                                    loggedFast -> "✓"
                                    hasIslEvent -> "◆"
                                    hasNatEvent -> "◇"
                                    hasFast -> "•"
                                    else -> " "
                                }
                                Text(
                                    marker,
                                    style = fonts.labelSmall,
                                    color = if (isToday) colors.onPrimary else if (hasIslEvent) extras.warmFg else colors.primary
                                )
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("• " + tr("Jeûne conseillé","صيام مستحب","Fast"))
                Pill("◆ " + tr("Événement","مناسبة","Event"), true)
            }
        }

        // Quick links to 7.3 & 7.4
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                Action(tr("Événements","المناسبات","Events"), soft = true) { go("events") }
            }
            Box(Modifier.weight(1f)) {
                Action(tr("Convertisseur","تحويل التاريخ","Converter"), soft = true) { go("converter") }
            }
        }

        // Events in this month
        if (monthEvents.isNotEmpty()) {
            Text(tr("Ce mois-ci","هذا الشهر","This month"), style = fonts.titleMedium)
            Panel {
                monthEvents.forEach { (d, title, national) ->
                    Item(
                        if (national) Icons.Outlined.Flag else Icons.Outlined.AutoAwesome,
                        title,
                        "${d.pretty()} · ${d.hijri(shift)}",
                        click = { go("dayDetail-$d") }
                    )
                }
            }
        }
    }
}

// 7.2 Day Detail Screen
@Composable fun DayDetailScreen(vm:PreferencesModel, p:Preferences, dateIso:String) {
    val date = remember(dateIso){ runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now()) }
    val shift = (p.value("shift","0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val schedule = remember(p){ p.schedule() }
    val times = remember(schedule, date){ schedule.times(date) }
    val islEvents = remember(date, shift){ islamicEventsOn(date, shift) }
    val natEvents = remember(date){ moroccanHolidaysOn(date) }
    val fasts = remember(date, shift){ recommendedFasts(date, shift) }
    val forbidden = remember(date, shift){ date.lunar(shift).isForbiddenFast() }
    val fastEntryList by remember(date){ vm.db.fasts().range(date.toString(), date.toString()) }.collectAsState(emptyList())
    val fastEntry = fastEntryList.firstOrNull()
    val scope = rememberCoroutineScope()

    Page {
        Hero(Sky.DOHR) {
            Text(date.pretty(), style = fonts.labelMedium)
            Text(date.hijri(shift), style = fonts.headlineMedium)
            islEvents.forEach { ev ->
                Pill(tr(ev.fr, ev.ar, ev.en), true)
            }
            natEvents.forEach { ev ->
                Pill(tr(ev.fr, ev.ar, ev.en))
            }
            if (fasts.isNotEmpty()) {
                Pill(fasts.map { fastKindLabel(it) }.joinToString(" · "))
            }
        }

        if (!forbidden) {
            Panel {
                val fasted = fastEntry?.status == "fasted"
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Jeûne effectué ce jour","صيام هذا اليوم","Fasted on this day"), style = fonts.titleSmall)
                        if (fasts.isNotEmpty()) {
                            Text(fastKindLabel(fasts.first()), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                    Switch(fasted, { checked ->
                        scope.launch {
                            if (checked) {
                                val k = if (date.lunar(shift).month == 9) "ramadan" else "sunnah"
                                vm.db.fasts().save(FastLog(date.toString(), k, "fasted", fastEntry?.tarawih ?: false))
                            } else {
                                vm.db.fasts().remove(date.toString())
                            }
                        }
                    })
                }
            }
        } else {
            Panel {
                Text(tr("Jour où le jeûne est interdit (Aïd / jours de Tachriq).","يوم يحرم فيه الصيام (العيد أو أيام التشريق).","Fasting is forbidden on this day (Eid / Tashriq)."), style = fonts.bodySmall, color = colors.onSurfaceVariant)
            }
        }

        Text(tr("Horaires de ce jour","مواقيت هذا اليوم","Prayer times for this day"), style = fonts.titleMedium)
        Panel {
            PairLine(tr("Imsak","الإمساك","Imsak"), times.imsak().hm())
            times.forEachIndexed { i, t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(sunIcons[i], null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(name(i), Modifier.weight(1f), style = fonts.titleSmall)
                    Text(t.hm(), style = fonts.titleMedium)
                }
            }
        }
    }
}

// 7.3 Upcoming Events Screen
@Composable fun EventsScreen(p:Preferences, go:(String)->Unit) {
    val today = LocalDate.now()
    val shift = (p.value("shift","0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val islamic = remember(today, shift){ upcomingIslamicEvents(today, shift) }
    val moroccan = remember(today, shift){ upcomingMoroccanHolidays(today, shift) }
    val nextFasts = remember(today, shift){
        (0L..30L).map { today.plusDays(it) }
            .mapNotNull { d ->
                val reasons = recommendedFasts(d, shift)
                if (reasons.isNotEmpty()) d to reasons else null
            }
            .take(10)
    }
    var tab by remember { mutableIntStateOf(0) }
    val firstEvent = islamic.firstOrNull()

    Page {
        firstEvent?.let { ev ->
            Hero(Sky.MAGHRIB) {
                Text(tr("Prochain événement","المناسبة القادمة","Next event"), style = fonts.labelMedium)
                Text(tr(ev.fr, ev.ar, ev.en), style = fonts.headlineMedium)
                Text(ev.date.pretty(), style = fonts.bodySmall)
                Pill(
                    if (ev.daysUntil == 0L) tr("Aujourd’hui","اليوم","Today")
                    else tr("Dans ${ev.daysUntil} jours","بعد ${ev.daysUntil} يوماً","In ${ev.daysUntil} days"),
                    true
                )
            }
        }

        SegmentedBar(
            labels = listOf(
                tr("Islamiques","إسلامية","Islamic"),
                tr("Maroc","المغرب","Morocco"),
                tr("Jeûnes","الصيام","Fasts")
            ),
            selectedIndex = tab,
            onSelect = { tab = it }
        )

        Panel {
            when (tab) {
                0 -> islamic.forEach { ev ->
                    Item(
                        if (ev.major) Icons.Outlined.AutoAwesome else Icons.Outlined.CalendarMonth,
                        tr(ev.fr, ev.ar, ev.en),
                        "${ev.date.pretty()} · ${ev.date.hijri(shift)}",
                        click = { go("dayDetail-${ev.date}") }
                    ) {
                        Pill(if (ev.daysUntil == 0L) tr("Aujourd’hui","اليوم","Today") else "\u2066J−${ev.daysUntil}\u2069", ev.major)
                    }
                }
                1 -> moroccan.forEach { ev ->
                    Item(
                        Icons.Outlined.Flag,
                        tr(ev.fr, ev.ar, ev.en),
                        ev.date.pretty(),
                        click = { go("dayDetail-${ev.date}") }
                    ) {
                        Pill(if (ev.daysUntil == 0L) tr("Aujourd’hui","اليوم","Today") else "\u2066J−${ev.daysUntil}\u2069")
                    }
                }
                else -> nextFasts.forEach { (d, reasons) ->
                    val diff = java.time.temporal.ChronoUnit.DAYS.between(today, d)
                    Item(
                        Icons.Outlined.NightsStay,
                        reasons.map { fastKindLabel(it) }.joinToString(" · "),
                        "${d.pretty()} · ${d.hijri(shift)}",
                        click = { go("dayDetail-$d") }
                    ) {
                        Pill(if (diff == 0L) tr("Aujourd’hui","اليوم","Today") else "\u2066J−$diff\u2069")
                    }
                }
            }
        }
    }
}

// 7.4 Date Converter (Gregorian <-> Hijri)
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ConverterScreen(p:Preferences, go:(String)->Unit) {
    val shift = (p.value("shift","0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val today = LocalDate.now()
    var gDate by remember { mutableStateOf(today) }
    val lDate = remember(gDate, shift){ gDate.lunar(shift) }
    var showDatePicker by remember { mutableStateOf(false) }

    var hYearText by remember(lDate){ mutableStateOf(lDate.year.toString()) }
    var hMonth by remember(lDate){ mutableIntStateOf(lDate.month) }
    var hDay by remember(lDate){ mutableIntStateOf(lDate.day) }
    var errorMsg by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val initialMillis = remember(gDate) { gDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton({
                    pickerState.selectedDateMillis?.let { ms ->
                        gDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        errorMsg = false
                    }
                    showDatePicker = false
                }) { Text(tr("Valider","تأكيد","OK")) }
            },
            dismissButton = {
                TextButton({ showDatePicker = false }) { Text(tr("Annuler","إلغاء","Cancel")) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    @Composable fun CompactStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(14.dp),
            color = extras.track,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(Modifier.padding(vertical = 6.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = fonts.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onMinus, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Remove, null, Modifier.size(16.dp))
                    }
                    Text(value, style = fonts.titleSmall.tnum(), maxLines = 1)
                    IconButton(onClick = onPlus, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    Page {
        // Gregorian -> Hijri
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("Date grégorienne","التاريخ الميلادي","Gregorian date"), style = fonts.titleMedium)
                TextButton({ showDatePicker = true }) {
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("Choisir","اختيار","Pick"))
                }
            }
            Text(gDate.pretty(), style = fonts.headlineMedium.tnum(), color = colors.primary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactStepper(tr("Jour","اليوم","Day"), "${gDate.dayOfMonth}", { gDate = gDate.minusDays(1) }, { gDate = gDate.plusDays(1) }, Modifier.weight(1f))
                CompactStepper(tr("Mois","الشهر","Month"), "${gDate.monthValue}", { gDate = gDate.minusMonths(1) }, { gDate = gDate.plusMonths(1) }, Modifier.weight(1f))
                CompactStepper(tr("Année","السنة","Year"), "${gDate.year}", { gDate = gDate.minusYears(1) }, { gDate = gDate.plusYears(1) }, Modifier.weight(1f))
            }
        }

        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            Surface(shape = CircleShape, color = colors.primaryContainer) {
                Icon(Icons.Outlined.SwapVert, null, Modifier.padding(8.dp).size(24.dp), tint = colors.onPrimaryContainer)
            }
        }

        // Hijri -> Gregorian
        Panel {
            Text(tr("Date hégirienne","التاريخ الهجري","Hijri date"), style = fonts.titleMedium)
            Text(gDate.hijri(shift), style = fonts.headlineMedium.tnum(), color = colors.primary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    hYearText,
                    { hYearText = it.filter(Char::isDigit).take(4) },
                    Modifier.weight(1f),
                    label = { Text(tr("Année","السنة","Year")) },
                    singleLine = true
                )
                CompactStepper(tr("Mois","الشهر","Month"), "$hMonth", { hMonth = if (hMonth > 1) hMonth - 1 else 12 }, { hMonth = if (hMonth < 12) hMonth + 1 else 1 }, Modifier.weight(1f))
                CompactStepper(tr("Jour","اليوم","Day"), "$hDay", { hDay = if (hDay > 1) hDay - 1 else 30 }, { hDay = if (hDay < 30) hDay + 1 else 1 }, Modifier.weight(1f))
            }
            if (errorMsg) Text(tr("Date hégirienne invalide","تاريخ هجري غير صالح","Invalid Hijri date"), color = colors.error, style = fonts.bodySmall)
            Action(tr("Convertir vers grégorien","تحويل إلى ميلادي","Convert to Gregorian"), soft = true) {
                val y = hYearText.toIntOrNull()
                if (y != null) {
                    runCatching {
                        val maxD = Lunar(y, hMonth, 1).monthLength()
                        gDate = Lunar(y, hMonth, hDay.coerceIn(1, maxD)).gregorian(shift)
                        errorMsg = false
                    }.onFailure { errorMsg = true }
                } else errorMsg = true
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                Action(tr("Aujourd’hui","اليوم","Today"), soft = true) { gDate = today; errorMsg = false }
            }
            Box(Modifier.weight(1f)) {
                Action(tr("Voir ce jour","عرض اليوم","View day")) { go("dayDetail-$gDate") }
            }
        }
    }
}
