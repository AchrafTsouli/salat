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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import java.time.*
import kotlinx.coroutines.*

@Composable fun RamadanScreen(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val now = clock()
    val schedule = remember(p) { p.schedule() }
    val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    val shift = (p.value("shift", "0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val status = remember(today, shift) { ramadanStatus(today, shift) }
    val times = remember(schedule, today) { schedule.times(today) }
    val imsak = times.imsak()
    val maghrib = times[4]
    val isha = times[5]

    val ramStart = status.startDate
    val ramEnd = ramStart.plusDays((status.lengthOfMonth - 1).toLong())
    val ramFasts by remember(ramStart, ramEnd) { vm.db.fasts().range(ramStart.toString(), ramEnd.toString()) }.collectAsState(emptyList())
    val todayFast = ramFasts.firstOrNull { it.date == today.toString() }
    val fastedCount = ramFasts.count { it.status == "fasted" }
    val tarawihCount = ramFasts.count { it.tarawih }
    val scope = rememberCoroutineScope()

    val fastingDuas = remember { listOf(68, 73, 74, 75).flatMap { HisnData.byCategory(ctx, it) } }

    val readingLogs by remember { vm.db.quranUser().readingLogs() }.collectAsState(emptyList())
    val khatmPages = readingLogs.map { it.page }.distinct().size.coerceAtMost(604)
    val zakatFitrKey = "zakat_fitr_${status.hijriYear}"

    Page {
        if (!status.inRamadan) {
            Hero(Sky.ISHA) {
                Text("رمضان ${status.hijriYear}", style = fonts.headlineLarge)
                Text("بعد ${status.daysUntilStart} يوماً", style = fonts.titleLarge)
                Text(status.startDate.pretty(), style = fonts.bodySmall)
            }
        } else {
            val badge = when {
                status.isOddNight -> "ليلة وترية · ${status.dayOfMonth} / ${status.lengthOfMonth}"
                status.isLastTenNights -> "العشر الأواخر · ${status.dayOfMonth} / ${status.lengthOfMonth}"
                else -> "اليوم ${status.dayOfMonth} / ${status.lengthOfMonth}"
            }
            Pill(badge, true)

            val beforeImsak = now < imsak.toInstant()
            val beforeIftar = !beforeImsak && now < maghrib.toInstant()
            val nextImsak = schedule.times(today.plusDays(1)).imsak()
            val countdownTarget = when {
                beforeImsak -> imsak
                beforeIftar -> maghrib
                else -> nextImsak
            }
            val heroSky = if (beforeIftar) Sky.MAGHRIB else Sky.FAJR
            val heroLabel = when {
                beforeImsak -> "الإمساك"
                beforeIftar -> "الإفطار"
                else -> "إمساك الغد"
            }
            val leftSec = Duration.between(now, countdownTarget).seconds.coerceAtLeast(0)

            Hero(heroSky) {
                Text(heroLabel, style = fonts.labelMedium)
                Text(countdownTarget.hm(), style = fonts.headlineLarge.copy(fontSize = 40.sp).tnum())
                Text(countdown(leftSec), style = fonts.titleMedium.tnum())
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(1f)) {
                Text("الإمساك", style = fonts.bodySmall, color = colors.onSurfaceVariant)
                Text(imsak.hm(), style = fonts.headlineMedium.tnum(), color = colors.primary)
                Text("${name(0)} · ${times[0].hm()}", style = fonts.labelSmall.tnum(), color = colors.onSurfaceVariant)
            }
            Panel(Modifier.weight(1f)) {
                Text("الإفطار · المغرب", style = fonts.bodySmall, color = colors.onSurfaceVariant)
                Text(maghrib.hm(), style = fonts.headlineMedium.tnum(), color = colors.primary)
                Text("التراويح · ${isha.plusMinutes(20).hm()}", style = fonts.labelSmall.tnum(), color = colors.onSurfaceVariant)
            }
        }

        if (status.inRamadan) {
            Panel {
                val fasted = todayFast?.status == "fasted"
                val tarawih = todayFast?.tarawih == true
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.NightsStay, null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("صيام اليوم", Modifier.weight(1f))
                    Switch(fasted, { checked ->
                        scope.launch {
                            vm.db.fasts().save(FastLog(today.toString(), "ramadan", if (checked) "fasted" else "missed", tarawih))
                        }
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("التراويح", Modifier.weight(1f))
                    Switch(tarawih, { checked ->
                        scope.launch {
                            vm.db.fasts().save(FastLog(today.toString(), "ramadan", todayFast?.status ?: "fasted", checked))
                        }
                    })
                }
            }
        }

        Panel(Modifier.clickable { go("fasting") }) {
            Item(
                Icons.Outlined.CalendarMonth,
                "متابعة الصيام (${status.hijriYear})",
                "\u2066$fastedCount / ${status.lengthOfMonth}\u2069 · التراويح: ${amount(tarawihCount)}",
                click = { go("fasting") }
            )
            LinearProgressIndicator({ fastedCount.toFloat() / status.lengthOfMonth.coerceAtLeast(1) }, Modifier.fillMaxWidth(), trackColor = extras.track)
        }

        Panel(Modifier.clickable { go("khatm") }) {
            PairLine("ختمة رمضان", "\u2066$khatmPages / 604\u2069")
            LinearProgressIndicator({ khatmPages / 604f }, Modifier.fillMaxWidth(), trackColor = extras.track)
            Text("الهدف: 20 صفحة يومياً (جزء واحد).", style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }

        Panel {
            Toggle(vm, p, zakatFitrKey, "أُخرجت زكاة الفطر (${status.hijriYear})")
            Text("تُخرج قبل صلاة عيد الفطر.", style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }

        Panel {
            Text("تذكيرات رمضان", style = fonts.titleMedium)
            Toggle(vm, p, "suhourReminder", "تذكير السحور (قبل الإمساك بـ 30 د)")
            Toggle(vm, p, "iftarReminder", "تذكير الإفطار (قبل المغرب بـ 10 د)")
            Toggle(vm, p, "fastReminder", "تذكير صيام التطوع (ليلة الصيام)")
        }

        if (fastingDuas.isNotEmpty()) {
            Text("أدعية الصائم والإفطار · حصن المسلم", style = fonts.titleMedium)
            fastingDuas.forEach { d ->
                Panel {
                    Text(d.title, style = fonts.labelMedium, color = colors.primary)
                    Text(
                        d.text,
                        Modifier.fillMaxWidth(),
                        style = fonts.titleMedium.copy(textDirection = TextDirection.Rtl, lineHeight = 36.sp),
                        textAlign = TextAlign.Right
                    )
                    Text(d.refs, style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable fun FastingTrackerScreen(vm: PreferencesModel, p: Preferences) {
    val today = LocalDate.now()
    val shift = (p.value("shift", "0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val status = remember(today, shift) { ramadanStatus(today, shift) }
    val ramStart = status.startDate
    val daysCount = status.lengthOfMonth
    val ramEnd = ramStart.plusDays((daysCount - 1).toLong())
    val ramFasts by remember(ramStart, ramEnd) { vm.db.fasts().range(ramStart.toString(), ramEnd.toString()) }.collectAsState(emptyList())
    val sunnahFasts by remember { vm.db.fasts().byKind("sunnah") }.collectAsState(emptyList())
    val byDate = remember(ramFasts) { ramFasts.associateBy { it.date } }
    val fasted = ramFasts.count { it.status == "fasted" }
    val missedRamadan = ramFasts.count { it.status == "missed" }
    val extraQada = (p.value("qada_fast_extra", "0").toIntOrNull() ?: 0).coerceAtLeast(0)
    val totalQada = missedRamadan + extraQada
    val scope = rememberCoroutineScope()

    Page {
        Panel {
            PairLine("رمضان ${status.hijriYear}", "\u2066$fasted / $daysCount\u2069")
            LinearProgressIndicator({ fasted.toFloat() / daysCount.coerceAtLeast(1) }, Modifier.fillMaxWidth(), trackColor = extras.track)
            Text("المس يوماً للتبديل: صائم ← قضاء ← غير محدد.", style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }

        Panel {
            val rows = (daysCount + 4) / 5
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0 until 5) {
                        val dayNum = r * 5 + c + 1
                        if (dayNum > daysCount) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val d = ramStart.plusDays((dayNum - 1).toLong())
                            val entry = byDate[d.toString()]
                            val bg = when (entry?.status) {
                                "fasted" -> colors.primary
                                "missed" -> extras.warmBg
                                else -> colors.background
                            }
                            val fg = when (entry?.status) {
                                "fasted" -> colors.onPrimary
                                "missed" -> extras.warmFg
                                else -> colors.onSurface
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
                                    .clickable {
                                        scope.launch {
                                            when (entry?.status) {
                                                null -> vm.db.fasts().save(FastLog(d.toString(), "ramadan", "fasted", entry?.tarawih ?: false))
                                                "fasted" -> vm.db.fasts().save(FastLog(d.toString(), "ramadan", "missed", entry.tarawih))
                                                else -> vm.db.fasts().remove(d.toString())
                                            }
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(dayNum.toString(), style = fonts.titleSmall, color = fg)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("صائم")
                Pill("قضاء", true)
            }
        }

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("أيام القضاء", style = fonts.titleMedium)
                    Text("يشمل $missedRamadan من هذا الشهر + $extraQada أخرى", style = fonts.bodySmall, color = colors.onSurfaceVariant)
                }
                IconButton({ vm.save("qada_fast_extra", (extraQada - 1).coerceAtLeast(0)) }) {
                    Icon(Icons.Outlined.Remove, "إنقاص")
                }
                Text(amount(totalQada), style = fonts.titleLarge, color = colors.primary)
                IconButton({ vm.save("qada_fast_extra", extraQada + 1) }) {
                    Icon(Icons.Outlined.Add, "زيادة")
                }
            }
        }

        Panel {
            PairLine("صيام التطوع المسجل", amount(sunnahFasts.count { it.status == "fasted" }))
        }
    }
}
