package com.tsouli.salat

import android.os.Bundle
import android.view.KeyEvent
import com.tsouli.salat.scheduling.*
import com.tsouli.salat.feature.*
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.flow.MutableSharedFlow

object TasbihVolumeBus {
    @Volatile var active: Boolean = false
    val taps = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
}

@AndroidEntryPoint
class MainActivity:ComponentActivity() {
    private val vm by viewModels<PreferencesModel>()
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if(com.tsouli.salat.scheduling.AdhanService.playing.value != null && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if(event.action == KeyEvent.ACTION_DOWN) stopAudio()
            return true
        }
        if(TasbihVolumeBus.active && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if(event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                TasbihVolumeBus.taps.tryEmit(Unit)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("route")?.takeIf { it.isNotEmpty() }?.let { pendingRoute.value = it }
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        intent?.getStringExtra("route")?.takeIf { it.isNotEmpty() }?.let { pendingRoute.value = it }
        enableEdgeToEdge()
        setContent {
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val p=prefs?:return@setContent
            SalatTheme(
                p.value("language","fr"),
                p.value("theme","auto"),
                p.value("accent","emerald"),
                p.value("fontScale","1.0").toFloatOrNull() ?: 1f
            ) {
                val light=colors.background.luminance()>.5
                SideEffect {
                    androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
                        isAppearanceLightStatusBars=light
                        isAppearanceLightNavigationBars=light
                    }
                }
                val playing by AdhanService.playing.collectAsState()
                LaunchedEffect(Unit) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { migrateQuranDataStoreToRoom(applicationContext.preferences, vm.db) } }
                LaunchedEffect(p.asMap().filterKeys{!it.name.startsWith("dhikr-")&&!it.name.startsWith("tasbih_")&&!it.name.startsWith("fav")&&!it.name.startsWith("read")&&!it.name.startsWith("bookmark")&&it.name!="verse"&&it.name!="migrated_quran_room"&&!it.name.startsWith("names99_")&&!it.name.startsWith("zakat_")}){
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
                        Planner.sync(applicationContext,p)
                        com.tsouli.salat.widget.refreshWidget(applicationContext)
                    }
                }
                if(playing!=null)Ringing(playing!!,vm,p)
                else if(p.value("setup")!="true") Welcome(vm,p) else {Gps(vm,p,true); SalatRoot(vm, pendingRoute)}
            }
        }
    }
}

