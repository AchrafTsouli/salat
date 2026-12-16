package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import androidx.datastore.preferences.core.Preferences
import java.time.*
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.*
import kotlin.math.ceil
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

// 3.11 Khatm Plan + Reading Statistics (B11 & B12)
@Composable fun KhatmScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val today = LocalDate.now()
    val plan by remember { vm.db.khatm().plan() }.collectAsState(null)
    val readingLogs by remember { vm.db.quranUser().readingLogs() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val locale = Locale.forLanguageTag(Language.current)

    // Reading stats (last 7 days + streak)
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
                Text(tr("Créer un plan de khatm","إنشاء خطة ختم","Create a Khatm plan"), style = fonts.titleLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 90).forEach { d ->
                        FilterChip(durationDays == d, { durationDays = d }, { Text(amount(d, "j", "ي", "d")) })
                    }
                }
                PairLine(tr("Durée","المدة","Duration"), amount(durationDays, "jours", "يوماً", "days"))
                Slider(durationDays.toFloat(), { durationDays = it.toInt() }, valueRange = 7f..180f)
                PairLine(tr("Date de fin","تاريخ الختم","End date"), endDate.pretty())
                PairLine(tr("Rythme","الورد اليومي","Daily pace"), amount(pagesPerDay, "pages/j", "صفحة/يوم", "pages/d"))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Rappel quotidien","تذكير يومي","Daily reminder"), Modifier.weight(1f))
                    Switch(reminderOn, { reminderOn = it })
                }
                Action(tr("Créer le plan","إنشاء الخطة","Create plan")) {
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
                Text(
                    if (finished) tr("Khatm terminé","تم الختم","Khatm completed")
                    else tr("Pages lues","صفحات مقروءة","Pages read"),
                    style = fonts.labelMedium
                )
                Text("\u2066$current / 604\u2069", style = fonts.headlineLarge.copy(fontSize = 38.sp))
                LinearProgressIndicator({ current / 604f }, Modifier.fillMaxWidth(), color = androidx.compose.ui.graphics.Color.White, trackColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f))
                if (behind > 0 && !finished) {
                    Pill(tr("Retard de $behind pages","تأخير $behind صفحة","$behind pages behind"), true)
                }
            }

            if (finished) {
                Action(tr("Nouveau plan","خطة جديدة","New plan")) {
                    scope.launch { vm.db.khatm().clear() }
                }
            } else {
                Panel {
                    Text(tr("Lecture du jour","ورد اليوم","Today’s reading"), style = fonts.titleMedium)
                    PairLine(tr("Pages","الصفحات","Pages"), "\u2066$nextFrom – $nextTo\u2069")
                    PairLine(tr("Échéance","تاريخ الختم","Target date"), end.pretty())
                    Toggle(vm, p, "khatmReminder", tr("Rappel quotidien (20:30)","تذكير يومي (20:30)","Daily reminder (20:30)"))
                    Action(tr("Lire maintenant (page $nextFrom)","اقرأ الآن (صفحة $nextFrom)","Read now (page $nextFrom)")) {
                        go("page$nextFrom")
                    }
                    Action(tr("Valider la lecture du jour (+$pagesPerDay p.)","تسجيل ورد اليوم (+$pagesPerDay ص)","Mark today’s portion (+$pagesPerDay p.)"), soft = true) {
                        scope.launch {
                            for (pg in nextFrom..nextTo) {
                                vm.db.quranUser().saveReadingLog(ReadingLog(today.toString(), pg))
                            }
                            vm.db.khatm().save(activePlan.copy(currentPage = nextTo))
                        }
                    }
                }
                Action(tr("Supprimer le plan","حذف الخطة","Delete plan"), danger = true) {
                    scope.launch { vm.db.khatm().clear() }
                }
            }
        }

        // B12 Reading Statistics
        Text(tr("Statistiques de lecture","إحصائيات القراءة","Reading statistics"), style = fonts.titleMedium)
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
                        Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style = fonts.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            PairLine(tr("Pages lues (7 jours)","صفحات مقروءة (7 أيام)","Pages read (7 days)"), amount(weekPages))
            PairLine(tr("Série de lecture","أيام متتالية","Reading streak"), amount(readingStreak, "j", "ي", "d"))
        }
        val last30Pages = remember(pagesByDate, today) {
            (0L..29L).map { i -> pagesByDate[today.minusDays(29 - i).toString()] ?: 0 }
        }
        ActivityHeatmap(
            title = tr("Régularité de lecture · 30 jours","انتظام القراءة · 30 يوماً","Reading consistency · 30 days"),
            values = last30Pages,
            maxPerDay = 20
        )
    }
}

