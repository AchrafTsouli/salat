package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
import kotlinx.coroutines.*
import android.content.*
import android.net.Uri
import android.app.Activity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.tsouli.salat.R

@Composable fun quranFontFamily(riwaya:String):FontFamily =
    remember(riwaya) { FontFamily(Font(if(riwaya=="warsh") R.font.warsh else R.font.hafs)) }

@Composable fun QuranText(text:String, size:Int=27, highlight:String="", riwaya:String="warsh") {
    val family = quranFontFamily(riwaya)
    val pattern = plain(highlight)
    val annotated = buildAnnotatedString {
        append(text)
        if(pattern.isNotBlank()) Regex("\\S+").findAll(text).forEach {
            if(plain(it.value).startsWith(pattern)) {
                addStyle(SpanStyle(background=colors.secondaryContainer, color=colors.onSecondaryContainer), it.range.first, it.range.last+1)
            }
        }
    }
    Text(
        annotated,
        Modifier.fillMaxWidth(),
        style = TextStyle(
            fontFamily = family,
            fontSize = size.sp,
            textDirection = TextDirection.Rtl,
            textAlign = TextAlign.Center,
            lineHeight = (size * 1.95).sp
        )
    )
}

@Composable fun Hafs(text:String, size:Int=27, highlight:String="") = QuranText(text, size, highlight, "hafs")

@Composable fun Source(riwaya:String="warsh") {
    val ctx = LocalContext.current
    val (label, url) = if(riwaya=="warsh") {
        "مجمع الملك فهد · رواية ورش 3.0 · qurancomplex.gov.sa" to "https://qurancomplex.gov.sa/fonts/warsh"
    } else {
        "© Tanzil Project · KFGQPC Hafs 3.0" to "https://tanzil.net/"
    }
    TextButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
        Text(label, style = fonts.bodySmall)
    }
}

private fun toArabicDigits(n:Int):String = n.toString().map { ch ->
    if(ch in '0'..'9') ('\u0660'.code + (ch - '0')).toChar() else ch
}.joinToString("")

