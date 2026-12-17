package com.tsouli.salat.feature

import android.Manifest.permission.*
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import java.time.*
import java.util.Locale
import kotlinx.coroutines.*

private fun Context.allowed(permission: String) = checkSelfPermission(permission) == PERMISSION_GRANTED
private fun Context.gpsAllowed() = allowed(ACCESS_COARSE_LOCATION) || allowed(ACCESS_FINE_LOCATION)
private fun Context.settings(action: String, pkg: Boolean = true) {
    val target = Intent(action)
    if (pkg) target.data = Uri.parse("package:$packageName")
    runCatching { startActivity(target) }.onFailure { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
}

@Composable fun Permissions(go: (String) -> Unit, setup: Boolean = false) {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { version++; onPauseOrDispose {} }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { version++ }
    val nm = ctx.getSystemService(NotificationManager::class.java)
    val alarm = ctx.getSystemService(AlarmManager::class.java)
    val power = ctx.getSystemService(PowerManager::class.java)
    Page {
        Text("تحقق من تفعيل الأذونات التالية ليصدح الأذان في وقته دون تأخير.", color = colors.onSurfaceVariant)
        key(version) {
            Panel {
                @Composable fun Permission(icon: ImageVector, title: String, info: String, granted: Boolean, click: () -> Unit) {
                    Item(icon, title, info, if (granted) null else click) {
                        if (granted) Icon(Icons.Outlined.CheckCircle, "ممنوح", tint = colors.primary)
                        else Pill(if (setup) "سماح" else "إصلاح", true)
                    }
                }
                Permission(
                    Icons.Outlined.Notifications,
                    "الإشعارات",
                    "لعرض التنبيهات والتذكيرات",
                    nm.areNotificationsEnabled()
                ) {
                    if (Build.VERSION.SDK_INT >= 33 && !ctx.allowed(POST_NOTIFICATIONS)) request.launch(POST_NOTIFICATIONS)
                    else ctx.settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                }
                Permission(
                    Icons.Outlined.Alarm,
                    "المنبهات الدقيقة",
                    "لتشغيل الأذان في موعده بالضبط",
                    Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()
                ) {
                    if (Build.VERSION.SDK_INT >= 31) ctx.settings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                }
                Permission(
                    Icons.Outlined.BatteryChargingFull,
                    "البطارية",
                    "لتجنب تأخير الأذان في وضع السكون",
                    power.isIgnoringBatteryOptimizations(ctx.packageName)
                ) {
                    ctx.settings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, false)
                }
                if (Build.VERSION.SDK_INT >= 34) Permission(
                    Icons.Outlined.Fullscreen,
                    "ملء الشاشة",
                    "لعرض شاشة الأذان والتذكير فوق شاشة القفل",
                    nm.canUseFullScreenIntent()
                ) {
                    ctx.settings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                }
                Permission(
                    Icons.Outlined.Layers,
                    "الظهور فوق التطبيقات",
                    "لفتح شاشة الأذان مباشرة حتى أثناء استخدام تطبيق آخر",
                    Settings.canDrawOverlays(ctx)
                ) {
                    ctx.settings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                }
                if (!setup) Permission(
                    Icons.Outlined.LocationOn,
                    "الموقع",
                    "اختياري عند تحديد المدينة يدوياً",
                    ctx.gpsAllowed()
                ) { go("place") }
            }
        }
        if (!setup) {
            var output by remember { mutableStateOf("") }
            LaunchedEffect(Unit) {
                output = withContext(Dispatchers.IO) {
                    ctx.contentResolver.query(Uri.parse("content://com.tsouli.salat.prayer/next"), null, null, null, null)?.use {
                        if (it.moveToFirst()) Instant.ofEpochMilli(it.getLong(1)).atZone(ZoneId.systemDefault()).hm() else "—"
                    } ?: "—"
                }
            }
            Panel { PairLine("الصلاة القادمة (المزود)", output) }
        }
        if (setup) Action("متابعة") { go("import") }
    }
}