// 3.12 Memorization (Hifz) with word-by-word reveal and spaced repetition
@Composable fun HifzScreen(vm:PreferencesModel) {
    val today = LocalDate.now()
    val items by remember { vm.db.hifz().allFlow() }.collectAsState(emptyList())
    val due = remember(items, today) { items.filter { it.nextReview <= today.toString() } }
    val scope = rememberCoroutineScope()

    var index by remember { mutableIntStateOf(0) }
    var hidden by remember { mutableStateOf(true) }
    var revealedWords by remember { mutableIntStateOf(0) }
    var addSurah by remember { mutableStateOf("1") }
    var addFrom by remember { mutableStateOf("1") }
    var addTo by remember { mutableStateOf("7") }

    val loaded by produceState(false) {
        withContext(Dispatchers.IO) { vm.book.index; vm.book.all }
        value = true
    }
    if (!loaded) { CircularProgressIndicator(); return }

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
                        if (items.isEmpty()) tr("Aucun verset en mémorisation","لا آيات للحفظ بعد","No verses in Hifz yet")
                        else tr("Révisions terminées","اكتملت المراجعة","Reviews complete"),
                        style = fonts.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        if (items.isEmpty()) tr("Ajoutez une sourate ou des versets ci-dessous pour commencer.","أضف سورة أو آيات أدناه للبدء.","Add a surah or verses below to start.")
                        else tr("Revenez demain pour la prochaine révision planifiée.","عُد غداً للمراجعة المجدولة التالية.","Come back tomorrow for your next scheduled review."),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (items.isNotEmpty()) {
                        Pill(amount(items.size, "versets suivis", "آية محفوظة", "verses tracked"))
                    }
                }
            }
        } else {
            val safeIdx = index.coerceIn(0, due.lastIndex)
            val current = due[safeIdx]
            val verse = vm.book.all[(current.verseId - 1).coerceIn(0, 6235)]
            val surah = vm.book.index[verse.s - 1]
            val words = remember(verse.id) { verse.text.split(Regex("\\s+")).filter { it.isNotBlank() } }
            val shownText = if (!hidden) {
                verse.text
            } else {
                words.mapIndexed { i, w -> if (i < revealedWords) w else "••••" }.joinToString(" ")
            }

            Panel {
                PairLine(tr("Révision du jour","مراجعة اليوم","Today’s review"), "\u2066${safeIdx + 1} / ${due.size}\u2069")
                LinearProgressIndicator({ (safeIdx + 1).toFloat() / due.size.coerceAtLeast(1) }, Modifier.fillMaxWidth())
            }

            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Pill("${surah.latin} · ${verse.ref}")
                    Spacer(Modifier.weight(1f))
                    Pill(tr("Niv. ${current.level}","مستوى ${current.level}","Lvl ${current.level}"), true)
                }
                Spacer(Modifier.height(10.dp))
                Hafs(shownText, 30)
                val hifzCtx = androidx.compose.ui.platform.LocalContext.current
                val prefs = vm.preferences.collectAsState().value
                TextButton({
                    val loops = prefs?.value("hifzLoops", "5")?.toIntOrNull() ?: 5
                    // Hifz text is Hafs, so a Hafs reciter is used (voice 3 when Warsh is the reading riwaya).
                    val voice = prefs?.let { if(it.riwaya() == "hafs") it.voice() else 3 } ?: 3
                    Audio.command(hifzCtx, "play", verse.id, voice, verse.id, loops, 2, "hafs")
                }) {
                    Icon(Icons.Outlined.Headphones, null); Spacer(Modifier.width(6.dp))
                    Text(tr("Écouter l’ayah en boucle","استمع للآية مكررة","Listen on repeat"))
                }
                Spacer(Modifier.height(10.dp))
                if (hidden && revealedWords < words.size) {
                    Action(tr("Révéler le mot suivant","إظهار الكلمة التالية","Reveal next word")) {
                        revealedWords = (revealedWords + 1).coerceAtMost(words.size)
                        if (revealedWords >= words.size) hidden = false
                    }
                    Action(tr("Tout révéler","إظهار الآية كاملة","Reveal full verse"), soft = true) {
                        hidden = false
                        revealedWords = words.size
                    }
                } else {
                    Action(tr("Masquer les mots","إخفاء الكلمات","Hide words"), soft = true) {
                        hidden = true
                        revealedWords = 0
                    }
                }

                // Spaced repetition review grade
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fun grade(nextLevel:Int, daysAhead:Long) {
                        scope.launch {
                            vm.db.hifz().save(current.copy(level = nextLevel, nextReview = today.plusDays(daysAhead).toString()))
                            hidden = true
                            revealedWords = 0
                            index = 0
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        Action(tr("À revoir","إعادة","Again"), danger = true) { grade(0, 1) }
                    }
                    Box(Modifier.weight(1f)) {
                        val nl = (current.level + 1).coerceAtMost(5)
                        val days = listOf(1L, 2L, 4L, 7L, 14L, 30L)[nl]
                        Action(tr("Bien (+${days}j)","جيد (+${days}ي)","Good (+${days}d)")) { grade(nl, days) }
                    }
                }
                TextButton({
                    scope.launch {
                        vm.db.hifz().remove(current.verseId)
                        hidden = true; revealedWords = 0; index = 0
                    }
                }) {
                    Text(tr("Retirer de la mémorisation","إزالة من الحفظ","Remove from Hifz"))
                }
            }
        }

        // Continue memorizing from the "Hifz" checkpoint: the next 5 ayat after it.
        val prefsNow = vm.preferences.collectAsState().value
        prefsNow?.checkpoints()?.firstOrNull { it.first == "Hifz" || it.first == "الحفظ" }?.let { (cpName, cpId) ->
            val start = vm.book.all.getOrNull(cpId - 1)
            if(start != null) Panel {
                Text(tr("Point « Hifz » : ${start.ref}","نقطة «الحفظ»: ${start.ref}","“Hifz” checkpoint: ${start.ref}"), style = fonts.titleSmall)
                Action(tr("Ajouter les 5 ayat suivantes","أضف الآيات الخمس التالية","Add the next 5 ayat"), soft = true) {
                    scope.launch {
                        val next = vm.book.all.drop(cpId - 1).take(5)
                        next.forEach { v -> vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, today.toString())) }
                        next.lastOrNull()?.let { vm.saveCheckpoint(cpName, (it.id + 1).coerceAtMost(vm.book.all.size)) }
                    }
                }
            }
        }

        // Add verses to memorization
        Panel {
            Text(tr("Ajouter des versets à mémoriser","إضافة آيات للحفظ","Add verses to memorize"), style = fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(addSurah, { addSurah = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), label = { Text(tr("Sourate","السورة","Surah")) }, singleLine = true)
                OutlinedTextField(addFrom, { addFrom = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), label = { Text(tr("De","من","From")) }, singleLine = true)
                OutlinedTextField(addTo, { addTo = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), label = { Text(tr("À","إلى","To")) }, singleLine = true)
            }
            val sNum = addSurah.toIntOrNull()
            val sObj = vm.book.index.firstOrNull { it.id == sNum }
            if (sObj != null) {
                Text("${sObj.latin} · ${sObj.name} (${sObj.count})", style = fonts.bodySmall, color = colors.onSurfaceVariant)
            }
            Action(tr("Ajouter à la révision","إضافة للمراجعة","Add to Hifz"), soft = true) {
                val sn = addSurah.toIntOrNull() ?: return@Action
                val f = addFrom.toIntOrNull() ?: 1
                val t = addTo.toIntOrNull() ?: f
                val matched = vm.book.all.filter { it.s == sn && it.n in f..t }.take(50)
                scope.launch {
                    matched.forEach { v ->
                        vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, today.toString()))
                    }
                }
            }
        }
    }
}
