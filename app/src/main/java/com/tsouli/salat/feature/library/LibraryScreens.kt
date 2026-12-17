package com.tsouli.salat.feature.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.feature.*
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val listPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 26.dp)

@Composable private fun Arabic(text: String, size: Int = 20, modifier: Modifier = Modifier) =
    Text(text, modifier.fillMaxWidth(), style = fonts.bodyLarge.copy(textDirection = TextDirection.Rtl, fontSize = size.sp, lineHeight = (size * 1.7f).sp), textAlign = TextAlign.Right)

@Composable fun HadithCard(vm: PreferencesModel, p: Preferences, h: Hadith, size: Int = 19) {
    val ctx = LocalContext.current
    val book = vm.library.books.find { it.id == h.book }
    val citation = "${book?.ar ?: ""} ${h.ref}"
    val favKey = "hfav:${h.id}"
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(if (book != null) "${book.ar} · ${h.ref}" else h.ref)
            Spacer(Modifier.weight(1f))
            IconButton({ if (p.value(favKey) == "true") vm.removeKey(favKey) else vm.save(favKey, "true") }) {
                Icon(if (p.value(favKey) == "true") Icons.Outlined.Star else Icons.Outlined.StarOutline, "مفضلة", tint = colors.primary)
            }
            IconButton({
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(citation, h.text + "\n" + citation))
            }) { Icon(Icons.Outlined.ContentCopy, "نسخ") }
            IconButton({
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, h.text + "\n" + citation), null))
            }) { Icon(Icons.Outlined.Share, "مشاركة") }
        }
        Arabic(h.text, size)
        if (h.grade.isNotEmpty()) Text("الحكم: " + h.grade, style = fonts.labelSmall, color = colors.onSurfaceVariant)
    }
}

@Composable fun LibraryHome(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val lib = vm.library
    val books by produceState<List<HBook>?>(null) { value = withContext(Dispatchers.IO) { lib.books } }
    val today by produceState<Hadith?>(null) { value = withContext(Dispatchers.IO) { lib.ofTheDay(LocalDate.now().toEpochDay()) } }
    val textBooks by produceState(emptyList<Library.TextBook>()) { value = withContext(Dispatchers.IO) { lib.textBooks } }
    if (books == null) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    Page {
        today?.let {
            Text("حديث اليوم", style = fonts.titleMedium)
            HadithCard(vm, p, it)
        }
        Panel {
            Item(Icons.Outlined.Search, "البحث في الأحاديث", click = { go("hsearch") })
            Item(Icons.Outlined.Star, "المفضلة", click = { go("hfav") })
            Item(Icons.Outlined.Mosque, "الأحكام والعبادات (مع الأدلة)", click = { go("guides") })
        }
        Text("كتب الحديث", style = fonts.titleMedium)
        Panel {
            books.orEmpty().forEach { b ->
                Item(Icons.AutoMirrored.Outlined.MenuBook, b.ar, amount(b.count, "حديثاً"), click = { go("hbook${b.id}") })
            }
        }
        Text("الكتب", style = fonts.titleMedium)
        Panel {
            if (textBooks.isEmpty()) Text("السيرة وقصص الأنبياء غير مثبتة بعد.", color = colors.onSurfaceVariant)
            textBooks.forEach { b -> Item(Icons.Outlined.AutoStories, b.ar, b.author, click = { go("tbook${b.id}") }) }
        }
        Text("hadith-api (fawazahmed0) · Unlicense · github.com/fawazahmed0/hadith-api", style = fonts.labelSmall, color = colors.onSurfaceVariant)
    }
}

