package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
import android.content.Intent
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

@Composable fun RangeSetting(vm:PreferencesModel,p:Preferences,key:String,label:String,default:Int,min:Int,max:Int,unit:String="min") {
    var v by remember(key,p.value(key)){mutableFloatStateOf(p.value(key,default.toString()).toFloat())}
    PairLine(label,amount(v.toInt(),unit,if(unit=="min")"دقيقة" else unit))
    Slider(
        value = v,
        onValueChange = { v = it },
        valueRange = min.toFloat()..max.toFloat(),
        onValueChangeFinished = { vm.save(key, v.toInt()) },
        colors = SliderDefaults.colors(inactiveTrackColor = extras.track)
    )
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
    val modes = listOf("sound", "notify", "mute")
    val curModeIdx = modes.indexOf(p.value("mode$i", "mute")).coerceAtLeast(0)
    val adj = (p.value("adj$i", "0").toIntOrNull() ?: 0).coerceIn(-30, 30)

    Page {
        Hero(Sky.entries[prayers.indexOf(i)]) {
            Text(name(i),style=fonts.titleLarge)
            Text(schedule.times(today)[i].hm(),style=fonts.headlineLarge.tnum())
        }
        Panel {
            Text(tr("Type d’alerte","نوع التنبيه","Alert type"), style = fonts.titleSmall)
            SegmentedBar(
                labels = listOf(AlertName("sound"), AlertName("notify"), AlertName("mute")),
                selectedIndex = curModeIdx,
                onSelect = { vm.save("mode$i", modes[it]) }
            )
            Item(Icons.Outlined.MusicNote,tr("Son de l’adhan","صوت الأذان","Adhan sound"),click={go("sound$i")})
            Toggle(vm,p,"before$i",tr("Rappel avant","تذكير قبل","Reminder before"))
            if(p.value("before$i")=="true") RangeSetting(vm,p,"lead$i",tr("Délai","المدة","Lead time"),10,5,30)
            Toggle(vm,p,"after$i",tr("Rappel si non cochée","تذكير إن لم تسجل","Remind if unchecked"))

            // Precision ±1 min stepper (replaces noisy 60-dot slider)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Ajustement","التعديل","Adjustment"), style = fonts.bodyLarge)
                    Text(tr("Calibrage fin (±1 min)","ضبط دقيق (±1 د)","Fine offset (±1 min)"), style = fonts.bodySmall, color = colors.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(14.dp), color = extras.track) {
                    Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton(
                            onClick = { vm.save("adj$i", (adj - 1).coerceAtLeast(-30)) },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.surface, contentColor = colors.onSurface)
                        ) { Icon(Icons.Outlined.Remove, tr("Moins 1 min","ناقص دقيقة","-1 min")) }
                        Text(
                            (if(adj > 0) "+" else "") + amount(adj, "min", "د", "min"),
                            Modifier.widthIn(min = 64.dp),
                            textAlign = TextAlign.Center,
                            style = fonts.titleSmall.tnum(),
                            color = colors.primary
                        )
                        FilledTonalIconButton(
                            onClick = { vm.save("adj$i", (adj + 1).coerceAtMost(30)) },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.surface, contentColor = colors.onSurface)
                        ) { Icon(Icons.Outlined.Add, tr("Plus 1 min","زائد دقيقة","+1 min")) }
                    }
                }
            }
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
            Text(first.toString(),Modifier.weight(1f),textAlign=TextAlign.Center,style=fonts.titleMedium.tnum())
            IconButton({first=if(week)first.plusWeeks(1) else first.plusMonths(1)}){Icon(Icons.Outlined.ChevronRight,tr("Suivant","التالي","Next"))}
        }
        Action(tr("Partager en image","مشاركة صورة","Share image"),soft=true){shareTable(ctx,schedule.place,headings,rows,LanguageTag(ctx))}
        Panel {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(Modifier.padding(bottom = 6.dp)) { (listOf("#")+headings).forEach{Text(it,Modifier.width(62.dp),style=fonts.labelSmall,color=colors.onSurfaceVariant)} }
                rows.forEach{(d,t)->
                    Row(Modifier.background(if(d==today)colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(8.dp)).padding(vertical=9.dp)){
                        Text(d.dayOfMonth.toString(),Modifier.width(62.dp),style=fonts.bodySmall.tnum())
                        t.forEach{Text(it.hm(),Modifier.width(62.dp),style=fonts.bodySmall.tnum())}
                    }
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
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text(tr("Ville","المدينة","City"))},singleLine=true)
        Panel {
            if(cities.none{it.name.contains(query,true)||it.arabic.contains(query)})Text(tr("Aucun résultat","لا نتائج","No results"))
            cities.filter{it.name.contains(query,true)||it.arabic.contains(query)}.forEach { city->
                Item(Icons.Outlined.LocationOn,if(Language.current=="ar")city.arabic else city.name,click={vm.save("city",city.code)}) {
                    if(city.code==p.schedule().place.code) Icon(Icons.Outlined.Check,null,tint=colors.primary)
                }
            }
        }
        Panel {
            Text(tr("Méthode","طريقة الحساب","Calculation method"),style=fonts.titleMedium)
            listOf("MA" to tr("Maroc","المغرب","Morocco"),"MWL" to tr("Ligue islamique mondiale","رابطة العالم الإسلامي","Muslim World League"),"SA" to tr("Umm al-Qura","أم القرى","Umm al-Qura")).forEach{(code,label)->
                Row(Modifier.fillMaxWidth().clickable{vm.save("method",code)},verticalAlignment=Alignment.CenterVertically){
                    RadioButton(p.schedule().method==code,{vm.save("method",code)});Text(label)
                }
            }
            Toggle(vm,p,"hanafi",tr("Asr hanafite","العصر الحنفي","Hanafi Asr"))
        }
    }
}
