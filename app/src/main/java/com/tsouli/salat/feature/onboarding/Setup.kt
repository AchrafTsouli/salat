package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*
import android.content.Intent
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*


import android.Manifest.permission.*
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.app.*
import android.provider.Settings
import android.location.*
import android.os.*
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.TimeUnit

private fun Context.allowed(permission:String)=checkSelfPermission(permission)==PERMISSION_GRANTED
private fun Context.gpsAllowed()=allowed(ACCESS_COARSE_LOCATION)||allowed(ACCESS_FINE_LOCATION)
private fun Context.settings(action:String,pkg:Boolean=true) {
    val target=Intent(action)
    if(pkg)target.data=Uri.parse("package:$packageName")
    runCatching{startActivity(target)}.onFailure{startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}
}
@Composable fun Permissions(go:(String)->Unit,setup:Boolean=false) {
    val ctx=LocalContext.current
    var version by remember {mutableIntStateOf(0)}
    LifecycleResumeEffect(Unit){version++;onPauseOrDispose{}}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){version++}
    val nm=ctx.getSystemService(NotificationManager::class.java)
    val alarm=ctx.getSystemService(AlarmManager::class.java)
    val power=ctx.getSystemService(PowerManager::class.java)
    Page {
        Text(tr("Les adhans restent désactivés jusqu’à votre choix explicite.","لن يعمل الأذان حتى تفعّله بنفسك.","Adhan stays off until you enable it."),color=colors.onSurfaceVariant)
        key(version) {
            Panel {
                @Composable fun Permission(icon:ImageVector,title:String,info:String,granted:Boolean,click:()->Unit){
                    Item(icon,title,info,if(granted)null else click){
                        if(granted)Icon(Icons.Outlined.CheckCircle,tr("Accordée","ممنوح","Granted"),tint=colors.primary)
                        else Pill(if(setup)tr("Autoriser","سماح","Allow") else tr("Corriger","إصلاح","Fix"),true)
                    }
                }
                Permission(Icons.Outlined.Notifications,tr("Notifications","الإشعارات","Notifications"),
                    tr("Afficher les rappels","لعرض التذكيرات","Display reminders"),nm.areNotificationsEnabled()){
                    if(Build.VERSION.SDK_INT>=33&&!ctx.allowed(POST_NOTIFICATIONS))request.launch(POST_NOTIFICATIONS)
                    else ctx.settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                }
                Permission(Icons.Outlined.Alarm,tr("Alarmes exactes","المنبهات الدقيقة","Exact alarms"),
                    tr("Déclencher à l’heure","للتنبيه في الموعد","Schedule on time"),Build.VERSION.SDK_INT<31||alarm.canScheduleExactAlarms()){
                    if(Build.VERSION.SDK_INT>=31)ctx.settings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                }
                Permission(Icons.Outlined.BatteryChargingFull,tr("Batterie","البطارية","Battery"),
                    tr("Éviter les retards en veille","لتجنب التأخير","Avoid delays while idle"),power.isIgnoringBatteryOptimizations(ctx.packageName)){
                    ctx.settings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,false)
                }
                if(Build.VERSION.SDK_INT>=34)Permission(Icons.Outlined.Fullscreen,tr("Plein écran","ملء الشاشة","Full screen"),
                    tr("Quand le téléphone est verrouillé","على شاشة القفل","On the lock screen"),nm.canUseFullScreenIntent()){
                    ctx.settings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                }
                if(!setup)Permission(Icons.Outlined.LocationOn,tr("Localisation","الموقع","Location"),
                    tr("Facultative en mode ville","اختيارية عند تحديد المدينة","Optional with a saved city"),ctx.gpsAllowed()){go("place")}
            }
        }
        if(!setup){
            var output by remember{mutableStateOf("")}
            LaunchedEffect(Unit){
                output=withContext(Dispatchers.IO){
                    ctx.contentResolver.query(Uri.parse("content://com.tsouli.salat.prayer/next"),null,null,null,null)?.use {
                        if(it.moveToFirst())Instant.ofEpochMilli(it.getLong(1)).atZone(ZoneId.systemDefault()).hm() else "—"
                    }?:"—"
                }
            }
            Panel{PairLine(tr("Donnée pour Atlas","بيانات Atlas","Atlas data"),output)}
        }
        if(setup) Action(tr("Continuer","متابعة","Continue")){go("import")}
    }
}
/** Usual calculation method per country (the user can still change it by hand). */
fun methodFor(country:String?)=when(country?.uppercase()) {
    "MA"->"MA"
    "SA","YE"->"SA"
    "EG","SD","LY","SY","LB","JO","PS","IQ"->"EG"
    "AE","OM","BH"->"DU"
    "KW"->"KW"
    "QA"->"QA"
    "PK","IN","BD","AF"->"PK"
    "SG","MY","ID","BN"->"SG"
    "TR"->"TR"
    "US","CA"->"NA"
    else->"MWL"
}

