package com.tsouli.salat.feature

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.core.update.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

@Composable fun RemindersScreen(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    Page {
        Panel {
            Text("تذكيرات الصلوات", style = fonts.titleMedium)
            Text(
                "لتفعيل التذكير قبل كل صلاة، افتح تفاصيل الصلاة من تبويب الصلاة.",
                style = fonts.bodySmall, color = colors.onSurfaceVariant
            )
            Toggle(vm, p, "persistent", "إشعار دائم للصلاة القادمة")
            Toggle(vm, p, "friday", "تذكير الجمعة (الكهف والصلاة على النبي)")
        }
        Panel {
            Text("الأذكار والصيام والقرآن", style = fonts.titleMedium)
            Toggle(vm, p, "adhkar0", "أذكار الصباح (بعد الفجر بـ 15 د)")
            Toggle(vm, p, "adhkar3", "أذكار المساء (بعد العصر بـ 15 د)")
            Toggle(vm, p, "fastReminder", "صيام التطوع (ليلة الصيام)")
            Toggle(vm, p, "suhourReminder", "السحور (قبل الإمساك بـ 30 د)")
            Toggle(vm, p, "iftarReminder", "الإفطار (قبل المغرب بـ 10 د)")
            Toggle(vm, p, "khatmReminder", "ورد الختمة اليومي")
        }
        Panel {
            Item(Icons.AutoMirrored.Outlined.VolumeOff, "الوضع الصامت أثناء الصلاة", click = { go("silence") })
            Item(Icons.Outlined.Shield, "حالة النظام", click = { go("status") })
        }
    }
}

