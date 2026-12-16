package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import java.time.*
import kotlinx.coroutines.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import org.json.JSONArray

data class Entry(val id:Int,val category:Int,val title:String,val text:String,val refs:String,val url:String,val repeats:Int)

object HisnData {
    @Volatile private var cached:List<Entry>?=null
    @Volatile private var cachedSeq:List<String>?=null

    fun entries(ctx:Context):List<Entry> = cached ?: synchronized(this) {
        cached ?: run {
            val array=JSONArray(ctx.assets.open("hisn.json").bufferedReader().use{it.readText()})
            List(array.length()){
                val row=array.getJSONObject(it)
                Entry(row.getInt("id"),row.getInt("category"),row.getString("title"),row.getString("text"),row.getString("refs"),row.getString("url"),row.getInt("repeats"))
            }.also { cached = it }
        }
    }

    fun sequence(ctx:Context):List<String> = cachedSeq ?: synchronized(this) {
        cachedSeq ?: run {
            val array=JSONArray(ctx.assets.open("sequence.json").bufferedReader().use{it.readText()})
            List(array.length()){ array.getString(it) }.also { cachedSeq = it }
        }
    }

    fun byId(ctx:Context, id:Int):Entry? = entries(ctx).firstOrNull { it.id == id }
    fun byCategory(ctx:Context, category:Int):List<Entry> = entries(ctx).filter { it.category == category }
}

private fun Context.vibratePulse(ms:Long, amp:Int=VibrationEffect.DEFAULT_AMPLITUDE) {
    runCatching {
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(ms, amp))
    }
}

