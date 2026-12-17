package com.tsouli.salat.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import java.time.*
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlinx.coroutines.*

// Khatm Plan + Reading Statistics
@Composable fun KhatmScreen(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val today = LocalDate.now()
    val plan by remember { vm.db.khatm().plan() }.collectAsState(null)
    val readingLogs by remember { vm.db.quranUser().readingLogs() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()

    val pagesByDate = remember(readingLogs) { readingLogs.groupBy { it.date }.mapValues { it.value.size } }
    val last7 = remember(today) { (0L..6L).map { today.minusDays(6 - it) } }
    val weekPages = last7.sumOf { pagesByDate[it.toString()] ?: 0 }
    val maxDayPages = last7.maxOf { pagesByDate[it.toString()] ?: 0 }.coerceAtLeast(1)
    val readingStreak = remember(pagesByDate, today) {
        var s = 0
        var c = if ((pagesByDate[today.toString()] ?: 0) > 0) today else today.minusDays(1)
        while ((pagesByDate[c.toString()] ?: 0) > 0) {
            s++
            c = c.minusDays(1)
        }
        s
    }

    var durationDays by remember { mutableIntStateOf(30) }
    var reminderOn by remember { mutableStateOf(false) }

    Page {
        val activePlan = plan
        if (activePlan == null) {
            val endDate = today.plusDays((durationDays - 1).toLong())
            val pagesPerDay = ceil(604.0 / durationDays.coerceAtLeast(1)).toInt()
            Panel {
                Text("إنشاء خطة ختم", style = fonts.titleLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 90).forEach { d ->
                        FilterChip(durationDays == d, { durationDays = d }, { Text(amount(d, "ي")) })
                    }
                }
                PairLine("المدة", amount(durationDays, "يوماً"))
                Slider(durationDays.toFloat(), { durationDays = it.toInt() }, valueRange = 7f..180f)
                PairLine("تاريخ الختم", endDate.pretty())
                PairLine("الورد اليومي", amount(pagesPerDay, "صفحة/يوم"))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("تذكير يومي", Modifier.weight(1f))
                    Switch(reminderOn, { reminderOn = it })
                }
                Action("إنشاء الخطة") {
                    scope.launch {
                        vm.db.khatm().save(KhatmPlan(1, today.toString(), endDate.toString(), 0, reminderOn))
                        vm.save("khatmReminder", reminderOn)
                    }
                }
            }
        } else {
            val start = runCatching { LocalDate.parse(activePlan.startDate) }.getOrDefault(today)
            val end = runCatching { LocalDate.parse(activePlan.endDate) }.getOrDefault(today.plusDays(29))
            val totalDays = ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(1) + 1
            val elapsedDays = (ChronoUnit.DAYS.between(start, today).toInt() + 1).coerceIn(1, totalDays)
            val pagesPerDay = ceil(604.0 / totalDays).toInt()
            val expectedPage = (elapsedDays * pagesPerDay).coerceAtMost(604)
            val current = activePlan.currentPage.coerceIn(0, 604)
            val behind = (expectedPage - current).coerceAtLeast(0)
            val finished = current >= 604
            val nextFrom = (current + 1).coerceAtMost(604)
            val nextTo = (current + pagesPerDay).coerceAtMost(604)

            Hero(if (finished) Sky.DOHR else Sky.ASR) {
                Text(if (finished) "تم الختم" else "صفحات مقروءة", style = fonts.labelMedium)
                Text("\u2066$current / 604\u2069", style = fonts.headlineLarge.copy(fontSize = 38.sp))
                LinearProgressIndicator({ current / 604f }, Modifier.fillMaxWidth(), color = androidx.compose.ui.graphics.Color.White, trackColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f))
                if (behind > 0 && !finished) {
                    Pill("تأخير $behind صفحة", true)
                }
            }

            if (finished) {
                Action("خطة جديدة") {
                    scope.launch { vm.db.khatm().clear() }
                }
            } else {
                Panel {
                    Text("ورد اليوم", style = fonts.titleMedium)
                    PairLine("الصفحات", "\u2066$nextFrom – $nextTo\u2069")
                    PairLine("تاريخ الختم", end.pretty())
                    Toggle(vm, p, "khatmReminder", "تذكير يومي (بعد العشاء)")
                    Action("اقرأ الآن (صفحة $nextFrom)") {
                        go("page$nextFrom")
                    }
                    Action("تسجيل ورد اليوم (+$pagesPerDay ص)", soft = true) {
                        scope.launch {
                            for (pg in nextFrom..nextTo) {
                                vm.db.quranUser().saveReadingLog(ReadingLog(today.toString(), pg))
                            }
                            vm.db.khatm().save(activePlan.copy(currentPage = nextTo))
                        }
                    }
                }
                Action("حذف الخطة", danger = true) {
                    scope.launch { vm.db.khatm().clear() }
                }
            }
        }

        Text("إحصائيات القراءة", style = fonts.titleMedium)
        Panel {
            Row(
                Modifier.fillMaxWidth().height(130.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                last7.forEach { d ->
                    val c = pagesByDate[d.toString()] ?: 0
                    val ratio = (c.toFloat() / maxDayPages.toFloat()).coerceIn(0.06f, 1f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (c > 0) "$c" else "", style = fonts.labelSmall, color = colors.onSurfaceVariant)
                        Box(
                            Modifier
                                .width(22.dp)
                                .height((82 * ratio).dp)
                                .background(
                                    if (d == today) colors.primary else colors.primaryContainer,
                                    RoundedCornerShape(7.dp)
                                )
                        )
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, ArabicLocale), style = fonts.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            PairLine("صفحات مقروءة (7 أيام)", amount(weekPages))
            PairLine("أيام متتالية", amount(readingStreak, "ي"))
        }
        val last30Pages = remember(pagesByDate, today) {
            (0L..29L).map { i -> pagesByDate[today.minusDays(29 - i).toString()] ?: 0 }
        }
        ActivityHeatmap(
            title = "انتظام القراءة · آخر 30 يوماً",
            values = last30Pages,
            maxPerDay = 20
        )
    }
}

