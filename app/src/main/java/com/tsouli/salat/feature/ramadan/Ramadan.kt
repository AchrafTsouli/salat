package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*

// 8.1 Ramadan Dashboard
@Composable fun RamadanScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val ctx = LocalContext.current
    val now = clock()
    val schedule = remember(p){ p.schedule() }
    val today = now.atZone(schedule.place.zoneAt(LocalDate.now())).toLocalDate()
    val shift = (p.value("shift","0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val status = remember(today, shift){ ramadanStatus(today, shift) }
    val times = remember(schedule, today){ schedule.times(today) }
    val imsak = times.imsak() // Suhour ends at Imsak (10 min before Fajr)
    val maghrib = times[4]
    val isha = times[5]

    val ramStart = status.startDate
    val ramEnd = ramStart.plusDays((status.lengthOfMonth - 1).toLong())
    val ramFasts by remember(ramStart, ramEnd){ vm.db.fasts().range(ramStart.toString(), ramEnd.toString()) }.collectAsState(emptyList())
    val todayFast = ramFasts.firstOrNull { it.date == today.toString() }
    val fastedCount = ramFasts.count { it.status == "fasted" }
    val tarawihCount = ramFasts.count { it.tarawih }
    val scope = rememberCoroutineScope()

    // Authentic fasting & iftar duas from Hisn al-Muslim (categories 68, 73, 74, 75)
    val fastingDuas = remember {
        listOf(68, 73, 74, 75).flatMap { HisnData.byCategory(ctx, it) }
    }

    // Khatm progress (pages read from Room reading_log / total 604)
    val readingLogs by remember { vm.db.quranUser().readingLogs() }.collectAsState(emptyList())
    val khatmPages = readingLogs.map { it.page }.distinct().size.coerceAtMost(604)
    val zakatFitrKey = "zakat_fitr_${status.hijriYear}"

    Page {
        if (!status.inRamadan) {
            Hero(Sky.ISHA) {
                Text(tr("Ramadan ${status.hijriYear}","رمضان ${status.hijriYear}","Ramadan ${status.hijriYear}"), style = fonts.headlineLarge)
                Text(
                    tr("Dans ${status.daysUntilStart} jours","بعد ${status.daysUntilStart} يوماً","In ${status.daysUntilStart} days"),
                    style = fonts.titleLarge
                )
                Text(status.startDate.pretty(), style = fonts.bodySmall)
            }
        } else {
            val badge = when {
                status.isOddNight -> tr("Nuit impaire · ${status.dayOfMonth} / ${status.lengthOfMonth}","ليلة وترية · ${status.dayOfMonth} / ${status.lengthOfMonth}","Odd night · ${status.dayOfMonth} / ${status.lengthOfMonth}")
                status.isLastTenNights -> tr("10 dernières nuits · ${status.dayOfMonth} / ${status.lengthOfMonth}","العشر الأواخر · ${status.dayOfMonth} / ${status.lengthOfMonth}","Last 10 nights · ${status.dayOfMonth} / ${status.lengthOfMonth}")
                else -> tr("Jour ${status.dayOfMonth} / ${status.lengthOfMonth}","اليوم ${status.dayOfMonth} / ${status.lengthOfMonth}","Day ${status.dayOfMonth} / ${status.lengthOfMonth}")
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
                beforeImsak -> tr("Fin du Suhour · Imsak","الإمساك","End of Suhoor · Imsak")
                beforeIftar -> tr("Rupture du jeûne · Iftar","الإفطار","Iftar in")
                else -> tr("Fin du Suhour demain · Imsak","إمساك الغد","Tomorrow’s Imsak")
            }
            val leftSec = Duration.between(now, countdownTarget).seconds.coerceAtLeast(0)

            Hero(heroSky) {
                Text(heroLabel, style = fonts.labelMedium)
                Text(countdownTarget.hm(), style = fonts.headlineLarge.copy(fontSize = 40.sp).tnum())
                Text(countdown(leftSec), style = fonts.titleMedium.tnum())
            }
        }

        // Suhour (Imsak) & Iftar (Maghrib) times
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(1f)) {
                Text(tr("Fin du Suhour · Imsak","الإمساك","End of Suhoor · Imsak"), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                Text(imsak.hm(), style = fonts.headlineMedium.tnum(), color = colors.primary)
                Text("${name(0)} · ${times[0].hm()}", style = fonts.labelSmall.tnum(), color = colors.onSurfaceVariant)
            }
            Panel(Modifier.weight(1f)) {
                Text(tr("Iftar · Maghrib","الإفطار · المغرب","Iftar · Maghrib"), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                Text(maghrib.hm(), style = fonts.headlineMedium.tnum(), color = colors.primary)
                Text("${tr("Tarawih","التراويح","Tarawih")} · ${isha.plusMinutes(20).hm()}", style = fonts.labelSmall.tnum(), color = colors.onSurfaceVariant)
            }
        }

        // Daily fast & Tarawih tracking
        if (status.inRamadan) {
            Panel {
                val fasted = todayFast?.status == "fasted"
                val tarawih = todayFast?.tarawih == true
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.NightsStay, null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Jeûne du jour","صيام اليوم","Today’s fast"), Modifier.weight(1f))
                    Switch(fasted, { checked ->
                        scope.launch {
                            vm.db.fasts().save(FastLog(today.toString(), "ramadan", if (checked) "fasted" else "missed", tarawih))
                        }
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Tarawih","التراويح","Tarawih"), Modifier.weight(1f))
                    Switch(tarawih, { checked ->
                        scope.launch {
                            vm.db.fasts().save(FastLog(today.toString(), "ramadan", todayFast?.status ?: "fasted", checked))
                        }
                    })
                }
            }
        }

        // Summary + link to 8.2 Fasting Tracker
        Panel(Modifier.clickable { go("fasting") }) {
            Item(
                Icons.Outlined.CalendarMonth,
                tr("Suivi des jeûnes (${status.hijriYear})","متابعة الصيام (${status.hijriYear})","Fasting tracker (${status.hijriYear})"),
                "\u2066$fastedCount / ${status.lengthOfMonth}\u2069 · ${tr("Tarawih","التراويح","Tarawih")}: ${amount(tarawihCount)}",
                click = { go("fasting") }
            )
            LinearProgressIndicator({ fastedCount.toFloat() / status.lengthOfMonth.coerceAtLeast(1) }, Modifier.fillMaxWidth(), trackColor = extras.track)
        }

        // Ramadan Khatm plan (G7)
        Panel(Modifier.clickable { go("khatm") }) {
            PairLine(tr("Khatm spécial Ramadan","ختمة رمضان","Ramadan Khatm"), "\u2066$khatmPages / 604\u2069")
            LinearProgressIndicator({ khatmPages / 604f }, Modifier.fillMaxWidth(), trackColor = extras.track)
            Text(tr("Objectif : 20 pages par jour (1 juz).","الهدف: 20 صفحة يومياً (جزء واحد).","Goal: 20 pages per day (1 juz)."), style = fonts.bodySmall, color = colors.onSurfaceVariant)
        }

        // Zakat al-Fitr reminder (G6)
        Panel {
            Toggle(vm, p, zakatFitrKey, tr("Zakat al-Fitr acquittée (${status.hijriYear})","أُخرجت زكاة الفطر (${status.hijriYear})","Zakat al-Fitr paid (${status.hijriYear})"))
            Text(
                tr("À verser avant la prière de l’Aïd al-Fitr.","تُخرج قبل صلاة عيد الفطر.","To be given before the Eid al-Fitr prayer."),
                style = fonts.bodySmall, color = colors.onSurfaceVariant
            )
        }

        // Suhour & Iftar reminders (G2 — OFF by default)
        Panel {
            Text(tr("Rappels Ramadan","تذكيرات رمضان","Ramadan reminders"), style = fonts.titleMedium)
            Toggle(vm, p, "suhourReminder", tr("Rappel Suhour (30 min avant Imsak)","تذكير السحور (قبل الإمساك بـ 30 د)","Suhoor reminder (30 min before Imsak)"))
            Toggle(vm, p, "iftarReminder", tr("Rappel Iftar (10 min avant Maghrib)","تذكير الإفطار (قبل المغرب بـ 10 د)","Iftar reminder (10 min before Maghrib)"))
            Toggle(vm, p, "fastReminder", tr("Rappel jeûnes surérogatoires (la veille)","تذكير صيام التطوع (ليلة الصيام)","Voluntary fast reminder (evening before)"))
        }

        // Authentic Fasting & Iftar Duas from Hisn al-Muslim (G5)
        if (fastingDuas.isNotEmpty()) {
            Text(tr("Douas du jeûne et de la rupture · Hisn al-Muslim","أدعية الصائم والإفطار · حصن المسلم","Fasting & Iftar duas · Hisn al-Muslim"), style = fonts.titleMedium)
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

// 8.2 Fasting Tracker (30 days grid + Qada make-up counter)
@Composable fun FastingTrackerScreen(vm:PreferencesModel, p:Preferences) {
    val today = LocalDate.now()
    val shift = (p.value("shift","0").toIntOrNull() ?: 0).coerceIn(-2, 2)
    val status = remember(today, shift){ ramadanStatus(today, shift) }
    val ramStart = status.startDate
    val daysCount = status.lengthOfMonth
    val ramEnd = ramStart.plusDays((daysCount - 1).toLong())
    val ramFasts by remember(ramStart, ramEnd){ vm.db.fasts().range(ramStart.toString(), ramEnd.toString()) }.collectAsState(emptyList())
    val sunnahFasts by remember{ vm.db.fasts().byKind("sunnah") }.collectAsState(emptyList())
    val byDate = remember(ramFasts){ ramFasts.associateBy { it.date } }
    val fasted = ramFasts.count { it.status == "fasted" }
    val missedRamadan = ramFasts.count { it.status == "missed" }
    val extraQada = (p.value("qada_fast_extra","0").toIntOrNull() ?: 0).coerceAtLeast(0)
    val totalQada = missedRamadan + extraQada
    val scope = rememberCoroutineScope()

    Page {
        Panel {
            PairLine(tr("Ramadan ${status.hijriYear}","رمضان ${status.hijriYear}","Ramadan ${status.hijriYear}"), "\u2066$fasted / $daysCount\u2069")
            LinearProgressIndicator({ fasted.toFloat() / daysCount.coerceAtLeast(1) }, Modifier.fillMaxWidth(), trackColor = extras.track)
            Text(
                tr("Touchez un jour pour basculer : jeûné → à rattraper → non renseigné.","المس يوماً للتبديل: صائم ← قضاء ← غير محدد.","Tap a day to cycle: fasted → missed → unset."),
                style = fonts.bodySmall, color = colors.onSurfaceVariant
            )
        }

        // 5x6 grid of Ramadan days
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
                Pill(tr("Jeûné","صائم","Fasted"))
                Pill(tr("À rattraper","قضاء","Missed"), true)
            }
        }

        // Qada make-up counter
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Jours à rattraper (qada)","أيام القضاء","Days to make up (qada)"), style = fonts.titleMedium)
                    Text(
                        tr("Inclut $missedRamadan j de ce Ramadan + $extraQada autres","يشمل $missedRamadan من هذا الشهر + $extraQada أخرى","Includes $missedRamadan from this Ramadan + $extraQada extra"),
                        style = fonts.bodySmall, color = colors.onSurfaceVariant
                    )
                }
                IconButton({ vm.save("qada_fast_extra", (extraQada - 1).coerceAtLeast(0)) }) {
                    Icon(Icons.Outlined.Remove, tr("Retirer","إنقاص","Decrease"))
                }
                Text(amount(totalQada), style = fonts.titleLarge, color = colors.primary)
                IconButton({ vm.save("qada_fast_extra", extraQada + 1) }) {
                    Icon(Icons.Outlined.Add, tr("Ajouter","زيادة","Increase"))
                }
            }
        }

        Panel {
            PairLine(tr("Jeûnes surérogatoires enregistrés","صيام التطوع المسجل","Voluntary fasts logged"), amount(sunnahFasts.count { it.status == "fasted" }))
        }
    }
}
