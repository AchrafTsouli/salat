package com.tsouli.salat.feature

import android.app.NotificationManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.scheduling.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*

fun Preferences.schedule(): Schedule {
    val city = cities.find { it.code.toString() == value("city") } ?: cities.first()
    val place = if (value("city") == "gps" || value("city") == "custom") Place(0, value("gpsLabel", "GPS"), value("gpsLabel", "GPS"), value("lat").toDouble(), value("lon").toDouble(), value("zone", "Africa/Casablanca")) else city
    return Schedule(place, List(6) { value("adj$it", "0").toInt() }, value("method", if (place.zone == "Africa/Casablanca") "MA" else "MWL"), value("hanafi") == "true")
}

fun ZonedDateTime.hm() = "\u2066" + format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)) + "\u2069"
fun name(i: Int) = prayerLabel(i)
fun shortPrayerName(i: Int) = listOf("فجر", "شروق", "ظهر", "عصر", "مغرب", "عشاء").getOrElse(i) { "فجر" }
fun LocalDate.pretty() = format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", ArabicLocale))
fun LocalDate.hijri(shift: Int = 0): String {
    val l = lunar(shift)
    val months = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
    return "${l.day} ${months[l.month - 1]} ${l.year}"
}

val sunIcons = listOf(Icons.Outlined.NightsStay, Icons.Outlined.WbTwilight, Icons.Outlined.WbSunny, Icons.Outlined.Cloud, Icons.Outlined.WbTwilight, Icons.Outlined.DarkMode)
fun countdown(seconds: Long) = "\u2066" + String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) + "\u2069"

@Composable fun clock(): Instant {
    var tick by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { tick = Instant.now(); delay(1000) } }
    return tick
}

fun AlertName(mode: String) = when (mode) {
    "sound" -> "أذان"
    "notify" -> "إشعار"
    else -> "صامت"
}

@Composable fun CityLine(place: Place, go: (String) -> Unit) {
    TextButton({ go("place") }) {
        Icon(Icons.Outlined.LocationOn, null)
        Text(place.arabic)
        Icon(Icons.Outlined.KeyboardArrowDown, null)
    }
}

@Composable private fun PrayerCircleCheck(checked: Boolean, highlight: Boolean = false, label: String = "", onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                when {
                    checked -> colors.primary
                    highlight -> colors.primaryContainer
                    else -> extras.track
                }
            )
            .border(
                width = if (highlight && !checked) 1.5.dp else 1.dp,
                color = if (highlight && !checked) colors.primary else colors.outlineVariant.copy(alpha = 0.6f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        Alignment.Center
    ) {
        if (checked) {
            Icon(Icons.Outlined.Check, label, Modifier.size(20.dp), tint = colors.onPrimary)
        } else {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (highlight) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.35f)))
        }
    }
}

