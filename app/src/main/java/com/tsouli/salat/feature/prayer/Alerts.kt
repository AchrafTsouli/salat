package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import com.tsouli.salat.scheduling.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
import kotlinx.coroutines.*
import android.content.Intent
import android.media.*
import android.net.Uri
import android.app.Activity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*

@Composable fun Ringing(state:Playing) {
    val activity = LocalContext.current as Activity
    DisposableEffect(Unit) {
        if(android.os.Build.VERSION.SDK_INT >= 27) {
            activity.setShowWhenLocked(true)
            activity.setTurnScreenOn(true)
        } else {
            activity.window.addFlags(0x00280000)
        }
        onDispose {
            if(android.os.Build.VERSION.SDK_INT >= 27) {
                activity.setShowWhenLocked(false)
                activity.setTurnScreenOn(false)
            } else {
                activity.window.clearFlags(0x00280000)
            }
            if(activity.intent.action == "ring") activity.finish()
        }
    }
    BackHandler { activity.stopAudio() }
    val sky = Sky.entries[prayers.indexOf(state.i).coerceIn(0, 4)]
    val dua = remember { HisnData.byId(activity, 1061) }

    // Continuous full-bleed vertical sky gradient (zero rectangular horizon seam!)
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
                    if(state.test) tr("Alarme de test","منبّه تجريبي","Test alarm")
                    else tr("C’est l’heure de la prière","حان وقت الصلاة","It is time for prayer"),
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = fonts.labelMedium,
                    color = Color.White
                )
            }
            Text(
                if(state.test) tr("Adhan · Test","أذان · تجربة","Adhan · Test") else name(state.i),
                style = fonts.headlineLarge,
                color = Color.White
            )
            Text(
                ZonedDateTime.now().hm(),
                style = fonts.headlineLarge.copy(fontSize = 62.sp, lineHeight = 72.sp).tnum(),
                color = Color.White
            )
            Action(tr("Arrêter l’adhan","إيقاف الأذان","Stop adhan"), dangerSolid = true) { activity.stopAudio() }
            dua?.let { d ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color(0xff082022).copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(tr("Douaa après l’adhan · Al-Bukhari 614","دعاء بعد الأذان · البخاري 614","Dua after adhan · Bukhari 614"), true)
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

@Composable fun Sound(vm:PreferencesModel,p:Preferences,i:Int) {
    val ctx=LocalContext.current
    val key="sound$i"
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)runCatching{
            ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
            vm.save(key,uri.toString())
        }
    }
    var player by remember{mutableStateOf<MediaPlayer?>(null)}
    var error by remember{mutableStateOf(false)}
    DisposableEffect(Unit){onDispose{player?.release()}}
    Page {
        Panel {
            Item(Icons.Outlined.Alarm,tr("Sonnerie système","نغمة النظام","System alarm"),click={vm.save(key,"")}){RadioButton(p.value(key).isEmpty(),null)}
            Item(Icons.Outlined.Folder,tr("Fichier du téléphone","ملف من الهاتف","Phone file"),click={picker.launch(arrayOf("audio/*"))}){RadioButton(p.value(key).isNotEmpty(),null)}
            RangeSetting(vm,p,"volume$i",tr("Volume","مستوى الصوت","Volume"),60,1,100,"%")
            Toggle(vm,p,"fade$i",tr("Montée progressive","رفع تدريجي","Fade in"))
        }
        Action(if(player==null)tr("Écouter","استماع","Listen") else tr("Arrêter","إيقاف","Stop")){
            if(player!=null){player?.release();player=null}
            else runCatching{
                val uri=if(p.value(key).isEmpty())RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) else Uri.parse(p.value(key))
                player=MediaPlayer.create(ctx,uri)!!.apply{
                    val vol=p.value("volume$i","60").toFloat()/100
                    setVolume(vol,vol)
                    setOnCompletionListener{it.release();player=null}
                    start()
                }
            }.onFailure{error=true}
        }
        if(error)Text(tr("Fichier indisponible","الملف غير متاح","File unavailable"))
    }
}

@Composable fun AlertSettings(vm:PreferencesModel,p:Preferences,go:(String)->Unit) {
    val ctx=LocalContext.current
    var testing by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    if(testing)LaunchedEffect(Unit){delay(12000);testing=false}
    Panel {
        Toggle(vm,p,"enabled",tr("Activer les alarmes régulières","تفعيل المنبهات اليومية","Enable regular alarms"))
        Text(tr("Laissez désactivé si Atlas assure déjà les alertes.","اتركه معطلاً إذا كان Atlas ينبهك.","Keep off if Atlas already sends alerts."),style=fonts.bodySmall,color=colors.onSurfaceVariant)
        Toggle(vm,p,"persistent",tr("Prochaine prière en notification","إشعار الصلاة المقبلة","Ongoing notification"))
        Toggle(vm,p,"adhkar0",tr("Adhkar · Fajr + 15 min","أذكار الصباح بعد الفجر بربع ساعة","Adhkar · Fajr + 15 min"))
        Toggle(vm,p,"adhkar3",tr("Adhkar · Asr + 15 min","أذكار المساء بعد العصر بربع ساعة","Adhkar · Asr + 15 min"))
        Toggle(vm,p,"friday",tr("Rappel du vendredi","تذكير الجمعة","Friday reminder"))
        Item(Icons.AutoMirrored.Outlined.VolumeOff,tr("Silence","الوضع الصامت","Silence"),click={go("silence")})
        Action(if(testing)tr("Annuler le test","إلغاء التجربة","Cancel test") else tr("Tester dans 6 secondes","تجربة بعد 6 ثوان","Test in 6 seconds"),soft=true){
            if(testing){ctx.stopAudio();testing=false}else{testing=ctx.testOnce();error=!testing}
        }
        if(error)Text(tr("Vérifiez les autorisations","تحقق من الأذونات","Check permissions"),color=colors.error)
    }
}

@Composable fun SilentMode(vm:PreferencesModel,p:Preferences){
    val ctx=LocalContext.current
    val sch=p.schedule()
    val now=Instant.now()
    val next=sch.period(now).first{it.second.toInstant()>now}
    Page {
        Hero(Sky.entries[prayers.indexOf(next.first)]){
            Icon(Icons.AutoMirrored.Outlined.VolumeOff,null)
            Text(tr("Pendant la prière","أثناء الصلاة","During prayer"),style=fonts.titleLarge)
        }
        Panel {
            Toggle(vm,p,"silence",tr("Silence automatique","صامت تلقائي","Automatic silence"))
            RangeSetting(vm,p,"duration",tr("Chaque prière","كل صلاة","Each prayer"),20,5,60)
            RangeSetting(vm,p,"fridayDuration",tr("Vendredi","الجمعة","Friday"),40,10,90)
        }
        if(Silence.until(ctx)>System.currentTimeMillis())Action(tr("Remettre le son","إعادة الصوت","Restore sound")){Silence.restore(ctx)}
    }
}
