package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import org.json.JSONArray
import org.json.JSONObject
import androidx.room.withTransaction

// 10.4 Reminders Settings Screen
@Composable fun RemindersScreen(vm:PreferencesModel, p:Preferences, go:(String)->Unit) {
    Page {
        Panel {
            Text(tr("Rappels des prières","تذكيرات الصلوات","Prayer reminders"), style = fonts.titleMedium)
            Text(
                tr("Pour activer un rappel avant chaque prière, ouvrez le détail de la prière depuis l’onglet Prières.","لتفعيل التذكير قبل كل صلاة، افتح تفاصيل الصلاة من تبويب الصلاة.","To enable reminders before each prayer, open each prayer’s detail from the Prayers tab."),
                style = fonts.bodySmall, color = colors.onSurfaceVariant
            )
            Toggle(vm, p, "persistent", tr("Notification permanente (prochaine prière)","إشعار دائم للصلاة القادمة","Ongoing next prayer notification"))
            Toggle(vm, p, "friday", tr("Rappel du vendredi (Al-Kahf et salawat)","تذكير الجمعة (الكهف والصلاة على النبي)","Friday reminder (Al-Kahf & salawat)"))
        }
        Panel {
            Text(tr("Adhkar, jeûnes et Coran","الأذكار والصيام والقرآن","Adhkar, fasting & Quran"), style = fonts.titleMedium)
            Toggle(vm, p, "adhkar0", tr("Adhkar du matin (Fajr + 15 min)","أذكار الصباح (بعد الفجر بـ 15 د)","Morning adhkar (Fajr + 15 min)"))
            Toggle(vm, p, "adhkar3", tr("Adhkar du soir (Asr + 15 min)","أذكار المساء (بعد العصر بـ 15 د)","Evening adhkar (Asr + 15 min)"))
            Toggle(vm, p, "fastReminder", tr("Jeûnes surérogatoires (la veille)","صيام التطوع (ليلة الصيام)","Voluntary fasts (evening before)"))
            Toggle(vm, p, "suhourReminder", tr("Suhour Ramadan (30 min avant Imsak)","السحور (قبل الإمساك بـ 30 د)","Ramadan Suhoor (30 min before Imsak)"))
            Toggle(vm, p, "iftarReminder", tr("Iftar Ramadan (10 min avant Maghrib)","الإفطار (قبل المغرب بـ 10 د)","Ramadan Iftar (10 min before Maghrib)"))
            Toggle(vm, p, "khatmReminder", tr("Khatm quotidien","ورد الختمة اليومي","Daily Khatm reminder"))
        }
        Panel {
            Item(Icons.AutoMirrored.Outlined.VolumeOff, tr("Silence pendant la prière","الوضع الصامت أثناء الصلاة","Silence during prayer"), click = { go("silence") })
            Item(Icons.Outlined.Shield, tr("État du système","حالة النظام","System status"), click = { go("status") })
        }
    }
}