@Composable fun PrayerCheck(vm: PreferencesModel, date: LocalDate, i: Int, entry: PrayerLog?, reached: Boolean, highlight: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    val notYet = "لم يحن وقت هذه الصلاة بعد"
    PrayerCircleCheck(entry != null && entry.status != "missed", highlight, name(i)) {
        if (!reached && entry == null) android.widget.Toast.makeText(ctx, notYet, android.widget.Toast.LENGTH_SHORT).show() else asking = true
    }
    if (asking) {
        fun pick(status: String?) {
            asking = false
            scope.launch {
                if (status == null) entry?.let { vm.db.logs().remove(it) }
                else vm.db.logs().save(PrayerLog(date.toString(), i, status))
            }
        }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(name(i)) },
            text = {
                Column {
                    listOf(
                        "done" to "صليتها في وقتها",
                        "group" to "صليتها في جماعة",
                        "late" to "صليتها متأخرة",
                        "missed" to "فاتتني (قضاء)",
                    ).forEach { (status, label) ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { pick(status) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(entry?.status == status, null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { if (entry != null) TextButton({ pick(null) }) { Text("مسح") } },
            dismissButton = { TextButton({ asking = false }) { Text("إلغاء") } },
        )
    }
}

@Composable fun Home(vm: PreferencesModel, p: Preferences, go: (String) -> Unit, onMenu: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val schedule = remember(p) { p.schedule() }
    val now = clock()
    val day = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    val times = remember(schedule, day) { schedule.times(day) }
    val period = remember(schedule, day) { schedule.period(now) }
    val next = period.first { it.second.toInstant() > now }
    val prev = period.last { it.second.toInstant() <= now }
    val left = Duration.between(now, next.second).seconds.coerceAtLeast(0)
    val shift = p.value("shift", "0").toInt()
    val ramadan = day.lunar(shift).month == 9
    val imsak = times.imsak()
    val target = if (ramadan && now < imsak.toInstant()) imsak else if (ramadan && now < times[4].toInstant()) times[4] else next.second
    val logs by remember(day) { vm.db.logs().range(day.toString(), day.toString()) }.collectAsState(emptyList())

    val duhaStart = times[1].plusMinutes(20).toInstant()
    val duhaEnd = times[2].minusMinutes(10).toInstant()
    val inDuha = now >= duhaStart && now <= duhaEnd
    val yesterdayMaghrib = remember(schedule, day) { schedule.times(day.minusDays(1))[4] }
    val nightSecBeforeFajr = Duration.between(yesterdayMaghrib, times[0]).seconds
    val lastThirdStartBeforeFajr = yesterdayMaghrib.plusSeconds(nightSecBeforeFajr * 2 / 3).toInstant()
    val nextDawn = remember(schedule, day) { schedule.times(day.plusDays(1))[0] }
    val nightSecTonight = Duration.between(times[4], nextDawn).seconds
    val lastThirdStartTonight = times[4].plusSeconds(nightSecTonight * 2 / 3).toInstant()
    val inLastThird = (now >= lastThirdStartBeforeFajr && now < times[0].toInstant()) || (now >= lastThirdStartTonight && now < nextDawn.toInstant())

    val nm = ctx.getSystemService(NotificationManager::class.java)
    val hasActivePrayerAlert = prayers.any { p.value("mode$it", "mute") != "mute" }
    val missingPerms = !ctx.canRing() || !nm.areNotificationsEnabled()
    val availableUpdate by com.tsouli.salat.core.update.AppUpdater.available.collectAsState()

    Page {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onMenu != null) {
                    Surface(
                        onClick = onMenu,
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
                    ) {
                        Icon(Icons.Outlined.Menu, "القائمة", Modifier.padding(9.dp))
                    }
                }
                CityLine(schedule.place, go)
            }
            Surface(
                onClick = { go("status") },
                shape = CircleShape,
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
            ) {
                Icon(Icons.Outlined.Notifications, "حالة النظام", Modifier.padding(9.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(day.pretty(), style = fonts.bodySmall, color = colors.onSurfaceVariant)
            Text(day.hijri(shift), style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }

        availableUpdate?.let { rel ->
            Surface(
                onClick = { go("about") },
                shape = RoundedCornerShape(14.dp),
                color = colors.primaryContainer,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f))
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.SystemUpdate, null, tint = colors.onPrimaryContainer)
                    Text(
                        "تحديث جديد متاح (${rel.tag}) — اضغط للتحديث",
                        Modifier.weight(1f),
                        style = fonts.bodySmall,
                        color = colors.onPrimaryContainer
                    )
                }
            }
        }

        if (hasActivePrayerAlert && (!p.alarmsEnabled() || missingPerms)) {
            Surface(
                onClick = { go(if (missingPerms) "status" else "settings") },
                shape = RoundedCornerShape(14.dp),
                color = extras.warmBg,
                border = BorderStroke(1.dp, extras.gold.copy(alpha = 0.45f))
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.NotificationsOff, null, tint = extras.warmFg)
                    Text(
                        if (missingPerms) "المنبهات غير مفعلة — تحقق من أذونات النظام" else "المنبهات اليومية متوقفة في الإعدادات — اضغط للتفعيل",
                        Modifier.weight(1f),
                        style = fonts.bodySmall,
                        color = extras.warmFg
                    )
                }
            }
        }

        Hero(Sky.entries[prayers.indexOf(next.first)]) {
            Text(
                when {
                    target == imsak -> "الإمساك"
                    ramadan && target == times[4] -> "الإفطار"
                    else -> "الصلاة القادمة"
                },
                style = fonts.labelMedium
            )
            if (target == next.second && !(ramadan && target == times[4])) Text(name(next.first), style = fonts.titleLarge)
            Text(target.hm(), style = fonts.headlineLarge.copy(fontSize = 42.sp).tnum())
            Text(countdown(Duration.between(now, target).seconds), style = fonts.titleMedium.tnum())
            Spacer(Modifier.height(2.dp))
            LinearProgressIndicator(
                progress = { (1f - left.toFloat() / Duration.between(prev.second, next.second).seconds.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = Color.White,
                trackColor = Color.White.copy(alpha = .24f)
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                prayers.forEach { prIdx ->
                    val isNext = prIdx == next.first
                    Box(
                        Modifier
                            .size(if (isNext) 8.dp else 5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isNext) 1f else 0.55f))
                    )
                }
            }
        }

        if (inDuha) {
            Surface(shape = RoundedCornerShape(14.dp), color = extras.warmBg) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.WbSunny, null, tint = extras.warmFg)
                    Text("وقت صلاة الضحى", style = fonts.titleSmall, color = extras.warmFg)
                }
            }
        }
        if (inLastThird) {
            Surface(shape = RoundedCornerShape(14.dp), color = colors.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.NightsStay, null, tint = colors.onPrimaryContainer)
                    Text("الثلث الأخير من الليل · قيام الليل", style = fonts.titleSmall, color = colors.onPrimaryContainer)
                }
            }
        }
        if (day.dayOfWeek == DayOfWeek.FRIDAY) {
            val kahfPage = remember(p.riwaya()) { vm.book.surahs(p.riwaya()).getOrNull(17)?.firstPage ?: 293 }
            Panel(Modifier.clickable { go("page$kahfPage") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).background(extras.warmBg, MaterialTheme.shapes.medium), Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = extras.warmFg)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("الجمعة · سورة الكهف", style = fonts.titleSmall)
                        Text("افتح السورة مباشرة في المصحف (ص $kahfPage)", style = fonts.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Pill("اقرأ", true)
                }
            }
        }

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("صلواتي", Modifier.weight(1f), style = fonts.titleLarge)
                Pill("\u2066${logs.count { it.status != "missed" }} / 5\u2069")
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                prayers.forEach { i ->
                    val entry = logs.find { it.prayer == i }
                    val done = entry != null && entry.status != "missed"
                    val isNext = i == next.first
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PrayerCheck(vm, day, i, entry, times[i].toInstant() <= now, isNext)
                        Text(
                            name(i),
                            style = fonts.labelSmall,
                            color = if (done || isNext) colors.onSurface else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Text("اختصارات", style = fonts.titleMedium)
        val am = times.morning(now)
        val quickRoutes = listOf("quran", if (am) "dhikr27" else "dhikr-2", "tasbih", "qibla")
        val quickIcons = listOf(Icons.AutoMirrored.Outlined.MenuBook, if (am) Icons.Outlined.WbSunny else Icons.Outlined.DarkMode, Icons.Outlined.Fingerprint, Icons.Outlined.Explore)
        val quickLabels = listOf("المصحف", if (am) "الصباح" else "المساء", "التسبيح", "القبلة")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickRoutes.forEachIndexed { i, route ->
                val warm = i % 2 == 1
                Surface(
                    onClick = { go(route) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(Modifier.padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            Modifier.size(40.dp).background(if (warm) extras.warmBg else colors.primaryContainer, RoundedCornerShape(12.dp)),
                            Alignment.Center
                        ) {
                            Icon(quickIcons[i], null, tint = if (warm) extras.warmFg else colors.onPrimaryContainer)
                        }
                        Text(quickLabels[i], style = fonts.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }
        }

        val riwaya = p.riwaya()
        val daily by produceState<Verse?>(null, day, riwaya) {
            value = withContext(Dispatchers.IO) {
                val list = vm.book.versesAll(riwaya)
                list[Math.floorMod(day.toEpochDay(), list.size.toLong()).toInt()]
            }
        }
        daily?.let { v ->
            Surface(
                onClick = { go("page${v.page}") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
            ) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(extras.gold))
                    Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PairLine("آية اليوم", "${v.ref} · ص ${v.page}")
                        QuranText(v.text, 24, riwaya = riwaya)
                        Source(riwaya)
                    }
                }
            }
        }

        islamicEventsOn(day, shift).forEach { ev ->
            Panel(Modifier.clickable { go("dayDetail-$day") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = colors.primary)
                    Text(ev.ar, Modifier.weight(1f), style = fonts.titleSmall)
                    Pill(day.hijri(shift), true)
                }
            }
        }
    }
}