@Composable fun AppearanceScreen(vm: PreferencesModel, p: Preferences) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val curTheme = p.value("theme", "auto")
    val accent = p.value("accent", "emerald")
    val scale = p.value("fontScale", "1.0").toFloatOrNull() ?: 1f
    val widgetStyle = p.value("widgetStyle", "follow")
    var widgetOpacity by remember(p.value("widgetOpacity")) {
        mutableFloatStateOf((p.value("widgetOpacity", "85").toFloatOrNull() ?: 85f).coerceIn(35f, 100f))
    }

    val effectiveWidgetStyle = if (widgetStyle == "follow") {
        when (curTheme) {
            "oled_gold", "oled" -> "oled_gold"
            "sky" -> "sky"
            "paper", "light" -> "paper"
            "dynamic" -> "dynamic"
            "deep_night" -> "pill"
            else -> "glass"
        }
    } else widgetStyle

    Page {
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("ثيمات التطبيق", Modifier.weight(1f), style = fonts.titleMedium)
                FilterChip(
                    selected = curTheme == "auto",
                    onClick = { vm.save("theme", "auto") },
                    label = { Text("تلقائي", style = fonts.labelSmall) }
                )
            }
            AppThemePresets.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { preset ->
                        val selected = curTheme == preset.id
                        Surface(
                            onClick = { vm.save("theme", preset.id) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = preset.previewCard,
                            border = BorderStroke(
                                width = if (selected) 2.2.dp else 1.dp,
                                color = if (selected) preset.previewAccent else preset.previewBorder
                            )
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(Modifier.size(16.dp).clip(CircleShape).background(preset.previewBg).border(1.dp, preset.previewBorder, CircleShape))
                                        Box(Modifier.size(16.dp).clip(CircleShape).background(preset.previewAccent))
                                    }
                                    if (selected) Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp), tint = preset.previewAccent)
                                }
                                Text(
                                    preset.ar,
                                    style = fonts.titleSmall,
                                    color = if (preset.isDark) Color(0xfff4faf8) else Color(0xff1c2b24),
                                    maxLines = 1
                                )
                                Text(
                                    preset.subtitle,
                                    style = fonts.labelSmall,
                                    color = if (preset.isDark) Color(0xffb5c8c4) else Color(0xff5a5649),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("مظهر الويدجت", Modifier.weight(1f), style = fonts.titleMedium)
                Pill("${widgetOpacity.toInt()}%")
            }
            // Live Widget Preview over realistic wallpaper gradient
            val alpha = widgetOpacity / 100f
            val wColors = when (effectiveWidgetStyle) {
                "oled_gold" -> listOf(Color.Black.copy(alpha = alpha), Color(0xffd4af37).copy(alpha = 0.65f), Color.White, Color(0xffb8b0a0), Color.White.copy(alpha = 0.07f), Color(0xffd4af37).copy(alpha = 0.22f), Color(0xfffde68a))
                "sky" -> listOf(Color(0xff14344d).copy(alpha = alpha), Color.White.copy(alpha = 0.28f), Color.White, Color.White.copy(alpha = 0.80f), Color.Black.copy(alpha = 0.22f), Color.White.copy(alpha = 0.25f), Color.White)
                "paper" -> listOf(Color(0xfffaf6ec).copy(alpha = alpha), Color(0xffbe9858).copy(alpha = 0.6f), Color(0xff1b2a24), Color(0xff5b6d65), Color(0xff105c4e).copy(alpha = 0.08f), Color(0xff105c4e), Color.White)
                "dynamic" -> listOf(colors.surface.copy(alpha = alpha), colors.primary.copy(alpha = 0.45f), colors.onSurface, colors.onSurfaceVariant, colors.surfaceVariant.copy(alpha = 0.55f), colors.primary, colors.onPrimary)
                "pill" -> listOf(Color(0xff0c1a1c).copy(alpha = alpha), Color.White.copy(alpha = 0.16f), Color(0xfff4faf8), Color(0xffb5cdc8), Color.Transparent, Color(0xff0e7c6b), Color.White)
                else -> listOf(Color(0xff0f1c1e).copy(alpha = alpha * 0.82f), Color.White.copy(alpha = 0.22f), Color(0xfff4faf8), Color(0xffc0dad4), Color.White.copy(alpha = 0.09f), Color(0xff14a88a), Color.White)
            }
            val wBg = wColors[0]
            val wBorder = wColors[1]
            val wText = wColors[2]
            val wSub = wColors[3]
            val wPill = wColors[4]
            val wActiveBg = wColors[5]
            val wActiveFg = wColors[6]
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xff0d2229), Color(0xff1b4b4a), Color(0xff7d5c32))))
                    .padding(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = wBg,
                    border = BorderStroke(1.dp, wBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(wActiveBg.copy(alpha = 0.22f)),
                                Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Mosque, null, Modifier.size(20.dp), tint = wActiveBg)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("10 رجب 1448 · الدار البيضاء", style = fonts.labelSmall, color = wSub, maxLines = 1)
                                    Surface(shape = CircleShape, color = wActiveBg.copy(alpha = 0.24f)) {
                                        Text("- 1:14:22", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = fonts.labelSmall.tnum(), color = wActiveBg)
                                    }
                                }
                                Text("المغرب، 17:27", style = fonts.titleSmall.tnum(), color = wText, maxLines = 1)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { 0.68f },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            color = wActiveBg,
                            trackColor = wSub.copy(alpha = 0.25f)
                        )
                    }
                }
            }
            val wStyles = listOf(
                "follow" to "مثل التطبيق",
                "glass" to "زجاجي",
                "oled_gold" to "OLED ذهبي",
                "sky" to "سماء المسجد",
                "pill" to "كبسولة",
                "paper" to "ورقي",
                "dynamic" to "خلفيتك"
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                wStyles.forEach { (id, lbl) ->
                    FilterChip(
                        selected = widgetStyle == id,
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                ctx.preferences.edit { it[stringPreferencesKey("widgetStyle")] = id }
                                com.tsouli.salat.widget.refreshWidget(ctx)
                            }
                        },
                        label = { Text(lbl, style = fonts.labelSmall) }
                    )
                }
            }
            PairLine("شفافية الويدجت", "${widgetOpacity.toInt()}%")
            Slider(
                value = widgetOpacity,
                onValueChange = { widgetOpacity = it },
                valueRange = 35f..100f,
                onValueChangeFinished = {
                    val op = widgetOpacity.toInt().toString()
                    scope.launch(Dispatchers.IO) {
                        ctx.preferences.edit { it[stringPreferencesKey("widgetOpacity")] = op }
                        com.tsouli.salat.widget.refreshWidget(ctx)
                    }
                },
                colors = SliderDefaults.colors(inactiveTrackColor = extras.track)
            )
        }

        if (curTheme in listOf("auto", "light", "dark", "oled")) {
            Panel {
                Text("لون التمييز", style = fonts.titleMedium)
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
        }

        Panel {
            PairLine("حجم النص", "\u2066${(scale * 100).toInt()} %\u2069")
            val scales = listOf("0.9" to "90%", "1.0" to "100%", "1.1" to "110%", "1.2" to "120%")
            SegmentedBar(
                labels = scales.map { it.second },
                selectedIndex = scales.indexOfFirst { it.first == p.value("fontScale", "1.0") }.let { if (it < 0) 1 else it },
                onSelect = { vm.save("fontScale", scales[it].first) }
            )
        }
    }
}