// 10.5 Appearance Settings Screen
@Composable fun AppearanceScreen(vm:PreferencesModel, p:Preferences) {
    val accent = p.value("accent", "emerald")
    val scale = p.value("fontScale", "1.0").toFloatOrNull() ?: 1f

    Page {
        Hero(Sky.ASR) {
            Text(tr("Aperçu","معاينة","Preview"), style = fonts.labelMedium)
            Text("Salat", style = fonts.headlineLarge)
            Pill(tr("Contraste WCAG AA vérifié","تباين عالٍ مُتحقق منه","WCAG AA contrast verified"))
        }

        Appearance(vm)

        Panel {
            Text(tr("Couleur d’accent","لون التمييز","Accent color"), style = fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AccentPalettes.forEach { pal ->
                    val selected = pal.id == accent
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(pal.dayPrimary)
                            .border(if (selected) 3.dp else 1.dp, if (selected) colors.onSurface else colors.outlineVariant, CircleShape)
                            .clickable { vm.save("accent", pal.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Icon(Icons.Outlined.Check, pal.id, tint = Color.White)
                    }
                }
            }
        }

        Panel {
            PairLine(tr("Taille du texte","حجم النص","Text size"), "\u2066${(scale * 100).toInt()} %\u2069")
            val scales = listOf("0.9" to "90%", "1.0" to "100%", "1.1" to "110%", "1.2" to "120%")
            SegmentedBar(
                labels = scales.map { it.second },
                selectedIndex = scales.indexOfFirst { it.first == p.value("fontScale", "1.0") }.coerceAtLeast(1),
                onSelect = { vm.save("fontScale", scales[it].first) }
            )
        }
    }
}

// 10.6 Backup and Restore (JSON via Android SAF — works with local storage & Google Drive)
@Composable fun BackupScreen(vm:PreferencesModel, p:Preferences) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusMsg by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val lastBackup = p.value("last_backup", "")

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) { buildBackupJson(ctx.preferences.data.first(), vm.db) }
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: error("Cannot open output stream")
                }
                val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm"))
                vm.save("last_backup", stamp)
                statusMsg = "OK · $stamp"
                isError = false
            }.onFailure {
                statusMsg = it.message ?: "Export error"
                isError = true
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val content = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Cannot read file")
                }
                val restoredCount = withContext(Dispatchers.IO) { restoreBackupJson(content, ctx.preferences, vm.db) }
                statusMsg = "$restoredCount"
                isError = false
            }.onFailure {
                statusMsg = it.message ?: "Import error"
                isError = true
            }
        }
    }

    Page {
        Hero(Sky.ISHA) {
            Icon(Icons.Outlined.CloudDone, null, Modifier.size(38.dp))
            Text(tr("Dernière sauvegarde","آخر نسخة احتياطية","Last backup"), style = fonts.labelMedium)
            Text(
                if (lastBackup.isEmpty()) tr("Aucune sauvegarde","لا توجد نسخة بعد","No backup yet") else lastBackup,
                style = fonts.titleLarge
            )
        }

        Panel {
            Text(
                tr(
                    "Exporte vos réglages, marque-pages, suivi des prières, qada, jeûnes, adhkar, tasbih, plan de khatm et mémorisation dans un fichier JSON (stockage local ou Google Drive via le sélecteur Android).",
                    "تصدير الإعدادات والعلامات ومتابعة الصلوات والقضاء والصيام والأذكار والتسبيح وخطة الختم والحفظ في ملف JSON (محلياً أو عبر Google Drive).",
                    "Exports settings, bookmarks, prayer tracking, qada, fasts, adhkar, tasbih, khatm plan, and hifz to a JSON file (local storage or Google Drive via Android’s document picker)."
                ),
                style = fonts.bodySmall,
                color = colors.onSurfaceVariant
            )
            Action(tr("Exporter une sauvegarde (fichier / Drive)","تصدير نسخة احتياطية (ملف / Drive)","Export backup (file / Drive)")) {
                exportLauncher.launch("salat-backup-${java.time.LocalDate.now()}.json")
            }
            Action(tr("Restaurer depuis un fichier","استعادة من ملف","Restore from file"), soft = true) {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }

        if (statusMsg.isNotEmpty()) {
            Panel {
                Text(
                    if (isError) tr("Erreur : $statusMsg","خطأ: $statusMsg","Error: $statusMsg")
                    else tr("Opération réussie ($statusMsg)","تمت العملية بنجاح ($statusMsg)","Success ($statusMsg)"),
                    color = if (isError) colors.error else colors.primary,
                    style = fonts.titleSmall
                )
            }
        }
    }
}

