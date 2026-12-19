package com.tsouli.salat.feature

import android.app.Activity
import android.content.*
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.*
import com.tsouli.salat.R
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import java.time.*
import kotlinx.coroutines.*

@Composable fun quranFontFamily(riwaya: String): FontFamily =
    remember(riwaya) { FontFamily(Font(if (riwaya == "warsh") R.font.warsh else R.font.hafs)) }

@Composable fun QuranText(text: String, size: Int = 27, highlight: String = "", riwaya: String = "warsh") {
    val family = quranFontFamily(riwaya)
    val pattern = plain(highlight)
    val annotated = buildAnnotatedString {
        append(text)
        if (pattern.isNotBlank()) Regex("\\S+").findAll(text).forEach {
            if (plain(it.value).startsWith(pattern)) {
                addStyle(SpanStyle(background = extras.warmBg, color = extras.warmFg), it.range.first, it.range.last + 1)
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

@Composable fun Source(riwaya: String = "warsh") {
    val ctx = LocalContext.current
    val (label, url) = if (riwaya == "warsh") {
        "مجمع الملك فهد · رواية ورش 3.0 · qurancomplex.gov.sa" to "https://qurancomplex.gov.sa/fonts/warsh"
    } else {
        "مشروع تنزيل · حفص 3.0 · tanzil.net" to "https://tanzil.net/"
    }
    TextButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
        Text(label, style = fonts.bodySmall)
    }
}

@Composable fun Index(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val book = vm.book
    val ctx = LocalContext.current
    val riwaya = p.riwaya()
    val loaded by produceState(false, riwaya) {
        withContext(Dispatchers.IO) { book.surahs(riwaya); book.versesAll(riwaya) }
        value = true
    }
    if (!loaded) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    val surahList = remember(riwaya) { book.surahs(riwaya) }
    val allVerses = remember(riwaya) { book.versesAll(riwaya) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val last = (pos?.verseId ?: p.value("verse", "1").toInt()).coerceIn(1, allVerses.size)
    val verse = allVerses[last - 1]
    val names = listOf("السور", "الأجزاء", "الأحزاب", "الأرباع", "الصفحات")
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val heads = remember(tab, query, riwaya) {
        if (tab == 0) surahList.filter { it.latin.contains(query, true) || plain(it.name).contains(plain(query)) || it.id.toString() == query }
            .map { allVerses[(it.start - 1).coerceIn(0, allVerses.lastIndex)] }
        else allVerses.distinctBy { when (tab) { 1 -> it.juz; 2 -> it.hizb; 3 -> it.quarter; else -> it.page } }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Hero(Sky.ASR) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("متابعة المصحف", style = fonts.labelMedium)
                    Pill(if (riwaya == "warsh") "ورش" else "حفص", true)
                }
                Text(surahList[verse.s - 1].name, style = fonts.headlineMedium)
                Text("صفحة ${verse.page} · ${verse.ref}", style = fonts.bodySmall.tnum())
                Spacer(Modifier.height(4.dp))
                Surface(
                    onClick = { go("page${verse.page}") },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, null, Modifier.size(16.dp), tint = Color.White)
                        Text("فتح المصحف", style = fonts.labelMedium, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SegmentedBar(
                labels = listOf("ورش عن نافع", "حفص عن عاصم"),
                selectedIndex = if (riwaya == "warsh") 0 else 1,
                onSelect = { idx ->
                    val r = if (idx == 0) "warsh" else "hafs"
                    if (r != riwaya && Audio.state.value.id != 0) Audio.command(ctx, "close", riwaya = r)
                    vm.update(mapOf("riwaya" to r, "voice" to if (r == "warsh") "0" else "3"))
                }
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("search", "goto", "checkpoints", "groups", "marks", "khatm", "hifz", "readerSettings").forEachIndexed { i, k ->
                    IconButton({ go(k) }) {
                        Icon(
                            listOf(Icons.Outlined.Search, Icons.Outlined.MyLocation, Icons.Outlined.Flag, Icons.Outlined.Category, Icons.Outlined.Bookmark, Icons.Outlined.CalendarToday, Icons.Outlined.Psychology, Icons.Outlined.Tune)[i],
                            listOf("بحث", "انتقال إلى", "نقاط المتابعة", "مجموعات السور", "العلامات", "الختمة", "الحفظ", "إعدادات القراءة")[i]
                        )
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                names.forEachIndexed { i, label -> FilterChip(i == tab, { tab = i; query = "" }, { Text(label) }) }
            }
            if (tab == 0) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("اسم السورة أو رقمها") }, singleLine = true)
            Source(riwaya)
        }
        itemsIndexed(heads) { i, v ->
            val surah = surahList[v.s - 1]
            val targetRoute = if (tab == 4) "page${v.page}" else if (tab == 0) "read${surah.start}" else "read${v.id}"
            Surface(
                onClick = { go(targetRoute) },
                shape = MaterialTheme.shapes.large,
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
            ) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill((if (tab == 0) surah.id else i + 1).toString())
                    Column(Modifier.weight(1f)) {
                        Text(if (tab == 0) surah.name else "${names[tab]} ${i + 1}", style = fonts.titleMedium, color = colors.onSurface)
                        Text(
                            if (tab == 0) (if (surah.meccan) "مكية" else "مدنية") + " · " + amount(surah.count, "آية") + " · ص ${surah.firstPage}"
                            else "${surah.name} · ${v.ref} · ص ${v.page}",
                            color = colors.onSurfaceVariant,
                            style = fonts.bodySmall.tnum()
                        )
                    }
                    if (tab == 0) Pill("ص ${surah.firstPage}", true)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Reading(
    vm: PreferencesModel,
    p: Preferences,
    first: Int,
    go: (String) -> Unit,
    initialPageOverride: Int = 0,
    onBack: (() -> Unit)? = null
) {
    val book = vm.book
    val riwaya = p.riwaya()
    val all by produceState<List<Verse>>(emptyList(), riwaya) {
        value = withContext(Dispatchers.IO) { book.surahs(riwaya); book.versesAll(riwaya) }
    }
    if (all.isEmpty()) { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }; return }
    val surahList = remember(riwaya) { book.surahs(riwaya) }
    val verseIdBySN = remember(riwaya) { book.verseIdMap(riwaya) }
    val safeFirst = first.coerceIn(1, all.size)
    val startPage = if (initialPageOverride in 1..604) initialPageOverride else all[safeFirst - 1].page.coerceIn(1, 604)

    val ctx = LocalContext.current
    val window = (ctx as Activity).window
    DisposableEffect(p.value("awake", "true")) {
        if (p.value("awake", "true") == "true") window.addFlags(128)
        onDispose { window.clearFlags(128) }
    }

    val playback by Audio.state.collectAsState()
    val activeIds = if (playback.id != 0 && playback.riwaya == riwaya) playback.activeIds else emptySet()
    val bookmarks by remember { vm.db.quranUser().bookmarks() }.collectAsState(emptyList())
    val bookmarkedMap = remember(bookmarks) { bookmarks.associateBy { it.verseId } }
    val scope = rememberCoroutineScope()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = safeFirst - 1)
    var menuVerses by remember { mutableStateOf<List<Verse>>(emptyList()) }
    var selectedMenuVerse by remember { mutableStateOf<Verse?>(null) }
    var tafsirVerse by remember { mutableStateOf<Verse?>(null) }
    var checkpointVerse by remember { mutableStateOf<Verse?>(null) }
    var showSurahPicker by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var autoScroll by remember { mutableStateOf(false) }
    var lastSeen by remember { mutableIntStateOf(safeFirst) }
    DisposableEffect(Unit) { onDispose { vm.pushHistory(p, lastSeen) } }
    // Start in serene full-screen mode; audio player stays hidden until user taps Audio or plays.
    var chromeVisible by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    // Track which playback verse we last auto-followed so paused audio NEVER hijacks Surah/Page navigation!
    var lastFollowedId by remember { mutableIntStateOf(if (playback.playing) 0 else playback.id) }
    // When opening a specific Surah/verse mid-page (e.g. Al-Kahf on p.293 or An-Nas on p.604), keep focus on it until the user turns the page.
    var focusedVerseId by remember(safeFirst, initialPageOverride) { mutableIntStateOf(if (initialPageOverride == 0) safeFirst else 0) }

    val theme = p.value("paper", "sepia")
    val size = p.value("size", "28").toInt()
    val mushafPages = p.isMushafMode()
    val westernDigits = p.useWesternDigits()

    val isNightPaper = theme == "night" || theme == "oled" || (theme == "auto" && colors.background.luminance() < 0.5f)
    val palette = when (theme) {
        "light" -> Day.copy(background = Color(0xfffdfbf5), surface = Color(0xffffffff))
        "sepia" -> Day.copy(background = Color(0xfff3e7c9), surface = Color(0xfffdf7e7), onSurface = Color(0xff221a0e), onBackground = Color(0xff221a0e), onSurfaceVariant = Color(0xff5b4a2e))
        "night" -> Night.copy(background = Color(0xff091617), surface = Color(0xff0f2223))
        "oled" -> OledNight.copy(background = Color(0xff000000), surface = Color(0xff060b0b))
        else -> colors
    }
    val frameGold = if (isNightPaper) Color(0xff9e824d) else Color(0xffbe9858)
    val quranFont = quranFontFamily(riwaya)

    MaterialTheme(colorScheme = palette) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            val current by remember(all) { derivedStateOf { all[state.firstVisibleItemIndex.coerceIn(0, all.lastIndex)] } }
            val pager = rememberPagerState(initialPage = startPage - 1) { 604 }
            val curPageNum = pager.currentPage + 1
            val pageVerse = remember(curPageNum, all) {
                all.firstOrNull { it.page == curPageNum } ?: all.lastOrNull { it.page <= curPageNum } ?: all.first()
            }
            val focusedVerse = if (focusedVerseId in 1..all.size) all[focusedVerseId - 1].takeIf { it.page == curPageNum } else null
            val visible = if (mushafPages) (focusedVerse ?: pageVerse) else current
            LaunchedEffect(curPageNum) {
                if (focusedVerseId in 1..all.size && all[focusedVerseId - 1].page != curPageNum) {
                    focusedVerseId = 0
                }
            }

            LaunchedEffect(playback.id, playback.playing, playback.riwaya, riwaya) {
                if (playback.playing && playback.id in 1..all.size && playback.riwaya == riwaya && playback.id != lastFollowedId) {
                    lastFollowedId = playback.id
                    val target = all[playback.id - 1]
                    if (mushafPages) {
                        val targetPageIdx = (target.page - 1).coerceIn(0, 603)
                        if (pager.currentPage != targetPageIdx) pager.animateScrollToPage(targetPageIdx)
                    } else {
                        state.animateScrollToItem((playback.id - 1).coerceIn(0, all.lastIndex))
                    }
                } else if (!playback.playing) {
                    lastFollowedId = playback.id
                }
            }
            LaunchedEffect(autoScroll) {
                while (autoScroll && !mushafPages) {
                    state.scrollBy((p.value("scrollSpeed", "2").toFloatOrNull() ?: 2f))
                    kotlinx.coroutines.delay(16)
                }
            }
            LaunchedEffect(visible.id, curPageNum) {
                lastSeen = visible.id
                vm.db.quranUser().savePosition(ReadingPosition(1, visible.id, System.currentTimeMillis()))
                vm.db.quranUser().saveReadingLog(ReadingLog(LocalDate.now().toString(), if (mushafPages) curPageNum else visible.page))
            }

            val topOverlay: @Composable () -> Unit = {
                Surface(
                    Modifier.fillMaxWidth(),
                    color = colors.background.copy(alpha = 0.94f),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onBack != null) {
                            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "رجوع") }
                        }
                        Row(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showSurahPicker = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        surahList[(visible.s - 1).coerceIn(0, surahList.lastIndex)].name,
                                        style = fonts.titleMedium,
                                        color = colors.onBackground,
                                        maxLines = 1
                                    )
                                    Icon(Icons.Outlined.KeyboardArrowDown, "اختيار السورة", Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                                }
                                Text(
                                    "الجزء ${formatMushafNumber(visible.juz, westernDigits)} · الحزب ${formatMushafNumber(visible.hizb, westernDigits)} · ص ${formatMushafNumber(if (mushafPages) curPageNum else visible.page, westernDigits)}",
                                    style = fonts.labelSmall.tnum(),
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        if (!mushafPages) IconButton({ autoScroll = !autoScroll }) {
                            Icon(if (autoScroll) Icons.Outlined.PauseCircle else Icons.Outlined.SlowMotionVideo, "تمرير تلقائي", tint = if (autoScroll) colors.primary else LocalContentColor.current)
                        }
                        val audioActive = playback.playing && playback.riwaya == riwaya
                        IconButton({ showPlayer = !showPlayer }) {
                            Icon(
                                Icons.Outlined.Headphones,
                                "مشغّل التلاوة",
                                tint = if (showPlayer || audioActive) colors.primary else colors.onBackground
                            )
                        }
                        IconButton({ showQuickSettings = true }) {
                            Icon(Icons.Outlined.Tune, "إعدادات المصحف")
                        }
                    }
                }
            }

            if (mushafPages) {
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                        beyondViewportPageCount = 1
                    ) { pageIdx ->
                        val pageNum = pageIdx + 1
                        val lines by produceState<List<MushafLine>>(emptyList(), riwaya, pageNum) {
                            value = withContext(Dispatchers.IO) { book.pageLines(riwaya, pageNum) }
                        }
                        val pVerse = remember(pageNum, all) {
                            all.firstOrNull { it.page == pageNum } ?: all.lastOrNull { it.page <= pageNum } ?: all.first()
                        }
                        val pageVerses = remember(pageNum, all) {
                            all.filter { it.page == pageNum }.ifEmpty { listOf(pVerse) }
                        }
                        val pSurahName = surahList[(pVerse.s - 1).coerceIn(0, surahList.lastIndex)].name
                        val isBookmarkedPage = bookmarkedMap.containsKey(pVerse.id)
                        MushafPageView(
                            pageNum = pageNum,
                            juz = pVerse.juz,
                            hizb = pVerse.hizb,
                            surahName = pSurahName,
                            riwaya = riwaya,
                            westernDigits = westernDigits,
                            lines = lines,
                            verseIdBySN = verseIdBySN,
                            maxVerseId = all.size,
                            quranFont = quranFont,
                            frameGold = frameGold,
                            isDarkPaper = isNightPaper,
                            activeVerseIds = activeIds,
                            bookmarkedIds = bookmarkedMap.keys,
                            ribbonMarked = isBookmarkedPage,
                            onToggleRibbon = {
                                scope.launch {
                                    if (isBookmarkedPage) vm.db.quranUser().removeBookmark(pVerse.id)
                                    else vm.db.quranUser().saveBookmark(Bookmark(pVerse.id, 0, LocalDate.now().toString()))
                                }
                            },
                            onToggleChrome = { chromeVisible = !chromeVisible },
                            onLineLongPress = { lineSpans, tappedVerseId ->
                                val onLine = lineSpans.mapNotNull { all.getOrNull(it.verseId - 1) }.distinctBy { it.id }
                                val choices = if (onLine.isNotEmpty()) onLine else pageVerses
                                menuVerses = choices
                                selectedMenuVerse = choices.firstOrNull { it.id == tappedVerseId } ?: choices.firstOrNull()
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = chromeVisible,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut()
                    ) { topOverlay() }

                    AnimatedVisibility(
                        visible = chromeVisible,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        Surface(
                            Modifier.fillMaxWidth(),
                            color = colors.background.copy(alpha = 0.95f),
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("ص ${formatMushafNumber(curPageNum, westernDigits)}", style = fonts.labelSmall.tnum(), color = colors.onBackground)
                                    Slider(
                                        value = curPageNum.toFloat(),
                                        onValueChange = { v ->
                                            val targetPg = v.toInt().coerceIn(1, 604)
                                            scope.launch { pager.scrollToPage(targetPg - 1) }
                                        },
                                        valueRange = 1f..604f,
                                        modifier = Modifier.weight(1f).height(26.dp),
                                        colors = SliderDefaults.colors(inactiveTrackColor = frameGold.copy(alpha = 0.25f))
                                    )
                                    Text(formatMushafNumber(604, westernDigits), style = fonts.labelSmall.tnum(), color = colors.onSurfaceVariant)
                                }
                                AnimatedVisibility(visible = showPlayer) {
                                    ReaderPlayer(vm, p, go, visible.id)
                                }
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    topOverlay()
                    LazyColumn(Modifier.weight(1f), state, contentPadding = PaddingValues(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(all, key = { it.id }) { v ->
                            Column {
                                if (v.n == 1) Ornament(surahList[v.s - 1].name)
                                Panel(Modifier.combinedClickable(onClick = {}, onLongClick = { menuVerses = listOf(v); selectedMenuVerse = v })) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Pill(v.ref)
                                        if (v.sajda) Pill("سجدة", true)
                                        Spacer(Modifier.weight(1f))
                                        if (bookmarkedMap.containsKey(v.id)) Icon(Icons.Outlined.Bookmark, null, tint = Color(listOf(0xff117665, 0xffb96527, 0xff4960bc)[(bookmarkedMap[v.id]?.color ?: 0).coerceIn(0, 2)]))
                                        IconButton({ menuVerses = listOf(v); selectedMenuVerse = v }) { Icon(Icons.Outlined.MoreHoriz, "خيارات") }
                                    }
                                    if (v.id in activeIds) Surface(color = colors.primaryContainer, shape = RoundedCornerShape(10.dp)) { QuranText(v.text, size, riwaya = riwaya) }
                                    else QuranText(v.text, size, riwaya = riwaya)
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = showPlayer) {
                        ReaderPlayer(vm, p, go, visible.id)
                    }
                }
            }

            if (showQuickSettings) {
                Dialog(onDismissRequest = { showQuickSettings = false }) {
                    Panel {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("أدوات وإعدادات المصحف", Modifier.weight(1f), style = fonts.titleMedium)
                                InfoButton(
                                    "تصفح المصحف",
                                    "لمسة واحدة في أي مكان بالصفحة لإظهار أو إخفاء الشريط. ضغطة مطوّلة على أي آية لعرض التفسير الميسر، الاستماع من الآية، العلامات، أو المشاركة."
                                )
                                IconButton({ showQuickSettings = false }, Modifier.size(34.dp)) { Icon(Icons.Outlined.Close, "إغلاق") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    Triple("search", Icons.Outlined.Search, "بحث"),
                                    Triple("goto", Icons.Outlined.MyLocation, "انتقال"),
                                    Triple("marks", Icons.Outlined.Bookmarks, "العلامات"),
                                    Triple("checkpoints", Icons.Outlined.Flag, "متابعة")
                                ).forEach { (route, icon, lbl) ->
                                    Surface(
                                        onClick = { showQuickSettings = false; go(route) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.primaryContainer.copy(alpha = 0.55f)
                                    ) {
                                        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(icon, null, Modifier.size(18.dp), tint = colors.onPrimaryContainer)
                                            Text(lbl, style = fonts.labelSmall, color = colors.onPrimaryContainer, maxLines = 1)
                                        }
                                    }
                                }
                            }
                            HorizontalDivider()
                            Text("الرواية", style = fonts.labelMedium, color = colors.onSurfaceVariant)
                            SegmentedBar(
                                labels = listOf("ورش عن نافع", "حفص عن عاصم"),
                                selectedIndex = if (riwaya == "warsh") 0 else 1,
                                onSelect = { idx ->
                                    val nextR = if (idx == 0) "warsh" else "hafs"
                                    if (nextR != riwaya && Audio.state.value.id != 0) Audio.command(ctx, "close", riwaya = nextR)
                                    vm.update(mapOf("riwaya" to nextR, "voice" to if (nextR == "warsh") "0" else "3"))
                                }
                            )
                            Text("نوع الأرقام", style = fonts.labelMedium, color = colors.onSurfaceVariant)
                            SegmentedBar(
                                labels = listOf("123 (876)", "١٢٣ (٨٧٦)"),
                                selectedIndex = if (westernDigits) 0 else 1,
                                onSelect = { idx -> vm.save("numerals", if (idx == 0) "western" else "arabic") }
                            )
                            Text("لون الصفحة", style = fonts.labelMedium, color = colors.onSurfaceVariant)
                            val paperIds = listOf("light", "sepia", "night", "oled")
                            SegmentedBar(
                                labels = listOf("فاتح", "ورقي", "ليلي", "OLED"),
                                selectedIndex = paperIds.indexOf(theme).coerceAtLeast(0),
                                onSelect = { vm.save("paper", paperIds[it]) }
                            )
                            Text("طريقة العرض", style = fonts.labelMedium, color = colors.onSurfaceVariant)
                            SegmentedBar(
                                labels = listOf("المصحف", "آية بآية"),
                                selectedIndex = if (mushafPages) 0 else 1,
                                onSelect = { vm.save("pages", if (it == 0) "true" else "false") }
                            )
                            Toggle(vm, p, "awake", "إبقاء الشاشة مضاءة", default = true)
                        }
                    }
                }
            }

            if (showSurahPicker) {
                var sQuery by remember { mutableStateOf("") }
                val filteredSurahs = remember(sQuery, surahList) {
                    if (sQuery.isBlank()) surahList
                    else surahList.filter { plain(it.name).contains(plain(sQuery)) || it.id.toString() == sQuery.trim() }
                }
                Dialog(onDismissRequest = { showSurahPicker = false }) {
                    Panel(Modifier.heightIn(max = 560.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("الانتقال إلى سورة", Modifier.weight(1f), style = fonts.titleMedium)
                            TextButton({ showSurahPicker = false }) { Text("إغلاق") }
                        }
                        OutlinedTextField(sQuery, { sQuery = it }, Modifier.fillMaxWidth(), label = { Text("اسم السورة أو رقمها") }, singleLine = true)
                        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(filteredSurahs, key = { it.id }) { s ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(if (s.id == visible.s) colors.primaryContainer else Color.Transparent)
                                        .clickable {
                                            showSurahPicker = false
                                            focusedVerseId = s.start
                                            scope.launch {
                                                if (mushafPages) pager.scrollToPage((s.firstPage - 1).coerceIn(0, 603))
                                                else state.scrollToItem((s.start - 1).coerceIn(0, all.lastIndex))
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Pill(formatMushafNumber(s.id, westernDigits))
                                    Column(Modifier.weight(1f)) {
                                        Text(s.name, style = fonts.titleSmall)
                                        Text("${if (s.meccan) "مكية" else "مدنية"} · ${amount(s.count, "آية")}", style = fonts.labelSmall, color = colors.onSurfaceVariant)
                                    }
                                    Text("ص ${formatMushafNumber(s.firstPage, westernDigits)}", style = fonts.labelSmall.tnum(), color = colors.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedMenuVerse?.let { v ->
        val existing = bookmarkedMap[v.id]
        Dialog(onDismissRequest = { selectedMenuVerse = null; menuVerses = emptyList() }) {
            Panel {
                if (menuVerses.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        menuVerses.forEach { cand ->
                            FilterChip(cand.id == v.id, { selectedMenuVerse = cand }, { Text(cand.ref) })
                        }
                    }
                }
                Text("${surahList[(v.s - 1).coerceIn(0, surahList.lastIndex)].name} · ${v.ref} · ص ${v.page}", style = fonts.titleMedium)
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    listOf(0xff117665, 0xffb96527, 0xff4960bc).forEachIndexed { i, c ->
                        IconButton({ scope.launch { vm.db.quranUser().saveBookmark(Bookmark(v.id, i, LocalDate.now().toString())) }; selectedMenuVerse = null }) {
                            Icon(Icons.Outlined.Bookmark, "علامة ${i + 1}", tint = Color(c))
                        }
                    }
                }
                if (existing != null) Action("إزالة العلامة", soft = true) {
                    scope.launch { vm.db.quranUser().removeBookmark(v.id) }; selectedMenuVerse = null
                }
                Item(Icons.Outlined.Headphones, "استمع من هنا", click = {
                    Audio.command(ctx, "play", v.id, p.voice(), riwaya = riwaya)
                    showPlayer = true
                    selectedMenuVerse = null
                })
                Item(Icons.Outlined.Flag, "نقطة متابعة", click = { checkpointVerse = v; selectedMenuVerse = null })
                Item(Icons.Outlined.Repeat, "تكرار", click = { selectedMenuVerse = null; go("repeat${v.id}") })
                Item(Icons.Outlined.Psychology, "إضافة للحفظ", click = {
                    scope.launch { vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, LocalDate.now().toString())) }
                    selectedMenuVerse = null; go("hifz")
                })
                Item(Icons.Outlined.AutoStories, "التفسير الميسر", click = { tafsirVerse = v; selectedMenuVerse = null })
                Item(Icons.Outlined.ContentCopy, "نسخ", click = {
                    val credit = if (riwaya == "warsh") "مجمع الملك فهد · رواية ورش 3.0" else "مشروع تنزيل · tanzil.net"
                    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(v.ref, v.text + "\n" + v.ref + " · " + credit))
                    selectedMenuVerse = null
                })
                Item(Icons.Outlined.Share, "مشاركة صورة", click = { shareVerse(ctx, v, riwaya); selectedMenuVerse = null })
            }
        }
    }

    checkpointVerse?.let { v -> CheckpointDialog(vm, p, v) { checkpointVerse = null } }

    tafsirVerse?.let { v ->
        val tafsirText by produceState<String?>(null, v.s, v.n, riwaya) {
            value = withContext(Dispatchers.IO) { vm.book.tafsirFor(v.s, v.n, riwaya) }
        }
        Dialog(onDismissRequest = { tafsirVerse = null }) {
            Panel {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Pill("${surahList[(v.s - 1).coerceIn(0, surahList.lastIndex)].name} · ${v.ref}")
                        Spacer(Modifier.weight(1f))
                        TextButton({ tafsirVerse = null }) { Text("إغلاق") }
                    }
                    QuranText(v.text, 22, riwaya = riwaya)
                    HorizontalDivider()
                    Text(
                        tafsirText ?: "جارٍ التحميل…",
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

private val mushafAyahMarkerRegex = Regex("\u06dd([٠-٩]+)")

private fun arabicDigitsToWestern(s: String): String = buildString(s.length) {
    for (ch in s) {
        if (ch in '\u0660'..'\u0669') append(('0'.code + (ch.code - 0x0660)).toChar())
        else append(ch)
    }
}

@Composable
private fun AyahNumberMedallion(
    numberText: String,
    baseSp: Float,
    frameGold: Color,
    inkColor: Color
) {
    val digitSp = when (numberText.length) {
        1 -> (baseSp * 0.50f).coerceIn(8.5f, 13.5f)
        2 -> (baseSp * 0.44f).coerceIn(8.0f, 12.0f)
        else -> (baseSp * 0.36f).coerceIn(7.0f, 10.5f)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(1.dp)) {
            val side = size.minDimension * 0.72f
            val left = (size.width - side) / 2f
            val top = (size.height - side) / 2f
            val rectSize = androidx.compose.ui.geometry.Size(side, side)
            val corner = androidx.compose.ui.geometry.CornerRadius(side * 0.16f, side * 0.16f)
            val fillTint = frameGold.copy(alpha = 0.16f)
            val stroke = Stroke(width = (size.minDimension * 0.06f).coerceIn(1.2f, 2.2f))
            // Classic 8-point Islamic Rub el Hizb / Mushaf ayah frame (two rotated squares)
            drawRoundRect(fillTint, Offset(left, top), rectSize, corner)
            rotate(45f, center) {
                drawRoundRect(fillTint, Offset(left, top), rectSize, corner)
                drawRoundRect(frameGold, Offset(left, top), rectSize, corner, style = stroke)
            }
            drawRoundRect(frameGold, Offset(left, top), rectSize, corner, style = stroke)
        }
        Text(
            text = numberText,
            style = fonts.labelSmall.copy(
                fontSize = digitSp.sp,
                lineHeight = digitSp.sp,
                fontWeight = FontWeight.Bold,
                textDirection = TextDirection.Ltr
            ).tnum(),
            color = inkColor,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MushafPageView(
    pageNum: Int,
    juz: Int,
    hizb: Int,
    surahName: String,
    riwaya: String,
    westernDigits: Boolean,
    lines: List<MushafLine>,
    verseIdBySN: Map<Long, Int>,
    maxVerseId: Int,
    quranFont: FontFamily,
    frameGold: Color,
    isDarkPaper: Boolean,
    activeVerseIds: Set<Int>,
    bookmarkedIds: Set<Int>,
    ribbonMarked: Boolean,
    onToggleRibbon: () -> Unit,
    onToggleChrome: () -> Unit,
    onLineLongPress: (List<LineSpan>, Int?) -> Unit
) {
    val isOpeningSpread = pageNum <= 2
    val isEven = pageNum % 2 == 0
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val ink = colors.onSurface
    val activeBg = colors.primaryContainer
    val activeFg = colors.onPrimaryContainer
    val markBg = extras.warmBg.copy(alpha = 0.45f)
    val spineShadow = if (isDarkPaper) Color.Black.copy(alpha = 0.45f) else Color(0xff5b3e14).copy(alpha = 0.16f)

    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .border(1.5.dp, frameGold, RoundedCornerShape(10.dp))
            .padding(3.dp)
            .border(0.8.dp, frameGold.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
            .clip(RoundedCornerShape(7.dp))
            .background(colors.surface)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(16.dp)
                .align(if (isEven) Alignment.CenterEnd else Alignment.CenterStart)
                .background(
                    Brush.horizontalGradient(
                        if (isEven) listOf(Color.Transparent, spineShadow)
                        else listOf(spineShadow, Color.Transparent)
                    )
                )
        )

        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            return@Box
        }

        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggleChrome).padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "الجزء ${formatMushafNumber(juz, westernDigits)} · الحزب ${formatMushafNumber(hizb, westernDigits)}",
                    style = fonts.labelSmall,
                    color = frameGold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(surahName, style = fonts.labelSmall, color = frameGold)
                    IconButton(onToggleRibbon, Modifier.size(26.dp)) {
                        Icon(
                            if (ribbonMarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            "شريط العلامة",
                            Modifier.size(20.dp),
                            tint = if (ribbonMarked) frameGold else frameGold.copy(alpha = 0.55f)
                        )
                    }
                }
            }

            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(100f)
                val maxHeightDp = maxHeight
                val lineCount = lines.size.coerceAtLeast(1)
                val idealBaseSp = if (isOpeningSpread) {
                    (maxWidth.value / 13.5f).coerceIn(22f, 30f)
                } else {
                    minOf(maxWidth.value / 15.0f, maxHeightDp.value / (lineCount * 1.62f)).coerceIn(16f, 25f)
                }

                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = if (isOpeningSpread) Arrangement.spacedBy(10.dp, Alignment.CenterVertically) else Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    lines.forEach { line ->
                        when (line.kind) {
                            "header" -> {
                                Surface(
                                    Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable(onClick = onToggleChrome),
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.2.dp, frameGold),
                                    color = extras.warmBg.copy(alpha = 0.78f)
                                ) {
                                    Text(
                                        "✧   ${line.text}   ✧",
                                        Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 10.dp),
                                        style = TextStyle(
                                            fontFamily = quranFont,
                                            fontSize = (idealBaseSp * 0.95f).sp,
                                            color = extras.warmFg,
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
                                    Modifier.fillMaxWidth().clickable(onClick = onToggleChrome).padding(vertical = 2.dp),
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
                                val spans = remember(line, riwaya) {
                                    parseMushafLineSpans(line, riwaya, verseIdBySN, maxVerseId)
                                }
                                val fittedSp = remember(line.text, maxWidthPx, idealBaseSp, quranFont) {
                                    val measured = textMeasurer.measure(
                                        text = AnnotatedString(line.text),
                                        style = TextStyle(fontFamily = quranFont, fontSize = idealBaseSp.sp, textDirection = TextDirection.Rtl),
                                        maxLines = 1,
                                        softWrap = false
                                    ).size.width.toFloat()
                                    if (measured > maxWidthPx * 0.96f && measured > 0f) {
                                        (idealBaseSp * (maxWidthPx * 0.94f / measured)).coerceAtLeast(12.5f)
                                    } else {
                                        idealBaseSp
                                    }
                                }
                                val (annotated, mappedSpans, inlineMap) = remember(
                                    line.text, spans, westernDigits, fittedSp, activeVerseIds, bookmarkedIds, activeBg, activeFg, markBg, frameGold, ink
                                ) {
                                    if (!westernDigits) {
                                        val built = buildAnnotatedString {
                                            append(line.text)
                                            for (sp in spans) {
                                                when {
                                                    sp.verseId in activeVerseIds -> addStyle(SpanStyle(background = activeBg, color = activeFg), sp.start, sp.end)
                                                    sp.verseId in bookmarkedIds -> addStyle(SpanStyle(background = markBg), sp.start, sp.end)
                                                }
                                            }
                                        }
                                        Triple(built, spans, emptyMap<String, InlineTextContent>())
                                    } else {
                                        val inline = LinkedHashMap<String, InlineTextContent>()
                                        val outSpans = ArrayList<LineSpan>(spans.size)
                                        val built = buildAnnotatedString {
                                            fun appendChunkWithMedallions(chunk: String, style: SpanStyle?, textColor: Color) {
                                                var cursor = 0
                                                for (m in mushafAyahMarkerRegex.findAll(chunk)) {
                                                    if (m.range.first > cursor) {
                                                        val part = chunk.substring(cursor, m.range.first)
                                                        if (style != null) withStyle(style) { append(part) } else append(part)
                                                    }
                                                    val numStr = arabicDigitsToWestern(m.groupValues[1])
                                                    val key = "ayah_${numStr}_${textColor.toArgb()}"
                                                    if (key !in inline) {
                                                        val wEm = when (numStr.length) {
                                                            1 -> 1.28f
                                                            2 -> 1.40f
                                                            else -> 1.58f
                                                        }
                                                        inline[key] = InlineTextContent(
                                                            Placeholder(
                                                                width = (fittedSp * wEm).sp,
                                                                height = (fittedSp * 1.28f).sp,
                                                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                                                            )
                                                        ) {
                                                            AyahNumberMedallion(numStr, fittedSp, frameGold, textColor)
                                                        }
                                                    }
                                                    if (style != null) withStyle(style) { appendInlineContent(key, "\uFFFD") }
                                                    else appendInlineContent(key, "\uFFFD")
                                                    cursor = m.range.last + 1
                                                }
                                                if (cursor < chunk.length) {
                                                    val tail = chunk.substring(cursor)
                                                    if (style != null) withStyle(style) { append(tail) } else append(tail)
                                                }
                                            }

                                            var rawCursor = 0
                                            for (sp in spans) {
                                                if (sp.start > rawCursor) {
                                                    appendChunkWithMedallions(line.text.substring(rawCursor, sp.start), null, ink)
                                                }
                                                val newStart = length
                                                val isActive = sp.verseId in activeVerseIds
                                                val style = when {
                                                    isActive -> SpanStyle(background = activeBg, color = activeFg)
                                                    sp.verseId in bookmarkedIds -> SpanStyle(background = markBg)
                                                    else -> null
                                                }
                                                appendChunkWithMedallions(
                                                    line.text.substring(sp.start, sp.end),
                                                    style,
                                                    if (isActive) activeFg else ink
                                                )
                                                outSpans.add(LineSpan(newStart, length, sp.verseId))
                                                rawCursor = sp.end
                                            }
                                            if (rawCursor < line.text.length) {
                                                appendChunkWithMedallions(line.text.substring(rawCursor), null, ink)
                                            }
                                        }
                                        Triple(built, outSpans, inline)
                                    }
                                }
                                var layoutResult by remember(annotated) { mutableStateOf<TextLayoutResult?>(null) }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .then(if (!isOpeningSpread) Modifier.weight(1f) else Modifier)
                                        .pointerInput(mappedSpans, line) {
                                            detectTapGestures(
                                                onTap = { onToggleChrome() },
                                                onLongPress = { offset ->
                                                    val charIdx = layoutResult?.getOffsetForPosition(offset)
                                                    val tappedId = if (charIdx != null) {
                                                        mappedSpans.firstOrNull { charIdx in it.start..it.end }?.verseId
                                                    } else null
                                                    onLineLongPress(spans, tappedId)
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = annotated,
                                        modifier = Modifier.fillMaxWidth(),
                                        style = TextStyle(
                                            fontFamily = quranFont,
                                            fontSize = fittedSp.sp,
                                            lineHeight = (fittedSp * 1.48f).sp,
                                            color = ink,
                                            textDirection = TextDirection.Rtl,
                                            textAlign = TextAlign.Center
                                        ),
                                        inlineContent = inlineMap,
                                        maxLines = 1,
                                        softWrap = false,
                                        onTextLayout = { layoutResult = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                Modifier.fillMaxWidth().clickable(onClick = onToggleChrome).padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(0.9.dp, frameGold),
                    color = colors.background
                ) {
                    Text(
                        formatMushafNumber(pageNum, westernDigits),
                        Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                        style = fonts.labelSmall.tnum(),
                        color = colors.onBackground
                    )
                }
            }
        }
    }
}

private fun shareVerse(ctx: Context, v: Verse, riwaya: String) {
    val fontRes = if (riwaya == "warsh") R.font.warsh else R.font.hafs
    val credit = if (riwaya == "warsh") "مجمع الملك فهد · رواية ورش 3.0" else "مشروع تنزيل · tanzil.net"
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