@Composable fun Days(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val now = clock()
    val schedule = remember(p) { p.schedule() }
    val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    var date by remember(today) { mutableStateOf(today) }
    val times = remember(schedule, date) { schedule.times(date) }
    val logs by remember(date) { vm.db.logs().range(date.toString(), date.toString()) }.collectAsState(emptyList())
    val current = if (date == today) prayers.lastOrNull { times[it].toInstant() <= now } else null
    val alarmsOn = p.alarmsEnabled()
    Page {
        SegmentedBar(
            labels = listOf("اليوم", "الأسبوع", "الشهر", "المتابعة"),
            selectedIndex = 0,
            onSelect = { idx ->
                when (idx) {
                    0 -> date = today
                    1 -> go("week")
                    2 -> go("month")
                    3 -> go("prayerTracking")
                }
            }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ date = date.minusDays(1) }) { Icon(Icons.Outlined.ChevronRight, "أمس") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(date.pretty(), style = fonts.titleSmall)
                Text(date.hijri(p.value("shift", "0").toInt()), style = fonts.bodySmall, color = colors.onSurfaceVariant)
            }
            IconButton({ date = date.plusDays(1) }) { Icon(Icons.Outlined.ChevronLeft, "غداً") }
        }
        Panel {
            times.forEachIndexed { i, time ->
                val mode = p.value("mode$i", "mute")
                val entry = logs.find { it.prayer == i }
                val info = name(i) + " · " + AlertName(mode)
                val isCurrent = i == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (isCurrent) colors.primaryContainer else Color.Transparent)
                        .then(if (i != 1) Modifier.clickable { go("detail$i") } else Modifier)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(sunIcons[i], null, tint = if (isCurrent) colors.onPrimaryContainer else colors.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(name(i), Modifier.weight(1f), style = fonts.titleSmall, color = if (isCurrent) colors.onPrimaryContainer else colors.onSurface)
                    Text(time.hm(), style = fonts.titleMedium.tnum(), color = if (isCurrent) colors.onPrimaryContainer else colors.onSurface)
                    if (i == 1) {
                        Spacer(Modifier.width(86.dp))
                    } else {
                        Spacer(Modifier.width(8.dp))
                        IconButton({ go("detail$i") }, Modifier.size(36.dp)) {
                            Icon(
                                when (mode) {
                                    "sound" -> Icons.AutoMirrored.Outlined.VolumeUp
                                    "notify" -> Icons.Outlined.Notifications
                                    else -> Icons.AutoMirrored.Outlined.VolumeOff
                                },
                                info,
                                Modifier.alpha(if (mode == "mute" || !alarmsOn) 0.35f else 1f),
                                tint = if (isCurrent) colors.onPrimaryContainer else colors.primary
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        PrayerCheck(vm, date, i, entry, times[i].toInstant() <= now, isCurrent)
                    }
                }
            }
        }
        CityLine(schedule.place, go)
        Panel {
            val dawn = schedule.times(date.plusDays(1))[0]
            val night = Duration.between(times[4], dawn).seconds
            PairLine("الإمساك", times.imsak().hm())
            PairLine("الضحى (تقريبي)", times[1].plusMinutes(20).hm())
            PairLine("منتصف الليل", times[4].plusSeconds(night / 2).hm())
            PairLine("الثلث الأخير", times[4].plusSeconds(night * 2 / 3).hm())
        }
    }
}