private suspend fun buildBackupJson(prefs: Preferences, db: SalatDb): String {
    val root = JSONObject()
    root.put("app", "com.tsouli.salat")
    root.put("schema", 4)
    val prefsObj = JSONObject()
    prefs.asMap().forEach { (k, v) -> prefsObj.put(k.name, v.toString()) }
    root.put("preferences", prefsObj)

    root.put("prayer_log", JSONArray().apply {
        db.logs().all().forEach { put(JSONObject().put("date", it.date).put("prayer", it.prayer).put("status", it.status)) }
    })
    root.put("dhikr_progress", JSONArray().apply {
        db.dhikr().allProgress().forEach { put(JSONObject().put("date", it.date).put("groupId", it.groupId).put("entryId", it.entryId).put("count", it.count)) }
    })
    root.put("dhikr_favorite", JSONArray().apply {
        db.dhikr().allFavorites().forEach { put(it) }
    })
    root.put("tasbih_session", JSONArray().apply {
        db.tasbih().all().forEach { put(JSONObject().put("date", it.date).put("count", it.count)) }
    })
    root.put("fast_log", JSONArray().apply {
        db.fasts().all().forEach { put(JSONObject().put("date", it.date).put("kind", it.kind).put("status", it.status).put("tarawih", it.tarawih)) }
    })
    root.put("qada_counter", JSONArray().apply {
        db.qada().all().forEach { put(JSONObject().put("prayer", it.prayer).put("count", it.count)) }
    })
    db.khatm().getPlan()?.let {
        root.put("khatm_plan", JSONObject().put("startDate", it.startDate).put("endDate", it.endDate).put("currentPage", it.currentPage).put("reminderEnabled", it.reminderEnabled))
    }
    root.put("hifz_item", JSONArray().apply {
        db.hifz().all().forEach { put(JSONObject().put("verseId", it.verseId).put("surah", it.surah).put("ayah", it.ayah).put("level", it.level).put("nextReview", it.nextReview)) }
    })
    root.put("bookmark", JSONArray().apply {
        db.quranUser().allBookmarks().forEach { put(JSONObject().put("verseId", it.verseId).put("color", it.color).put("date", it.date)) }
    })
    db.quranUser().getPosition()?.let {
        root.put("reading_position", JSONObject().put("verseId", it.verseId).put("updatedAt", it.updatedAt))
    }
    root.put("reading_log", JSONArray().apply {
        db.quranUser().allReadingLogs().forEach { put(JSONObject().put("date", it.date).put("page", it.page)) }
    })
    return root.toString(2)
}

/**
 * First preference that would crash the app if restored (prayer times read these with toInt(),
 * toDouble() or ZoneId.of() at every launch), or null when all of them are usable.
 */
internal fun invalidBackupPreference(prefs: Map<String, String>): String? {
    val gps = prefs["city"] == "gps" || prefs["city"] == "custom"
    for ((k, v) in prefs) {
        val ok = when {
            k == "lat" -> (v.isEmpty() && !gps) || v.toDoubleOrNull()?.let { it in -90.0..90.0 } == true
            k == "lon" -> (v.isEmpty() && !gps) || v.toDoubleOrNull()?.let { it in -180.0..180.0 } == true
            k == "zone" -> runCatching { java.time.ZoneId.of(v) }.isSuccess
            k in setOf("shift", "loops", "gap", "size", "verse") || Regex("adj\\d+").matches(k) -> v.toIntOrNull() != null
            k in setOf("duration", "fridayDuration") || Regex("lead\\d+").matches(k) -> v.toLongOrNull() != null
            Regex("volume\\d+").matches(k) -> v.toFloatOrNull() != null
            else -> true
        }
        if (!ok) return k
    }
    if (gps && (prefs["lat"].isNullOrEmpty() || prefs["lon"].isNullOrEmpty())) return "lat/lon"
    return null
}

/**
 * Restores a backup all or nothing: the whole file is read and checked first, the database is
 * written in one transaction, and the preferences last. A bad file changes nothing.
 */