// Memorization (Hifz) with word-by-word reveal and spaced repetition (respects current riwaya)
@Composable fun HifzScreen(vm: PreferencesModel, p: Preferences) {
    val today = LocalDate.now()
    val riwaya = p.riwaya()
    val items by remember { vm.db.hifz().allFlow() }.collectAsState(emptyList())
    val due = remember(items, today) { items.filter { it.nextReview <= today.toString() } }
    val scope = rememberCoroutineScope()

    var index by remember { mutableIntStateOf(0) }
    var hidden by remember { mutableStateOf(true) }
    var revealedWords by remember { mutableIntStateOf(0) }
    var addSurah by remember { mutableStateOf("1") }
    var addFrom by remember { mutableStateOf("1") }
    var addTo by remember { mutableStateOf("7") }

    val loaded by produceState(false, riwaya) {
        withContext(Dispatchers.IO) { vm.book.surahs(riwaya); vm.book.versesAll(riwaya) }
        value = true
    }
    if (!loaded) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    val all = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahs = remember(riwaya) { vm.book.surahs(riwaya) }

    Page {
        if (due.isEmpty()) {
            Panel {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(48.dp), tint = colors.primary)
                    Text(
                        if (items.isEmpty()) "لا آيات للحفظ بعد" else "اكتملت المراجعة",
                        style = fonts.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        if (items.isEmpty()) "أضف سورة أو آيات أدناه للبدء." else "عُد غداً للمراجعة المجدولة التالية.",
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (items.isNotEmpty()) {
                        Pill(amount(items.size, "آية محفوظة"))
                    }
                }
            }
        } else {
            val safeIdx = index.coerceIn(0, due.lastIndex)
            val current = due[safeIdx]
            val verse = all.firstOrNull { it.s == current.surah && it.n == current.ayah }
                ?: all[(current.verseId - 1).coerceIn(0, all.lastIndex)]
            val surah = surahs[(verse.s - 1).coerceIn(0, surahs.lastIndex)]
            val words = remember(verse.id, riwaya) { verse.text.split(Regex("\\s+")).filter { it.isNotBlank() } }
            val shownText = if (!hidden) {
                verse.text
            } else {
                words.mapIndexed { i, w -> if (i < revealedWords) w else "••••" }.joinToString(" ")
            }

            Panel {
                PairLine("مراجعة اليوم", "\u2066${safeIdx + 1} / ${due.size}\u2069")
                LinearProgressIndicator({ (safeIdx + 1).toFloat() / due.size.coerceAtLeast(1) }, Modifier.fillMaxWidth())
            }

            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Pill("${surah.name} · ${verse.ref}")
                    Spacer(Modifier.weight(1f))
                    Pill("مستوى ${current.level}", true)
                }
                Spacer(Modifier.height(10.dp))
                QuranText(shownText, 30, riwaya = riwaya)
                val hifzCtx = LocalContext.current
                TextButton({
                    val loops = p.value("hifzLoops", "5").toIntOrNull() ?: 5
                    Audio.command(hifzCtx, "play", verse.id, p.voice(), verse.id, loops, 2, riwaya)
                }) {
                    Icon(Icons.Outlined.Headphones, null); Spacer(Modifier.width(6.dp))
                    Text("استمع للآية مكررة")
                }
                Spacer(Modifier.height(10.dp))
                if (hidden && revealedWords < words.size) {
                    Action("إظهار الكلمة التالية") {
                        revealedWords = (revealedWords + 1).coerceAtMost(words.size)
                        if (revealedWords >= words.size) hidden = false
                    }
                    Action("إظهار الآية كاملة", soft = true) {
                        hidden = false
                        revealedWords = words.size
                    }
                } else {
                    Action("إخفاء الكلمات", soft = true) {
                        hidden = true
                        revealedWords = 0
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fun grade(nextLevel: Int, daysAhead: Long) {
                        scope.launch {
                            vm.db.hifz().save(current.copy(level = nextLevel, nextReview = today.plusDays(daysAhead).toString()))
                            hidden = true
                            revealedWords = 0
                            index = 0
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        Action("إعادة", danger = true) { grade(0, 1) }
                    }
                    Box(Modifier.weight(1f)) {
                        val nl = (current.level + 1).coerceAtMost(5)
                        val days = listOf(1L, 2L, 4L, 7L, 14L, 30L)[nl]
                        Action("جيد (+${days}ي)") { grade(nl, days) }
                    }
                }
                TextButton({
                    scope.launch {
                        vm.db.hifz().remove(current.verseId)
                        hidden = true; revealedWords = 0; index = 0
                    }
                }) {
                    Text("إزالة من الحفظ")
                }
            }
        }

        p.checkpoints().firstOrNull { it.first == "الحفظ" || it.first == "Hifz" }?.let { (cpName, cpId) ->
            val start = all.getOrNull(cpId - 1)
            if (start != null) Panel {
                Text("نقطة «الحفظ»: ${start.ref}", style = fonts.titleSmall)
                Action("أضف الآيات الخمس التالية", soft = true) {
                    scope.launch {
                        val next = all.drop(cpId - 1).take(5)
                        next.forEach { v -> vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, today.toString())) }
                        next.lastOrNull()?.let { vm.saveCheckpoint(cpName, (it.id + 1).coerceAtMost(all.size)) }
                    }
                }
            }
        }

        Panel {
            Text("إضافة آيات للحفظ", style = fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(addSurah, { addSurah = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), label = { Text("السورة") }, singleLine = true)
                OutlinedTextField(addFrom, { addFrom = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), label = { Text("من") }, singleLine = true)
                OutlinedTextField(addTo, { addTo = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), label = { Text("إلى") }, singleLine = true)
            }
            val sNum = addSurah.toIntOrNull()
            val sObj = surahs.firstOrNull { it.id == sNum }
            if (sObj != null) {
                Text("${sObj.name} (${sObj.count} آية)", style = fonts.bodySmall, color = colors.onSurfaceVariant)
            }
            Action("إضافة للمراجعة", soft = true) {
                val sn = addSurah.toIntOrNull() ?: return@Action
                val f = addFrom.toIntOrNull() ?: 1
                val t = addTo.toIntOrNull() ?: f
                val matched = all.filter { it.s == sn && it.n in f..t }.take(50)
                scope.launch {
                    matched.forEach { v ->
                        vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, today.toString()))
                    }
                }
            }
        }
    }
}
