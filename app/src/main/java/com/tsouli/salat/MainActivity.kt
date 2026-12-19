package com.tsouli.salat

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.feature.*
import com.tsouli.salat.scheduling.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableSharedFlow

object TasbihVolumeBus {
    @Volatile var active: Boolean = false
    val taps = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vm by viewModels<PreferencesModel>()
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (AdhanService.playing.value != null && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.action == KeyEvent.ACTION_DOWN) stopAudio()
            return true
        }
        if (TasbihVolumeBus.active && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                TasbihVolumeBus.taps.tryEmit(Unit)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun applyRingWindowFlags(enable: Boolean) {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(enable)
            setTurnScreenOn(enable)
        } else {
            @Suppress("DEPRECATION")
            val legacy = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            if (enable) window.addFlags(legacy) else window.clearFlags(legacy)
        }
        if (enable) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == "ring" || AdhanService.playing.value != null) {
            applyRingWindowFlags(true)
        }
        intent.getStringExtra("route")?.takeIf { it.isNotEmpty() }?.let { pendingRoute.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == "ring" || AdhanService.playing.value != null) {
            applyRingWindowFlags(true)
        }
        intent?.getStringExtra("route")?.takeIf { it.isNotEmpty() }?.let { pendingRoute.value = it }
        enableEdgeToEdge()
        setContent {
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val p = prefs ?: return@setContent
            SalatTheme(
                p.value("theme", "auto"),
                p.value("accent", "emerald"),
                p.value("fontScale", "1.0").toFloatOrNull() ?: 1f
            ) {
                val light = colors.background.luminance() > .5
                SideEffect {
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
                val playing by AdhanService.playing.collectAsState()
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        migrateQuranDataStoreToRoom(applicationContext.preferences, vm.db)
                    }
                }
                LaunchedEffect(
                    p.asMap().filterKeys {
                        !it.name.startsWith("dhikr-") && !it.name.startsWith("tasbih_") && !it.name.startsWith("fav") &&
                            !it.name.startsWith("read") && !it.name.startsWith("bookmark") && it.name != "verse" &&
                            it.name != "migrated_quran_room" && !it.name.startsWith("names99_") && !it.name.startsWith("zakat_")
                    }
                ) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        Planner.sync(applicationContext, p)
                        com.tsouli.salat.widget.refreshWidget(applicationContext)
                    }
                }
                if (playing != null) Ringing(playing!!, vm, p)
                else if (p.value("setup") != "true") Welcome(vm, p)
                else {
                    Gps(vm, p, true)
                    SalatRoot(vm, pendingRoute)
                }
            }
        }
    }
}

private data class DrawerEntry(val route: String, val icon: ImageVector, val label: String)