private suspend fun restoreBackupJson(raw: String, store: androidx.datastore.core.DataStore<Preferences>, db: SalatDb): Int {
    val root = JSONObject(raw)
    require(root.optString("app") == "com.tsouli.salat") { "Invalid backup file" }
    val prefs = LinkedHashMap<String, String>()
    root.optJSONObject("preferences")?.let { po ->
        val keys = po.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            // Never auto-enable regular alarms on restore unless user explicitly toggles them
            if (k == "enabled") continue
            prefs[k] = po.getString(k)
        }
    }
    invalidBackupPreference(prefs)?.let { throw IllegalArgumentException("Invalid backup file ($it)") }

    fun <T> rows(name: String, read: (JSONObject) -> T): List<T> =
        root.optJSONArray(name)?.let { arr -> List(arr.length()) { read(arr.getJSONObject(it)) } } ?: emptyList()
    val prayerLogs = rows("prayer_log") { PrayerLog(it.getString("date"), it.getInt("prayer"), it.getString("status")) }
    val dhikrProgress = rows("dhikr_progress") { DhikrProgress(it.getString("date"), it.getInt("groupId"), it.getInt("entryId"), it.getInt("count")) }
    val favorites = root.optJSONArray("dhikr_favorite")?.let { arr -> List(arr.length()) { DhikrFavorite(arr.getInt(it)) } } ?: emptyList()
    val tasbih = rows("tasbih_session") { TasbihSession(it.getString("date"), it.getInt("count")) }
    val fasts = rows("fast_log") { FastLog(it.getString("date"), it.getString("kind"), it.getString("status"), it.optBoolean("tarawih", false)) }
    val qada = rows("qada_counter") { QadaCounter(it.getInt("prayer"), it.getInt("count")) }
    val khatm = root.optJSONObject("khatm_plan")?.let { KhatmPlan(1, it.getString("startDate"), it.getString("endDate"), it.getInt("currentPage"), it.optBoolean("reminderEnabled", false)) }
    val hifz = rows("hifz_item") { HifzItem(it.getInt("verseId"), it.getInt("surah"), it.getInt("ayah"), it.getInt("level"), it.getString("nextReview")) }
    val bookmarks = rows("bookmark") { Bookmark(it.getInt("verseId"), it.getInt("color"), it.getString("date")) }
    val position = root.optJSONObject("reading_position")?.let { ReadingPosition(1, it.getInt("verseId"), it.optLong("updatedAt", System.currentTimeMillis())) }
    val readingLogs = rows("reading_log") { ReadingLog(it.getString("date"), it.getInt("page")) }

    db.withTransaction {
        prayerLogs.forEach { db.logs().save(it) }
        dhikrProgress.forEach { db.dhikr().saveProgress(it) }
        favorites.forEach { db.dhikr().addFavorite(it) }
        tasbih.forEach { db.tasbih().save(it) }
        fasts.forEach { db.fasts().save(it) }
        qada.forEach { db.qada().save(it) }
        khatm?.let { db.khatm().save(it) }
        hifz.forEach { db.hifz().save(it) }
        bookmarks.forEach { db.quranUser().saveBookmark(it) }
        position?.let { db.quranUser().savePosition(it) }
        readingLogs.forEach { db.quranUser().saveReadingLog(it) }
    }
    if (prefs.isNotEmpty()) store.edit { mp -> prefs.forEach { (k, v) -> mp[stringPreferencesKey(k)] = v } }
    return prefs.size + prayerLogs.size + dhikrProgress.size + favorites.size + tasbih.size + fasts.size + qada.size +
        (if (khatm != null) 1 else 0) + hifz.size + bookmarks.size + (if (position != null) 1 else 0) + readingLogs.size
}

