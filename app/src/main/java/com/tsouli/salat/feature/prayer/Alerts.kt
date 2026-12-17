package com.tsouli.salat.feature

import android.app.Activity
import android.content.Intent
import android.media.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import com.tsouli.engine.*
import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.salat.scheduling.*
import java.time.*
import kotlinx.coroutines.*

@Composable fun Ringing(state: Playing, vm: PreferencesModel, p: Preferences) {
    val activity = LocalContext.current as Activity
    DisposableEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            activity.setShowWhenLocked(true)
            activity.setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            activity.window.addFlags(0x00280000)
        }
        onDispose {
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                activity.setShowWhenLocked(false)
                activity.setTurnScreenOn(false)
            } else {
                @Suppress("DEPRECATION")
                activity.window.clearFlags(0x00280000)
            }
            if (activity.intent.action == "ring") activity.finish()
        }
    }
    BackHandler { activity.stopAudio() }
    val sky = Sky.entries[prayers.indexOf(state.i).coerceIn(0, 4)]
    val dua = remember { HisnData.byId(activity, 1061) }

    val fullSkyBrush = Brush.verticalGradient(
        0.0f to Color(sky.start),
        0.52f to Color(sky.start),
        0.82f to Color(sky.end).copy(alpha = 0.85f),
        1.0f to Color(sky.end)
    )

    Box(Modifier.fillMaxSize().background(fullSkyBrush)) {
        Landscape(sky, Modifier.fillMaxWidth().aspectRatio(1.55f).align(Alignment.BottomCenter), transparentSky = true)
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(top = 56.dp, start = 26.dp, end = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.14f)) {
                Text(
                    if (state.test) "منبّه تجريبي" else "حان وقت الصلاة",
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = fonts.labelMedium,
                    color = Color.White
                )
            }
            Text(
                if (state.test) "أذان · تجربة" else name(state.i),
                style = fonts.headlineLarge,
                color = Color.White
            )
            Text(
                ZonedDateTime.now().hm(),
                style = fonts.headlineLarge.copy(fontSize = 62.sp, lineHeight = 72.sp).tnum(),
                color = Color.White
            )
            Action("إيقاف الأذان", dangerSolid = true) { activity.stopAudio() }
            if (!state.test) GoPrayButtons(vm, p, state.i) { activity.stopAudio() }
            dua?.let { d ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color(0xff082022).copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("دعاء بعد الأذان · البخاري 614", true)
                        Text(
                            d.text,
                            style = fonts.bodyLarge.copy(textDirection = TextDirection.Rtl, lineHeight = 30.sp),
                            color = Color.White.copy(alpha = 0.95f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable fun GoPrayButtons(vm: PreferencesModel, p: Preferences, i: Int, after: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val date = LocalDate.now(p.schedule().place.zoneAt(LocalDate.now())).toString()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) {
            Action("صليت") {
                scope.launch {
                    vm.db.logs().save(com.tsouli.salat.core.database.PrayerLog(date, i, "done"))
                    GoPray.clear(ctx, i)
                    after()
                }
            }
        }
        Box(Modifier.weight(1f)) {
            Action("سأقوم للصلاة", soft = true) {
                GoPray.schedule(ctx, p, i, date)
                after()
            }
        }
    }
}

@Composable fun GoPrayScreen(vm: PreferencesModel, p: Preferences, i: Int, close: () -> Unit) {
    val activity = LocalContext.current as Activity
    DisposableEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            activity.setShowWhenLocked(true)
            activity.setTurnScreenOn(true)
        }
        onDispose {
            if (android.os.Build.VERSION.SDK_INT >= 27) {
                activity.setShowWhenLocked(false)
                activity.setTurnScreenOn(false)
            }
        }
    }
    val verse by produceState<Verse?>(null) {
        value = withContext(Dispatchers.IO) { vm.book.versesAll("hafs").find { it.s == 4 && it.n == 103 } }
    }
    val sky = Sky.entries[prayers.indexOf(i).coerceIn(0, 4)]
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(sky.start), Color(sky.end))))) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(name(i), style = fonts.headlineLarge, color = Color.White)
            Text("اترك ما بيدك وقم إلى الصلاة", style = fonts.titleMedium, color = Color.White, textAlign = TextAlign.Center)
            verse?.let { v ->
                Surface(shape = MaterialTheme.shapes.large, color = Color(0xff082022).copy(alpha = 0.56f)) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(v.text, style = fonts.bodyLarge.copy(textDirection = TextDirection.Rtl, lineHeight = 32.sp), color = Color.White, textAlign = TextAlign.Center)
                        Pill("النساء ١٠٣", true)
                    }
                }
            }
            GoPrayButtons(vm, p, i) { close() }
        }
    }
}

