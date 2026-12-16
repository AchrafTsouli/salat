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


import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.saveable.rememberSaveable

@Composable fun SearchBook(vm:PreferencesModel,p:Preferences,marks:Boolean,go:(String)->Unit) {
    var query by rememberSaveable{mutableStateOf("")}
    val roomBookmarks by remember { vm.db.quranUser().bookmarks() }.collectAsState(emptyList())
    val bmMap = remember(roomBookmarks) { roomBookmarks.associateBy { it.verseId } }
    val matches by produceState<List<Verse>?>(null,query,marks,roomBookmarks){
        value=null
        if(!marks)delay(220)
        value=withContext(Dispatchers.IO){
            if(marks) roomBookmarks.mapNotNull { b -> vm.book.all.getOrNull(b.verseId - 1) }
            else vm.book.search(query)
        }
    }
    LazyColumn(Modifier.padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        if(!marks)item {OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text(tr("Rechercher en arabe","ابحث بالعربية","Search in Arabic"))})}
        item {Source()}
        if(matches==null)item{LinearProgressIndicator()}
        if(matches?.isEmpty()==true&&(query.isNotEmpty()||marks))item{Notice(if(marks) tr("Aucun marque-page","لا توجد علامات","No bookmarks") else tr("Aucun résultat","لا نتائج","No results"))}
        items(matches.orEmpty()){v->
            Panel(Modifier.clickable{go("read${v.id}")}){
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Pill(v.ref)
                    if(marks){
                        bmMap[v.id]?.let { b ->
                            Icon(Icons.Outlined.Bookmark,null,tint=Color(listOf(0xff117665,0xffb96527,0xff4960bc)[b.color.coerceIn(0,2)]))
                            Text(b.date, style=fonts.bodySmall, color=colors.onSurfaceVariant)
                        }
                    }
                }
                Hafs(v.text,23,query)
            }
        }
    }
}
@Composable fun Jump(vm:PreferencesModel,go:(String)->Unit){
    var kind by remember{mutableIntStateOf(0)}
    var a by remember{mutableStateOf("1")}
    var b by remember{mutableStateOf("1")}
    val names=listOf(tr("Sourate","سورة","Surah"),tr("Page","صفحة","Page"),tr("Juz","جزء","Juz"))
    Page {
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){names.forEachIndexed{i,label->FilterChip(i==kind,{kind=i},{Text(label)})}}
        OutlinedTextField(a,{a=it.filter(Char::isDigit).take(3)},label={Text(names[kind])})
        if(kind==0)OutlinedTextField(b,{b=it.filter(Char::isDigit).take(3)},label={Text(tr("Verset","الآية","Verse"))})
        val n=a.toIntOrNull()
        val v=vm.book.all.firstOrNull{when(kind){0->it.s==n&&it.n==b.toIntOrNull();1->it.page==n;else->it.juz==n}}
        if(v!=null)Action(tr("Ouvrir","فتح","Open")){go("read${v.id}")}
        else Text(tr("Référence invalide","مرجع غير صالح","Invalid reference"))
    }
}
@Composable fun ReaderSettings(vm:PreferencesModel,p:Preferences){
    Page {
        Panel {
            Toggle(vm,p,"pages",tr("Par page · texte ajustable","حسب الصفحة · خط قابل للتعديل","By page · reflowable text"))
            Toggle(vm,p,"awake",tr("Garder l’écran allumé","إبقاء الشاشة مضاءة","Keep screen on"))
            RangeSetting(vm,p,"size",tr("Taille","الحجم","Size"),28,18,54,"sp")
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf("auto","light","sepia","night").forEachIndexed{i,id->
                    FilterChip(p.value("paper","auto")==id,{vm.save("paper",id)},{Text(tr("Auto/Clair/Sépia/Nuit","تلقائي/فاتح/ورقي/ليلي","Auto/Light/Sepia/Night").split('/')[i])})
                }
            }
        }
        Source()
        val ctx=LocalContext.current
        Text(remember{ctx.assets.open("licenses/tanzil.txt").bufferedReader().use{it.readText()}},style=fonts.bodySmall)
    }
}
