package com.tsouli.salat.feature

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.scheduling.LiveNotifMode
import com.tsouli.salat.scheduling.iqamaMinutes
import com.tsouli.salat.scheduling.prayerLabel
import com.tsouli.salat.scheduling.resolveLiveNotifState
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.math.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

data class MosqueItem(val name: String, val lat: Double, val lon: Double, val distanceKm: Double) {
    val walkMinutes: Int get() = ((distanceKm / 4.8) * 60.0).roundToInt().coerceAtLeast(1)
}

private fun loadCachedMosques(ctx: Context, lat: Double, lon: Double): List<MosqueItem> = runCatching {
    val prefs = ctx.getSharedPreferences("mosques_cache", Context.MODE_PRIVATE)
    val cLat = prefs.getFloat("lat", Float.NaN).toDouble()
    val cLon = prefs.getFloat("lon", Float.NaN).toDouble()
    if (cLat.isNaN() || cLon.isNaN()) return emptyList()
    if (Place(0, "", "", lat, lon).direction(cLat, cLon).km > 1.5) return emptyList()
    val arr = JSONArray(prefs.getString("items", "[]") ?: "[]")
    val origin = Place(0, "", "", lat, lon)
    List(arr.length()) { idx ->
        val o = arr.getJSONObject(idx)
        val mLat = o.getDouble("lat")
        val mLon = o.getDouble("lon")
        MosqueItem(o.getString("name"), mLat, mLon, origin.direction(mLat, mLon).km)
    }.sortedBy { it.distanceKm }
}.getOrDefault(emptyList())

private fun saveCachedMosques(ctx: Context, lat: Double, lon: Double, list: List<MosqueItem>) {
    runCatching {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().put("name", m.name).put("lat", m.lat).put("lon", m.lon))
        }
        ctx.getSharedPreferences("mosques_cache", Context.MODE_PRIVATE).edit()
            .putFloat("lat", lat.toFloat())
            .putFloat("lon", lon.toFloat())
            .putString("items", arr.toString())
            .apply()
    }
}

private suspend fun fetchNearbyMosques(lat: Double, lon: Double): List<MosqueItem> = withContext(Dispatchers.IO) {
    val rLat = (lat * 1000.0).roundToInt() / 1000.0
    val rLon = (lon * 1000.0).roundToInt() / 1000.0
    val query = "[out:json][timeout:12];(node[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:3000,$rLat,$rLon);way[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:3000,$rLat,$rLon););out center 25;"
    val endpoints = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )
    var lastError: Throwable? = null
    for (endpoint in endpoints) {
        val conn = URL(endpoint).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.doOutput = true
        conn.setRequestProperty("User-Agent", "SalatPersonalApp/1.0 (OpenStreetMap Overpass)")
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        try {
            conn.outputStream.use { it.write(("data=" + URLEncoder.encode(query, "UTF-8")).toByteArray()) }
            if (conn.responseCode != 200) {
                lastError = IllegalStateException("HTTP ${conn.responseCode}")
                continue
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val elements = JSONObject(body).getJSONArray("elements")
            val origin = Place(0, "", "", lat, lon)
            val result = mutableListOf<MosqueItem>()
            for (i in 0 until elements.length()) {
                val el = elements.getJSONObject(i)
                val mLat = if (el.has("lat")) el.getDouble("lat") else el.optJSONObject("center")?.optDouble("lat") ?: continue
                val mLon = if (el.has("lon")) el.getDouble("lon") else el.optJSONObject("center")?.optDouble("lon") ?: continue
                val tags = el.optJSONObject("tags")
                val mName = tags?.optString("name:ar")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name:fr")?.takeIf { it.isNotBlank() }
                    ?: "مسجد"
                val dist = origin.direction(mLat, mLon).km
                result.add(MosqueItem(mName, mLat, mLon, dist))
            }
            return@withContext result.distinctBy { "${it.name}-${(it.lat * 1000).roundToInt()}" }.sortedBy { it.distanceKm }
        } catch (e: Throwable) {
            lastError = e
        } finally {
            conn.disconnect()
        }
    }
    throw (lastError ?: IllegalStateException("Overpass unavailable"))
}