@Composable fun SalatRoot(vm: PreferencesModel, pendingRoute: MutableState<String?> = remember { mutableStateOf(null) }) {
    val nav = rememberNavController()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val p = preferences ?: return
    val topRoutes = listOf("home", "prayer", "quran", "adhkar")
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val go: (String) -> Unit = { route ->
        if (route in topRoutes) {
            nav.navigate(route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }
        } else {
            nav.navigate("screen/$route") { launchSingleTop = true }
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        com.tsouli.salat.core.update.AppUpdater.check(ctx, force = false)
    }
    LaunchedEffect(pendingRoute.value) {
        val r = pendingRoute.value ?: return@LaunchedEffect
        pendingRoute.value = null
        if (r.matches(Regex("[A-Za-z0-9_-]+"))) go(r)
    }
    val current by nav.currentBackStackEntryAsState()
    val currentRoute = current?.destination?.route
    val currentScreenArg = current?.arguments?.getString("page") ?: ""
    val isFullReader = currentRoute == "screen/{page}" && (currentScreenArg.startsWith("read") || currentScreenArg.startsWith("page"))
    val activeKey = if (currentRoute == "screen/{page}") currentScreenArg else currentRoute.orEmpty()
    val audioState by Audio.state.collectAsState()

    val drawerSections = listOf(
        "الأساسية" to listOf(
            DrawerEntry("home", Icons.Outlined.Home, "الرئيسية"),
            DrawerEntry("prayer", Icons.Outlined.WbSunny, "مواقيت الصلاة"),
            DrawerEntry("quran", Icons.AutoMirrored.Outlined.MenuBook, "القرآن الكريم"),
            DrawerEntry("adhkar", Icons.Outlined.NightsStay, "الأذكار"),
            DrawerEntry("tasbih", Icons.Outlined.Fingerprint, "التسبيح"),
        ),
        "العبادات والعلم" to listOf(
            DrawerEntry("guides", Icons.Outlined.Mosque, "الأحكام والعبادات"),
            DrawerEntry("library", Icons.Outlined.LocalLibrary, "الحديث والكتب"),
            DrawerEntry("names99", Icons.Outlined.AutoAwesome, "أسماء الله الحسنى"),
            DrawerEntry("qibla", Icons.Outlined.Explore, "القبلة"),
        ),
        "التقويم والأدوات" to listOf(
            DrawerEntry("ramadan", Icons.Outlined.DarkMode, "رمضان"),
            DrawerEntry("calendar", Icons.Outlined.CalendarMonth, "التقويم الهجري"),
            DrawerEntry("mosques", Icons.Outlined.LocationOn, "المساجد القريبة"),
            DrawerEntry("zakat", Icons.Outlined.Calculate, "الزكاة"),
        ),
        "التطبيق" to listOf(
            DrawerEntry("appearance", Icons.Outlined.Palette, "المظهر والويدجت"),
            DrawerEntry("settings", Icons.Outlined.Settings, "الإعدادات"),
            DrawerEntry("backup", Icons.Outlined.CloudDone, "النسخ الاحتياطي"),
            DrawerEntry("status", Icons.Outlined.Shield, "حالة النظام"),
            DrawerEntry("about", Icons.Outlined.Info, "حول التطبيق"),
        )
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isFullReader,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.widthIn(max = 304.dp),
                drawerContainerColor = colors.surface
            ) {
                val place = remember(p) { p.schedule().place }
                Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(Color(0xff0b3d37), Color(0xff145c52))))
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.Mosque, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                Text("صلاة", style = fonts.headlineMedium, color = Color.White)
                            }
                            Text(place.arabic, style = fonts.bodySmall, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    drawerSections.forEachIndexed { idx, (sectionTitle, items) ->
                        if (idx > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = colors.outlineVariant.copy(alpha = 0.5f))
                        Text(
                            sectionTitle,
                            Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                            style = fonts.labelSmall,
                            color = colors.primary
                        )
                        items.forEach { entry ->
                            val selected = activeKey == entry.route
                            NavigationDrawerItem(
                                label = { Text(entry.label, style = fonts.bodyMedium) },
                                icon = { Icon(entry.icon, null, Modifier.size(20.dp)) },
                                selected = selected,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    if (!selected) go(entry.route)
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp).height(46.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = colors.primaryContainer,
                                    selectedIconColor = colors.onPrimaryContainer,
                                    selectedTextColor = colors.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(bottomBar = {
            if (!isFullReader && audioState.id != 0) {
                val riwaya = p.riwaya()
                val ref = "${audioState.surah}:${audioState.ayah}"
                Box(Modifier.navigationBarsPadding()) {
                    MiniPlayer(
                        label = ref,
                        artist = voices.getOrElse(audioState.voice) { voices.first() }.ar,
                        playing = audioState.playing,
                        toggle = { Audio.command(ctx, "toggle", riwaya = riwaya) },
                        next = { Audio.command(ctx, "next", riwaya = riwaya) },
                        close = { Audio.command(ctx, "close", riwaya = riwaya) },
                        open = { go("audio") }
                    )
                }
            }
        }) { padding ->
            NavHost(
                navController = nav,
                startDestination = "home",
                modifier = if (isFullReader) Modifier.fillMaxSize() else Modifier.padding(padding),
                enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { -it / 14 } },
                exitTransition = { fadeOut(tween(140)) },
                popEnterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 14 } },
                popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it / 14 } }
            ) {
                val topLabels = listOf("الرئيسية", "الصلاة", "القرآن", "الأذكار")
                topRoutes.forEachIndexed { i, route ->
                    composable(route) {
                        Column(Modifier.statusBarsPadding()) {
                            if (i != 0) Toolbar(topLabels[i], menu = openDrawer)
                            when (i) {
                                0 -> Home(vm, p, go, onMenu = openDrawer)
                                1 -> Days(vm, p, go)
                                2 -> Index(vm, p, go)
                                3 -> Adhkar(vm, p, go)
                            }
                        }
                    }
                }
                composable("screen/{page}") { entry ->
                    val page = entry.arguments?.getString("page") ?: ""
                    val label = when {
                        page.startsWith("detail") -> name(page.last().digitToInt())
                        page == "dhikr-1" -> "المفضلة"
                        page == "dhikr27" -> "أذكار الصباح"
                        page == "dhikr-2" -> "أذكار المساء"
                        page.startsWith("dhikr") -> "الأذكار"
                        page == "tasbih" -> "التسبيح"
                        page == "tasbihHistory" -> "التسلسلات والسجل"
                        page == "calendar" -> "التقويم"
                        page.startsWith("dayDetail") -> "تفاصيل اليوم"
                        page == "events" -> "المناسبات"
                        page == "converter" -> "تحويل التاريخ"
                        page == "ramadan" -> "رمضان"
                        page == "fasting" -> "صيامي"
                        page == "prayerTracking" -> "متابعة الصلوات"
                        page == "prayerStats" -> "الإحصائيات"
                        page == "qada" -> "قضاء الصلاة"
                        page == "travel" -> "وضع السفر"
                        page == "khatm" -> "خطة الختم"
                        page == "hifz" -> "الحفظ والمراجعة"
                        page == "mosques" -> "مساجد قريبة"
                        page == "zakat" -> "الزكاة"
                        page == "names99" -> "أسماء الله الحسنى"
                        page == "reminders" -> "التذكيرات"
                        page == "appearance" -> "المظهر"
                        page == "backup" -> "النسخ الاحتياطي"
                        page == "about" -> "حول التطبيق"
                        page == "audio" -> "الاستماع"
                        page == "voices" -> "القراء"
                        page == "downloads" -> "التنزيلات"
                        page.startsWith("repeat") -> "التكرار"
                        page == "marks" -> "العلامات"
                        page == "search" -> "بحث"
                        page == "goto" -> "انتقال إلى"
                        page.startsWith("read") -> "القراءة"
                        page == "settings" -> "الإعدادات"
                        page == "silence" -> "الوضع الصامت"
                        page.startsWith("sound") -> "صوت الأذان"
                        page.startsWith("gopray") -> "قم إلى الصلاة"
                        page == "checkpoints" -> "نقاط المتابعة"
                        page == "library" || page.startsWith("hbook") || page.startsWith("hsec") -> "الحديث والكتب"
                        page == "hsearch" -> "البحث في الحديث"
                        page == "hfav" -> "المفضلة"
                        page == "guides" || page.startsWith("guide_") -> "الأحكام والعبادات"
                        page.startsWith("tbook") || page.startsWith("tchap") -> "الكتب"
                        page == "groups" -> "مجموعات السور"
                        page == "status" -> "حالة النظام"
                        page == "qibla" -> "القبلة"
                        page == "calibrate" -> "المعايرة"
                        page == "place" -> "الموقع والحساب"
                        page == "week" || page == "month" -> "المواقيت"
                        else -> "المزيد"
                    }
                    val fullReader = page.startsWith("read") || page.startsWith("page")
                    val infoHint = when (page) {
                        "guides" -> "عن الأحكام والعبادات" to vm.library.guideNote.second
                        else -> null
                    }
                    Column(if (fullReader) Modifier.fillMaxSize() else Modifier.statusBarsPadding()) {
                        if (!fullReader) Toolbar(
                            label = label,
                            back = { nav.popBackStack() },
                            info = infoHint,
                            actions = {
                                IconButton(openDrawer) { Icon(Icons.Outlined.Menu, "القائمة") }
                            }
                        )
                        when {
                            page == "week" || page == "month" -> Timetable(p, page == "week")
                            page.startsWith("dhikr") -> Adhkar(vm, p, go, page.drop(5).toInt())
                            page == "tasbih" -> TasbihScreen(vm, p, go)
                            page == "tasbihHistory" -> TasbihHistory(vm, p)
                            page == "calendar" -> CalendarScreen(vm, p, go)
                            page.startsWith("dayDetail") -> DayDetailScreen(vm, p, page.removePrefix("dayDetail").removePrefix("-").removePrefix("/"))
                            page == "events" -> EventsScreen(p, go)
                            page == "converter" -> ConverterScreen(p, go)
                            page == "ramadan" -> RamadanScreen(vm, p, go)
                            page == "fasting" -> FastingTrackerScreen(vm, p)
                            page == "prayerTracking" -> PrayerTrackingScreen(vm, p, go)
                            page == "prayerStats" -> PrayerStatsScreen(vm)
                            page == "qada" -> QadaScreen(vm)
                            page == "travel" -> TravelModeScreen(vm, p)
                            page == "khatm" -> KhatmScreen(vm, p, go)
                            page == "hifz" -> HifzScreen(vm, p)
                            page == "mosques" -> MosquesScreen(p, go)
                            page == "zakat" -> ZakatScreen(vm, p)
                            page == "names99" -> Names99Screen(vm, p)
                            page == "reminders" -> RemindersScreen(vm, p, go)
                            page == "appearance" -> AppearanceScreen(vm, p)
                            page == "backup" -> BackupScreen(vm, p)
                            page == "about" -> AboutScreen()
                            page == "audio" -> PlayerControls(vm, p, go)
                            page == "voices" -> Voices(vm, p)
                            page == "downloads" -> Downloads(vm, p)
                            page.startsWith("repeat") -> Repeat(vm, p, page.drop(6).toInt(), go)
                            page == "readerSettings" -> ReaderSettings(vm, p)
                            page.startsWith("page") -> Reading(vm, p, 1, go, initialPageOverride = page.drop(4).toIntOrNull() ?: 1, onBack = { nav.popBackStack() })
                            page.startsWith("read") -> Reading(vm, p, page.drop(4).toIntOrNull() ?: 1, go, onBack = { nav.popBackStack() })
                            page == "marks" || page == "search" -> SearchBook(vm, p, page == "marks", go)
                            page == "goto" -> Jump(vm, p, go)
                            page == "silence" -> SilentMode(vm, p)
                            page.startsWith("sound") -> Sound(vm, p, page.last().digitToInt())
                            page == "checkpoints" -> CheckpointsScreen(vm, p, go)
                            page == "library" -> com.tsouli.salat.feature.library.LibraryHome(vm, p, go)
                            page == "hsearch" -> com.tsouli.salat.feature.library.HadithSearchScreen(vm, p)
                            page == "hfav" -> com.tsouli.salat.feature.library.HadithFavouritesScreen(vm, p)
                            page.startsWith("hbook") -> com.tsouli.salat.feature.library.HadithBookScreen(vm, p, page.drop(5).toIntOrNull() ?: 1, go)
                            page.startsWith("hsec") -> page.drop(4).split('_').let { com.tsouli.salat.feature.library.HadithListScreen(vm, p, it[0].toIntOrNull() ?: 1, it.getOrNull(1)?.toIntOrNull() ?: -1) }
                            page == "guides" -> com.tsouli.salat.feature.library.GuidesScreen(vm, go)
                            page.startsWith("guide_") -> com.tsouli.salat.feature.library.GuideScreen(vm, p, page.removePrefix("guide_"))
                            page.startsWith("tbook") -> com.tsouli.salat.feature.library.TextBookScreen(vm, page.drop(5).toIntOrNull() ?: 1, go)
                            page.startsWith("tchap") -> page.drop(5).split('_').let { com.tsouli.salat.feature.library.TextChapterScreen(vm, p, it[0].toIntOrNull() ?: 1, it.getOrNull(1)?.toIntOrNull() ?: 1, go) }
                            page == "groups" -> GroupsScreen(vm, p, go)
                            page.startsWith("gopray") -> GoPrayScreen(vm, p, page.drop(6).toIntOrNull() ?: 0) { nav.popBackStack() }
                            page == "status" -> Permissions(go)
                            page == "qibla" -> Compass(p, go)
                            page == "calibrate" -> Calibration()
                            page == "place" -> PlaceOptions(vm, p)
                            page.startsWith("detail") -> Detail(vm, p, page.last().digitToInt(), go)
                            page == "samples" -> Page { Samples(vm) }
                            page == "settings" -> Page {
                                AlertSettings(vm, p, go)
                                Panel {
                                    Item(Icons.Outlined.LocationOn, "الموقع والحساب", click = { go("place") })
                                    Item(Icons.Outlined.NotificationsActive, "التذكيرات", click = { go("reminders") })
                                    Item(Icons.AutoMirrored.Outlined.MenuBook, "إعدادات قراءة القرآن", click = { go("readerSettings") })
                                    Item(Icons.Outlined.Palette, "المظهر", click = { go("appearance") })
                                    Item(Icons.Outlined.CloudDone, "النسخ الاحتياطي والاستعادة", click = { go("backup") })
                                    Item(Icons.Outlined.Shield, "حالة النظام", click = { go("status") })
                                    Item(Icons.Outlined.Info, "حول التطبيق والتراخيص", click = { go("about") })
                                }
                            }
                            else -> Notice("قيد الإعداد")
                        }
                    }
                }
            }
        }
    }
}