/** Usual calculation method per country (the user can still change it by hand). */
fun methodFor(country: String?) = when (country?.uppercase()) {
    "MA" -> "MA"
    "SA", "YE" -> "SA"
    "EG", "SD", "LY", "SY", "LB", "JO", "PS", "IQ" -> "EG"
    "AE", "OM", "BH" -> "DU"
    "KW" -> "KW"
    "QA" -> "QA"
    "PK", "IN", "BD", "AF" -> "PK"
    "SG", "MY", "ID", "BN" -> "SG"
    "TR" -> "TR"
    "US", "CA" -> "NA"
    else -> "MWL"
}

/**
 * Preferences for a place anywhere in the world: real name (Geocoder), Morocco zone/method or the
 * phone's zone and the country's usual method. Blocking: call from Dispatchers.IO.
 */
fun Context.placePrefs(lat: Double, lon: Double, kind: String, p: Preferences, knownName: String? = null, knownCountry: String? = null): Map<String, String> {
    val found = if (knownName != null) null else runCatching {
        @Suppress("DEPRECATION") Geocoder(this, Locale.forLanguageTag("ar")).getFromLocation(lat, lon, 1)?.firstOrNull()
    }.getOrNull()
    val country = knownCountry ?: found?.countryCode
    val nearest = cities.minBy { it.direction(lat, lon).km }
    val nearMorocco = nearest.direction(lat, lon).km < 8
    val morocco = country == "MA" || (country == null && nearMorocco)
    val label = knownName ?: found?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        ?: if (nearMorocco) nearest.arabic else "الموقع الحالي"
    val m = mutableMapOf(
        "city" to kind, "gpsLabel" to label, "lat" to lat.toString(), "lon" to lon.toString(),
        "zone" to if (morocco) "Africa/Casablanca" else ZoneId.systemDefault().id
    )
    if (p.value("methodAuto") != "false") m["method"] = methodFor(if (morocco) "MA" else country)
    return m
}