@Composable fun Sound(vm: PreferencesModel, p: Preferences, i: Int) {
    val ctx = LocalContext.current
    val key = "sound$i"
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            vm.save(key, uri.toString())
        }
    }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var error by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { player?.release() } }
    Page {
        Panel {
            val cur = p.value(key)
            val def = if (i == 0) "fajr_afasy" else "makkah"
            val matchedRaw = if (cur.startsWith("raw:")) adhans.find { "raw:${it.key}" == cur }?.key ?: def else if (cur.isEmpty()) def else null
            adhans.forEach { a ->
                val chosen = matchedRaw == a.key
                Item(Icons.Outlined.Mosque, a.ar, a.credit, click = {
                    player?.release(); player = null
                    vm.save(key, "raw:${a.key}")
                }) { RadioButton(chosen, null) }
            }
            Item(Icons.Outlined.Alarm, "نغمة النظام", click = { vm.save(key, "system") }) { RadioButton(cur == "system", null) }
            Item(Icons.Outlined.Folder, "ملف من الهاتف", click = { picker.launch(arrayOf("audio/*")) }) {
                RadioButton(cur.isNotEmpty() && cur != "system" && !cur.startsWith("raw:"), null)
            }
            RangeSetting(vm, p, "volume$i", "مستوى الصوت", 80, 1, 100, "%")
            Toggle(vm, p, "fade$i", "رفع تدريجي")
        }
        Action(if (player == null) "استماع" else "إيقاف") {
            error = false
            if (player != null) {
                player?.release()
                player = null
            } else runCatching {
                player?.release()
                val uri = ctx.adhanUri(p.value(key), i)
                val vol = (p.value("volume$i", "80").toFloatOrNull() ?: 80f).coerceIn(5f, 100f) / 100f
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(ctx, uri)
                    setVolume(vol, vol)
                    setOnCompletionListener { it.release(); player = null }
                    prepare()
                    start()
                }
                player = mp
            }.onFailure { error = true }
        }
        if (error) Text("الملف غير متاح", color = colors.error)
    }
}

@Composable fun AlertSettings(vm: PreferencesModel, p: Preferences, go: (String) -> Unit) {
    val ctx = LocalContext.current
    var testing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    if (testing) LaunchedEffect(Unit) { delay(22000); testing = false }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("تفعيل المنبهات اليومية", Modifier.weight(1f))
            Switch(p.alarmsEnabled(), { vm.save("enabled", it) })
        }
        Text("أوقفه فقط إذا كنت لا تريد تشغيل الأذان من هذا التطبيق.", style = fonts.bodySmall, color = colors.onSurfaceVariant)
        Toggle(vm, p, "persistent", "إشعار الصلاة القادمة")
        Toggle(vm, p, "adhkar0", "أذكار الصباح بعد الفجر بربع ساعة")
        Toggle(vm, p, "adhkar3", "أذكار المساء بعد العصر بربع ساعة")
        Toggle(vm, p, "friday", "تذكير الجمعة")
        Toggle(vm, p, "goPray", "وضع «قم إلى الصلاة»: تنبيه بملء الشاشة حتى «صليت»")
        if (p.value("goPray") == "true") {
            RangeSetting(vm, p, "goPrayDelay", "التذكير كل", 10, 3, 30)
            RangeSetting(vm, p, "goPrayMax", "عدد التذكيرات", 3, 1, 6, "×")
        }
        Item(Icons.AutoMirrored.Outlined.VolumeOff, "الوضع الصامت", click = { go("silence") })
        Action(if (testing) "إلغاء التجربة" else "تجربة بعد 6 ثوان", soft = true) {
            if (testing) {
                ctx.stopAudio()
                testing = false
            } else {
                testing = ctx.testOnce()
                error = !testing
            }
        }
        if (error) Text("تحقق من الأذونات", color = colors.error)
    }
}

@Composable fun SilentMode(vm: PreferencesModel, p: Preferences) {
    val ctx = LocalContext.current
    val sch = p.schedule()
    val now = Instant.now()
    val next = sch.period(now).first { it.second.toInstant() > now }
    Page {
        Hero(Sky.entries[prayers.indexOf(next.first)]) {
            Icon(Icons.AutoMirrored.Outlined.VolumeOff, null)
            Text("أثناء الصلاة", style = fonts.titleLarge)
        }
        Panel {
            Toggle(vm, p, "silence", "صامت تلقائي")
            RangeSetting(vm, p, "duration", "كل صلاة", 20, 5, 60)
            RangeSetting(vm, p, "fridayDuration", "الجمعة", 40, 10, 90)
        }
        if (Silence.until(ctx) > System.currentTimeMillis()) Action("إعادة الصوت") { Silence.restore(ctx) }
    }
}