/**
 * Preferences for a place anywhere in the world: real name (Geocoder), Morocco zone/method or the
 * phone's zone and the country's usual method. Blocking: call from Dispatchers.IO.
 */
fun android.content.Context.placePrefs(lat:Double, lon:Double, kind:String, p:Preferences, knownName:String?=null, knownCountry:String?=null):Map<String,String> {
    val found = if(knownName != null) null else runCatching {
        @Suppress("DEPRECATION") android.location.Geocoder(this, Locale.forLanguageTag(p.value("language","fr"))).getFromLocation(lat, lon, 1)?.firstOrNull()
    }.getOrNull()
    val country = knownCountry ?: found?.countryCode
    val nearest = cities.minBy { it.direction(lat, lon).km }
    val nearMorocco = nearest.direction(lat, lon).km < 8
    val morocco = country == "MA" || (country == null && nearMorocco)
    val label = knownName ?: found?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        ?: if(nearMorocco) (if(p.value("language","fr") == "ar") nearest.arabic else nearest.name) else "GPS"
    val m = mutableMapOf("city" to kind, "gpsLabel" to label, "lat" to lat.toString(), "lon" to lon.toString(),
        "zone" to if(morocco) "Africa/Casablanca" else ZoneId.systemDefault().id)
    if(p.value("methodAuto") != "false") m["method"] = methodFor(if(morocco) "MA" else country)
    return m
}