@Composable fun Index(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    val book = vm.book
    val riwaya = p.riwaya()
    val loaded by produceState(false, riwaya) {
        withContext(Dispatchers.IO) { book.surahs(riwaya); book.versesAll(riwaya) }
        value = true
    }
    if(!loaded) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    val surahList = remember(riwaya) { book.surahs(riwaya) }
    val allVerses = remember(riwaya) { book.versesAll(riwaya) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val last = (pos?.verseId ?: p.value("verse", "1").toInt()).coerceIn(1, allVerses.size)
    val verse = allVerses[last - 1]
    val names = listOf(tr("Sourates","السور","Surahs"), tr("Juz","الأجزاء","Juz"), tr("Hizb","الأحزاب","Hizb"), tr("Quarts","الأرباع","Quarters"), tr("Pages","الصفحات","Pages"))
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val heads = remember(tab, query, riwaya) {
        if(tab == 0) surahList.filter { it.latin.contains(query, true) || plain(it.name).contains(plain(query)) || it.id.toString() == query }.map { allVerses[(it.start - 1).coerceIn(0, allVerses.lastIndex)] }
        else allVerses.distinctBy { when(tab) { 1 -> it.juz; 2 -> it.hizb; 3 -> it.quarter; else -> it.page } }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Hero(Sky.ASR) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Reprendre le Mushaf","متابعة المصحف","Continue Mushaf"), style = fonts.labelMedium)
                    Pill(if(riwaya == "warsh") tr("Warsh","ورش","Warsh") else tr("Hafs","حفص","Hafs"), true)
                }
                QuranText(surahList[verse.s - 1].name, 24, riwaya = riwaya)
                Text("${tr("Page","صفحة","Page")} ${verse.page} · ${verse.ref}")
                TextButton({ go("page${verse.page}") }) { Text(tr("Ouvrir le Mushaf","فتح المصحف","Open Mushaf"), color = Color.White) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = riwaya == "warsh",
                    onClick = { vm.update(mapOf("riwaya" to "warsh", "voice" to "0")) },
                    label = { Text(tr("Warsh (ورش)","ورش عن نافع","Warsh")) }
                )
                FilterChip(
                    selected = riwaya == "hafs",
                    onClick = { vm.update(mapOf("riwaya" to "hafs", "voice" to "3")) },
                    label = { Text(tr("Hafs (حفص)","حفص عن عاصم","Hafs")) }
                )
                Spacer(Modifier.weight(1f))
                TextButton({ go("readerSettings") }) { Text(tr("Options","خيارات","Options")) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("search", "goto", "marks", "khatm", "hifz", "readerSettings").forEachIndexed { i, k ->
                    IconButton({ go(k) }) {
                        Icon(
                            listOf(Icons.Outlined.Search, Icons.Outlined.MyLocation, Icons.Outlined.Bookmark, Icons.Outlined.EventNote, Icons.Outlined.Psychology, Icons.Outlined.Settings)[i],
                            listOf(tr("Rechercher","بحث","Search"), tr("Aller à","انتقال إلى","Go to"), tr("Marque-pages","العلامات","Bookmarks"), tr("Khatm","الختمة","Khatm"), tr("Mémorisation","الحفظ","Hifz"), tr("Lecture","القراءة","Reading"))[i]
                        )
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                names.forEachIndexed { i, label -> FilterChip(i == tab, { tab = i; query = "" }, { Text(label) }) }
            }
            if(tab == 0) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(tr("Nom ou numéro","الاسم أو الرقم","Name or number")) }, singleLine = true)
            Source(riwaya)
        }
        itemsIndexed(heads) { i, v ->
            val surah = surahList[v.s - 1]
            val targetRoute = if(tab == 4) "page${v.page}" else if(tab == 0) "page${surah.firstPage}" else "read${v.id}"
            Surface(onClick = { go(targetRoute) }, shape = MaterialTheme.shapes.large, color = colors.surface) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill((if(tab == 0) surah.id else i + 1).toString())
                    Column(Modifier.weight(1f)) {
                        Text(if(tab == 0) surah.latin else "${names[tab]} ${i + 1}", style = fonts.titleSmall)
                        Text(
                            if(tab == 0) (if(surah.meccan) tr("Mecquoise","مكية","Meccan") else tr("Médinoise","مدنية","Medinan")) + " · " + amount(surah.count, "versets", "آية", "verses") + " · p. ${surah.firstPage}"
                            else "${v.ref} · p. ${v.page}",
                            color = colors.onSurfaceVariant,
                            style = fonts.bodySmall
                        )
                    }
                    Box(Modifier.width(120.dp)) { QuranText(surah.name, 22, riwaya = riwaya) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Reading(
    vm:PreferencesModel,
    p:Preferences,
    first:Int,
    go:(String)->Unit,
    initialPageOverride:Int = 0,
    onBack:(()->Unit)? = null
) {
    val book = vm.book
    val riwaya = p.riwaya()
    val all by produceState<List<Verse>>(emptyList(), riwaya) {
        value = withContext(Dispatchers.IO) { book.surahs(riwaya); book.versesAll(riwaya) }
    }
    if(all.isEmpty()) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    val surahList = remember(riwaya) { book.surahs(riwaya) }
    val safeFirst = first.coerceIn(1, all.size)
    val startPage = if(initialPageOverride in 1..604) initialPageOverride else all[safeFirst - 1].page.coerceIn(1, 604)

    val ctx = LocalContext.current
    val window = (ctx as Activity).window
    DisposableEffect(p.value("awake", "true")) {
        if(p.value("awake", "true") == "true") window.addFlags(128)
        onDispose { window.clearFlags(128) }
    }

    val playback by Audio.state.collectAsState()
    val bookmarks by remember { vm.db.quranUser().bookmarks() }.collectAsState(emptyList())
    val bookmarkedMap = remember(bookmarks) { bookmarks.associateBy { it.verseId } }
    val scope = rememberCoroutineScope()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = safeFirst - 1)
    var menuVerses by remember { mutableStateOf<List<Verse>>(emptyList()) }
    var selectedMenuVerse by remember { mutableStateOf<Verse?>(null) }
    var tafsirVerse by remember { mutableStateOf<Verse?>(null) }

    val theme = p.value("paper", "sepia")
    val size = p.value("size", "28").toInt()
    val mushafPages = p.isMushafMode()

    val isNightPaper = theme == "night" || (theme == "auto" && colors.background.luminance() < 0.5f)
    val palette = when(theme) {
        "light" -> Day.copy(background = Color(0xfffdfbf5), surface = Color(0xffffffff))
        "sepia" -> Day.copy(background = Color(0xfff5e9cc), surface = Color(0xfffdf6e3), onSurface = Color(0xff231b0e), onBackground = Color(0xff231b0e), onSurfaceVariant = Color(0xff5b4a2e))
        "night" -> Night.copy(background = Color(0xff0b1c1d), surface = Color(0xff102627))
        else -> colors
    }
    val frameGold = if(isNightPaper) Color(0xff9d824b) else Color(0xffbe9858)
    val quranFont = quranFontFamily(riwaya)

    MaterialTheme(colorScheme = palette) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                val current by remember(all) { derivedStateOf { all[state.firstVisibleItemIndex.coerceIn(0, all.lastIndex)] } }
                val pager = rememberPagerState(initialPage = startPage - 1) { 604 }
                val curPageNum = pager.currentPage + 1
                val pageVerse = remember(curPageNum, all) {
                    all.firstOrNull { it.page == curPageNum } ?: all.lastOrNull { it.page <= curPageNum } ?: all.first()
                }
                val visible = if(mushafPages) pageVerse else current

                LaunchedEffect(playback.id, riwaya) {
                    if(playback.id in 1..all.size) {
                        val target = all[playback.id - 1]
                        if(mushafPages) pager.scrollToPage((target.page - 1).coerceIn(0, 603))
                        else state.scrollToItem((playback.id - 1).coerceIn(0, all.lastIndex))
                    }
                }
                LaunchedEffect(visible.id, curPageNum) {
                    vm.db.quranUser().savePosition(ReadingPosition(1, visible.id, System.currentTimeMillis()))
                    vm.db.quranUser().saveReadingLog(ReadingLog(LocalDate.now().toString(), if(mushafPages) curPageNum else visible.page))
                }

                // Compact Mushaf header bar (leaves maximum height for the 15-line printed page!)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if(onBack != null) {
                        IconButton(onBack) {
                            Icon(
                                if(Language.current == "ar") Icons.Outlined.ArrowForward else Icons.Outlined.ArrowBack,
                                tr("Retour","رجوع","Back")
                            )
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                surahList[(visible.s - 1).coerceIn(0, surahList.lastIndex)].name,
                                style = TextStyle(fontFamily = quranFont, fontSize = 18.sp, color = colors.onBackground),
                                maxLines = 1
                            )
                            Surface(
                                onClick = {
                                    val nextR = if(riwaya == "warsh") "hafs" else "warsh"
                                    vm.update(mapOf("riwaya" to nextR, "voice" to if(nextR == "warsh") "0" else "3"))
                                },
                                shape = CircleShape,
                                color = colors.secondaryContainer
                            ) {
                                Text(
                                    if(riwaya == "warsh") "ورش" else "حفص",
                                    Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = fonts.labelSmall,
                                    color = colors.onSecondaryContainer
                                )
                            }
                        }
                        Text(
                            "${tr("Juz","الجزء","Juz")} ${visible.juz} · ${tr("Hizb","الحزب","Hizb")} ${visible.hizb} · ${tr("p.","ص","p.")} ${if(mushafPages) curPageNum else visible.page}",
                            style = fonts.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    IconButton({ go("audio") }) { Icon(Icons.Outlined.Headphones, tr("Écoute","الاستماع","Listening")) }
                    IconButton({ go("readerSettings") }) { Icon(Icons.Outlined.Tune, tr("Lecture","القراءة","Reading")) }
                    IconButton({ go("marks") }) { Icon(Icons.Outlined.Bookmarks, tr("Marque-pages","العلامات","Bookmarks")) }
                }

                if(mushafPages) {
                    // Authentic RTL Mushaf 604-page HorizontalPager (swipe left-to-right turns page 1 -> 2 -> 3)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            beyondViewportPageCount = 1
                        ) { pageIdx ->
                            val pageNum = pageIdx + 1
                            val lines by produceState<List<MushafLine>>(emptyList(), riwaya, pageNum) {
                                value = withContext(Dispatchers.IO) { book.pageLines(riwaya, pageNum) }
                            }
                            val pageVerses = remember(pageNum, all) {
                                all.filter { it.page == pageNum }.ifEmpty {
                                    listOfNotNull(all.lastOrNull { it.page <= pageNum })
                                }
                            }
                            MushafPageView(
                                pageNum = pageNum,
                                lines = lines,
                                quranFont = quranFont,
                                frameGold = frameGold,
                                activeVerseId = playback.id,
                                bookmarkedIds = bookmarkedMap.keys,
                                onLineClick = { line ->
                                    // Pick verses appearing on or starting from this line
                                    val onLine = findVersesOnLine(line, all)
                                    val choices = if(onLine.isNotEmpty()) onLine else pageVerses
                                    menuVerses = choices
                                    selectedMenuVerse = choices.firstOrNull()
                                }
                            )
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), state, contentPadding = PaddingValues(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(all, key = { it.id }) { v ->
                            Column {
                                if(v.n == 1) Ornament(surahList[v.s - 1].name)
                                Panel(Modifier.combinedClickable(onClick = {}, onLongClick = { menuVerses = listOf(v); selectedMenuVerse = v })) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Pill(v.ref)
                                        if(v.sajda) Pill(tr("Sajda","سجدة","Sajda"), true)
                                        Spacer(Modifier.weight(1f))
                                        if(bookmarkedMap.containsKey(v.id)) Icon(Icons.Outlined.Bookmark, null, tint = Color(listOf(0xff117665, 0xffb96527, 0xff4960bc)[(bookmarkedMap[v.id]?.color ?: 0).coerceIn(0, 2)]))
                                        IconButton({ menuVerses = listOf(v); selectedMenuVerse = v }) { Icon(Icons.Outlined.MoreHoriz, tr("Options","خيارات","Options")) }
                                    }
                                    if(playback.id == v.id) Surface(color = colors.primaryContainer) { QuranText(v.text, size, riwaya = riwaya) }
                                    else QuranText(v.text, size, riwaya = riwaya)
                                }
                            }
                        }
                    }
                }
                PlayerControls(vm, p, go, true)
            }
        }
    }

    // Verse action menu (works seamlessly from both Mushaf line tap and verse-by-verse long press!)
    selectedMenuVerse?.let { v ->
        val existing = bookmarkedMap[v.id]
        Dialog(onDismissRequest = { selectedMenuVerse = null; menuVerses = emptyList() }) {
            Panel {
                if(menuVerses.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        menuVerses.forEach { cand ->
                            FilterChip(cand.id == v.id, { selectedMenuVerse = cand }, { Text(cand.ref) })
                        }
                    }
                }
                Text("${surahList[(v.s - 1).coerceIn(0, surahList.lastIndex)].latin} · ${v.ref} · p. ${v.page}", style = fonts.titleMedium)
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    listOf(0xff117665, 0xffb96527, 0xff4960bc).forEachIndexed { i, c ->
                        IconButton({ scope.launch { vm.db.quranUser().saveBookmark(Bookmark(v.id, i, LocalDate.now().toString())) }; selectedMenuVerse = null }) {
                            Icon(Icons.Outlined.Bookmark, tr("Marquer","حفظ","Bookmark") + " " + (i + 1), tint = Color(c))
                        }
                    }
                }
                if(existing != null) Action(tr("Retirer le marque-page","إزالة العلامة","Remove bookmark"), soft = true) {
                    scope.launch { vm.db.quranUser().removeBookmark(v.id) }; selectedMenuVerse = null
                }
                Item(Icons.Outlined.Headphones, tr("Écouter à partir d’ici","استمع من هنا","Play from here"), click = {
                    Audio.command(ctx, "play", v.id, p.voice(), riwaya = riwaya); selectedMenuVerse = null
                })
                Item(Icons.Outlined.Repeat, tr("Répéter","تكرار","Repeat"), click = { selectedMenuVerse = null; go("repeat${v.id}") })
                Item(Icons.Outlined.Psychology, tr("Mémoriser (Hifz)","إضافة للحفظ","Add to Hifz"), click = {
                    scope.launch { vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, LocalDate.now().toString())) }
                    selectedMenuVerse = null; go("hifz")
                })
                Item(Icons.Outlined.AutoStories, tr("Tafsir (Al-Muyassar)","التفسير الميسر","Tafsir (Al-Muyassar)"), click = { tafsirVerse = v; selectedMenuVerse = null })
                Item(Icons.Outlined.ContentCopy, tr("Copier","نسخ","Copy"), click = {
                    val credit = if(riwaya == "warsh") "KFGQPC Warsh V30 · qurancomplex.gov.sa" else "Tanzil Project · https://tanzil.net"
                    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(v.ref, v.text + "\n" + v.ref + " · " + credit))
                    selectedMenuVerse = null
                })
                Item(Icons.Outlined.Share, tr("Partager une image","مشاركة صورة","Share image"), click = { shareVerse(ctx, v, riwaya); selectedMenuVerse = null })
            }
        }
    }

    tafsirVerse?.let { v ->
        val tafsirText by produceState<String?>(null, v.s, v.n) {
            value = withContext(Dispatchers.IO) { vm.book.tafsirFor(v.s, v.n) }
        }
        Dialog(onDismissRequest = { tafsirVerse = null }) {
            Panel {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Pill("${surahList[(v.s - 1).coerceIn(0, surahList.lastIndex)].name} · ${v.ref}")
                        Spacer(Modifier.weight(1f))
                        TextButton({ tafsirVerse = null }) { Text(tr("Fermer","إغلاق","Close")) }
                    }
                    QuranText(v.text, 22, riwaya = riwaya)
                    HorizontalDivider()
                    Text(
                        tafsirText ?: tr("Chargement…","جارٍ التحميل…","Loading…"),
                        Modifier.fillMaxWidth(),
                        style = fonts.bodyLarge.copy(textDirection = TextDirection.Rtl, lineHeight = 30.sp),
                        textAlign = TextAlign.Right
                    )
                    Text(
                        "التفسير الميسر · مجمع الملك فهد (quranenc.com)",
                        Modifier.fillMaxWidth(),
                        style = fonts.labelSmall.copy(textDirection = TextDirection.Rtl),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Right
                    )
                }
            }
        }
    }
}