// 10.8 About & Licenses Screen
@Composable fun AboutScreen() {
    val ctx = LocalContext.current
    var expandedLicense by remember { mutableStateOf<String?>(null) }

    fun openUrl(u:String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }

    Page {
        Hero(Sky.FAJR) {
            Text("Salat", style = fonts.headlineLarge)
            Text(tr("Version 1.0 · Usage personnel","الإصدار 1.0 · للاستخدام الشخصي","Version 1.0 · Personal use"), style = fonts.bodyMedium)
        }

        Text(tr("Sources religieuses et licences","المصادر الشرعية والتراخيص","Religious sources & licenses"), style = fonts.titleMedium)
        Panel {
            Item(Icons.AutoMirrored.Outlined.MenuBook, "Tanzil.net (Uthmani 1.1)", tr("Texte coranique · CC BY 3.0 (sans modification)","النص القرآني · CC BY 3.0","Quran text · CC BY 3.0"), click = { openUrl("https://tanzil.net/") })
            Item(Icons.Outlined.TextFields, "KFGQPC Warsh 3.0 & Hafs 3.0", tr("Complexe du Roi Fahd · Mushaf 604 pages (15 lignes/page), usage non commercial","مجمع الملك فهد · مصحف ورش وحفص 604 صفحة","King Fahd Complex · 604-page Warsh & Hafs Mushaf, non-commercial"), click = { openUrl("https://qurancomplex.gov.sa/fonts/warsh") })
            Item(Icons.Outlined.AutoStories, "Al-Tafsir al-Muyassar", tr("Complexe du Roi Fahd (via QuranEnc)","مجمع الملك فهد (عبر QuranEnc)","King Fahd Complex (via QuranEnc)"), click = { openUrl("https://quranenc.com/en/browse/arabic_moyassar") })
            Item(Icons.Outlined.NightsStay, "Hisn al-Muslim (حصن المسلم)", tr("Saʿid al-Qahtani · binwahaf.com (usage personnel)","سعيد القحطاني · binwahaf.com","Sa'id al-Qahtani · binwahaf.com"), click = { openUrl("https://binwahaf.com/") })
            Item(Icons.Outlined.AutoAwesome, tr("99 noms d’Allah","أسماء الله الحسنى","99 Names of Allah"), tr("Jamiʿ at-Tirmidhi · hadith 3507 (Sunnah.com)","جامع الترمذي · حديث 3507","Jami' at-Tirmidhi · hadith 3507"), click = { openUrl("https://sunnah.com/tirmidhi:3507") })
            Item(Icons.Outlined.AutoStories, "OpenITI", tr("Sira d’Ibn Hisham, al-Fusul et Qisas al-Anbiya’ d’Ibn Kathir · CC BY-NC-SA 4.0","سيرة ابن هشام والفصول وقصص الأنبياء لابن كثير · CC BY-NC-SA 4.0","Ibn Hisham’s Sira, Ibn Kathir’s al-Fusul and Qisas al-Anbiya’ · CC BY-NC-SA 4.0"), click = { openUrl("https://openiti.org") })
            Item(Icons.Outlined.LocalLibrary, "hadith-api (fawazahmed0)", tr("9 recueils de hadiths en arabe · Unlicense (domaine public)","تسعة كتب حديث بالعربية · Unlicense","9 Arabic hadith collections · Unlicense"), click = { openUrl("https://github.com/fawazahmed0/hadith-api") })
            Item(Icons.Outlined.Mosque, tr("Enregistrements d’adhan","تسجيلات الأذان","Adhan recordings"), "Wikimedia Commons · " + com.tsouli.salat.scheduling.adhans.joinToString(" · ") { it.credit }, click = { openUrl("https://commons.wikimedia.org/wiki/Category:Adhan") })
            Item(Icons.Outlined.Headphones, "EveryAyah.com", tr("Audio Coran (3 récitateurs Warsh + 5 Hafs · usage personnel)","تلاوات القرآن (3 قراء ورش + 5 حفص) · استخدام شخصي","Quran audio (3 Warsh + 5 Hafs reciters · personal use)"), click = { openUrl("https://everyayah.com/") })
        }

        Text(tr("Données techniques et bibliothèques","المصادر التقنية والمكتبات","Technical sources & libraries"), style = fonts.titleMedium)
        Panel {
            Item(Icons.Outlined.Schedule, "Batoul Apps · adhan-kotlin", tr("Calcul astronomique hors ligne · licence MIT + calibrage Habous","حساب فلكي دون اتصال · MIT + معايرة الأوقاف","Offline astronomical calculation · MIT + Habous calibration"), click = { openUrl("https://www.habous.gov.ma/") })
            Item(Icons.Outlined.Map, "OpenStreetMap · Overpass API", tr("Mosquées proches · licence ODbL","المساجد القريبة · ODbL","Nearby mosques · ODbL"), click = { openUrl("https://www.openstreetmap.org/copyright") })
            Item(Icons.Outlined.FontDownload, "Manrope & Noto Sans Arabic", tr("Polices d’interface · SIL OFL 1.1","خطوط الواجهة · SIL OFL 1.1","UI fonts · SIL OFL 1.1"), click = { expandedLicense = if (expandedLicense == "tanzil") null else "tanzil" })
        }

        Panel {
            Text(tr("Textes de licences inclus","نصوص التراخيص المضمنة","Included license notices"), style = fonts.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("warsh.txt" to "Warsh", "hafs.txt" to "Hafs", "tanzil.txt" to "Tanzil", "manrope.txt" to "Manrope", "noto-sans-arabic.txt" to "Noto Arabic").forEach { (file, lbl) ->
                    FilterChip(expandedLicense == file, { expandedLicense = if (expandedLicense == file) null else file }, { Text(lbl) })
                }
            }
            expandedLicense?.takeIf { it.endsWith(".txt") }?.let { file ->
                val txt = remember(file) { runCatching { ctx.assets.open("licenses/$file").bufferedReader().use { it.readText() } }.getOrDefault("") }
                Text(txt, style = fonts.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
