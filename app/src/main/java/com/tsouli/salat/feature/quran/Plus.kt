package com.tsouli.salat.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*

// ---------------------------------------------------------------------------------------------
// Checkpoints and reading history (stored in preferences, so backups carry them).
// ---------------------------------------------------------------------------------------------

private const val CP = "cp:"

/** Named checkpoints, newest first: name to verse id. */
fun Preferences.checkpoints(): List<Pair<String, Int>> = asMap()
    .mapNotNull { (k, v) ->
        if (k.name.startsWith(CP)) v.toString().split('|').let { parts ->
            parts[0].toIntOrNull()?.let { id -> Triple(k.name.removePrefix(CP), id, parts.getOrNull(1)?.toLongOrNull() ?: 0L) }
        } else null
    }
    .sortedByDescending { it.third }.map { it.first to it.second }

fun PreferencesModel.saveCheckpoint(name: String, verseId: Int) = save(CP + name.trim(), "$verseId|${System.currentTimeMillis()}")
fun PreferencesModel.removeCheckpoint(name: String) = removeKey(CP + name)

/** Last positions left in the reader, newest first (at most 10). */
fun Preferences.readHistory(): List<Int> = value("readHistory").split(',').mapNotNull { it.toIntOrNull() }
fun PreferencesModel.pushHistory(p: Preferences, verseId: Int) {
    val list = (listOf(verseId) + p.readHistory().filter { it != verseId }).take(10)
    save("readHistory", list.joinToString(","))
}

@Composable fun CheckpointDialog(vm: PreferencesModel, p: Preferences, verse: Verse, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val existing = p.checkpoints()
    AlertDialog(
        onDismissRequest = close,
        title = { Text("نقطة متابعة · ${verse.ref}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("القراءة", "الحفظ", "المراجعة", "الورد")
                    .filter { s -> existing.none { it.first == s } }.plus(existing.map { it.first })
                    .forEach { n ->
                        Surface(onClick = { vm.saveCheckpoint(n, verse.id); close() }, shape = MaterialTheme.shapes.small, color = colors.surfaceVariant) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Flag, null, tint = colors.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(n, Modifier.weight(1f))
                                existing.find { it.first == n }?.let { Text("استبدال", style = fonts.labelSmall, color = colors.onSurfaceVariant) }
                            }
                        }
                    }
                OutlinedTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), label = { Text("اسم جديد") }, singleLine = true)
            }
        },
        confirmButton = { TextButton({ if (name.isNotBlank()) { vm.saveCheckpoint(name, verse.id); close() } }, enabled = name.isNotBlank()) { Text("حفظ") } },
        dismissButton = { TextButton(close) { Text("إلغاء") } },
    )
}