private val arDigitMap = mapOf('٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4', '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9')
private val ayahEndRegex = Regex("\u06dd([٠-٩]+)")

private fun findVersesOnLine(line:MushafLine, all:List<Verse>):List<Verse> {
    val nums = ayahEndRegex.findAll(line.text).mapNotNull { m ->
        m.groupValues[1].map { arDigitMap[it] ?: it }.joinToString("").toIntOrNull()
    }.toList()
    val found = nums.mapNotNull { n -> all.firstOrNull { it.s == line.surah && it.n == n } }.toMutableList()
    val first = all.getOrNull(line.firstVerseId - 1)
    if(first != null && found.none { it.id == first.id }) found.add(0, first)
    return found.distinctBy { it.id }
}

@Composable
private fun MushafPageView(
    pageNum: Int,
    lines: List<MushafLine>,
    quranFont: FontFamily,
    frameGold: Color,
    activeVerseId: Int,
    bookmarkedIds: Set<Int>,
    onLineClick: (MushafLine) -> Unit
) {
    val isOpeningSpread = pageNum <= 2
    val isEven = pageNum % 2 == 0
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val ink = colors.onSurface

    // Outer double golden Mushaf frame + subtle spine accent
    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .border(1.5.dp, frameGold, RoundedCornerShape(10.dp))
            .padding(3.dp)
            .border(0.8.dp, frameGold.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
            .background(colors.surface, RoundedCornerShape(7.dp))
    ) {
        if(lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            return@Box
        }

        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(100f)
                val maxHeightDp = maxHeight
                val lineCount = lines.size.coerceAtLeast(1)
                val idealBaseSp = if(isOpeningSpread) {
                    (maxWidth.value / 13.5f).coerceIn(22f, 30f)
                } else {
                    minOf(maxWidth.value / 15.2f, maxHeightDp.value / (lineCount * 1.65f)).coerceIn(16f, 25f)
                }

                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = if(isOpeningSpread) Arrangement.spacedBy(10.dp, Alignment.CenterVertically) else Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    lines.forEach { line ->
                        when(line.kind) {
                            "header" -> {
                                Surface(
                                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.2.dp, frameGold),
                                    color = colors.secondaryContainer.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        "✧   ${line.text}   ✧",
                                        Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 10.dp),
                                        style = TextStyle(
                                            fontFamily = quranFont,
                                            fontSize = (idealBaseSp * 0.95f).sp,
                                            color = colors.onSecondaryContainer,
                                            textDirection = TextDirection.Rtl,
                                            textAlign = TextAlign.Center
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            "basmala" -> {
                                Text(
                                    line.text,
                                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    style = TextStyle(
                                        fontFamily = quranFont,
                                        fontSize = (idealBaseSp * 0.96f).sp,
                                        color = ink,
                                        textDirection = TextDirection.Rtl,
                                        textAlign = TextAlign.Center
                                    ),
                                    maxLines = 1
                                )
                            }
                            else -> {
                                // Measure exact width with TextMeasurer so EVERY Mushaf line fits cleanly on 1 line with zero wrapping!
                                val fittedSp = remember(line.text, maxWidthPx, idealBaseSp, quranFont) {
                                    val measured = textMeasurer.measure(
                                        text = AnnotatedString(line.text),
                                        style = TextStyle(fontFamily = quranFont, fontSize = idealBaseSp.sp, textDirection = TextDirection.Rtl),
                                        maxLines = 1,
                                        softWrap = false
                                    ).size.width.toFloat()
                                    if(measured > maxWidthPx * 0.97f && measured > 0f) {
                                        (idealBaseSp * (maxWidthPx * 0.96f / measured)).coerceAtLeast(12.5f)
                                    } else {
                                        idealBaseSp
                                    }
                                }
                                val isPlayingLine = activeVerseId > 0 && activeVerseId == line.firstVerseId
                                val hasBookmark = line.firstVerseId in bookmarkedIds
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .then(if(!isOpeningSpread) Modifier.weight(1f) else Modifier)
                                        .background(
                                            when {
                                                isPlayingLine -> colors.primaryContainer.copy(alpha = 0.65f)
                                                hasBookmark -> colors.secondaryContainer.copy(alpha = 0.35f)
                                                else -> Color.Transparent
                                            },
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onLineClick(line) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        line.text,
                                        Modifier.fillMaxWidth(),
                                        style = TextStyle(
                                            fontFamily = quranFont,
                                            fontSize = fittedSp.sp,
                                            lineHeight = (fittedSp * 1.48f).sp,
                                            color = ink,
                                            textDirection = TextDirection.Rtl,
                                            textAlign = TextAlign.Center
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mushaf page number footer
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if(isEven) "◀" else "", style = fonts.labelSmall, color = frameGold)
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(0.8.dp, frameGold),
                    color = colors.background
                ) {
                    Text(
                        "${toArabicDigits(pageNum)} · $pageNum",
                        Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        style = fonts.labelSmall,
                        color = colors.onBackground
                    )
                }
                Text(if(!isEven) "▶" else "", style = fonts.labelSmall, color = frameGold)
            }
        }
    }
}

private fun shareVerse(ctx:Context, v:Verse, riwaya:String) {
    val fontRes = if(riwaya == "warsh") R.font.warsh else R.font.hafs
    val credit = if(riwaya == "warsh") "KFGQPC Warsh V30 · qurancomplex.gov.sa" else "Tanzil Project · https://tanzil.net"
    val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ctx.resources.getFont(fontRes); textSize = 60f; color = 0xff153934.toInt()
    }
    val layout = android.text.StaticLayout.Builder.obtain(v.text, 0, v.text.length, paint, 940)
        .setTextDirection(android.text.TextDirectionHeuristics.RTL).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setLineSpacing(24f, 1f).build()
    val bmp = android.graphics.Bitmap.createBitmap(1080, layout.height + 260, android.graphics.Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(bmp).apply {
        drawColor(0xfff9f8f2.toInt()); translate(70f, 85f); layout.draw(this)
        drawText("${v.ref}   ·   $credit", 0f, layout.height + 90f, android.graphics.Paint(1).apply { textSize = 28f; color = 0xff056859.toInt() })
    }
    val file = java.io.File(java.io.File(ctx.cacheDir, "share").apply { mkdirs() }, "verse.png")
    file.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "com.tsouli.salat.files", file)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
}
