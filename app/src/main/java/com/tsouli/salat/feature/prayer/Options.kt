package com.tsouli.salat.feature

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.R
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.scheduling.defaultIqamaMinutes
import com.tsouli.salat.scheduling.iqamaEnabled
import java.time.*
import kotlinx.coroutines.*

@Composable fun RangeSetting(vm: PreferencesModel, p: Preferences, key: String, label: String, default: Int, min: Int, max: Int, unit: String = "دقيقة") {
    var v by remember(key, p.value(key)) { mutableFloatStateOf(p.value(key, default.toString()).toFloat()) }
    PairLine(label, amount(v.toInt(), unit))
    Slider(
        value = v,
        onValueChange = { v = it },
        valueRange = min.toFloat()..max.toFloat(),
        onValueChangeFinished = { vm.save(key, v.toInt()) },
        colors = SliderDefaults.colors(inactiveTrackColor = extras.track)
    )
}

@Composable fun Toggle(vm: PreferencesModel, p: Preferences, key: String, label: String, default: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(p.value(key, default.toString()).toBoolean(), { vm.save(key, it) })
    }
}

@Composable fun Detail(vm: PreferencesModel, p: Preferences, i: Int, go: (String) -> Unit) {
    val schedule = p.schedule()
    val today = LocalDate.now(schedule.place.zoneAt(LocalDate.now()))
    val modes = listOf("sound", "notify", "mute")
    val curModeIdx = modes.indexOf(p.value("mode$i", "mute")).coerceAtLeast(0)
    val adj = (p.value("adj$i", "0").toIntOrNull() ?: 0).coerceIn(-30, 30)

    Page {
        Hero(Sky.entries[prayers.indexOf(i)]) {
            Text(name(i), style = fonts.titleLarge)
            Text(schedule.times(today)[i].hm(), style = fonts.headlineLarge.tnum())
        }
        Panel {
            Text("نوع التنبيه", style = fonts.titleSmall)
            SegmentedBar(
                labels = listOf(AlertName("sound"), AlertName("notify"), AlertName("mute")),
                selectedIndex = curModeIdx,
                onSelect = { idx ->
                    val chosen = modes[idx]
                    if (chosen != "mute") vm.update(mapOf("mode$i" to chosen, "enabled" to "true"))
                    else vm.save("mode$i", chosen)
                }
            )
            Item(Icons.Outlined.MusicNote, "صوت الأذان", click = { go("sound$i") })
            Toggle(vm, p, "before$i", "تذكير قبل الصلاة")
            if (p.value("before$i") == "true") RangeSetting(vm, p, "lead$i", "المدة", 10, 5, 30)
            Toggle(vm, p, "after$i", "تذكير إن لم تُسجل")
            if (p.iqamaEnabled()) {
                RangeSetting(vm, p, "iqama$i", "مدة الإقامة بعد الأذان", defaultIqamaMinutes(i), 0, 45)
            }

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("التعديل", style = fonts.bodyLarge)
                    Text("ضبط دقيق (±1 د)", style = fonts.bodySmall, color = colors.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(14.dp), color = extras.track) {
                    Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton(
                            onClick = { vm.save("adj$i", (adj - 1).coerceAtLeast(-30)) },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.surface, contentColor = colors.onSurface)
                        ) { Icon(Icons.Outlined.Remove, "ناقص دقيقة") }
                        Text(
                            (if (adj > 0) "+" else "") + amount(adj, "د"),
                            Modifier.widthIn(min = 64.dp),
                            textAlign = TextAlign.Center,
                            style = fonts.titleSmall.tnum(),
                            color = colors.primary
                        )
                        FilledTonalIconButton(
                            onClick = { vm.save("adj$i", (adj + 1).coerceAtMost(30)) },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.surface, contentColor = colors.onSurface)
                        ) { Icon(Icons.Outlined.Add, "زائد دقيقة") }
                    }
                }
            }
        }
    }
}

@Composable fun Timetable(p: Preferences, week: Boolean) {
    val schedule = remember(p) { p.schedule() }
    val today = LocalDate.now(schedule.place.zoneAt(LocalDate.now()))
    var first by remember { mutableStateOf(if (week) today.with(DayOfWeek.MONDAY) else today.withDayOfMonth(1)) }
    val rows = remember(first, schedule) { List(if (week) 7 else first.lengthOfMonth()) { val d = first.plusDays(it.toLong()); d to schedule.times(d) } }
    val ctx = LocalContext.current
    val headings = (0..5).map { name(it) }
    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ first = if (week) first.minusWeeks(1) else first.minusMonths(1) }) { Icon(Icons.Outlined.ChevronRight, "السابق") }
            Text(first.toString(), Modifier.weight(1f), textAlign = TextAlign.Center, style = fonts.titleMedium.tnum())
            IconButton({ first = if (week) first.plusWeeks(1) else first.plusMonths(1) }) { Icon(Icons.Outlined.ChevronLeft, "التالي") }
        }
        Action("مشاركة صورة", soft = true) { shareTable(ctx, schedule.place, headings, rows) }
        Panel {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(Modifier.padding(bottom = 6.dp)) { (listOf("اليوم") + headings).forEach { Text(it, Modifier.width(62.dp), style = fonts.labelSmall, color = colors.onSurfaceVariant) } }
                rows.forEach { (d, t) ->
                    Row(Modifier.background(if (d == today) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(8.dp)).padding(vertical = 9.dp)) {
                        Text(d.dayOfMonth.toString(), Modifier.width(62.dp), style = fonts.bodySmall.tnum())
                        t.forEach { Text(it.hm(), Modifier.width(62.dp), style = fonts.bodySmall.tnum()) }
                    }
                }
            }
        }
    }
}

