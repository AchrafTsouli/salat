package com.tsouli.salat.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.Preferences
import androidx.work.*
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import kotlinx.coroutines.*

fun Preferences.voice(): Int {
    val saved = value("voice", "")
    if (saved.isEmpty()) return if (riwaya() == "warsh") 0 else 3
    return (saved.toIntOrNull() ?: 0).coerceIn(voices.indices)
}

@Composable fun PlayerControls(vm: PreferencesModel, p: Preferences, go: (String) -> Unit, short: Boolean = false) {
    val state by Audio.state.collectAsState()
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val ctx = LocalContext.current
    val active = state.id != 0 && state.riwaya == riwaya
    val id = (if (!active) (pos?.verseId ?: 1) else state.id).coerceIn(1, allVerses.size)
    val v = allVerses[id - 1]
    fun command(action: String) = Audio.command(ctx, action, riwaya = riwaya)
    if (short) {
        if (state.id != 0) MiniPlayer(v.ref, voices[state.voice].ar, state.playing, { command("toggle") }, { command("next") }, { command("close") })
        return
    }
    Page {
        Hero(Sky.ISHA) {
            Text(surahList[v.s - 1].name, style = fonts.titleLarge)
            Text(v.ref)
            Text(voices[if (state.id == 0) p.voice() else state.voice].ar)
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.error) Text("تعذر التشغيل. تحقق من الاتصال.", color = colors.error)
        QuranText(v.text, riwaya = riwaya)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton({ command("prev") }) { Icon(Icons.Outlined.SkipPrevious, "السابق") }
            IconButton({ if (state.id == 0 || state.error) Audio.command(ctx, "play", id, p.voice(), riwaya = riwaya) else command("toggle") }) {
                Icon(if (state.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (state.playing) "إيقاف مؤقت" else "استماع")
            }
            IconButton({ command("next") }) { Icon(Icons.Outlined.SkipNext, "التالي") }
            IconButton({ command("close") }) { Icon(Icons.Outlined.Close, "إيقاف") }
        }
        Action("تشغيل ${surahList[v.s - 1].name} من البداية", soft = true) {
            Audio.command(ctx, "play", surahList[v.s - 1].start, p.voice(), riwaya = riwaya)
        }
        Panel {
            Text("سرعة التلاوة", style = fonts.titleSmall)
            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                speeds.forEach { spd ->
                    val selected = kotlin.math.abs(state.speed - spd) < 0.05f
                    FilterChip(
                        selected = selected,
                        onClick = { Audio.command(ctx, "speed", riwaya = riwaya, speedVal = spd) },
                        label = { Text("${spd}×", style = fonts.labelSmall.tnum()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            val sleepRemMin = if (state.sleepUntilMs > System.currentTimeMillis()) {
                ((state.sleepUntilMs - System.currentTimeMillis()) / 60_000L + 1L).toInt()
            } else 0
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("مؤقت النوم", Modifier.weight(1f), style = fonts.titleSmall)
                when {
                    state.sleepAtEndOfSurah -> Pill("نهاية السورة", true)
                    sleepRemMin > 0 -> Pill("بعد $sleepRemMin د", true)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    0 to "إيقاف",
                    15 to "15 د",
                    30 to "30 د",
                    60 to "60 د",
                    -2 to "نهاية السورة"
                ).forEach { (mins, lbl) ->
                    val activeChip = when (mins) {
                        0 -> !state.sleepAtEndOfSurah && sleepRemMin == 0
                        -2 -> state.sleepAtEndOfSurah
                        else -> sleepRemMin > 0 && sleepRemMin in (mins - 14)..mins
                    }
                    FilterChip(
                        selected = activeChip,
                        onClick = { Audio.command(ctx, "sleep", riwaya = riwaya, sleepMinutes = mins) },
                        label = { Text(lbl, style = fonts.labelSmall) }
                    )
                }
            }
        }
        Panel {
            Item(Icons.Outlined.Mic, "القارئ", voices[p.voice()].ar, { go("voices") })
            Item(Icons.Outlined.Repeat, "التكرار", click = { go("repeat$id") })
            Item(Icons.Outlined.Download, "التنزيلات", click = { go("downloads") })
        }
        Source(riwaya)
        Text("التلاوات · everyayah.com", style = fonts.bodySmall)
    }
}

@Composable fun Voices(vm: PreferencesModel, p: Preferences) {
    val ctx = LocalContext.current
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val id = (pos?.verseId ?: 1).coerceIn(1, allVerses.size)
    val group = surahList[allVerses[id - 1].s - 1]
    val state by Audio.state.collectAsState()
    var filter by remember { mutableIntStateOf(0) }
    Page {
        Text(group.name, style = fonts.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("الكل", "ورش", "حفص").forEachIndexed { idx, lbl ->
                FilterChip(filter == idx, { filter = idx }, { Text(lbl) })
            }
        }
        voices.forEachIndexed { i, voice ->
            if (filter == 1 && voice.riwaya != "warsh") return@forEachIndexed
            if (filter == 2 && voice.riwaya != "hafs") return@forEachIndexed
            val trackCount = remember(group.id, voice.numbering) { vm.book.surahCountFor(group.id, voice.numbering).coerceAtLeast(1) }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(p.voice() == i, {
                        vm.save("voice", i)
                        if (state.id != 0 && state.voice != i) {
                            Audio.command(ctx, "play", state.id, i, riwaya = riwaya)
                        }
                    })
                    Text(voice.ar, Modifier.weight(1f))
                    Pill(if (voice.riwaya == "warsh") "ورش" else "حفص", voice.riwaya == "warsh")
                    val active = state.voice == i && state.playing
                    IconButton({ if (active) Audio.command(ctx, "close") else Audio.command(ctx, "play", id, i, id, riwaya = riwaya) }) {
                        Icon(if (active) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, "مقطع")
                    }
                }
                GetSurah(group, i, trackCount)
            }
        }
    }
}

@Composable fun GetSurah(surah: Surah, i: Int, fileCount: Int = surah.count) {
    val ctx = LocalContext.current
    val work = WorkManager.getInstance(ctx)
    val key = "surah-$i-${surah.id}"
    val info by remember(key) { work.getWorkInfosForUniqueWorkFlow(key) }.collectAsState(emptyList())
    val current = info.firstOrNull { !it.state.isFinished }
    val count = remember(info) { ctx.dir(i, surah.id).listFiles()?.count { it.extension == "mp3" } ?: 0 }
    if (current != null) {
        val n = current.progress.getInt("n", count)
        LinearProgressIndicator({ n.toFloat() / fileCount.coerceAtLeast(1) }, Modifier.fillMaxWidth())
        TextButton({ work.cancelUniqueWork(key) }) { Text("إلغاء $n / $fileCount") }
    } else if (count >= fileCount) Pill("تم التنزيل")
    else {
        if (info.firstOrNull()?.state == WorkInfo.State.FAILED) Text("فشل التنزيل", color = colors.error)
        TextButton({
            val task = OneTimeWorkRequestBuilder<CacheSurah>().addTag("audio-cache")
                .setInputData(workDataOf("voice" to i, "s" to surah.id, "count" to fileCount))
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            work.enqueueUniqueWork(key, ExistingWorkPolicy.KEEP, task)
        }) { Text("تنزيل · " + surah.name) }
    }
}

@Composable fun Downloads(vm: PreferencesModel, p: Preferences) {
    val ctx = LocalContext.current
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    var tick by remember { mutableIntStateOf(0) }
    val jobs by remember { WorkManager.getInstance(ctx).getWorkInfosByTagFlow("audio-cache") }.collectAsState(emptyList())
    val files by produceState<List<Pair<Int, Surah>>>(emptyList(), tick, jobs, riwaya) {
        value = withContext(Dispatchers.IO) {
            voices.indices.flatMap { i ->
                surahList.filter { ctx.dir(i, it.id).listFiles()?.any { file -> file.extension == "mp3" } == true }.map { i to it }
            }
        }
    }
    var remove by remember { mutableStateOf<Pair<Int, Surah>?>(null) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val group = surahList[allVerses[(pos?.verseId ?: 1).coerceIn(1, allVerses.size) - 1].s - 1]
    val trackCount = remember(group.id, p.voice()) { vm.book.surahCountFor(group.id, voices[p.voice()].numbering).coerceAtLeast(1) }
    LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { key(tick) { Panel { Text(voices[p.voice()].ar); GetSurah(group, p.voice(), trackCount) } } }
        if (files.isEmpty() && jobs.none { !it.state.isFinished }) item { Notice("لا توجد ملفات") }
        items(files) { (i, s) ->
            val bytes = ctx.dir(i, s.id).listFiles()?.sumOf { it.length() } ?: 0
            Panel {
                Item(Icons.Outlined.MusicNote, s.name, voices[i].ar + " · " + amount(bytes / 1048576.0, "م.ب"), { Audio.command(ctx, "play", s.start, i, riwaya = riwaya) }) {
                    IconButton({ remove = i to s }) { Icon(Icons.Outlined.Delete, "حذف") }
                }
            }
        }
    }
    remove?.let { (i, s) ->
        Dialog({ remove = null }) {
            Panel {
                Text(s.name + " · " + voices[i].ar)
                Action("حذف", danger = true) {
                    WorkManager.getInstance(ctx).cancelUniqueWork("surah-$i-${s.id}")
                    ctx.dir(i, s.id).listFiles()?.filter { it.extension == "mp3" }?.forEach { it.delete() }
                    tick++
                    remove = null
                }
            }
        }
    }
}

@Composable fun Repeat(vm: PreferencesModel, p: Preferences, id: Int, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    val v = allVerses[id.coerceIn(1, allVerses.size) - 1]
    val group = surahList[v.s - 1]
    var from by remember { mutableIntStateOf(v.n) }
    var end by remember { mutableIntStateOf(v.n) }
    Page {
        Text(group.name, style = fonts.headlineMedium)
        Panel {
            PairLine("البداية", amount(from))
            Slider(from.toFloat(), { from = it.toInt(); end = maxOf(end, from) }, valueRange = 1f..group.count.toFloat(), steps = (group.count - 2).coerceAtLeast(0))
            PairLine("النهاية", amount(end))
            Slider(end.toFloat(), { end = maxOf(from, it.toInt()) }, valueRange = 1f..group.count.toFloat(), steps = (group.count - 2).coerceAtLeast(0))
            RangeSetting(vm, p, "loops", "التكرار", 3, 1, 20, "×")
            RangeSetting(vm, p, "gap", "الفاصل", 2, 0, 15, "ث")
        }
        Action("استماع") {
            Audio.command(ctx, "play", group.start + from - 1, p.voice(), group.start + end - 1, p.value("loops", "3").toInt(), p.value("gap", "2").toInt(), riwaya = riwaya)
            go("audio")
        }
    }
}