@Composable fun SalatRoot(vm:PreferencesModel, pendingRoute:MutableState<String?> = remember{mutableStateOf(null)}) {
    val nav=rememberNavController()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val p=preferences?:return
    val go:(String)->Unit={route->nav.navigate(if(route in listOf("home","prayer","quran","adhkar","more"))route else "screen/$route")}
    LaunchedEffect(pendingRoute.value) {
        val r = pendingRoute.value ?: return@LaunchedEffect
        pendingRoute.value = null
        // Any app can start MainActivity with a "route" extra: only a plain screen name is followed
        // (a "/" or "?" would match no destination and make navigate() crash the app).
        if (r.matches(Regex("[A-Za-z0-9_-]+"))) go(r)
    }
    val current by nav.currentBackStackEntryAsState()
    val tabs=listOf("home","prayer","quran","adhkar","more")
    val labels=listOf(tr("Accueil","الرئيسية","Home"),tr("Prières","الصلاة","Prayers"),
        tr("Coran","القرآن","Quran"),tr("Adhkar","الأذكار","Adhkar"),tr("Plus","المزيد","More"))
    val icons=listOf(Icons.Outlined.Home,Icons.Outlined.WbSunny,Icons.AutoMirrored.Outlined.MenuBook,Icons.Outlined.NightsStay,Icons.Outlined.GridView)
    val audioState by Audio.state.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current

    Scaffold(bottomBar={
        if(current?.destination?.route in tabs) Column {
            // Globally docked audio mini-player across all main tabs
            if(audioState.id != 0) {
                val riwaya = p.riwaya()
                val ref = "${audioState.surah}:${audioState.ayah}"
                MiniPlayer(
                    label = ref,
                    artist = voices.getOrElse(audioState.voice){ voices.first() }.label(),
                    playing = audioState.playing,
                    toggle = { Audio.command(ctx, "toggle", riwaya = riwaya) },
                    next = { Audio.command(ctx, "next", riwaya = riwaya) },
                    close = { Audio.command(ctx, "close", riwaya = riwaya) },
                    open = { go("audio") }
                )
            }
            HorizontalDivider(thickness = 0.8.dp, color = colors.outlineVariant.copy(alpha = 0.7f))
            NavigationBar(containerColor=colors.surface, tonalElevation = 0.dp) {
                tabs.forEachIndexed { i,route ->
                    NavigationBarItem(current?.destination?.route==route,{
                        nav.navigate(route){popUpTo("home"){saveState=true};launchSingleTop=true;restoreState=true}
                    },{Icon(icons[i],null)},label={Text(labels[i],style=fonts.labelSmall,maxLines=1)},
                        colors=NavigationBarItemDefaults.colors(indicatorColor=colors.primaryContainer,
                            selectedIconColor=colors.onPrimaryContainer,selectedTextColor=colors.primary))
                }
            }
        }
    }) { padding ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 14 } },
            exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { -it / 14 } },
            popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it / 14 } }
        ) {
            tabs.forEachIndexed { i,route ->
                composable(route) {
                    Column {
                        if(i!=0)Toolbar(labels[i])
                        when(i) {
                            0->Home(vm,p,go)
                            1->Days(vm,p,go)
                            2->Index(vm,p,go)
                            3->Adhkar(vm,p,go)
                            4->Page {
                                val tiles=listOf(
                                    Triple("qibla", Icons.Outlined.Explore, tr("Qibla","القبلة","Qibla")),
                                    Triple("calendar", Icons.Outlined.CalendarMonth, tr("Calendrier","التقويم","Calendar")),
                                    Triple("ramadan", Icons.Outlined.NightsStay, tr("Ramadan","رمضان","Ramadan")),
                                    Triple("mosques", Icons.Outlined.LocationOn, tr("Mosquées","المساجد","Mosques")),
                                    Triple("zakat", Icons.Outlined.Calculate, tr("Zakat","الزكاة","Zakat")),
                                    Triple("names99", Icons.Outlined.AutoAwesome, tr("99 noms d’Allah","أسماء الله الحسنى","99 Names")),
                                    Triple("library", Icons.Outlined.LocalLibrary, tr("Hadith & livres","الحديث والكتب","Hadith & books")),
                                    Triple("guides", Icons.Outlined.Mosque, tr("Ahkam & ʿibadat","الأحكام والعبادات","Rulings & worship"))
                                )
                                Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                    tiles.chunked(2).forEach { pair ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                            pair.forEach { (r, icon, title) ->
                                                Panel(Modifier.weight(1f).clickable{go(r)}) {
                                                    Icon(icon, null, tint=colors.primary)
                                                    Text(title, style=fonts.titleMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                                Panel {
                                    Item(Icons.Outlined.Fingerprint,tr("Tasbih","التسبيح","Tasbih"),click={go("tasbih")})
                                    Item(Icons.Outlined.Settings,tr("Réglages","الإعدادات","Settings"),click={go("settings")})
                                    Item(Icons.Outlined.CloudDone,tr("Sauvegarde","النسخ الاحتياطي","Backup"),click={go("backup")})
                                    Item(Icons.Outlined.Info,tr("À propos","حول التطبيق","About"),click={go("about")})
                                }
                            }
                            else->Notice(labels[i],tr("Module en préparation","قيد الإعداد","In development"))
                        }
                    }
                }
            }
            composable("screen/{page}") { entry->
                val page=entry.arguments?.getString("page")?:""
                val label=when {
                    page.startsWith("detail")->name(page.last().digitToInt())
                    page=="dhikr-1"->tr("Favoris","المفضلة","Favorites")
                    page=="dhikr27"->tr("Adhkar du matin","أذكار الصباح","Morning adhkar")
                    page=="dhikr-2"->tr("Adhkar du soir","أذكار المساء","Evening adhkar")
                    page.startsWith("dhikr")->tr("Adhkar","الأذكار","Adhkar")
                    page=="tasbih"->tr("Tasbih","التسبيح","Tasbih")
                    page=="tasbihHistory"->tr("Séquences et historique","التسلسلات والسجل","Sequences & history")
                    page=="calendar"->tr("Calendrier","التقويم","Calendar")
                    page.startsWith("dayDetail")->tr("Détail du jour","تفاصيل اليوم","Day detail")
                    page=="events"->tr("Événements","المناسبات","Events")
                    page=="converter"->tr("Convertir une date","تحويل التاريخ","Date converter")
                    page=="ramadan"->tr("Ramadan","رمضان","Ramadan")
                    page=="fasting"->tr("Mes jeûnes","صيامي","My fasts")
                    page=="prayerTracking"->tr("Suivi des prières","متابعة الصلوات","Prayer tracking")
                    page=="prayerStats"->tr("Statistiques","الإحصائيات","Statistics")
                    page=="qada"->tr("Rattrapage (qada)","قضاء الصلاة","Make-up (Qada)")
                    page=="travel"->tr("Mode voyage","وضع السفر","Travel mode")
                    page=="khatm"->tr("Plan de khatm","خطة الختم","Khatm plan")
                    page=="hifz"->tr("Mémorisation (hifz)","الحفظ والمراجعة","Memorization (Hifz)")
                    page=="mosques"->tr("Mosquées proches","مساجد قريبة","Nearby mosques")
                    page=="zakat"->tr("Zakat","الزكاة","Zakat")
                    page=="names99"->tr("99 noms d’Allah","أسماء الله الحسنى","99 Names of Allah")
                    page=="reminders"->tr("Rappels","التذكيرات","Reminders")
                    page=="appearance"->tr("Apparence","المظهر","Appearance")
                    page=="backup"->tr("Sauvegarde","النسخ الاحتياطي","Backup")
                    page=="about"->tr("À propos","حول التطبيق","About")
                    page=="audio"->tr("Écoute","الاستماع","Listening")
                    page=="voices"->tr("Récitateurs","القراء","Reciters")
                    page=="downloads"->tr("Téléchargements","التنزيلات","Downloads")
                    page.startsWith("repeat")->tr("Répétition","التكرار","Repeat")
                    page=="marks"->tr("Marque-pages","العلامات","Bookmarks")
                    page=="search"->tr("Recherche","بحث","Search")
                    page=="goto"->tr("Aller à","انتقال إلى","Go to")
                    page.startsWith("read")->tr("Lecture","القراءة","Reading")
                    page=="settings"->tr("Réglages","الإعدادات","Settings")
                    page=="silence"->tr("Silence","الوضع الصامت","Silence")
                    page.startsWith("sound")->tr("Son de l’adhan","صوت الأذان","Adhan sound")
                    page.startsWith("gopray")->tr("Va prier","قم إلى الصلاة","Go pray")
                    page=="checkpoints"->tr("Points de reprise","نقاط المتابعة","Checkpoints")
                    page=="library"||page.startsWith("hbook")||page.startsWith("hsec")->tr("Hadith & livres","الحديث والكتب","Hadith & books")
                    page=="hsearch"->tr("Recherche de hadith","البحث في الحديث","Hadith search")
                    page=="hfav"->tr("Favoris","المفضلة","Favourites")
                    page=="guides"||page.startsWith("guide_")->tr("Ahkam & ʿibadat","الأحكام والعبادات","Rulings & worship")
                    page.startsWith("tbook")||page.startsWith("tchap")->tr("Livres","الكتب","Books")
                    page=="groups"->tr("Groupes de sourates","مجموعات السور","Surah groups")
                    page=="status"->tr("État du système","حالة النظام","System status")
                    page=="qibla"->tr("Qibla","القبلة","Qibla")
                    page=="calibrate"->tr("Calibration","المعايرة","Calibration")
                    page=="place"->tr("Lieu et méthode","الموقع والحساب","Location and method")
                    page=="week"||page=="month"->tr("Horaires","المواقيت","Times")
                    else->tr("Plus","المزيد","More")
                }
                val isFullReader = page.startsWith("read") || page.startsWith("page")
                Column {
                    if(!isFullReader) Toolbar(label,{nav.popBackStack()})
                    when {
                        page=="week"||page=="month"->Timetable(p,page=="week")
                        page.startsWith("dhikr")->Adhkar(vm,p,go,page.drop(5).toInt())
                        page=="tasbih"->TasbihScreen(vm,p,go)
                        page=="tasbihHistory"->TasbihHistory(vm,p)
                        page=="calendar"->CalendarScreen(vm,p,go)
                        page.startsWith("dayDetail")->DayDetailScreen(vm,p,page.removePrefix("dayDetail").removePrefix("-").removePrefix("/"))
                        page=="events"->EventsScreen(p,go)
                        page=="converter"->ConverterScreen(p,go)
                        page=="ramadan"->RamadanScreen(vm,p,go)
                        page=="fasting"->FastingTrackerScreen(vm,p)
                        page=="prayerTracking"->PrayerTrackingScreen(vm,p,go)
                        page=="prayerStats"->PrayerStatsScreen(vm)
                        page=="qada"->QadaScreen(vm)
                        page=="travel"->TravelModeScreen(vm,p)
                        page=="khatm"->KhatmScreen(vm,p,go)
                        page=="hifz"->HifzScreen(vm)
                        page=="mosques"->MosquesScreen(p,go)
                        page=="zakat"->ZakatScreen(vm,p)
                        page=="names99"->Names99Screen(vm,p)
                        page=="reminders"->RemindersScreen(vm,p,go)
                        page=="appearance"->AppearanceScreen(vm,p)
                        page=="backup"->BackupScreen(vm,p)
                        page=="about"->AboutScreen()
                        page=="audio"->PlayerControls(vm,p,go)
                        page=="voices"->Voices(vm,p)
                        page=="downloads"->Downloads(vm,p)
                        page.startsWith("repeat")->Repeat(vm,p,page.drop(6).toInt(),go)
                        page=="readerSettings"->ReaderSettings(vm,p)
                        page.startsWith("page")->Reading(vm,p,1,go,initialPageOverride=page.drop(4).toIntOrNull()?:1,onBack={nav.popBackStack()})
                        page.startsWith("read")->Reading(vm,p,page.drop(4).toIntOrNull()?:1,go,onBack={nav.popBackStack()})
                        page=="marks"||page=="search"->SearchBook(vm,p,page=="marks",go)
                        page=="goto"->Jump(vm,p,go)
                        page=="silence"->SilentMode(vm,p)
                        page.startsWith("sound")->Sound(vm,p,page.last().digitToInt())
                        page=="checkpoints"->CheckpointsScreen(vm,p,go)
                        page=="library"->com.tsouli.salat.feature.library.LibraryHome(vm,p,go)
                        page=="hsearch"->com.tsouli.salat.feature.library.HadithSearchScreen(vm,p)
                        page=="hfav"->com.tsouli.salat.feature.library.HadithFavouritesScreen(vm,p)
                        page.startsWith("hbook")->com.tsouli.salat.feature.library.HadithBookScreen(vm,p,page.drop(5).toIntOrNull()?:1,go)
                        page.startsWith("hsec")->page.drop(4).split('_').let{com.tsouli.salat.feature.library.HadithListScreen(vm,p,it[0].toIntOrNull()?:1,it.getOrNull(1)?.toIntOrNull()?:-1)}
                        page=="guides"->com.tsouli.salat.feature.library.GuidesScreen(vm,go)
                        page.startsWith("guide_")->com.tsouli.salat.feature.library.GuideScreen(vm,p,page.removePrefix("guide_"))
                        page.startsWith("tbook")->com.tsouli.salat.feature.library.TextBookScreen(vm,page.drop(5).toIntOrNull()?:1,go)
                        page.startsWith("tchap")->page.drop(5).split('_').let{com.tsouli.salat.feature.library.TextChapterScreen(vm,p,it[0].toIntOrNull()?:1,it.getOrNull(1)?.toIntOrNull()?:1,go)}
                        page=="groups"->GroupsScreen(vm,p,go)
                        page.startsWith("gopray")->GoPrayScreen(vm,p,page.drop(6).toIntOrNull()?:0){nav.popBackStack()}
                        page=="status"->Permissions(go)
                        page=="qibla"->Compass(p,go)
                        page=="calibrate"->Calibration()
                        page=="place"->PlaceOptions(vm,p)
                        page.startsWith("detail")->Detail(vm,p,page.last().digitToInt(),go)
                        page=="samples"->Page { Samples(vm) }
                        page=="settings"->Page {
                            AlertSettings(vm,p,go)
                            Panel {
                                Item(Icons.Outlined.LocationOn,tr("Lieu et méthode","الموقع والحساب","Location and method"),click={go("place")})
                                Item(Icons.Outlined.NotificationsActive,tr("Rappels","التذكيرات","Reminders"),click={go("reminders")})
                                Item(Icons.AutoMirrored.Outlined.MenuBook,tr("Réglages de lecture Coran","إعدادات قراءة القرآن","Quran reading settings"),click={go("readerSettings")})
                                Item(Icons.Outlined.Palette,tr("Apparence et langue","المظهر واللغة","Appearance & language"),click={go("appearance")})
                                Item(Icons.Outlined.CloudDone,tr("Sauvegarde et restauration","النسخ الاحتياطي والاستعادة","Backup & restore"),click={go("backup")})
                                Item(Icons.Outlined.Shield,tr("État du système","حالة النظام","System status"),click={go("status")})
                                Item(Icons.Outlined.Info,tr("À propos et licences","حول التطبيق والتراخيص","About & licenses"),click={go("about")})
                            }
                        }
                        else->Notice(tr("Module en préparation","قيد الإعداد","In development"))
                    }
                }
            }
        }
    }
}

@Composable fun Page(content:@Composable ColumnScope.()->Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable fun Appearance(vm:PreferencesModel) {
    val data by vm.preferences.collectAsStateWithLifecycle()
    val langs = listOf("fr", "ar", "en")
    val themes = listOf("auto", "light", "dark", "oled")
    Panel {
        Text(tr("Langue","اللغة","Language"),style=fonts.titleMedium)
        SegmentedBar(
            labels = listOf("Français", "العربية", "English"),
            selectedIndex = langs.indexOf(Language.current).coerceAtLeast(0),
            onSelect = { vm.save("language", langs[it]) }
        )
        Text(tr("Apparence","المظهر","Appearance"),style=fonts.titleMedium)
        SegmentedBar(
            labels = listOf(tr("Auto","تلقائي","Auto"), tr("Clair","فاتح","Light"), tr("Sombre","داكن","Dark"), "OLED"),
            selectedIndex = themes.indexOf(data?.value("theme", "auto") ?: "auto").coerceAtLeast(0),
            onSelect = { vm.save("theme", themes[it]) }
        )
    }
}

@Composable fun Samples(vm:PreferencesModel) {
    var sky by remember { mutableIntStateOf(2) }
    val skies=Sky.entries
    Hero(skies[sky]) {
        Text("Salat",style=fonts.headlineLarge)
        Text(tr("Aperçu du thème","معاينة المظهر","Theme preview"))
        TextButton({sky=(sky+1)%5}) { Text(skies[sky].name,color=Color.White) }
    }
    Appearance(vm)
    Panel {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Pill(tr("En cours","الآن","Current"))
            Pill(tr("Autoriser","سماح","Allow"),true)
        }
        var minutes by remember { mutableFloatStateOf(20f) }
        PairLine(tr("Chaque prière","كل صلاة","Each prayer"),amount(minutes.toInt(),"min","دقيقة"))
        Slider(minutes,{minutes=it},valueRange=5f..60f,colors=SliderDefaults.colors(inactiveTrackColor=extras.track))
    }
    var n by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth(),Alignment.Center){Counter(n,33){n=(n+1)%34}}
    Ornament("Salat")
    var play by remember { mutableStateOf(false) }
    if(n>=0) MiniPlayer("Salat",tr("Aperçu","معاينة","Preview"),play,{play=!play},{},{play=false})
    Action(tr("Réinitialiser","إعادة الضبط","Reset"),danger=true){n=0}
    Spacer(Modifier.height(20.dp))
}