private fun shareTable(context: android.content.Context, place: Place, names: List<String>, rows: List<Pair<LocalDate, List<ZonedDateTime>>>) {
    val image = android.graphics.Bitmap.createBitmap(1360, 180 + rows.size * 66, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(image)
    val ink = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff10483e.toInt()
        textSize = 34f
        typeface = context.resources.getFont(R.font.noto_500)
    }
    canvas.drawColor(0xfff9f8f2.toInt())
    canvas.drawText(place.arabic + " · " + rows.first().first + " – " + rows.last().first, 40f, 65f, ink)
    names.forEachIndexed { i, n -> canvas.drawText(n, 170f + 194 * i, 135f, ink) }
    rows.forEachIndexed { j, (date, times) ->
        val y = 201f + j * 66
        canvas.drawText(date.dayOfMonth.toString(), 40f, y, ink)
        times.forEachIndexed { i, t -> canvas.drawText(t.hm(), 170f + 194 * i, y, ink) }
    }
    val dir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
    val file = java.io.File(dir, "salat.png")
    file.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "com.tsouli.salat.files", file)
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            null
        )
    )
}

@Composable fun PlaceOptions(vm: PreferencesModel, p: Preferences) {
    var query by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var world by remember { mutableStateOf<List<android.location.Address>?>(null) }
    var searching by remember { mutableStateOf(false) }
    Page {
        Gps(vm, p)
        Panel {
            Toggle(vm, p, "autoTravel", "تحديث المدينة تلقائياً عند السفر (> 25 كم)", default = true)
        }
        val place = p.schedule().place
        if (p.value("city") == "gps" || p.value("city") == "custom") Pill("${place.arabic} · ${p.schedule().method} · ${place.zone}")
        OutlinedTextField(query, { query = it; world = null }, Modifier.fillMaxWidth(), label = { Text("المدينة (في أي مكان في العالم)") }, singleLine = true)
        if (query.length >= 2) Action("البحث في العالم", soft = true) {
            searching = true
            scope.launch {
                world = withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION") android.location.Geocoder(ctx, java.util.Locale.forLanguageTag("ar")).getFromLocationName(query, 8)
                    }.getOrNull().orEmpty()
                }
                searching = false
            }
        }
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        world?.let { list ->
            Panel {
                if (list.isEmpty()) Text("لم يتم العثور على مكان (يلزم الاتصال بالإنترنت)")
                list.forEach { a ->
                    val label = a.locality ?: a.subAdminArea ?: a.adminArea ?: a.featureName ?: query
                    Item(Icons.Outlined.Public, label, listOfNotNull(a.adminArea, a.countryName).distinct().joinToString(" · "), click = {
                        scope.launch {
                            vm.update(withContext(Dispatchers.IO) { ctx.placePrefs(a.latitude, a.longitude, "custom", p, label, a.countryCode) })
                            world = null; query = ""
                        }
                    })
                }
            }
        }
        Panel {
            if (cities.none { it.name.contains(query, true) || it.arabic.contains(query) }) Text("لا توجد مدينة مغربية مطابقة — استعمل البحث العالمي")
            cities.filter { it.name.contains(query, true) || it.arabic.contains(query) }.forEach { city ->
                Item(Icons.Outlined.LocationOn, city.arabic, click = {
                    vm.update(if (p.value("methodAuto") == "false") mapOf("city" to city.code.toString()) else mapOf("city" to city.code.toString(), "method" to "MA"))
                }) {
                    if (city.code == p.schedule().place.code) Icon(Icons.Outlined.Check, null, tint = colors.primary)
                }
            }
        }
        Panel {
            Text("طريقة الحساب", style = fonts.titleMedium)
            listOf(
                "MA" to "المغرب (وزارة الأوقاف)",
                "MWL" to "رابطة العالم الإسلامي",
                "SA" to "أم القرى",
                "EG" to "الهيئة المصرية العامة للمساحة",
                "PK" to "كراتشي",
                "DU" to "دبي",
                "KW" to "الكويت",
                "QA" to "قطر",
                "SG" to "سنغافورة",
                "TR" to "تركيا (الشؤون الدينية)",
                "NA" to "أمريكا الشمالية (ISNA)",
                "MC" to "لجنة رؤية الهلال"
            ).forEach { (code, label) ->
                val pick = { vm.update(mapOf("method" to code, "methodAuto" to "false")) }
                Row(Modifier.fillMaxWidth().clickable { pick() }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(p.schedule().method == code, { pick() })
                    Text(label)
                }
            }
            Toggle(vm, p, "hanafi", "العصر الحنفي")
        }
    }
}