@Composable fun Gps(vm: PreferencesModel, p: Preferences, auto: Boolean = false) {
    val gpsScope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var state by remember { mutableIntStateOf(0) }
    var requestId by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (ctx.gpsAllowed()) requestId++ else state = 2
    }
    if (auto) LifecycleResumeEffect(p.value("city")) {
        if (p.value("city") == "gps" && ctx.gpsAllowed()) requestId++
        onPauseOrDispose {}
    }
    DisposableEffect(requestId) {
        val lm = ctx.getSystemService(LocationManager::class.java)
        val handler = Handler(Looper.getMainLooper())
        var resolved = false
        val activeListeners = mutableListOf<LocationListener>()
        fun cleanup() {
            handler.removeCallbacksAndMessages(null)
            activeListeners.forEach { runCatching { lm.removeUpdates(it) } }
            activeListeners.clear()
        }
        fun accept(loc: Location) {
            if (resolved) return
            resolved = true
            cleanup()
            val origin = p.schedule().place
            if (!auto || origin.direction(loc.latitude, loc.longitude).km > 8) {
                gpsScope.launch {
                    vm.update(withContext(Dispatchers.IO) { ctx.placePrefs(loc.latitude, loc.longitude, "gps", p) })
                }
            }
            state = 4
        }
        if (requestId > 0 && ctx.gpsAllowed()) {
            state = 1
            runCatching {
                val candidates = buildList {
                    if (Build.VERSION.SDK_INT >= 31 && lm.allProviders.contains(LocationManager.FUSED_PROVIDER)) add(LocationManager.FUSED_PROVIDER)
                    if (lm.allProviders.contains(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
                    if (ctx.allowed(ACCESS_FINE_LOCATION) && lm.allProviders.contains(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
                }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

                // Instant last-known location if recent (< 30 min) so indoors never hangs.
                val bestLast = candidates
                    .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                    .maxByOrNull { it.time }
                if (bestLast != null && System.currentTimeMillis() - bestLast.time < 30 * 60 * 1000L) {
                    accept(bestLast)
                } else {
                    require(candidates.isNotEmpty())
                    candidates.forEach { prov ->
                        val l = object : LocationListener {
                            override fun onLocationChanged(loc: Location) { accept(loc) }
                            override fun onProviderDisabled(provider: String) {}
                            override fun onProviderEnabled(provider: String) {}
                            @Deprecated("Deprecated in API 29")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        }
                        runCatching {
                            lm.requestLocationUpdates(prov, 0L, 0f, l, Looper.getMainLooper())
                            activeListeners.add(l)
                        }
                    }
                    require(activeListeners.isNotEmpty())
                    handler.postDelayed({
                        if (!resolved) {
                            if (bestLast != null) accept(bestLast)
                            else {
                                cleanup()
                                state = 3
                            }
                        }
                    }, 12000)
                }
            }.onFailure {
                cleanup()
                state = 3
            }
        }
        onDispose { cleanup() }
    }
    if (!auto) {
        Action("استخدام موقعي") {
            if (ctx.gpsAllowed()) requestId++ else permission.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
        }
        when (state) {
            1 -> LinearProgressIndicator(Modifier.fillMaxWidth())
            2 -> Text("تم رفض الإذن. اختر مدينة من القائمة.")
            3 -> Text("تعذر تحديد الموقع. تحقق من نظام تحديد المواقع.")
            4 -> Pill("تم حفظ الموقع")
        }
    }
}

@Composable fun Welcome(vm: PreferencesModel, p: Preferences) {
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) { if (page < 0) { delay(900); page = 0 } }
    Scaffold { inset ->
        Column(Modifier.padding(inset)) {
            when (page) {
                -1 -> Box(Modifier.fillMaxSize().background(colors.primaryContainer), Alignment.Center) {
                    Landscape(Sky.ASR, Modifier.fillMaxWidth().aspectRatio(1.89f))
                    Text("صلاة", Modifier.padding(bottom = 240.dp), style = fonts.headlineLarge, color = colors.onPrimaryContainer)
                }
                in 0..2 -> Page {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("صلاة", style = fonts.headlineLarge, color = colors.primary)
                        TextButton({ page = 3 }) { Text("تخطي") }
                    }
                    Hero(Sky.entries[page * 2]) {
                        Icon(listOf(Icons.Outlined.WbSunny, Icons.AutoMirrored.Outlined.MenuBook, Icons.Outlined.NightsStay)[page], null, Modifier.size(58.dp))
                    }
                    Text(listOf("كل صلاة في وقتها", "القرآن معك", "وقت للذكر")[page], style = fonts.headlineLarge)
                    Text(
                        listOf(
                            "اختر مدينتك لحساب المواقيت دون اتصال.",
                            "تابع القراءة من آخر آية في المصحف.",
                            "أذكار الصباح والمساء والتسبيح."
                        )[page]
                    )
                    LinearProgressIndicator({ (page + 1) / 3f }, Modifier.fillMaxWidth())
                    Action("متابعة") { page++ }
                    Appearance(vm)
                }
                3 -> {
                    Toolbar("مدينتك", { page-- })
                    Box(Modifier.weight(1f)) { PlaceOptions(vm, p) }
                    Box(Modifier.padding(16.dp)) { Action("متابعة") { page++ } }
                }
                4 -> {
                    Toolbar("الأذونات", { page-- })
                    Permissions({ page++ }, true)
                }
                else -> {
                    Toolbar("البدء", { page-- })
                    Page {
                        Notice("التطبيق جاهز", "يمكنك ضبط تنبيهات الأذان والإعدادات في أي وقت.")
                        Action("فتح التطبيق") { vm.save("setup", true) }
                    }
                }
            }
        }
    }
}