@Composable fun BackupScreen(vm: PreferencesModel, p: Preferences) {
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
                        ?: error("تعذر فتح الملف")
                }
                val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm"))
                vm.save("last_backup", stamp)
                statusMsg = stamp
                isError = false
            }.onFailure {
                statusMsg = it.message ?: "خطأ في التصدير"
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
                        ?: error("تعذر قراءة الملف")
                }
                val restoredCount = withContext(Dispatchers.IO) { restoreBackupJson(content, ctx.preferences, vm.db) }
                statusMsg = "$restoredCount"
                isError = false
            }.onFailure {
                statusMsg = it.message ?: "خطأ في الاستعادة"
                isError = true
            }
        }
    }

    Page {
        Hero(Sky.ISHA) {
            Icon(Icons.Outlined.CloudDone, null, Modifier.size(38.dp))
            Text("آخر نسخة احتياطية", style = fonts.labelMedium)
            Text(if (lastBackup.isEmpty()) "لا توجد نسخة بعد" else lastBackup, style = fonts.titleLarge)
        }

        Panel {
            Text(
                "تصدير الإعدادات والعلامات ومتابعة الصلوات والقضاء والصيام والأذكار والتسبيح وخطة الختم والحفظ في ملف JSON (محلياً أو عبر Google Drive).",
                style = fonts.bodySmall,
                color = colors.onSurfaceVariant
            )
            Action("تصدير نسخة احتياطية (ملف / Drive)") {
                exportLauncher.launch("salat-backup-${java.time.LocalDate.now()}.json")
            }
            Action("استعادة من ملف", soft = true) {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }

        if (statusMsg.isNotEmpty()) {
            Panel {
                Text(
                    if (isError) "خطأ: $statusMsg" else "تمت العملية بنجاح ($statusMsg)",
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

private suspend fun restoreBackupJson(raw: String, store: androidx.datastore.core.DataStore<Preferences>, db: SalatDb): Int {
    val root = JSONObject(raw)
    require(root.optString("app") == "com.tsouli.salat") { "ملف نسخ احتياطي غير صالح" }
    val prefs = LinkedHashMap<String, String>()
    root.optJSONObject("preferences")?.let { po ->
        val keys = po.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "enabled" || k == "language") continue
            prefs[k] = po.getString(k)
        }
    }
    invalidBackupPreference(prefs)?.let { throw IllegalArgumentException("ملف نسخ احتياطي غير صالح ($it)") }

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

@Composable fun AboutScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVer = remember { AppUpdater.currentVersionName(ctx) }
    val cachedUpdate by AppUpdater.available.collectAsState()
    var checkState by remember { mutableStateOf<UpdateCheckResult>(cachedUpdate?.let { UpdateCheckResult.Available(it) } ?: UpdateCheckResult.Idle) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var installHint by remember { mutableStateOf("") }
    var expandedLicense by remember { mutableStateOf<String?>(null) }

    fun openUrl(u: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }

    Page {
        Hero(Sky.FAJR) {
            Text("صلاة", style = fonts.headlineLarge)
            Text("الإصدار $currentVer", style = fonts.bodyMedium)
        }

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("تحديثات التطبيق", Modifier.weight(1f), style = fonts.titleMedium)
                Pill("v$currentVer")
            }
            when (val st = checkState) {
                UpdateCheckResult.Idle -> Text("يتحقق التطبيق تلقائياً من إصدارات GitHub الجديدة.", style = fonts.bodySmall, color = colors.onSurfaceVariant)
                UpdateCheckResult.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is UpdateCheckResult.UpToDate -> Text("لديك أحدث إصدار (v${st.currentVersion}).", style = fonts.bodySmall, color = colors.primary)
                is UpdateCheckResult.Error -> Text(st.message, style = fonts.bodySmall, color = colors.onSurfaceVariant)
                is UpdateCheckResult.Available -> {
                    val rel = st.release
                    Text("إصدار جديد متاح: ${rel.tag}", style = fonts.titleSmall, color = colors.primary)
                    if (rel.notes.isNotEmpty()) {
                        Text(rel.notes.take(400), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                    }
                    downloadProgress?.let { prog ->
                        LinearProgressIndicator({ prog }, Modifier.fillMaxWidth())
                        Text("جارٍ التحميل… ${(prog * 100).toInt()}%", style = fonts.labelSmall.tnum(), color = colors.primary)
                    }
                    if (downloadProgress == null) {
                        Action("تحميل وتثبيت ${rel.tag}") {
                            installHint = ""
                            downloadProgress = 0f
                            scope.launch {
                                val res = AppUpdater.downloadApk(ctx, rel) { downloadProgress = it }
                                downloadProgress = null
                                res.onSuccess { file ->
                                    val launched = AppUpdater.installApk(ctx, file)
                                    if (!launched) installHint = "اسمح بتثبيت التطبيقات من هذا المصدر ثم اضغط مرة أخرى."
                                }.onFailure {
                                    installHint = "تعذر تحميل التحديث. يمكنك فتح صفحة الإصدارات مباشرة."
                                }
                            }
                        }
                    }
                }
            }
            if (installHint.isNotEmpty()) Text(installHint, style = fonts.bodySmall, color = colors.error)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    Action("التحقق من التحديثات", soft = true) {
                        installHint = ""
                        checkState = UpdateCheckResult.Checking
                        scope.launch { checkState = AppUpdater.check(ctx, force = true) }
                    }
                }
                IconButton({ openUrl(AppUpdater.RELEASES_PAGE) }) {
                    Icon(Icons.Outlined.OpenInBrowser, "صفحة الإصدارات")
                }
            }
        }

        Text("المصادر الشرعية والتراخيص", style = fonts.titleMedium)
        Panel {
            Item(Icons.AutoMirrored.Outlined.MenuBook, "Tanzil.net (العثماني 1.1)", "النص القرآني برواية حفص · CC BY 3.0", click = { openUrl("https://tanzil.net/") })
            Item(Icons.Outlined.TextFields, "مجمع الملك فهد (ورش 3.0 وحفص 3.0)", "مصحف المدينة المنورة 604 صفحات (15 سطراً)", click = { openUrl("https://qurancomplex.gov.sa/fonts/warsh") })
            Item(Icons.Outlined.AutoStories, "التفسير الميسر", "مجمع الملك فهد لطباعة المصحف الشريف (عبر QuranEnc)", click = { openUrl("https://quranenc.com/en/browse/arabic_moyassar") })
            Item(Icons.Outlined.NightsStay, "حصن المسلم", "سعيد بن علي بن وهف القحطاني · binwahaf.com", click = { openUrl("https://binwahaf.com/") })
            Item(Icons.Outlined.AutoAwesome, "أسماء الله الحسنى", "جامع الترمذي · حديث 3507 (Sunnah.com)", click = { openUrl("https://sunnah.com/tirmidhi:3507") })
            Item(Icons.Outlined.AutoStories, "OpenITI", "سيرة ابن هشام والفصول وقصص الأنبياء لابن كثير · CC BY-NC-SA 4.0", click = { openUrl("https://openiti.org") })
            Item(Icons.Outlined.LocalLibrary, "hadith-api (fawazahmed0)", "تسعة كتب حديث بالعربية · Unlicense", click = { openUrl("https://github.com/fawazahmed0/hadith-api") })
            Item(Icons.Outlined.Mosque, "أصوات الأذان", "Internet Archive · adhan.notifications · Mp3CollectionAdzan", click = { openUrl("https://archive.org/details/adhan.notifications") })
            Item(Icons.Outlined.Headphones, "EveryAyah.com", "تلاوات القرآن (3 قراء ورش + 5 حفص) · استخدام شخصي", click = { openUrl("https://everyayah.com/") })
        }

        Text("المصادر التقنية والمكتبات", style = fonts.titleMedium)
        Panel {
            Item(Icons.Outlined.Schedule, "Batoul Apps · adhan-kotlin", "حساب فلكي دون اتصال · MIT + معايرة الأوقاف", click = { openUrl("https://www.habous.gov.ma/") })
            Item(Icons.Outlined.Map, "OpenStreetMap · Overpass API", "المساجد القريبة · ODbL", click = { openUrl("https://www.openstreetmap.org/copyright") })
            Item(Icons.Outlined.FontDownload, "Noto Sans Arabic", "خط الواجهة · SIL OFL 1.1", click = { expandedLicense = if (expandedLicense == "noto-sans-arabic.txt") null else "noto-sans-arabic.txt" })
        }

        Panel {
            Text("نصوص التراخيص المضمنة", style = fonts.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("warsh.txt" to "ورش", "hafs.txt" to "حفص", "tanzil.txt" to "تنزيل", "noto-sans-arabic.txt" to "Noto Arabic").forEach { (file, lbl) ->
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
