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


@Composable fun RangeSetting(vm:PreferencesModel,p:Preferences,key:String,label:String,default:Int,min:Int,max:Int,unit:String="min") {
    var v by remember(key,p.value(key)){mutableFloatStateOf(p.value(key,default.toString()).toFloat())}
    PairLine(label,amount(v.toInt(),unit,if(unit=="min")"دقيقة" else unit))
    Slider(v,{v=it},valueRange=min.toFloat()..max.toFloat(),steps=max-min-1,onValueChangeFinished={vm.save(key,v.toInt())})
}
@Composable fun Toggle(vm:PreferencesModel,p:Preferences,key:String,label:String,default:Boolean=false) {
    Row(verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f))
        Switch(p.value(key,default.toString()).toBoolean(),{vm.save(key,it)})
    }
}
@Composable fun Detail(vm:PreferencesModel,p:Preferences,i:Int,go:(String)->Unit){
    val schedule=p.schedule()
    val today=LocalDate.now(schedule.place.zoneAt(LocalDate.now()))
    Page {
        Hero(Sky.entries[prayers.indexOf(i)]) {
            Text(name(i),style=fonts.titleLarge)
            Text(schedule.times(today)[i].hm(),style=fonts.headlineLarge)
        }
        Panel {
            listOf("sound","notify","mute").forEach{mode->
                Row(Modifier.fillMaxWidth().clickable{vm.save("mode$i",mode)},verticalAlignment=Alignment.CenterVertically){
                    RadioButton(p.value("mode$i","mute")==mode,null)
                    Text(AlertName(mode),Modifier.padding(10.dp))
                }
            }
            Item(Icons.Outlined.MusicNote,tr("Son de l’adhan","صوت الأذان","Adhan sound"),click={go("sound$i")})
            Toggle(vm,p,"before$i",tr("Rappel avant","تذكير قبل","Reminder before"))
            if(p.value("before$i")=="true")RangeSetting(vm,p,"lead$i",tr("Délai","المدة","Lead time"),10,5,30)
            Toggle(vm,p,"after$i",tr("Rappel si non cochée","تذكير إن لم تسجل","Remind if unchecked"))
            RangeSetting(vm,p,"adj$i",tr("Ajustement","التعديل","Adjustment"),0,-30,30)
        }
    }
}
@Composable fun Timetable(p:Preferences,week:Boolean){
    val schedule=remember(p){p.schedule()}
    val today=LocalDate.now(schedule.place.zoneAt(LocalDate.now()))
    var first by remember{mutableStateOf(if(week)today.with(DayOfWeek.MONDAY) else today.withDayOfMonth(1))}
    val rows=remember(first,schedule){List(if(week)7 else first.lengthOfMonth()){ val d=first.plusDays(it.toLong()); d to schedule.times(d)}}
    val ctx=LocalContext.current
    val headings=(0..5).map{name(it)}
    Page {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton({first=if(week)first.minusWeeks(1) else first.minusMonths(1)}){Icon(Icons.Outlined.ChevronLeft,tr("Précédent","السابق","Previous"))}
            Text(first.toString(),Modifier.weight(1f),textAlign=TextAlign.Center)
            IconButton({first=if(week)first.plusWeeks(1) else first.plusMonths(1)}){Icon(Icons.Outlined.ChevronRight,tr("Suivant","التالي","Next"))}
        }
        Action(tr("Partager en image","مشاركة صورة","Share image"),soft=true){shareTable(ctx,schedule.place,headings,rows,LanguageTag(ctx))}
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Row { (listOf("#")+headings).forEach{Text(it,Modifier.width(62.dp),style=fonts.labelSmall)} }
            rows.forEach{(d,t)->
                Row(Modifier.background(if(d==today)colors.primaryContainer else colors.surface).padding(vertical=9.dp)){
                    Text(d.dayOfMonth.toString(),Modifier.width(62.dp))
                    t.forEach{Text(it.hm(),Modifier.width(62.dp),style=fonts.bodySmall)}
                }
            }
        }
    }
}
private fun LanguageTag(context:android.content.Context)=context.resources.configuration.locales[0].language
private fun shareTable(context:android.content.Context,place:Place,names:List<String>,rows:List<Pair<LocalDate,List<ZonedDateTime>>>,lang:String) {
    val image=android.graphics.Bitmap.createBitmap(1360,180+rows.size*66,android.graphics.Bitmap.Config.ARGB_8888)
    val canvas=android.graphics.Canvas(image)
    val ink=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=0xff10483e.toInt();textSize=34f}
    canvas.drawColor(0xfff9f8f2.toInt())
    canvas.drawText((if(lang=="ar")place.arabic else place.name)+" · "+rows.first().first+" – "+rows.last().first,40f,65f,ink)
    names.forEachIndexed{i,n->canvas.drawText(n,170f+194*i,135f,ink)}
    rows.forEachIndexed{j,(date,times)->
        val y=201f+j*66
        canvas.drawText(date.dayOfMonth.toString(),40f,y,ink)
        times.forEachIndexed{i,t->canvas.drawText(t.hm(),170f+194*i,y,ink)}
    }
    val dir=java.io.File(context.cacheDir,"share").apply{mkdirs()}
    val file=java.io.File(dir,"salat.png")
    file.outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    val uri=androidx.core.content.FileProvider.getUriForFile(context,"com.tsouli.salat.files",file)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),null))
}
@Composable fun PlaceOptions(vm:PreferencesModel,p:Preferences) {
    var query by remember{mutableStateOf("")}
    Page {
        Gps(vm,p)
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text(tr("Ville","المدينة","City"))})
        Panel {
            if(cities.none{it.name.contains(query,true)||it.arabic.contains(query)})Text(tr("Aucun résultat","لا نتائج","No results"))
            cities.filter{it.name.contains(query,true)||it.arabic.contains(query)}.forEach { city->
                Item(Icons.Outlined.LocationOn,if(Language.current=="ar")city.arabic else city.name,click={vm.save("city",city.code)}) {
                    if(city.code==p.schedule().place.code) Icon(Icons.Outlined.Check,null)
                }
            }
        }
        Panel {
            Text(tr("Méthode","طريقة الحساب","Calculation method"),style=fonts.titleMedium)
            listOf("MA" to tr("Maroc","المغرب","Morocco"),"MWL" to tr("Ligue islamique mondiale","رابطة العالم الإسلامي","Muslim World League"),"SA" to tr("Umm al-Qura","أم القرى","Umm al-Qura")).forEach{(code,label)->
                Row(verticalAlignment=Alignment.CenterVertically){RadioButton(p.schedule().method==code,{vm.save("method",code)});Text(label)}
            }
            Toggle(vm,p,"hanafi",tr("Asr hanafite","العصر الحنفي","Hanafi Asr"))
        }
    }
}


