package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import kotlin.math.*
import kotlinx.coroutines.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import org.json.JSONObject

data class MosqueItem(val name:String, val lat:Double, val lon:Double, val distanceKm:Double)

private suspend fun fetchNearbyMosques(lat:Double, lon:Double):List<MosqueItem> = withContext(Dispatchers.IO) {
    // Round coordinates to 3 decimals (~110 m) so exact user location never leaves the phone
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
                val mName = tags?.optString("name:fr")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name:ar")?.takeIf { it.isNotBlank() }
                    ?: "Mosquée"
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

// 9.2 Nearby Mosques (OpenStreetMap Overpass API)
@Composable fun MosquesScreen(p:Preferences, go:(String)->Unit) {
    val ctx = LocalContext.current
    val place = p.schedule().place
    var reload by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var mosques by remember { mutableStateOf<List<MosqueItem>>(emptyList()) }

    LaunchedEffect(place.lat, place.lon, reload) {
        loading = true
        error = null
        runCatching { fetchNearbyMosques(place.lat, place.lon) }
            .onSuccess { mosques = it; loading = false }
            .onFailure { error = it.message ?: "network"; loading = false }
    }

    val primaryCol = colors.primary
    val surfaceCol = colors.surface
    val lineCol = colors.outlineVariant

    Page {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            CityLine(place, go)
            TextButton({ reload++ }) { Text(tr("Actualiser","تحديث","Refresh")) }
        }

        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Notice(tr("Recherche sur OpenStreetMap…","جارٍ البحث على OpenStreetMap…","Searching OpenStreetMap…"))
        } else if (error != null) {
            Notice(
                tr("Hors connexion ou service indisponible","لا يوجد اتصال أو الخدمة غير متاحة","Offline or service unavailable"),
                tr("Vérifiez votre connexion Internet puis réessayez.","تحقق من الاتصال بالإنترنت ثم أعد المحاولة.","Check your internet connection and try again."),
                error = true
            )
            Action(tr("Réessayer","إعادة المحاولة","Retry")) { reload++ }
        } else {
            // Schematic relative map canvas around current place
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
                    // User dot
                    drawCircle(Color(0xFF358DCD), 9.dp.toPx(), Offset(cx, cy))
                    // Mosque pins scaled within 3 km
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
                    tr("Données © OpenStreetMap · rayon 3 km (position arrondie)","بيانات © OpenStreetMap · نطاق 3 كم","Data © OpenStreetMap · 3 km radius (rounded position)"),
                    style = fonts.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            if (mosques.isEmpty()) {
                Notice(tr("Aucune mosquée trouvée dans un rayon de 3 km","لم يتم العثور على مساجد ضمن 3 كم","No mosques found within 3 km"))
            } else {
                Text(tr("Autour de moi (${mosques.size})","بالقرب مني (${mosques.size})","Nearby (${mosques.size})"), style = fonts.titleMedium)
                Panel {
                    mosques.forEach { m ->
                        val distText = if (m.distanceKm < 1.0) {
                            amount((m.distanceKm * 1000).roundToInt(), "m", "م")
                        } else {
                            amount((m.distanceKm * 10).roundToInt() / 10.0, "km", "كم")
                        }
                        Item(
                            Icons.Outlined.AccountBalance,
                            m.name,
                            distText,
                            click = {
                                val uri = Uri.parse("geo:${m.lat},${m.lon}?q=${m.lat},${m.lon}(${Uri.encode(m.name)})")
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            }
                        ) {
                            Pill(tr("Itinéraire","المسار","Route"))
                        }
                    }
                }
            }
        }
    }
}