@Composable fun HadithBookScreen(vm: PreferencesModel, p: Preferences, bookId: Int, go: (String) -> Unit) {
    val lib = vm.library
    val sections by produceState<List<HSection>?>(null, bookId) { value = withContext(Dispatchers.IO) { lib.sections(bookId) } }
    val s = sections ?: run { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    if (s.size <= 1) { HadithListScreen(vm, p, bookId, s.firstOrNull()?.id ?: -1); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(s, key = { it.id }) { sec ->
            Surface(onClick = { go("hsec${bookId}_${sec.id}") }, shape = MaterialTheme.shapes.large, color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(sec.id.toString())
                    Column(Modifier.weight(1f)) {
                        Text(sec.title, style = fonts.titleSmall)
                        if (sec.first > 0) Text("${sec.first} – ${sec.last}", style = fonts.bodySmall.tnum(), color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable fun HadithListScreen(vm: PreferencesModel, p: Preferences, bookId: Int, section: Int) {
    val lib = vm.library
    val list by produceState<List<Hadith>?>(null, bookId, section) {
        value = withContext(Dispatchers.IO) {
            if (section < 0) lib.all(bookId)
            else lib.hadiths(bookId, section).ifEmpty { if (lib.sections(bookId).size <= 1) lib.all(bookId) else emptyList() }
        }
    }
    val l = list ?: run { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(l, key = { it.id }) { h -> HadithCard(vm, p, h) }
    }
}

@Composable fun HadithSearchScreen(vm: PreferencesModel, p: Preferences) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Hadith>?>(null) }
    LaunchedEffect(query) {
        kotlinx.coroutines.delay(350)
        results = if (query.trim().length < 2) null else withContext(Dispatchers.IO) { vm.library.search(query) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("كلمات البحث (مثال: النية)") }, singleLine = true)
            results?.let { Text(amount(it.size, "نتيجة") + if (it.size >= 150) " (بحد أقصى 150)" else "", style = fonts.labelSmall, color = colors.onSurfaceVariant) }
        }
        items(results.orEmpty(), key = { it.id }) { h -> HadithCard(vm, p, h) }
    }
}

@Composable fun HadithFavouritesScreen(vm: PreferencesModel, p: Preferences) {
    val ids = p.asMap().keys.mapNotNull { k -> k.name.takeIf { it.startsWith("hfav:") }?.removePrefix("hfav:")?.toIntOrNull() }
    val list by produceState(emptyList<Hadith>(), ids) { value = withContext(Dispatchers.IO) { ids.mapNotNull { vm.library.byId(it) } } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (list.isEmpty()) item { Text("المس ☆ على حديث لإضافته هنا.", color = colors.onSurfaceVariant) }
        items(list, key = { it.id }) { h -> HadithCard(vm, p, h) }
    }
}

private fun guideIcon(key: String) = when (key) {
    "water" -> Icons.Outlined.WaterDrop
    "terrain" -> Icons.Outlined.Landscape
    "shower" -> Icons.Outlined.Shower
    "prayer" -> Icons.Outlined.SelfImprovement
    "undo" -> Icons.Outlined.Replay
    "travel" -> Icons.Outlined.FlightTakeoff
    "janaza" -> Icons.Outlined.VolunteerActivism
    "eid", "star" -> Icons.Outlined.AutoAwesome
    "rain" -> Icons.Outlined.Water
    "eclipse", "night", "moon" -> Icons.Outlined.NightsStay
    "sun" -> Icons.Outlined.WbSunny
    "compass" -> Icons.Outlined.Explore
    "zakat" -> Icons.Outlined.Calculate
    "fasting" -> Icons.Outlined.DarkMode
    "kaaba" -> Icons.Outlined.Public
    "bell" -> Icons.Outlined.NotificationsActive
    "heart" -> Icons.Outlined.FavoriteBorder
    else -> Icons.Outlined.Mosque
}

@Composable fun GuidesScreen(vm: PreferencesModel, go: (String) -> Unit) {
    val categories = listOf(
        "all" to "الكل",
        "tahara" to "الطهارة",
        "faraid" to "الصلوات",
        "sunan" to "السنن والنوافل",
        "pillars" to "المناسك والأركان",
        "adab" to "الآداب والعبادات"
    )
    var selectedCat by remember { mutableStateOf("all") }
    val guides = vm.library.guides
    val filtered = remember(selectedCat, guides) {
        if (selectedCat == "all") guides else guides.filter { it.category == selectedCat }
    }
    Page {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { (id, label) ->
                FilterChip(
                    selected = selectedCat == id,
                    onClick = { selectedCat = id },
                    label = { Text(label) }
                )
            }
        }
        Panel {
            filtered.forEach { g ->
                val hasIllustrations = g.steps.any { it.pose != null }
                val subtitle = amount(g.steps.size, "خطوة") + if (hasIllustrations) " · رسوم توضيحية" else ""
                Item(guideIcon(g.icon), g.ar, subtitle, click = { go("guide_${g.id}") })
            }
        }
    }
}

@Composable fun GuideScreen(vm: PreferencesModel, p: Preferences, id: String) {
    val g = vm.library.guides.find { it.id == id } ?: return Notice("الدليل غير موجود")
    val hafs by produceState<List<Verse>>(emptyList()) { value = withContext(Dispatchers.IO) { vm.book.versesAll("hafs") } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(g.ar, Modifier.weight(1f), style = fonts.headlineMedium)
                InfoButton("مصادر الدليل", vm.library.guideNote.second)
            }
        }
        itemsIndexed(g.steps) { i, step ->
            var open by remember { mutableStateOf(false) }
            Panel(Modifier.clickable { open = !open }) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill("${i + 1}")
                    Column(Modifier.weight(1f)) {
                        Text(step.ar, style = fonts.titleSmall)
                        Text(
                            if (open) "إخفاء الأدلة" else "عرض الأدلة (${step.evidence.size})",
                            style = fonts.labelSmall, color = colors.primary
                        )
                    }
                }
                step.pose?.let { GuidePoseIllustration(it) }
                if (open) step.evidence.forEach { e ->
                    HorizontalDivider()
                    e.quran?.let { q ->
                        val (s, n) = q.split(':').map { it.toInt() }
                        hafs.find { it.s == s && it.n == n }?.let { v ->
                            QuranText(v.text, 22, riwaya = "hafs")
                            Pill("القرآن $q")
                        }
                    }
                    e.hadith?.let { ref ->
                        val h by produceState<Hadith?>(null, ref) { value = withContext(Dispatchers.IO) { vm.library.byRef(ref) } }
                        h?.let { HadithCard(vm, p, it, 17) }
                    }
                }
            }
        }
    }
}

