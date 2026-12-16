package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.ui.*
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog

// ---------------------------------------------------------------------------------------------
// B1 Checkpoints and reading history (stored in preferences, so backups carry them).
// ---------------------------------------------------------------------------------------------

private const val CP = "cp:"

/** Named checkpoints, newest first: name to verse id. */
fun Preferences.checkpoints():List<Pair<String,Int>> = asMap()
    .mapNotNull { (k, v) -> if(k.name.startsWith(CP)) v.toString().split('|').let { parts -> parts[0].toIntOrNull()?.let { id -> Triple(k.name.removePrefix(CP), id, parts.getOrNull(1)?.toLongOrNull() ?: 0L) } } else null }
    .sortedByDescending { it.third }.map { it.first to it.second }

fun PreferencesModel.saveCheckpoint(name:String, verseId:Int) = save(CP + name.trim(), "$verseId|${System.currentTimeMillis()}")
fun PreferencesModel.removeCheckpoint(name:String) = removeKey(CP + name)

/** Last positions left in the reader, newest first (at most 10). */
fun Preferences.readHistory():List<Int> = value("readHistory").split(',').mapNotNull { it.toIntOrNull() }
fun PreferencesModel.pushHistory(p:Preferences, verseId:Int) {
    val list = (listOf(verseId) + p.readHistory().filter { it != verseId }).take(10)
    save("readHistory", list.joinToString(","))
}

@Composable fun CheckpointDialog(vm:PreferencesModel, p:Preferences, verse:Verse, close:() -> Unit) {
    var name by remember { mutableStateOf("") }
    val existing = p.checkpoints()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(tr("Point de reprise · ${verse.ref}","نقطة متابعة · ${verse.ref}","Checkpoint · ${verse.ref}")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(tr("Lecture","القراءة","Reading"), tr("Hifz","الحفظ","Hifz"), tr("Révision","المراجعة","Review"), tr("Wird","الورد","Wird"))
                    .filter { s -> existing.none { it.first == s } }.plus(existing.map { it.first })
                    .forEach { n ->
                        Surface(onClick = { vm.saveCheckpoint(n, verse.id); close() }, shape = MaterialTheme.shapes.small, color = colors.surfaceVariant) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Flag, null, tint = colors.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(n, Modifier.weight(1f))
                                existing.find { it.first == n }?.let { Text(tr("remplacer","استبدال","replace"), style = fonts.labelSmall, color = colors.onSurfaceVariant) }
                            }
                        }
                    }
                OutlinedTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), label = { Text(tr("Nouveau nom","اسم جديد","New name")) }, singleLine = true)
            }
        },
        confirmButton = { TextButton({ if(name.isNotBlank()) { vm.saveCheckpoint(name, verse.id); close() } }, enabled = name.isNotBlank()) { Text(tr("Enregistrer","حفظ","Save")) } },
        dismissButton = { TextButton(close) { Text(tr("Annuler","إلغاء","Cancel")) } },
    )
}

