package com.tsouli.salat.core.designsystem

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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*

val colors @Composable get()=MaterialTheme.colorScheme
val fonts @Composable get()=MaterialTheme.typography

@Composable fun Panel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    Surface(modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,color=colors.surface) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable fun Pill(text:String,warm:Boolean=false) {
    Surface(shape=CircleShape,color=if(warm)colors.secondaryContainer else colors.primaryContainer,
        contentColor=if(warm)colors.onSecondaryContainer else colors.onPrimaryContainer) {
        Text(text,Modifier.padding(horizontal=12.dp,vertical=6.dp),style=fonts.labelMedium)
    }
}
@Composable fun PairLine(label:String,value:String) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f)); Spacer(Modifier.width(10.dp))
        Text(value,style=fonts.titleSmall,color=colors.primary)
    }
}
@Composable fun Action(label:String,soft:Boolean=false,danger:Boolean=false,click:()->Unit) {
    Button(click,Modifier.fillMaxWidth().heightIn(min=53.dp),shape=MaterialTheme.shapes.medium,
        colors=ButtonDefaults.buttonColors(
            containerColor=when { danger->colors.error;soft->colors.primaryContainer;else->colors.primary },
            contentColor=when { danger->colors.onError;soft->colors.onPrimaryContainer;else->colors.onPrimary })
    ){ Text(label) }
}
@Composable fun Item(icon:ImageVector,label:String,hint:String="",click:(()->Unit)?=null,end:@Composable ()->Unit={}) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .then(if(click==null)Modifier else Modifier.clickable(onClick=click)).padding(vertical=8.dp),
        horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(colors.primaryContainer,MaterialTheme.shapes.medium),Alignment.Center) {
            Icon(icon,null,tint=colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(label)
            if(hint.isNotEmpty()) Text(hint,style=fonts.bodySmall,color=colors.onSurfaceVariant)
        }
        end()
    }
}
@Composable fun Toolbar(label:String,back:(()->Unit)?=null,actions:@Composable RowScope.()->Unit={}) {
    Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
        if(back!=null) IconButton(back){Icon(if(Language.current=="ar") Icons.Outlined.ArrowForward else Icons.Outlined.ArrowBack,tr("Retour","رجوع","Back"))}
        Text(label,Modifier.weight(1f),style=fonts.headlineMedium)
        actions()
    }
}
@Composable fun Counter(n:Int,total:Int,click:()->Unit) {
    Box(Modifier.size(240.dp).clip(CircleShape).background(colors.surface).clickable(onClick=click),Alignment.Center) {
        CircularProgressIndicator({n.toFloat()/total.coerceAtLeast(1)},Modifier.fillMaxSize(),strokeWidth=10.dp,trackColor=colors.outlineVariant)
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Text(amount(n),style=fonts.headlineLarge.copy(fontSize=56.sp,lineHeight=72.sp))
            Text("/ "+amount(total),color=colors.onSurfaceVariant)
        }
    }
}
@Composable fun Notice(text:String,detail:String="",error:Boolean=false) {
    Column(Modifier.fillMaxWidth().padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Icon(if(error)Icons.Outlined.ErrorOutline else Icons.Outlined.Info,null,Modifier.size(38.dp),tint=if(error)colors.error else colors.primary)
        Text(text,style=fonts.titleMedium,textAlign=TextAlign.Center)
        Text(detail,color=colors.onSurfaceVariant,textAlign=TextAlign.Center)
    }
}
@Composable fun MiniPlayer(label:String,artist:String,playing:Boolean,toggle:()->Unit,next:()->Unit,close:()->Unit) {
    Panel {
        Item(if(playing)Icons.Outlined.Pause else Icons.Outlined.PlayArrow,label,artist,toggle) {
            IconButton(next){Icon(Icons.Outlined.SkipNext,tr("Suivant","التالي","Next"))}
            IconButton(close){Icon(Icons.Outlined.Close,tr("Fermer","إغلاق","Close"))}
        }
    }
}
@Composable fun Ornament(label:String) {
    Surface(shape=CircleShape,border=BorderStroke(1.dp,colors.onSecondaryContainer),color=colors.secondaryContainer) {
        Text("✧   $label   ✧",Modifier.fillMaxWidth().padding(12.dp),textAlign=TextAlign.Center,color=colors.onSecondaryContainer)
    }
}
enum class Sky(val start:Long,val end:Long,val sun:Float) {
    FAJR(0xff253967,0xffed9daf,113f), DOHR(0xff10516c,0xff75cfe5,48f),
    ASR(0xff064e50,0xffeeba64,96f), MAGHRIB(0xff612f47,0xffff8245,119f), ISHA(0xff101932,0xff354575,60f)
}
@Composable fun Landscape(sky:Sky,modifier:Modifier=Modifier) {
    Canvas(modifier) {
        withTransform({
            if(this@Canvas.layoutDirection==LayoutDirection.Rtl) scale(-1f,1f,center)
            scale(size.width/360f,size.height/190f,Offset.Zero)
        }) {
            val start=Color(sky.start)
            drawRect(Brush.horizontalGradient(0f to start,.44f to start,1f to Color(sky.end),endX=360f),size=androidx.compose.ui.geometry.Size(360f,190f))
            val gold=Color(0xffffdc9c)
            if(sky==Sky.ISHA||sky==Sky.FAJR)repeat(36){drawCircle(gold,.55f+it%3*.38f,Offset(160f+it*37%198,12f+it*29%83))}
            val sun=Offset(275f,sky.sun)
            listOf(55f,43f,31f).forEach{drawCircle(gold.copy(alpha=if(it==31f)1f else .12f),it,sun)}
            if(sky==Sky.ISHA)drawCircle(Color(0xff303e67),29f,sun+Offset(10f,-9f))
            fun path(color:Color,d:String)=drawPath(PathParser().parsePathString(d).toPath(),color)
            path(Color(0xff357d77),"M0 190Q85 170 144 148T247 127L360 79V190Z")
            val teal=Color(0xff094747)
            for((x,y) in listOf(322f to 19f,228f to 44f)) translate(x,y){
                path(teal,"M0 133V52l-3-5h4V35l4-13 4 13v12h4l-3 5v81Z")
                path(gold,"M4 39h2v7H4zm0 21h2v12H4z")
            }
            path(teal,"M210 170v-23h30v-11h10c-4-22 17-24 25-38 8 14 29 16 25 38h9v10h39v34Z")
            drawLine(teal,Offset(275f,104f),Offset(275f,89f),1.4f)
            path(teal,"M275 84a5 5 0 1 0 6 5 5 5 0 0 1-6-5")
            repeat(7){path(gold,"M${251+it*7.4} 159v-12q2-7 4 0v12Z")}
            path(Color(0xff083f40),"M0 178Q72 182 127 167T254 162Q315 170 360 140V190H0z")
        }
    }
}
@Composable fun Hero(sky:Sky,content:@Composable ColumnScope.()->Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min=190.dp).clip(MaterialTheme.shapes.large)) {
        Landscape(sky,Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxWidth(.60f).padding(18.dp),verticalArrangement=Arrangement.spacedBy(4.dp),content=content)
        }
    }
}