// 9.3 Zakat Calculator (manual gold/silver prices + date, no API key)
@Composable fun ZakatScreen(vm:PreferencesModel, p:Preferences) {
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

    fun num(s:String) = s.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val gPrice = num(goldPrice)
    val sPrice = num(silverPrice)
    val nisab = if (useSilverNisab) 595.0 * sPrice else 85.0 * gPrice
    val totalWealth = (num(goldGrams) * gPrice + num(silverGrams) * sPrice + num(cash) + num(investments) - num(debts)).coerceAtLeast(0.0)
    val eligible = nisab > 0 && totalWealth >= nisab
    val zakatDue = if (eligible) totalWealth * 0.025 else 0.0

    Page {
        // Live Result Hero at the TOP so user sees Zakat & Nisab update live!
        Hero(if (eligible) Sky.ASR else Sky.ISHA) {
            Text(
                if (eligible) tr("Zakat à verser · 2,5 %","الزكاة الواجبة · 2,5 %","Zakat due · 2.5%")
                else tr("Sous le nisab","دون النصاب","Below Nisab"),
                style = fonts.labelMedium
            )
            Text(amount(zakatDue.roundToInt(), currency), style = fonts.headlineLarge.copy(fontSize = 36.sp).tnum())
            Text("${tr("Patrimoine net","صافي المال","Net wealth")} · ${amount(totalWealth.roundToInt(), currency)}", style = fonts.bodySmall.tnum())
            Text("${tr("Nisab","النصاب","Nisab")} · ${amount(nisab.roundToInt(), currency)}", style = fonts.bodySmall.tnum())
        }

        val currencies = listOf("MAD", "EUR", "USD")
        SegmentedBar(
            labels = currencies,
            selectedIndex = currencies.indexOf(currency).coerceAtLeast(0),
            onSelect = { vm.save("zakat_currency", currencies[it]) }
        )

        // Manual prices per gram + date
        Panel {
            Text(tr("Cours au gramme (saisie manuelle)","سعر الغرام (إدخال يدوي)","Price per gram (manual)"), style = fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    goldPrice, { goldPrice = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    Modifier.weight(1f), label = { Text(tr("Or ($currency/g)","الذهب ($currency/غ)","Gold ($currency/g)")) }, singleLine = true
                )
                OutlinedTextField(
                    silverPrice, { silverPrice = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    Modifier.weight(1f), label = { Text(tr("Argent ($currency/g)","الفضة ($currency/غ)","Silver ($currency/g)")) }, singleLine = true
                )
            }
            SegmentedBar(
                labels = listOf(tr("Nisab Or (85 g)","نصاب الذهب (85 غ)","Gold Nisab (85 g)"), tr("Nisab Argent (595 g)","نصاب الفضة (595 غ)","Silver Nisab (595 g)")),
                selectedIndex = if (useSilverNisab) 1 else 0,
                onSelect = { vm.save("zakat_nisab", if (it == 1) "silver" else "gold") }
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (priceDate.isEmpty()) tr("Date non enregistrée","لم يُحفظ التاريخ","Date not saved")
                    else tr("Dernière saisie : $priceDate","آخر تحديث: $priceDate","Last updated: $priceDate"),
                    style = fonts.bodySmall, color = colors.onSurfaceVariant
                )
                TextButton({
                    vm.update(mapOf(
                        "zakat_gold_price" to goldPrice,
                        "zakat_silver_price" to silverPrice,
                        "zakat_price_date" to LocalDate.now().toString()
                    ))
                }) { Text(tr("Enregistrer le cours","حفظ السعر","Save prices")) }
            }
        }

        // Wealth inputs
        Panel {
            Text(tr("Mes avoirs (détenus 1 an lunaire)","أموالي (حال عليها الحول)","My assets (held 1 lunar year)"), style = fonts.titleMedium)
            OutlinedTextField(goldGrams, { goldGrams = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text(tr("Or (grammes)","الذهب (غرام)","Gold (grams)")) }, singleLine = true)
            OutlinedTextField(silverGrams, { silverGrams = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text(tr("Argent (grammes)","الفضة (غرام)","Silver (grams)")) }, singleLine = true)
            OutlinedTextField(cash, { cash = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text(tr("Épargne et liquidités ($currency)","المدخرات والسيولة ($currency)","Cash & savings ($currency)")) }, singleLine = true)
            OutlinedTextField(investments, { investments = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text(tr("Placements / commerce ($currency)","استثمارات وتجارة ($currency)","Investments / trade ($currency)")) }, singleLine = true)
            OutlinedTextField(debts, { debts = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } }, Modifier.fillMaxWidth(), label = { Text(tr("Dettes exigibles à déduire ($currency)","الديون المستحقة ($currency)","Short-term debts ($currency)")) }, singleLine = true)
        }
    }
}

// 9.4 99 Names of Allah (verbatim from Jami` at-Tirmidhi 3507)
data class DivineName(val index:Int, val arabic:String)

