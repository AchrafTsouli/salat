package com.tsouli.salat.feature

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import kotlinx.coroutines.*

@Composable fun SearchBook(vm: PreferencesModel, p: Preferences, marks: Boolean, go: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val riwaya = p.riwaya()
    val roomBookmarks by remember { vm.db.quranUser().bookmarks() }.collectAsState(emptyList())
    val bmMap = remember(roomBookmarks) { roomBookmarks.associateBy { it.verseId } }
    val matches by produceState<List<Verse>?>(null, query, marks, roomBookmarks, riwaya) {
        value = null
        if (!marks) delay(220)
        value = withContext(Dispatchers.IO) {
            val all = vm.book.versesAll(riwaya)
            if (marks) roomBookmarks.mapNotNull { b -> all.getOrNull(b.verseId - 1) }
            else vm.book.search(query, riwaya)
        }
    }
    LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!marks) item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("ابحث في القرآن") }) }
        item { Source(riwaya) }
        if (matches == null) item { LinearProgressIndicator() }
        if (matches?.isEmpty() == true && (query.isNotEmpty() || marks)) item { Notice(if (marks) "لا توجد علامات" else "لا نتائج") }
        items(matches.orEmpty()) { v ->
            Panel(Modifier.clickable { go("read${v.id}") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(v.ref)
                    Pill("ص ${v.page}")
                    if (marks) {
                        bmMap[v.id]?.let { b ->
                            Icon(Icons.Outlined.Bookmark, null, tint = Color(listOf(0xff117665, 0xffb96527, 0xff4960bc)[b.color.coerceIn(0, 2)]))
                            Text(b.date, style = fonts.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
                QuranText(v.text, 23, query, riwaya)
            }
        }
    }
}

@Composable fun Jump(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val riwaya = p.riwaya()
    val all by produceState<List<Verse>>(emptyList(), riwaya) {
        value = withContext(Dispatchers.IO) { vm.book.versesAll(riwaya) }
    }
    if (all.isEmpty()) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    var kind by remember { mutableIntStateOf(1) }
    var a by remember { mutableStateOf("1") }
    var b by remember { mutableStateOf("1") }
    val names = listOf("سورة", "صفحة", "جزء")
    Page {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { names.forEachIndexed { i, label -> FilterChip(i == kind, { kind = i }, { Text(label) }) } }
        OutlinedTextField(a, { a = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), label = { Text(names[kind]) }, singleLine = true)
        if (kind == 0) OutlinedTextField(b, { b = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(), label = { Text("الآية") }, singleLine = true)
        val n = a.toIntOrNull()
        val v = when (kind) {
            0 -> all.firstOrNull { it.s == n && it.n == b.toIntOrNull() }
            1 -> if (n != null && n in 1..604) (all.firstOrNull { it.page == n } ?: all.lastOrNull { it.page <= n }) else null
            else -> all.firstOrNull { it.juz == n }
        }
        if (v != null) Action("فتح · صفحة ${v.page}") {
            if (kind == 1 && n != null && n in 1..604) go("page$n") else go("read${v.id}")
        }
        else Text("مرجع غير صالح")
    }
}

@Composable fun ReaderSettings(vm: PreferencesModel, p: Preferences) {
    val ctx = LocalContext.current
    val riwaya = p.riwaya()
    val mushafMode = p.isMushafMode()
    Page {
        Panel {
            Text("الرواية", style = fonts.titleMedium)
            SegmentedBar(
                labels = listOf("ورش عن نافع", "حفص عن عاصم"),
                selectedIndex = if (riwaya == "warsh") 0 else 1,
                onSelect = { idx ->
                    val r = if (idx == 0) "warsh" else "hafs"
                    if (r != riwaya && Audio.state.value.id != 0) Audio.command(ctx, "close", riwaya = r)
                    vm.update(mapOf("riwaya" to r, "voice" to if (r == "warsh") "0" else "3"))
                }
            )
            Text("طريقة القراءة", style = fonts.titleMedium)
            SegmentedBar(
                labels = listOf("المصحف · 604 ص", "آية بآية"),
                selectedIndex = if (mushafMode) 0 else 1,
                onSelect = { idx -> vm.save("pages", if (idx == 0) "true" else "false") }
            )
            Text("نوع الأرقام في المصحف", style = fonts.titleSmall)
            SegmentedBar(
                labels = listOf("123 (876)", "١٢٣ (٨٧٦)"),
                selectedIndex = if (p.useWesternDigits()) 0 else 1,
                onSelect = { idx -> vm.save("numerals", if (idx == 0) "western" else "arabic") }
            )
            Toggle(vm, p, "awake", "إبقاء الشاشة مضاءة", default = true)
            if (!mushafMode) {
                RangeSetting(vm, p, "size", "حجم الخط", 28, 18, 54, "نقطة")
            }
            Text("خلفية القراءة", style = fonts.titleSmall)
            val papers = listOf("light", "sepia", "night", "oled", "auto")
            val paperLabels = listOf("فاتح", "ورقي", "ليلي", "OLED", "تلقائي")
            SegmentedBar(
                labels = paperLabels,
                selectedIndex = papers.indexOf(p.value("paper", "sepia")).coerceAtLeast(0),
                onSelect = { vm.save("paper", papers[it]) }
            )
        }
        Source(riwaya)
        val licenseFile = if (riwaya == "warsh") "licenses/warsh.txt" else "licenses/tanzil.txt"
        Text(remember(licenseFile) { ctx.assets.open(licenseFile).bufferedReader().use { it.readText() } }, style = fonts.bodySmall, color = colors.onSurfaceVariant)
    }
}