@Composable fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable fun Appearance(vm: PreferencesModel) {
    val data by vm.preferences.collectAsStateWithLifecycle()
    val themes = listOf("auto", "light", "dark", "oled")
    Panel {
        Text("المظهر", style = fonts.titleMedium)
        SegmentedBar(
            labels = listOf("تلقائي", "فاتح", "داكن", "OLED"),
            selectedIndex = themes.indexOf(data?.value("theme", "auto") ?: "auto").coerceAtLeast(0),
            onSelect = { vm.save("theme", themes[it]) }
        )
    }
}

@Composable fun Samples(vm: PreferencesModel) {
    var sky by remember { mutableIntStateOf(2) }
    val skies = Sky.entries
    Hero(skies[sky]) {
        Text("صلاة", style = fonts.headlineLarge)
        Text("معاينة المظهر")
        TextButton({ sky = (sky + 1) % 5 }) { Text(skies[sky].name, color = Color.White) }
    }
    Appearance(vm)
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("الآن")
            Pill("سماح", true)
        }
        var minutes by remember { mutableFloatStateOf(20f) }
        PairLine("كل صلاة", amount(minutes.toInt(), "دقيقة"))
        Slider(minutes, { minutes = it }, valueRange = 5f..60f, colors = SliderDefaults.colors(inactiveTrackColor = extras.track))
    }
    var n by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth(), Alignment.Center) { Counter(n, 33) { n = (n + 1) % 34 } }
    Ornament("صلاة")
    var play by remember { mutableStateOf(false) }
    if (n >= 0) MiniPlayer("صلاة", "معاينة", play, { play = !play }, {}, { play = false })
    Action("إعادة الضبط", danger = true) { n = 0 }
    Spacer(Modifier.height(20.dp))
}