@Composable fun CheckpointsScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val riwaya = p.riwaya()
    val all = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahs = remember(riwaya) { vm.book.surahs(riwaya) }
    val pg = tr("p.","ص","p.")
    fun label(id:Int):Pair<String,String> {
        val v = all[(id - 1).coerceIn(0, all.lastIndex)]
        return surahs[v.s - 1].name to "${v.ref} · $pg ${v.page}"
    }
    Page {
        Text(tr("Points de reprise","نقاط المتابعة","Checkpoints"), style = fonts.titleMedium)
        Panel {
            val cps = p.checkpoints()
            if(cps.isEmpty()) Text(tr("Aucun point. Dans le Mushaf, touchez une ayah puis « Point de reprise ».","لا توجد نقاط. في المصحف، المس آية ثم «نقطة متابعة».","No checkpoint yet. In the Mushaf, tap an ayah then “Checkpoint”."), color = colors.onSurfaceVariant)
            cps.forEach { (name, id) ->
                val (s, ref) = label(id)
                Item(Icons.Outlined.Flag, "$name · $s", ref, click = { go("read$id") }) {
                    IconButton({ vm.removeCheckpoint(name) }) { Icon(Icons.Outlined.Delete, tr("Supprimer","حذف","Delete")) }
                }
            }
        }
        Text(tr("Dernières positions","آخر المواضع","Recent positions"), style = fonts.titleMedium)
        Panel {
            val history = p.readHistory()
            if(history.isEmpty()) Text(tr("Vide pour l’instant","فارغ حالياً","Empty for now"), color = colors.onSurfaceVariant)
            history.forEach { id ->
                val (s, ref) = label(id)
                Item(Icons.Outlined.History, s, ref, click = { go("read$id") })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// B3 Player inside the reader: plays from the ayah on screen, no separate screen needed.
// ---------------------------------------------------------------------------------------------

@Composable fun ReaderPlayer(vm:PreferencesModel, p:Preferences, go:(String)->Unit, visibleId:Int) {
    val ctx = LocalContext.current
    val state by Audio.state.collectAsState()
    val riwaya = p.riwaya()
    val all = remember(riwaya) { vm.book.versesAll(riwaya) }
    val id = if(state.id == 0) visibleId else state.id
    val v = all[(id - 1).coerceIn(0, all.lastIndex)]
    var repeatOne by remember { mutableStateOf(false) }
    fun cmd(action:String) = Audio.command(ctx, action, riwaya = riwaya)
    Surface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = MaterialTheme.shapes.large, color = colors.surfaceVariant) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { go("voices") }.padding(start = 8.dp)) {
                Text(v.ref, style = fonts.labelLarge)
                Text(voices[if(state.id == 0) p.voice() else state.voice].label(), style = fonts.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
            if(state.loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            IconButton({ cmd("prev") }, enabled = state.id != 0) { Icon(Icons.Outlined.SkipPrevious, tr("Précédent","السابق","Previous")) }
            IconButton({
                if(state.id == 0 || state.error) Audio.command(ctx, "play", visibleId, p.voice(), riwaya = riwaya) else cmd("toggle")
            }) { Icon(if(state.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if(state.playing) "Pause" else tr("Écouter d’ici","استمع من هنا","Play from here")) }
            IconButton({ cmd("next") }, enabled = state.id != 0) { Icon(Icons.Outlined.SkipNext, tr("Suivant","التالي","Next")) }
            IconButton({
                repeatOne = !repeatOne
                if(repeatOne) Audio.command(ctx, "play", id, p.voice(), id, 99, p.value("gap", "2").toIntOrNull() ?: 2, riwaya)
                else Audio.command(ctx, "play", id, p.voice(), riwaya = riwaya)
            }) { Icon(if(repeatOne) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat, tr("Répéter l’ayah","تكرار الآية","Repeat ayah"), tint = if(repeatOne) colors.primary else LocalContentColor.current) }
            TextButton({ cmd("speed") }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(amount(state.speed, "×")) }
            if(state.id != 0) IconButton({ repeatOne = false; cmd("close") }) { Icon(Icons.Outlined.Close, tr("Arrêter","إيقاف","Stop")) }
        }
    }
    if(state.error) Text(tr("Lecture impossible. Vérifiez le réseau.","تعذر التشغيل. تحقق من الاتصال.","Cannot play. Check the network."), Modifier.padding(horizontal = 16.dp), color = colors.error, style = fonts.labelSmall)
}

// ---------------------------------------------------------------------------------------------
// B4 Surah groups. The four classical groups follow the hadith of Wathila ibn al-Asqaʿ (Musnad
// Ahmad); al-Mufassal starts at Qaf (50), the most common view, with its three usual parts.
// Al-Mi'un and al-Mathani have no fixed list in the sources: they are shown by their definition
// (Mi'un: about 100 ayat or more) and labelled as such. Practical groups cite their hadith.
// ---------------------------------------------------------------------------------------------

data class SurahGroup(val fr:String, val ar:String, val en:String, val surahs:List<Int>, val source:String, val note:String = "")

fun surahGroups(counts:List<Int>):List<SurahGroup> {
    val tiwal = listOf(2, 3, 4, 5, 6, 7, 8, 9)
    val miun = (10..49).filter { counts[it - 1] >= 100 }
    val mathani = (10..49).filter { it !in miun }
    val wathila = "مسند أحمد · حديث واثلة بن الأسقع: «أُعطيتُ مكانَ التوراةِ السبعَ، وأُعطيتُ مكانَ الزبورِ المئينَ، وأُعطيتُ مكانَ الإنجيلِ المثانيَ، وفُضِّلتُ بالمفصَّلِ»"
    return listOf(
        SurahGroup("As-Sabʿ at-Tiwal (les sept longues)", "السبع الطوال", "As-Sabʿ at-Tiwal (the seven long)", tiwal, wathila,
            "البقرة إلى الأعراف، والسابعة الأنفال مع التوبة على أشهر الأقوال (وقيل: يونس)"),
        SurahGroup("Al-Mi'un", "المئون", "Al-Mi'un", miun, wathila, "ما بلغت آياته نحو المئة أو زادت (تعريف، لا قائمة منصوصة)"),
        SurahGroup("Al-Mathani", "المثاني", "Al-Mathani", mathani, wathila, "ما دون المئين قبل المفصل (تعريف، لا قائمة منصوصة)"),
        SurahGroup("Tiwal al-Mufassal", "طوال المفصل", "Long Mufassal", (50..77).toList(), wathila, "من ق إلى المرسلات"),
        SurahGroup("Awsat al-Mufassal", "أوساط المفصل", "Middle Mufassal", (78..92).toList(), wathila, "من النبأ إلى الليل"),
        SurahGroup("Qisar al-Mufassal", "قصار المفصل", "Short Mufassal", (93..114).toList(), wathila, "من الضحى إلى الناس"),
        SurahGroup("Juz’ ʿAmma", "جزء عمّ", "Juz’ ʿAmma", (78..114).toList(), "الجزء الثلاثون"),
        SurahGroup("Juz’ Tabarak", "جزء تبارك", "Juz’ Tabarak", (67..77).toList(), "الجزء التاسع والعشرون"),
        SurahGroup("Vendredi · Al-Kahf", "يوم الجمعة · الكهف", "Friday · Al-Kahf", listOf(18), "حديث أبي سعيد الخدري · صحيح الجامع 6470"),
        SurahGroup("Fajr du vendredi", "فجر الجمعة", "Friday Fajr", listOf(32, 76), "صحيح البخاري 891 · صحيح مسلم 879، 880"),
        SurahGroup("Prière du vendredi", "صلاة الجمعة", "Friday prayer", listOf(62, 63, 87, 88), "صحيح مسلم 877 (الجمعة والمنافقون) · 878 (الأعلى والغاشية)"),
        SurahGroup("Avant de dormir", "قبل النوم", "Before sleep", listOf(32, 67, 17, 39, 109, 112, 113, 114),
            "السجدة والملك: الترمذي 2892 · الإسراء والزمر: الترمذي 2920 · الكافرون: أبو داود 5055 · المعوذات: البخاري 5017"),
    )
}

@Composable fun GroupsScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val riwaya = p.riwaya()
    val surahs = remember(riwaya) { vm.book.surahs(riwaya) }
    val groups = remember(surahs) { surahGroups(surahs.map { it.count }) }
    var open by remember { mutableStateOf<SurahGroup?>(null) }
    Page {
        groups.forEach { g ->
            Panel(Modifier.clickable { open = if(open == g) null else g }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(g.fr, g.ar, g.en), style = fonts.titleSmall)
                        Text(amount(g.surahs.size, "sourates", "سورة", "surahs"), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text(g.ar, style = fonts.titleMedium.copy(textDirection = TextDirection.Rtl), color = colors.primary)
                }
                if(open == g) {
                    if(g.note.isNotEmpty()) Text(g.note, Modifier.fillMaxWidth(), style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
                    g.surahs.forEach { n ->
                        val s = surahs[n - 1]
                        Item(Icons.AutoMirrored.Outlined.MenuBook, "${s.id}. ${s.latin}", "${s.name} · ${amount(s.count, "versets", "آية", "verses")}", click = { go("page${s.firstPage}") })
                    }
                    Text(g.source, Modifier.fillMaxWidth(), style = fonts.labelSmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