@Composable fun Gps(vm:PreferencesModel,p:Preferences,auto:Boolean=false) {
    val gpsScope = rememberCoroutineScope()
    val ctx=LocalContext.current
    var state by remember{mutableIntStateOf(0)}
    var requestId by remember{mutableIntStateOf(0)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){
        if(ctx.gpsAllowed())requestId++ else state=2
    }
    if(auto) LifecycleResumeEffect(p.value("city")){
        if(p.value("city")=="gps"&&ctx.gpsAllowed())requestId++
        onPauseOrDispose{}
    }
    DisposableEffect(requestId){
        val lm=ctx.getSystemService(LocationManager::class.java)
        val handler=Handler(Looper.getMainLooper())
        val listener=object:LocationListener{
            override fun onLocationChanged(loc:Location){
                lm.removeUpdates(this)
                handler.removeCallbacksAndMessages(null)
                val origin=p.schedule().place
                if(!auto||origin.direction(loc.latitude,loc.longitude).km>8){
                    gpsScope.launch {
                        vm.update(withContext(Dispatchers.IO){ ctx.placePrefs(loc.latitude,loc.longitude,"gps",p) })
                    }
                }
                state=4
            }
            override fun onProviderDisabled(provider:String){}
            override fun onProviderEnabled(provider:String){}
            override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
        }
        if(requestId>0&&ctx.gpsAllowed()){
            state=1
            runCatching{
                val provider=if(ctx.allowed(ACCESS_FINE_LOCATION)&&lm.isProviderEnabled(LocationManager.GPS_PROVIDER))LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
                require(lm.isProviderEnabled(provider))
                lm.requestLocationUpdates(provider,0L,0f,listener,Looper.getMainLooper())
                handler.postDelayed({lm.removeUpdates(listener);state=3},30000)
            }.onFailure{state=3}
        }
        onDispose { handler.removeCallbacksAndMessages(null);lm.removeUpdates(listener) }
    }
    if(!auto){
        Action(tr("Utiliser ma position","استخدام موقعي","Use my location")){
            if(ctx.gpsAllowed())requestId++ else permission.launch(arrayOf(ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION))
        }
        when(state){
            1->LinearProgressIndicator(Modifier.fillMaxWidth())
            2->Text(tr("Accès refusé. Sélectionnez une ville.","الإذن مرفوض. اختر مدينة.","Access denied. Choose a city."))
            3->Text(tr("Position introuvable. Vérifiez le GPS.","تعذر تحديد الموقع.","Location unavailable. Check GPS."))
            4->Pill(tr("Position enregistrée","تم حفظ الموقع","Location saved"))
        }
    }
}
@Composable fun Welcome(vm:PreferencesModel,p:Preferences) {
    var page by androidx.compose.runtime.saveable.rememberSaveable{mutableIntStateOf(-1)}
    LaunchedEffect(Unit){if(page<0){delay(900);page=0}}
    val next=tr("Continuer","متابعة","Continue")
    Scaffold { inset->
        Column(Modifier.padding(inset)) {
            when(page){
                -1->Box(Modifier.fillMaxSize().background(colors.primaryContainer),Alignment.Center){
                    Landscape(Sky.ASR,Modifier.fillMaxWidth().aspectRatio(1.89f))
                    Text("Salat",Modifier.padding(bottom=240.dp),style=fonts.headlineLarge,color=colors.onPrimaryContainer)
                }
                in 0..2->Page {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        Text("Salat",style=fonts.headlineLarge,color=colors.primary)
                        TextButton({page=3}){Text(tr("Passer","تخطي","Skip"))}
                    }
                    Hero(Sky.entries[page*2]){
                        Icon(listOf(Icons.Outlined.WbSunny,Icons.AutoMirrored.Outlined.MenuBook,Icons.Outlined.NightsStay)[page],null,Modifier.size(58.dp))
                    }
                    Text(listOf(tr("Chaque prière à son heure","كل صلاة في وقتها","Every prayer on time"),
                        tr("Le Coran avec vous","القرآن معك","Quran on the go"),tr("Un instant pour le dhikr","وقت للذكر","A moment for dhikr"))[page],style=fonts.headlineLarge)
                    Text(listOf(tr("Choisissez une ville pour calculer les horaires hors connexion.","اختر مدينتك لحساب المواقيت دون اتصال.","Choose a city to calculate times offline."),
                        tr("Reprenez la lecture au dernier verset.","تابع القراءة من آخر آية.","Resume from the last verse."),
                        tr("Retrouvez vos adhkar du matin et du soir.","أذكار الصباح والمساء.","Morning and evening adhkar."))[page])
                    LinearProgressIndicator({(page+1)/3f},Modifier.fillMaxWidth())
                    Action(next){page++}
                    Appearance(vm)
                }
                3->{
                    Toolbar(tr("Votre ville","مدينتك","Your city"),{page--})
                    Box(Modifier.weight(1f)){PlaceOptions(vm,p)}
                    Box(Modifier.padding(16.dp)){Action(next){page++}}
                }
                4->{Toolbar(tr("Autorisations","الأذونات","Permissions"),{page--});Permissions({page++},true)}
                else->{
                    Toolbar(tr("Import Atlas","استيراد Atlas","Atlas import"),{page--})
                    Page {
                        Notice(tr("Aucun réglage partagé","لا إعدادات مشتركة","No shared settings"),
                            tr("Atlas reste inchangé. Vous pourrez régler Salat séparément.","يمكنك ضبط التطبيق بشكل مستقل.","You can configure Salat separately."))
                        Action(tr("Ouvrir Salat","فتح التطبيق","Open Salat")){vm.save("setup",true)}
                    }
                }
            }
        }
    }
}