@Composable fun CheckpointsScreen(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val riwaya = p.riwaya()
    val all = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahs = remember(riwaya) { vm.book.surahs(riwaya) }
    fun label(id: Int): Pair<String, String> {
        val v = all[(id - 1).coerceIn(0, all.lastIndex)]
        return surahs[v.s - 1].name to "${v.ref} · ص ${v.page}"
    }
    Page {
        Text("نقاط المتابعة", style = fonts.titleMedium)
        Panel {
            val cps = p.checkpoints()
            if (cps.isEmpty()) Text("لا توجد نقاط بعد. في المصحف، المس آية ثم اختر «نقطة متابعة».", color = colors.onSurfaceVariant)
            cps.forEach { (name, id) ->
                val (s, ref) = label(id)
                Item(Icons.Outlined.Flag, "$name · $s", ref, click = { go("read$id") }) {
                    IconButton({ vm.removeCheckpoint(name) }) { Icon(Icons.Outlined.Delete, "حذف") }
                }
            }
        }
        Text("آخر المواضع", style = fonts.titleMedium)
        Panel {
            val history = p.readHistory()
            if (history.isEmpty()) Text("فارغ حالياً", color = colors.onSurfaceVariant)
            history.forEach { id ->
                val (s, ref) = label(id)
                Item(Icons.Outlined.History, s, ref, click = { go("read$id") })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Player inside the reader: plays from the ayah on screen, no separate screen needed.
// ---------------------------------------------------------------------------------------------

@Composable fun ReaderPlayer(vm: PreferencesModel, p: Preferences, go: (String) -> Unit, visibleId: Int) {
    val ctx = LocalContext.current
    val state by Audio.state.collectAsState()
    val riwaya = p.riwaya()
    val all = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahs = remember(riwaya) { vm.book.surahs(riwaya) }
    val visibleVerse = all[(visibleId - 1).coerceIn(0, all.lastIndex)]
    val playingMatch = state.id != 0 && state.riwaya == riwaya
    val pausedOnSamePage = playingMatch && !state.playing && all[(state.id - 1).coerceIn(0, all.lastIndex)].page == visibleVerse.page
    val active = playingMatch && (state.playing || pausedOnSamePage)
    val id = if (active) state.id else visibleId
    val v = all[(id - 1).coerceIn(0, all.lastIndex)]
    val sName = surahs[(v.s - 1).coerceIn(0, surahs.lastIndex)].name
    var repeatOne by remember { mutableStateOf(false) }
    fun cmd(action: String) = Audio.command(ctx, action, riwaya = riwaya)
    Surface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = MaterialTheme.shapes.large, color = colors.surfaceVariant) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { go("voices") }.padding(horizontal = 6.dp)) {
                Text("$sName · ${v.ref}", style = fonts.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    voices[if (active) state.voice else p.voice()].ar,
                    style = fonts.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.loading && active) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            IconButton({ cmd("prev") }, Modifier.size(38.dp), enabled = active) { Icon(Icons.Outlined.SkipPrevious, "السابق") }
            IconButton({
                if (!active || state.error) {
                    repeatOne = false
                    Audio.command(ctx, "play", visibleId, p.voice(), riwaya = riwaya)
                } else cmd("toggle")
            }, Modifier.size(40.dp)) {
                Icon(if (active && state.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (active && state.playing) "إيقاف مؤقت" else "استمع من هنا")
            }
            IconButton({ cmd("next") }, Modifier.size(38.dp), enabled = active) { Icon(Icons.Outlined.SkipNext, "التالي") }
            IconButton({
                repeatOne = !repeatOne
                if (repeatOne) Audio.command(ctx, "play", id, p.voice(), id, 99, p.value("gap", "2").toIntOrNull() ?: 2, riwaya)
                else Audio.command(ctx, "play", id, p.voice(), riwaya = riwaya)
            }, Modifier.size(38.dp)) {
                Icon(if (repeatOne) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat, "تكرار الآية", tint = if (repeatOne) colors.primary else LocalContentColor.current)
            }
            TextButton({ cmd("speed") }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(amount(state.speed, "×")) }
            if (playingMatch) IconButton({ repeatOne = false; cmd("close") }, Modifier.size(34.dp)) { Icon(Icons.Outlined.Close, "إيقاف") }
        }
    }
    if (state.error) Text("تعذر التشغيل. تحقق من الاتصال.", Modifier.padding(horizontal = 16.dp), color = colors.error, style = fonts.labelSmall)
}

// ---------------------------------------------------------------------------------------------
// Surah groups (hadith of Wathila ibn al-Asqaʿ in Musnad Ahmad + sahih practical groups).
// ---------------------------------------------------------------------------------------------

data class SurahGroup(val ar: String, val surahs: List<Int>, val source: String, val note: String = "")

fun surahGroups(counts: List<Int>): List<SurahGroup> {
    val tiwal = listOf(2, 3, 4, 5, 6, 7, 8, 9)
    val miun = (10..49).filter { counts[it - 1] >= 100 }
    val mathani = (10..49).filter { it !in miun }
    val wathila = "مسند أحمد · حديث واثلة بن الأسقع: «أُعطيتُ مكانَ التوراةِ السبعَ، وأُعطيتُ مكانَ الزبورِ المئينَ، وأُعطيتُ مكانَ الإنجيلِ المثانيَ، وفُضِّلتُ بالمفصَّلِ»"
    return listOf(
        SurahGroup("السبع الطوال", tiwal, wathila, "البقرة إلى الأعراف، والسابعة الأنفال مع التوبة على أشهر الأقوال (وقيل: يونس)"),
        SurahGroup("المئون", miun, wathila, "ما بلغت آياته نحو المئة أو زادت (تعريف، لا قائمة منصوصة)"),
        SurahGroup("المثاني", mathani, wathila, "ما دون المئين قبل المفصل (تعريف، لا قائمة منصوصة)"),
        SurahGroup("طوال المفصل", (50..77).toList(), wathila, "من ق إلى المرسلات"),
        SurahGroup("أوساط المفصل", (78..92).toList(), wathila, "من النبأ إلى الليل"),
        SurahGroup("قصار المفصل", (93..114).toList(), wathila, "من الضحى إلى الناس"),
        SurahGroup("جزء عمّ", (78..114).toList(), "الجزء الثلاثون"),
        SurahGroup("جزء تبارك", (67..77).toList(), "الجزء التاسع والعشرون"),
        SurahGroup("يوم الجمعة · الكهف", listOf(18), "حديث أبي سعيد الخدري · صحيح الجامع 6470"),
        SurahGroup("فجر الجمعة", listOf(32, 76), "صحيح البخاري 891 · صحيح مسلم 879، 880"),
        SurahGroup("صلاة الجمعة", listOf(62, 63, 87, 88), "صحيح مسلم 877 (الجمعة والمنافقون) · 878 (الأعلى والغاشية)"),
        SurahGroup("قبل النوم", listOf(32, 67, 17, 39, 109, 112, 113, 114),
            "السجدة والملك: الترمذي 2892 · الإسراء والزمر: الترمذي 2920 · الكافرون: أبو داود 5055 · المعوذات: البخاري 5017"),
    )
}

@Composable fun GroupsScreen(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val riwaya = p.riwaya()
    val surahs = remember(riwaya) { vm.book.surahs(riwaya) }
    val groups = remember(surahs) { surahGroups(surahs.map { it.count }) }
    var open by remember { mutableStateOf<SurahGroup?>(null) }
    Page {
        groups.forEach { g ->
            Panel(Modifier.clickable { open = if (open == g) null else g }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.ar, style = fonts.titleMedium, color = colors.primary)
                        Text(amount(g.surahs.size, "سورة"), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Icon(if (open == g) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = colors.onSurfaceVariant)
                }
                if (open == g) {
                    if (g.note.isNotEmpty()) Text(g.note, Modifier.fillMaxWidth(), style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
                    g.surahs.forEach { n ->
                        val s = surahs[n - 1]
                        Item(Icons.AutoMirrored.Outlined.MenuBook, "${s.id}. ${s.name}", "${amount(s.count, "آية")} · ص ${s.firstPage}", click = { go("page${s.firstPage}") })
                    }
                    Text(g.source, Modifier.fillMaxWidth(), style = fonts.labelSmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