@Composable fun Adhkar(vm:PreferencesModel,p:Preferences,go:(String)->Unit,group:Int=0) {
    val ctx=LocalContext.current
    val all=remember{HisnData.entries(ctx)}
    val date=LocalDate.now().toString()
    val progressList by remember(date){vm.db.dhikr().progressForDate(date)}.collectAsState(emptyList())
    val favIds by remember{vm.db.dhikr().favorites()}.collectAsState(emptyList())
    val favSet=remember(favIds){favIds.toSet()}
    val scope=rememberCoroutineScope()

    fun countOf(g:Int,e:Entry):Int {
        val roomVal=progressList.firstOrNull{it.groupId==g && it.entryId==e.id}?.count ?: 0
        val prefVal=p.value("dhikr-$date-$g-${e.id}","0").toIntOrNull() ?: 0
        return maxOf(roomVal, prefVal)
    }

    fun isFavorite(id:Int):Boolean = id in favSet || p.value("fav$id")=="true"

    fun toggleFavorite(id:Int) {
        val currentlyFav=isFavorite(id)
        scope.launch {
            if(currentlyFav) {
                vm.db.dhikr().removeFavorite(id)
                vm.save("fav$id", false)
            } else {
                vm.db.dhikr().addFavorite(DhikrFavorite(id))
                vm.save("fav$id", true)
            }
        }
    }

    fun itemsFor(g:Int)=when(g){
        -1->all.filter{isFavorite(it.id)}
        -2->all.filter{it.category==27&&it.id !in setOf(1133,1134,1135)}
        27->all.filter{it.category==27&&it.id!=1137}
        else->all.filter{it.category==g}
    }

    // 4.1 Categories Screen
    if(group==0){
        val categories=remember(all){all.distinctBy{it.category}.sortedBy{it.category}}
        var query by remember{mutableStateOf("")}
        val featuredDouas=listOf(
            Triple(104, Icons.Outlined.Flight, tr("Voyage","السفر","Travel")),
            Triple(49, Icons.Outlined.Favorite, tr("Malade / Guérison","عيادة المريض","Healing")),
            Triple(10, Icons.Outlined.Home, tr("Maison","المنزل","Home")),
            Triple(69, Icons.Outlined.Restaurant, tr("Repas","الطعام","Meals")),
            Triple(12, Icons.Outlined.AccountBalance, tr("Mosquée","المسجد","Mosque")),
            Triple(64, Icons.Outlined.WaterDrop, tr("Pluie","المطر","Rain"))
        )
        LazyColumn(Modifier.padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=20.dp)){
            item{
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    for(g in listOf(27,-2)){
                        val entries=itemsFor(g)
                        val done=entries.count{countOf(g,it)>=it.repeats}
                        val finished=entries.isNotEmpty() && done>=entries.size
                        Panel(Modifier.weight(1f).clickable{go("dhikr$g")}){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                                Icon(if(g==27)Icons.Outlined.WbSunny else Icons.Outlined.NightsStay,null,tint=colors.primary)
                                if(finished) Icon(Icons.Outlined.CheckCircle,tr("Terminé","مكتمل","Done"),tint=colors.primary)
                            }
                            Text(if(g==27)tr("Matin","الصباح","Morning")else tr("Soir","المساء","Evening"),style=fonts.titleLarge)
                            LinearProgressIndicator({done.toFloat()/entries.size.coerceAtLeast(1)},Modifier.fillMaxWidth())
                            Text(if(finished) tr("Terminé","مكتمل","Done")+" · \u2066$done / ${entries.size}\u2069" else "\u2066$done / ${entries.size}\u2069",style=fonts.bodySmall,color=colors.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                Panel {
                    val dailyRows=listOf(
                        Triple(25, Icons.Outlined.WbSunny, tr("Après la prière","بعد الصلاة","After prayer")),
                        Triple(28, Icons.Outlined.Bed, tr("Sommeil","النوم","Sleep")),
                        Triple(1, Icons.Outlined.Alarm, tr("Réveil","الاستيقاظ","Waking up")),
                        Triple(-1, Icons.Outlined.FavoriteBorder, tr("Favoris","المفضلة","Favorites"))
                    )
                    dailyRows.forEach { (g,icon,title) ->
                        val entries=itemsFor(g)
                        val hint=if(g==-1) amount(entries.size,"favoris","مفضلة","favorites") else {
                            val d=entries.count{countOf(g,it)>=it.repeats}
                            "\u2066$d / ${entries.size}\u2069"
                        }
                        Item(icon,title,hint,click={go("dhikr$g")})
                    }
                    Item(Icons.Outlined.Fingerprint,tr("Tasbih","التسبيح","Tasbih"),tr("Compteur plein écran","مسبحة بملء الشاشة","Full-screen counter"),click={go("tasbih")})
                }
            }
            item {
                Text(tr("Douas courantes","أدعية يومية","Daily supplications"),style=fonts.titleMedium)
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    featuredDouas.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (cat,icon,label) ->
                                Panel(Modifier.weight(1f).clickable{go("dhikr$cat")}) {
                                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                        Icon(icon,null,tint=colors.primary)
                                        Text(label,style=fonts.titleSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(tr("Hisn al-Muslim · toutes les catégories","حصن المسلم · جميع الأبواب","Hisn al-Muslim · all categories"),style=fonts.titleMedium)
                OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text(tr("Recherche en arabe","بحث بالعربية","Search in Arabic"))},singleLine=true)
            }
            items(categories.filter{it.category !in listOf(1,25,27,28)&&plain(it.title).contains(plain(query))}){e->
                Panel(Modifier.clickable{go("dhikr${e.category}")}){
                    Text(e.title,Modifier.fillMaxWidth(),style=fonts.bodyLarge.copy(textDirection=TextDirection.Rtl),textAlign=TextAlign.Right)
                }
            }
        }
        return
    }

    // 4.3 Favorites Screen
    if(group==-1) {
        val entries=itemsFor(-1)
        var filter by remember{mutableIntStateOf(0)} // 0=All, 1=Adhkar (1,25,27,28), 2=Douas
        if(entries.isEmpty()){
            Page {
                Notice(tr("Aucun favori","لا مفضلات","No favorites"),
                    tr("Touchez le cœur sur un dhikr pour l’ajouter ici.","المس القلب على أي ذكر لإضافته هنا.","Tap the heart on a dhikr to save it here."))
            }
            return
        }
        val filtered=entries.filter {
            when(filter) {
                1 -> it.category in setOf(1,25,27,28)
                2 -> it.category !in setOf(1,25,27,28)
                else -> true
            }
        }
        LazyColumn(Modifier.padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=20.dp)) {
            item {
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    listOf(tr("Tous","الكل","All"),tr("Adhkar","أذكار","Adhkar"),tr("Douas","أدعية","Douas")).forEachIndexed { idx,lbl ->
                        FilterChip(filter==idx,{filter=idx},{Text(lbl)})
                    }
                }
            }
            if(filtered.isEmpty()) {
                item { Notice(tr("Aucun favori dans cette catégorie","لا مفضلات في هذا القسم","No favorites here")) }
            }
            items(filtered,key={it.id}) { item ->
                Panel(Modifier.clickable{go("dhikr${item.category}")}) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Pill(item.title.take(28))
                        Spacer(Modifier.weight(1f))
                        IconButton({toggleFavorite(item.id)}) {
                            Icon(Icons.Outlined.Favorite,tr("Retirer des favoris","إزالة من المفضلة","Remove favorite"),tint=colors.primary)
                        }
                    }
                    Text(item.text,style=fonts.titleMedium.copy(textDirection=TextDirection.Rtl,lineHeight=34.sp),textAlign=TextAlign.Right,modifier=Modifier.fillMaxWidth())
                    Text(item.refs,style=fonts.bodySmall.copy(textDirection=TextDirection.Rtl),color=colors.onSurfaceVariant)
                }
            }
        }
        return
    }

    // 4.2 Reading Adhkar Screen
    val entries=itemsFor(group)
    if(entries.isEmpty()){Notice(tr("Aucun dhikr","لا توجد أذكار","No adhkar"));return}
    val done=entries.count{countOf(group,it)>=it.repeats}
    val allDone=done>=entries.size
    var index by remember(group){mutableIntStateOf(entries.indexOfFirst{countOf(group,it)<it.repeats}.coerceAtLeast(0))}
    var showReview by remember(group){mutableStateOf(false)}

    if(allDone && !showReview) {
        Page {
            LinearProgressIndicator({1f},Modifier.fillMaxWidth())
            Panel {
                Column(Modifier.fillMaxWidth().padding(vertical=16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.CheckCircle,null,Modifier.size(54.dp),tint=colors.primary)
                    Text(when(group) {
                        27 -> tr("Adhkar du matin terminés","أتممت أذكار الصباح","Morning adhkar complete")
                        -2 -> tr("Adhkar du soir terminés","أتممت أذكار المساء","Evening adhkar complete")
                        else -> tr("Série terminée","اكتملت الأذكار","All adhkar complete")
                    },style=fonts.headlineMedium,textAlign=TextAlign.Center)
                    Pill("\u2066${entries.size} / ${entries.size}\u2069")
                    Action(tr("Relire","مراجعة","Review"),soft=true){ showReview=true; index=0 }
                    Action(tr("Réinitialiser aujourd’hui","إعادة الضبط لليوم","Reset today"),soft=true){
                        scope.launch {
                            vm.db.dhikr().resetGroup(date, group)
                            entries.forEach { vm.save("dhikr-$date-$group-${it.id}", "0") }
                            index=0
                        }
                    }
                }
            }
        }
        return
    }

    val item=entries[index.coerceIn(0,entries.lastIndex)]
    val favorite=isFavorite(item.id)
    val num=countOf(group,item)
    val itemDone=num>=item.repeats

    fun increment(){
        if(num < item.repeats) {
            val nextVal=(num+1).coerceAtMost(item.repeats)
            scope.launch {
                vm.db.dhikr().saveProgress(DhikrProgress(date, group, item.id, nextVal))
            }
            ctx.vibratePulse(if(nextVal==item.repeats) 55L else 18L)
            if(nextVal==item.repeats && index < entries.lastIndex) {
                scope.launch {
                    delay(450)
                    index=(index+1).coerceAtMost(entries.lastIndex)
                }
            }
        }
    }

    key(item.id){
        Page {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator({done.toFloat()/entries.size.coerceAtLeast(1)},Modifier.weight(1f))
                Text("\u2066$done / ${entries.size}\u2069",style=fonts.labelMedium,color=colors.onSurfaceVariant)
            }
            Panel(Modifier.clickable{increment()}){
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Pill("\u2066${index+1} / ${entries.size}\u2069")
                    Spacer(Modifier.width(8.dp))
                    Text(item.title,Modifier.weight(1f),style=fonts.bodySmall,color=colors.onSurfaceVariant,maxLines=1)
                    IconButton({toggleFavorite(item.id)}){
                        Icon(if(favorite)Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            tr("Favori","مفضل","Favorite"),
                            tint=if(favorite)colors.primary else colors.onSurfaceVariant)
                    }
                }
                Text(item.text,style=fonts.titleLarge.copy(textDirection=TextDirection.Rtl,lineHeight=42.sp),textAlign=TextAlign.Right,modifier=Modifier.fillMaxWidth())
                Box(Modifier.fillMaxWidth(),Alignment.Center){
                    if(itemDone) {
                        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(160.dp).background(colors.primaryContainer,CircleShape),Alignment.Center) {
                                Icon(Icons.Outlined.Check,tr("Dhikr terminé","اكتمل الذكر","Dhikr complete"),Modifier.size(64.dp),tint=colors.onPrimaryContainer)
                            }
                            Pill(tr("Dhikr terminé","اكتمل الذكر","Dhikr complete"))
                        }
                    } else {
                        Counter(num,item.repeats){increment()}
                    }
                }
                Text(
                    if(itemDone) tr("Passez au suivant ou réinitialisez.","انتقل للتالي أو أعد العدّ.","Continue to next or reset.")
                    else tr("Touchez la carte pour compter","المس البطاقة للعدّ","Tap the card to count"),
                    Modifier.fillMaxWidth(),textAlign=TextAlign.Center,style=fonts.bodySmall,color=colors.onSurfaceVariant
                )
                Text(item.refs,style=fonts.bodySmall.copy(textDirection=TextDirection.Rtl),color=colors.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    TextButton({ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.url)))}){Text("حصن المسلم · binwahaf.com")}
                    if(num>0) TextButton({
                        scope.launch {
                            vm.db.dhikr().saveProgress(DhikrProgress(date, group, item.id, 0))
                            vm.save("dhikr-$date-$group-${item.id}", "0")
                        }
                    }){Text(tr("Réinitialiser","إعادة","Reset"))}
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                TextButton({index--},enabled=index>0){Text(tr("Précédent","السابق","Previous"))}
                TextButton({index++},enabled=index<entries.lastIndex){Text(tr("Suivant","التالي","Next"))}
            }
        }
    }
}