@Composable fun MosquesScreen(p: Preferences, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val schedule = remember(p) { p.schedule() }
    val place = schedule.place
    val now = clock()
    val liveState = remember(schedule, now, p) {
        resolveLiveNotifState(schedule, now, iqamaMinutesFor = { idx -> p.iqamaMinutes(idx) })
    }
    val minsToIqama: Int? = remember(liveState, now, p) {
        when (liveState.mode) {
            LiveNotifMode.IQAMA_COUNTDOWN -> (liveState.offsetMillis / 60_000L).toInt().coerceAtLeast(1)
            LiveNotifMode.NEAR_ADHAN -> {
                val adhanRemMin = (liveState.offsetMillis / 60_000L).toInt()
                val iq = p.iqamaMinutes(liveState.prayerIndex).toInt().takeIf { it > 0 } ?: 15
                adhanRemMin + iq
            }
            else -> null
        }
    }

    var reload by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var fromCache by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var mosques by remember { mutableStateOf<List<MosqueItem>>(emptyList()) }

    LaunchedEffect(place.lat, place.lon, reload) {
        val cached = withContext(Dispatchers.IO) { loadCachedMosques(ctx, place.lat, place.lon) }
        if (cached.isNotEmpty()) {
            mosques = cached
            fromCache = true
        }
        loading = cached.isEmpty() || reload > 0
        error = null
        runCatching { fetchNearbyMosques(place.lat, place.lon) }
            .onSuccess {
                mosques = it
                fromCache = false
                loading = false
                withContext(Dispatchers.IO) { saveCachedMosques(ctx, place.lat, place.lon, it) }
            }
            .onFailure {
                loading = false
                if (mosques.isEmpty()) error = it.message ?: "network"
            }
    }

    val primaryCol = colors.primary
    val surfaceCol = colors.surface
    val lineCol = colors.outlineVariant

    Page {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            CityLine(place, go)
            TextButton({ reload++ }) { Text("تحديث") }
        }

        if (mosques.isNotEmpty() && minsToIqama != null) {
            val nearest = mosques.first()
            val canCatch = nearest.walkMinutes <= minsToIqama
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.DirectionsWalk, null, tint = if (canCatch) colors.primary else extras.warmFg)
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (canCatch) "تلحق جماعة ${prayerLabel(liveState.prayerIndex)} بإذن الله"
                            else "أسرع للّحاق بجماعة ${prayerLabel(liveState.prayerIndex)}",
                            style = fonts.titleSmall,
                            color = if (canCatch) colors.primary else extras.warmFg
                        )
                        Text(
                            "أقرب مسجد: ${nearest.name} · مشياً ~${nearest.walkMinutes} د · الإقامة بعد ~$minsToIqama د",
                            style = fonts.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Notice("جارٍ البحث على OpenStreetMap…")
        } else if (error != null) {
            Notice("لا يوجد اتصال أو الخدمة غير متاحة", "تحقق من الاتصال بالإنترنت ثم أعد المحاولة.", error = true)
            Action("إعادة المحاولة") { reload++ }
        } else {
            Panel {
                Canvas(Modifier.fillMaxWidth().height(210.dp)) {
                    drawRect(surfaceCol)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radiusPx = min(cx, cy) * 0.85f
                    drawCircle(lineCol, radiusPx, Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                    drawCircle(lineCol, radiusPx * 0.5f, Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                    drawLine(lineCol, Offset(cx, 12f), Offset(cx, size.height - 12f), 1.5f)
                    drawLine(lineCol, Offset(12f, cy), Offset(size.width - 12f, cy), 1.5f)
                    drawCircle(Color(0xFF358DCD), 9.dp.toPx(), Offset(cx, cy))
                    val maxKm = mosques.maxOfOrNull { it.distanceKm }?.coerceIn(0.5, 3.0) ?: 2.0
                    mosques.take(15).forEach { m ->
                        val dy = -(m.lat - place.lat) * 111.0
                        val dx = (m.lon - place.lon) * 111.0 * cos(Math.toRadians(place.lat))
                        val px = cx + (dx / maxKm * radiusPx).toFloat().coerceIn(-radiusPx, radiusPx)
                        val py = cy + (dy / maxKm * radiusPx).toFloat().coerceIn(-radiusPx, radiusPx)
                        drawCircle(primaryCol, 7.dp.toPx(), Offset(px, py))
                    }
                }
                Text(
                    if (fromCache) "بيانات محفوظة دون اتصال · © OpenStreetMap" else "بيانات © OpenStreetMap · نطاق 3 كم",
                    style = fonts.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            if (mosques.isEmpty()) {
                Notice("لم يتم العثور على مساجد ضمن 3 كم")
            } else {
                Text("بالقرب مني (${mosques.size})", style = fonts.titleMedium)
                Panel {
                    mosques.forEach { m ->
                        val distText = if (m.distanceKm < 1.0) {
                            amount((m.distanceKm * 1000).roundToInt(), "م")
                        } else {
                            amount((m.distanceKm * 10).roundToInt() / 10.0, "كم")
                        }
                        val etaText = "$distText · مشياً ~${m.walkMinutes} د"
                        val jamaahPill = when {
                            minsToIqama == null -> "المسار"
                            m.walkMinutes <= minsToIqama - 2 -> "تلحق الجماعة"
                            m.walkMinutes <= minsToIqama + 3 -> "أسرع"
                            else -> "المسار"
                        }
                        val highlightPill = minsToIqama != null && m.walkMinutes <= minsToIqama - 2
                        Item(
                            Icons.Outlined.AccountBalance,
                            m.name,
                            etaText,
                            click = {
                                val uri = Uri.parse("geo:${m.lat},${m.lon}?q=${m.lat},${m.lon}(${Uri.encode(m.name)})")
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            }
                        ) {
                            Pill(jamaahPill, highlightPill)
                        }
                    }
                }
            }
        }
    }
}

@Composable fun ZakatScreen(vm: PreferencesModel, p: Preferences) {
    val currency = p.value("zakat_currency", "MAD")
    val useSilverNisab = p.value("zakat_nisab", "gold") == "silver"
    var goldPrice by remember(p.value("zakat_gold_price")) { mutableStateOf(p.value("zakat_gold_price", "850")) }
    var silverPrice by remember(p.value("zakat_silver_price")) { mutableStateOf(p.value("zakat_silver_price", "10")) }
    val priceDate = p.value("zakat_price_date", "")

    var goldGrams by remember { mutableStateOf("0") }
    var silverGrams by remember { mutableStateOf("0") }
    var cash by remember { mutableStateOf("0") }
    var investments by remember { mutableStateOf("0") }
    var debts by remember { mutableStateOf("0") }

    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val gPrice = num(goldPrice)
    val sPrice = num(silverPrice)
    val nisab = if (useSilverNisab) 595.0 * sPrice else 85.0 * gPrice
    val totalWealth = (num(goldGrams) * gPrice + num(silverGrams) * sPrice + num(cash) + num(investments) - num(debts)).coerceAtLeast(0.0)
    val eligible = nisab > 0 && totalWealth >= nisab
    val zakatDue = if (eligible) totalWealth * 0.025 else 0.0
    val curLabel = when (currency) { "MAD" -> "درهم"; "EUR" -> "يورو"; else -> "دولار" }

    Page {
        Hero(if (eligible) Sky.ASR else Sky.ISHA) {
            Text(if (eligible) "الزكاة الواجبة · 2.5%" else "دون النصاب", style = fonts.labelMedium)
            Text(amount(zakatDue.roundToInt(), curLabel), style = fonts.headlineLarge.copy(fontSize = 36.sp).tnum())
            Text("صافي المال · ${amount(totalWealth.roundToInt(), curLabel)}", style = fonts.bodySmall.tnum())
            Text("النصاب · ${amount(nisab.roundToInt(), curLabel)}", style = fonts.bodySmall.tnum())
        }

        val currencies = listOf("MAD", "EUR", "USD")
        SegmentedBar(
            labels = listOf("درهم (MAD)", "يورو (EUR)", "دولار (USD)"),
            selectedIndex = currencies.indexOf(currency).coerceAtLeast(0),
            onSelect = { vm.save("zakat_currency", currencies[it]) }
        )

        Panel {
            Text("سعر الغرام (إدخال يدوي)", style = fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    goldPrice, { goldPrice = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    Modifier.weight(1f), label = { Text("الذهب ($curLabel/غ)") }, singleLine = true
                )
                OutlinedTextField(
                    silverPrice, { silverPrice = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    Modifier.weight(1f), label = { Text("الفضة ($curLabel/غ)") }, singleLine = true
                )
            }
            SegmentedBar(
                labels = listOf("نصاب الذهب (85 غ)", "نصاب الفضة (595 غ)"),
                selectedIndex = if (useSilverNisab) 1 else 0,
                onSelect = { vm.save("zakat_nisab", if (it == 1) "silver" else "gold") }
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (priceDate.isEmpty()) "لم يُحفظ التاريخ" else "آخر تحديث: $priceDate",
                    style = fonts.bodySmall, color = colors.onSurfaceVariant
                )
                TextButton({
                    vm.update(
                        mapOf(
                            "zakat_gold_price" to goldPrice,
                            "zakat_silver_price" to silverPrice,
                            "zakat_price_date" to LocalDate.now().toString()
                        )
                    )
                }) { Text("حفظ السعر") }
            }
        }

        Panel {
            Text("أموالي (حال عليها الحول)", style = fonts.titleMedium)
            OutlinedTextField(goldGrams, { goldGrams = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text("الذهب (غرام)") }, singleLine = true)
            OutlinedTextField(silverGrams, { silverGrams = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text("الفضة (غرام)") }, singleLine = true)
            OutlinedTextField(cash, { cash = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text("المدخرات والسيولة ($curLabel)") }, singleLine = true)
            OutlinedTextField(investments, { investments = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text("استثمارات وتجارة ($curLabel)") }, singleLine = true)
            OutlinedTextField(debts, { debts = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text("الديون المستحقة ($curLabel)") }, singleLine = true)
        }
    }
}

data class DivineName(val index: Int, val arabic: String)

object Names99Data {
    @Volatile private var cached: Pair<String, List<DivineName>>? = null
    fun load(ctx: Context): Pair<String, List<DivineName>> = cached ?: synchronized(this) {
        cached ?: run {
            val obj = JSONObject(ctx.assets.open("names99.json").bufferedReader().use { it.readText() })
            val src = obj.getString("source")
            val arr = obj.getJSONArray("names")
            val list = List(arr.length()) {
                val itObj = arr.getJSONObject(it)
                DivineName(itObj.getInt("index"), itObj.getString("arabic"))
            }
            (src to list).also { cached = it }
        }
    }
}

@Composable fun Names99Screen(vm: PreferencesModel, p: Preferences) {
    val ctx = LocalContext.current
    val (sourceLabel, allNames) = remember { Names99Data.load(ctx) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DivineName?>(null) }
    var mode by remember { mutableIntStateOf(0) }
    var cardIdx by remember { mutableIntStateOf(0) }

    val memorized = remember(p) {
        p.value("names99_mem", "").split(',').mapNotNull { it.toIntOrNull() }.toSet()
    }
    fun toggleMemorized(idx: Int) {
        val next = if (idx in memorized) memorized - idx else memorized + idx
        vm.save("names99_mem", next.sorted().joinToString(","))
    }

    val filtered = remember(query, allNames) {
        if (query.isBlank()) allNames
        else allNames.filter { plain(it.arabic).contains(plain(query)) || it.index.toString() == query.trim() }
    }

    Page {
        Panel {
            PairLine("المحفوظة", "\u2066${memorized.size} / 99\u2069")
            LinearProgressIndicator({ memorized.size / 99f }, Modifier.fillMaxWidth(), trackColor = extras.track)
            Text(sourceLabel, style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
        }

        SegmentedBar(
            labels = listOf("شبكة", "بطاقات الحفظ"),
            selectedIndex = mode,
            onSelect = { mode = it }
        )

        if (mode == 1 && allNames.isNotEmpty()) {
            val cur = allNames[cardIdx.coerceIn(0, allNames.lastIndex)]
            val mem = cur.index in memorized
            Panel {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("\u2066${cur.index} / 99\u2069")
                        if (mem) Pill("محفوظ ✓", true)
                    }
                    Text(
                        cur.arabic,
                        style = fonts.headlineLarge.copy(fontSize = 48.sp, lineHeight = 72.sp, textDirection = TextDirection.Rtl),
                        textAlign = TextAlign.Center,
                        color = colors.primary
                    )
                    Text(sourceLabel, style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                    Action(if (mem) "إزالة من المحفوظة" else "تحديد كمحفوظ", soft = mem) { toggleMemorized(cur.index) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ cardIdx = (cardIdx - 1).coerceAtLeast(0) }, enabled = cardIdx > 0) { Text("السابق") }
                        TextButton({
                            val nextUnmem = allNames.indexOfFirst { it.index !in memorized && it.index > cur.index }
                                .takeIf { it >= 0 }
                                ?: allNames.indexOfFirst { it.index !in memorized }.takeIf { it >= 0 }
                            if (nextUnmem != null) cardIdx = nextUnmem
                        }) { Text("غير محفوظ") }
                        TextButton({ cardIdx = (cardIdx + 1).coerceAtMost(allNames.lastIndex) }, enabled = cardIdx < allNames.lastIndex) { Text("التالي") }
                    }
                }
            }
        } else {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("ابحث بالاسم أو الرقم") },
                singleLine = true
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { n ->
                            val mem = n.index in memorized
                            Surface(
                                onClick = { selected = n },
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = if (mem) colors.primaryContainer else colors.surface,
                                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
                            ) {
                                Column(
                                    Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        if (mem) "${n.index} ✓" else "${n.index}",
                                        style = fonts.labelSmall.tnum(),
                                        color = if (mem) colors.onPrimaryContainer else colors.onSurfaceVariant
                                    )
                                    Text(
                                        n.arabic,
                                        style = fonts.titleMedium.copy(textDirection = TextDirection.Rtl),
                                        textAlign = TextAlign.Center,
                                        color = if (mem) colors.onPrimaryContainer else colors.onSurface
                                    )
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    selected?.let { cur ->
        val mem = cur.index in memorized
        Dialog(onDismissRequest = { selected = null }) {
            Panel {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Pill("\u2066${cur.index} / 99\u2069")
                    Text(
                        cur.arabic,
                        style = fonts.headlineLarge.copy(fontSize = 42.sp, lineHeight = 64.sp, textDirection = TextDirection.Rtl),
                        textAlign = TextAlign.Center,
                        color = colors.primary
                    )
                    Text(sourceLabel, style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                    Action(if (mem) "محفوظ ✓ (إزالة)" else "تحديد كمحفوظ", soft = mem) { toggleMemorized(cur.index) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton({ selected = allNames[(cur.index - 2).coerceAtLeast(0)] }, enabled = cur.index > 1) { Text("السابق") }
                        TextButton({ selected = null }) { Text("إغلاق") }
                        TextButton({ selected = allNames[cur.index.coerceAtMost(allNames.lastIndex)] }, enabled = cur.index < allNames.size) { Text("التالي") }
                    }
                }
            }
        }
    }
}