@Composable fun TextBookScreen(vm: PreferencesModel, bookId: Int, go: (String) -> Unit) {
    val chapters by produceState<List<Library.Chapter>?>(null, bookId) { value = withContext(Dispatchers.IO) { vm.library.chapters(bookId) } }
    val book by produceState<Library.TextBook?>(null, bookId) { value = withContext(Dispatchers.IO) { vm.library.textBooks.find { it.id == bookId } } }
    val chList = chapters ?: run { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        book?.let { b -> item { Text("${b.ar} · ${b.author}", style = fonts.titleMedium); Text(b.source, style = fonts.labelSmall, color = colors.onSurfaceVariant) } }
        items(chList, key = { it.id }) { c ->
            Surface(onClick = { go("tchap${bookId}_${c.id}") }, shape = MaterialTheme.shapes.medium, color = colors.surface) {
                Text(
                    c.title,
                    Modifier.fillMaxWidth().padding(start = (12 + 14 * (c.level - 1).coerceIn(0, 3)).dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    style = (if (c.level <= 1) fonts.titleSmall else fonts.bodyMedium).copy(textDirection = TextDirection.Rtl),
                    textAlign = TextAlign.Right
                )
            }
        }
    }
}

@Composable fun TextChapterScreen(vm: PreferencesModel, p: Preferences, bookId: Int, chapter: Int, go: (String) -> Unit) {
    val text by produceState<String?>(null, bookId, chapter) { value = withContext(Dispatchers.IO) { vm.library.chapterText(bookId, chapter) } }
    val chapters by produceState<List<Library.Chapter>>(emptyList(), bookId) { value = withContext(Dispatchers.IO) { vm.library.chapters(bookId) } }
    val idx = chapters.indexOfFirst { it.id == chapter }
    val size = p.value("bookSize", "19").toIntOrNull() ?: 19
    Page {
        chapters.getOrNull(idx)?.let { Text(it.title, Modifier.fillMaxWidth(), style = fonts.headlineSmall.copy(textDirection = TextDirection.Rtl), textAlign = TextAlign.Right) }
        text?.split("\n")?.filter { it.isNotBlank() }?.forEach { para -> Arabic(para, size) } ?: CircularProgressIndicator()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (idx > 0) TextButton({ go("tchap${bookId}_${chapters[idx - 1].id}") }) { Text("السابق") } else Spacer(Modifier)
            Row {
                TextButton({ vm.save("bookSize", (size - 1).coerceAtLeast(14)) }) { Text("ع−") }
                TextButton({ vm.save("bookSize", (size + 1).coerceAtMost(30)) }) { Text("ع+") }
            }
            if (idx in 0 until chapters.lastIndex) TextButton({ go("tchap${bookId}_${chapters[idx + 1].id}") }) { Text("التالي") } else Spacer(Modifier)
        }
    }
}
