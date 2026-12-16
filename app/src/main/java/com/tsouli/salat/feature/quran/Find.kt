package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import androidx.compose.runtime.saveable.rememberSaveable

@Composable fun SearchBook(vm:PreferencesModel,p:Preferences,marks:Boolean,go:(String)->Unit) {
    var query by rememberSaveable{mutableStateOf("")}
    val riwaya = p.riwaya()
    val roomBookmarks by remember { vm.db.quranUser().bookmarks() }.collectAsState(emptyList())
    val bmMap = remember(roomBookmarks) { roomBookmarks.associateBy { it.verseId } }
    val matches by produceState<List<Verse>?>(null,query,marks,roomBookmarks,riwaya){
        value=null
        if(!marks)delay(220)
        value=withContext(Dispatchers.IO){
            val all = vm.book.versesAll(riwaya)
            if(marks) roomBookmarks.mapNotNull { b -> all.getOrNull(b.verseId - 1) }
            else vm.book.search(query, riwaya)
        }
    }
    LazyColumn(Modifier.padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        if(!marks)item {OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text(tr("Rechercher en arabe","ابحث بالعربية","Search in Arabic"))})}
        item {Source(riwaya)}
        if(matches==null)item{LinearProgressIndicator()}
        if(matches?.isEmpty()==true&&(query.isNotEmpty()||marks))item{Notice(if(marks) tr("Aucun marque-page","لا توجد علامات","No bookmarks") else tr("Aucun résultat","لا نتائج","No results"))}
        items(matches.orEmpty()){v->
            Panel(Modifier.clickable{go("read${v.id}")}){
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Pill(v.ref)
                    Pill(tr("p. ${v.page}","ص ${v.page}","p. ${v.page}"))
                    if(marks){
                        bmMap[v.id]?.let { b ->
                            Icon(Icons.Outlined.Bookmark,null,tint=Color(listOf(0xff117665,0xffb96527,0xff4960bc)[b.color.coerceIn(0,2)]))
                            Text(b.date, style=fonts.bodySmall, color=colors.onSurfaceVariant)
                        }
                    }
                }
                QuranText(v.text,23,query,riwaya)
            }
        }
    }
}

@Composable fun Jump(vm:PreferencesModel,p:Preferences,go:(String)->Unit){
    val riwaya = p.riwaya()
    val all = remember(riwaya) { vm.book.versesAll(riwaya) }
    var kind by remember{mutableIntStateOf(1)} // Default to Page for Mushaf convenience!
    var a by remember{mutableStateOf("1")}
    var b by remember{mutableStateOf("1")}
    val names=listOf(tr("Sourate","سورة","Surah"),tr("Page","صفحة","Page"),tr("Juz","جزء","Juz"))
    Page {
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){names.forEachIndexed{i,label->FilterChip(i==kind,{kind=i},{Text(label)})}}
        OutlinedTextField(a,{a=it.filter(Char::isDigit).take(3)},Modifier.fillMaxWidth(),label={Text(names[kind])},singleLine=true)
        if(kind==0)OutlinedTextField(b,{b=it.filter(Char::isDigit).take(3)},Modifier.fillMaxWidth(),label={Text(tr("Verset","الآية","Verse"))},singleLine=true)
        val n=a.toIntOrNull()
        val v=when(kind) {
            0 -> all.firstOrNull { it.s == n && it.n == b.toIntOrNull() }
            1 -> if(n != null && n in 1..604) (all.firstOrNull { it.page == n } ?: all.lastOrNull { it.page <= n }) else null
            else -> all.firstOrNull { it.juz == n }
        }
        if(v!=null)Action(tr("Ouvrir · page ${v.page}","فتح · صفحة ${v.page}","Open · page ${v.page}")){
            if(kind==1 && n != null && n in 1..604) go("page$n") else go("read${v.id}")
        }
        else Text(tr("Référence invalide","مرجع غير صالح","Invalid reference"))
    }
}

@Composable fun ReaderSettings(vm:PreferencesModel,p:Preferences){
    val riwaya = p.riwaya()
    val mushafMode = p.isMushafMode()
    Page {
        Panel {
            Text(tr("Récitation (Riwaya)","الرواية","Riwaya"), style=fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = riwaya == "warsh",
                    onClick = { vm.update(mapOf("riwaya" to "warsh", "voice" to "0")) },
                    label = { Text(tr("Warsh ʿan Nafiʿ (Maroc)","ورش عن نافع","Warsh (Morocco)")) }
                )
                FilterChip(
                    selected = riwaya == "hafs",
                    onClick = { vm.update(mapOf("riwaya" to "hafs", "voice" to "3")) },
                    label = { Text(tr("Hafs ʿan ʿAsim","حفص عن عاصم","Hafs")) }
                )
            }
            Text(tr("Affichage","طريقة القراءة","Display mode"), style=fonts.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mushafMode,
                    onClick = { vm.save("pages", "true") },
                    label = { Text(tr("Mushaf · par page (604 p.)","المصحف · صفحة بصفحة","Mushaf · page by page")) }
                )
                FilterChip(
                    selected = !mushafMode,
                    onClick = { vm.save("pages", "false") },
                    label = { Text(tr("Verset par verset","آية بآية","Verse by verse")) }
                )
            }
            Toggle(vm,p,"awake",tr("Garder l’écran allumé","إبقاء الشاشة مضاءة","Keep screen on"), default=true)
            if(!mushafMode) {
                RangeSetting(vm,p,"size",tr("Taille du texte","حجم الخط","Text size"),28,18,54,"sp")
            }
            Text(tr("Papier / thème de lecture","خلفية القراءة","Reading theme"), style=fonts.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf("auto","light","sepia","night").forEachIndexed{i,id->
                    FilterChip(p.value("paper","sepia")==id,{vm.save("paper",id)},{Text(tr("Auto/Clair/Sépia/Nuit","تلقائي/فاتح/ورقي/ليلي","Auto/Light/Sepia/Night").split('/')[i])})
                }
            }
        }
        Source(riwaya)
        val ctx=LocalContext.current
        val licenseFile = if(riwaya=="warsh") "licenses/warsh.txt" else "licenses/tanzil.txt"
        Text(remember(licenseFile){ctx.assets.open(licenseFile).bufferedReader().use{it.readText()}},style=fonts.bodySmall,color=colors.onSurfaceVariant)
    }
}