object Names99Data {
    @Volatile private var cached:Pair<String, List<DivineName>>? = null
    fun load(ctx:Context):Pair<String, List<DivineName>> = cached ?: synchronized(this) {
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

@Composable fun Names99Screen(vm:PreferencesModel, p:Preferences) {
    val ctx = LocalContext.current
    val (sourceLabel, allNames) = remember { Names99Data.load(ctx) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DivineName?>(null) }
    var mode by remember { mutableIntStateOf(0) } // 0 = Grid, 1 = Flashcards
    var cardIdx by remember { mutableIntStateOf(0) }

    val memorized = remember(p) {
        p.value("names99_mem", "").split(',').mapNotNull { it.toIntOrNull() }.toSet()
    }
    fun toggleMemorized(idx:Int) {
        val next = if (idx in memorized) memorized - idx else memorized + idx
        vm.save("names99_mem", next.sorted().joinToString(","))
    }

    val filtered = remember(query, allNames) {
        if (query.isBlank()) allNames
        else allNames.filter { plain(it.arabic).contains(plain(query)) || it.index.toString() == query.trim() }
    }

    Page {
        Panel {
            PairLine(tr("Mémorisés","المحفوظة","Memorized"), "\u2066${memorized.size} / 99\u2069")
            LinearProgressIndicator({ memorized.size / 99f }, Modifier.fillMaxWidth(), trackColor = extras.track)
            Text(sourceLabel, style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl), color = colors.onSurfaceVariant)
        }

        SegmentedBar(
            labels = listOf(tr("Grille","شبكة","Grid"), tr("Flashcards","بطاقات الحفظ","Flashcards")),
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
                        if (mem) Pill(tr("Mémorisé ✓","محفوظ ✓","Memorized ✓"), true)
                    }
                    Text(
                        cur.arabic,
                        style = fonts.headlineLarge.copy(fontSize = 48.sp, lineHeight = 72.sp, textDirection = TextDirection.Rtl),
                        textAlign = TextAlign.Center,
                        color = colors.primary
                    )
                    Text(
                        sourceLabel,
                        style = fonts.bodySmall.copy(textDirection = TextDirection.Rtl),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Action(
                        if (mem) tr("Retirer des mémorisés","إزالة من المحفوظة","Remove from memorized")
                        else tr("Marquer comme mémorisé","تحديد كمحفوظ","Mark as memorized"),
                        soft = mem
                    ) { toggleMemorized(cur.index) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ cardIdx = (cardIdx - 1).coerceAtLeast(0) }, enabled = cardIdx > 0) {
                            Text(tr("Précédent","السابق","Previous"))
                        }
                        TextButton({
                            val nextUnmem = allNames.indexOfFirst { it.index !in memorized && it.index > cur.index }
                                .takeIf { it >= 0 }
                                ?: allNames.indexOfFirst { it.index !in memorized }
                                    .takeIf { it >= 0 }
                            if (nextUnmem != null) cardIdx = nextUnmem
                        }) {
                            Text(tr("À apprendre","غير محفوظ","Next unlearned"))
                        }
                        TextButton({ cardIdx = (cardIdx + 1).coerceAtMost(allNames.lastIndex) }, enabled = cardIdx < allNames.lastIndex) {
                            Text(tr("Suivant","التالي","Next"))
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text(tr("Rechercher en arabe ou par numéro","ابحث بالعربية أو بالرقم","Search in Arabic or by number")) },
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
                    Action(
                        if (mem) tr("Mémorisé ✓ (retirer)","محفوظ ✓ (إزالة)","Memorized ✓ (remove)")
                        else tr("Marquer comme mémorisé","تحديد كمحفوظ","Mark as memorized"),
                        soft = mem
                    ) { toggleMemorized(cur.index) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton({ selected = allNames[(cur.index - 2).coerceAtLeast(0)] }, enabled = cur.index > 1) {
                            Text(tr("Précédent","السابق","Previous"))
                        }
                        TextButton({ selected = null }) { Text(tr("Fermer","إغلاق","Close")) }
                        TextButton({ selected = allNames[cur.index.coerceAtMost(allNames.lastIndex)] }, enabled = cur.index < allNames.size) {
                            Text(tr("Suivant","التالي","Next"))
                        }
                    }
                }
            }
        }
    }
}
