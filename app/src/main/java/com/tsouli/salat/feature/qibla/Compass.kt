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
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*


import android.hardware.*
import android.os.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.animation.core.*
import kotlin.math.*

@Composable fun Compass(p:Preferences,go:(String)->Unit) {
    val ctx=LocalContext.current
    val place=p.schedule().place
    val direction=place.direction()
    val sensors=ctx.getSystemService(SensorManager::class.java)
    val sensor=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    var azimuth by remember { mutableStateOf<Double?>(null) }
    var accuracy by remember { mutableIntStateOf(-1) }
    val declination=remember(place){GeomagneticField(place.lat.toFloat(),place.lon.toFloat(),0f,System.currentTimeMillis()).declination}
    DisposableEffect(place,sensor) {
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(s:Sensor?,a:Int){accuracy=a}
            override fun onSensorChanged(e:SensorEvent) {
                val matrix=FloatArray(9)
                SensorManager.getRotationMatrixFromVector(matrix,e.values)
                val data=FloatArray(3)
                SensorManager.getOrientation(matrix,data)
                azimuth=Math.toDegrees(data[0].toDouble())+declination
                accuracy=e.accuracy
            }
        }
        if(sensor!=null)sensors.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
        onDispose{sensors.unregisterListener(listener)}
    }
    val rotation=((direction.degrees-(azimuth?:0.0)+540)%360)-180
    val reliable=accuracy>=SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM && azimuth!=null
    val aligned=reliable&&abs(rotation)<3
    var buzzed by remember{mutableStateOf(false)}
    LaunchedEffect(aligned,abs(rotation)>8) {
        if(aligned&&!buzzed){
            ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(70,VibrationEffect.DEFAULT_AMPLITUDE))
            buzzed=true
        }else if(abs(rotation)>8)buzzed=false
    }
    val ink=colors.primary
    val paper=colors.surface
    val line=colors.outlineVariant
    val gold=colors.onSecondaryContainer
    val north=tr("N","ش","N")
    Page {
        Box(Modifier.fillMaxWidth(),Alignment.Center){CityLine(place,go)}
        Text(when{
            sensor==null->tr("Capteur indisponible","المستشعر غير متاح","Sensor unavailable")
            !reliable->tr("Calibrez la boussole","عاير البوصلة","Calibrate compass")
            aligned->tr("Vous êtes aligné","أنت في اتجاه القبلة","Aligned")
            else->(if(rotation>0)tr("À droite","إلى اليمين","Turn right") else tr("À gauche","إلى اليسار","Turn left"))+" "+amount(abs(rotation).roundToInt(),"°")
        },Modifier.fillMaxWidth(),textAlign=TextAlign.Center,style=fonts.headlineMedium)
        if(sensor!=null) Canvas(Modifier.fillMaxWidth().padding(18.dp).aspectRatio(1f)) {
            val r=size.minDimension/2
            drawCircle(paper)
            drawCircle(if(aligned)ink else line,r-3.dp.toPx(),style=Stroke(3.dp.toPx()))
            rotate(-(azimuth?:0.0).toFloat()){
                repeat(72){i->rotate(i*5f){
                    drawLine(if(i%3==0)ink else line,center-Offset(0f,r*.91f),center-Offset(0f,r*(if(i%3==0).82f else .86f)),2.dp.toPx())
                }}
                drawContext.canvas.nativeCanvas.drawText(north,center.x,center.y-r*.66f,android.graphics.Paint(1).apply{color=ink.toArgb();textSize=18.sp.toPx();textAlign=android.graphics.Paint.Align.CENTER})
            }
            if(reliable)rotate(rotation.toFloat()){
                val pointer=Path().apply {moveTo(center.x,center.y-.68f*r);lineTo(center.x+r*.12f,center.y+r*.06f);lineTo(center.x,center.y);lineTo(center.x-r*.12f,center.y+r*.06f);close()}
                drawPath(pointer,ink)
                rotate(180f){drawPath(pointer,line)}
                drawCircle(gold,r*.055f)
                val pos=center-Offset(.08f*r,.93f*r)
                drawRect(Color(0xff162c2a),pos,androidx.compose.ui.geometry.Size(.16f*r,.16f*r))
                drawLine(Color(0xffffda92),pos+Offset(0f,r*.05f),pos+Offset(.16f*r,r*.05f),4.dp.toPx())
            }
        }
        Panel {
            PairLine(tr("Direction","الاتجاه","Bearing"),amount(direction.degrees,"°"))
            PairLine(tr("Distance","المسافة","Distance"),amount(direction.km.roundToInt(),"km","كم"))
        }
        if(sensor!=null)Action(tr("Calibration","المعايرة","Calibration"),soft=true){go("calibrate")}
    }
}
@Composable fun Calibration(){
    val loop=rememberInfiniteTransition(label="eight")
    val t by loop.animateFloat(0f,(2*PI).toFloat(),infiniteRepeatable(tween(5000,easing=LinearEasing)),label="motion")
    val ink=colors.primary
    Page {
        Text(tr("Décrivez un huit avec le téléphone.","حرّك الهاتف على شكل رقم 8.","Move your phone in a figure eight."))
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.5f)){
            fun point(u:Float)=center+Offset(sin(u)*size.width*.4f,sin(2*u)*size.height*.3f)
            repeat(120){drawCircle(ink,2.dp.toPx(),point(it*2f*PI.toFloat()/120))}
            drawRoundRect(ink,point(t)-Offset(12.dp.toPx(),22.dp.toPx()),androidx.compose.ui.geometry.Size(24.dp.toPx(),44.dp.toPx()),androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
        }
    }
}
