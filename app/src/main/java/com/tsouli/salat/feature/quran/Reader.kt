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
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import android.content.*
import android.net.Uri
import android.app.Activity
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.flow.*
import com.tsouli.salat.R

@Composable fun Hafs(text:String,size:Int=27,highlight:String=""){
    val pattern=plain(highlight)
    val annotated=buildAnnotatedString{
        append(text)
        if(pattern.isNotBlank())Regex("\\S+").findAll(text).forEach{
            if(plain(it.value).startsWith(pattern))addStyle(SpanStyle(background=colors.secondaryContainer,color=colors.onSecondaryContainer),it.range.first,it.range.last+1)
        }
    }
    Text(annotated,Modifier.fillMaxWidth(),style=TextStyle(fontFamily=FontFamily(Font(R.font.hafs)),fontSize=size.sp,
        textDirection=TextDirection.Rtl,textAlign=TextAlign.Center,lineHeight=(size*1.95).sp))
}
@Composable fun Source(){
    val ctx=LocalContext.current
    TextButton({ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://tanzil.net/")))}) {
        Text("© Tanzil Project · tanzil.net",style=fonts.bodySmall)
    }
}
@Composable fun Index(vm:PreferencesModel,p:Preferences,go:(String)->Unit) {
    val book=vm.book
    val loaded by produceState(false){withContext(Dispatchers.IO){book.index;book.all};value=true}
    if(!loaded){CircularProgressIndicator();return}
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val last=(pos?.verseId ?: p.value("verse","1").toInt()).coerceIn(1,6236)
    val verse=book.all[last-1]
    val names=listOf(tr("Sourates","السور","Surahs"),tr("Juz","الأجزاء","Juz"),tr("Hizb","الأحزاب","Hizb"),tr("Quarts","الأرباع","Quarters"),tr("Pages","الصفحات","Pages"))
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var query by rememberSaveable{mutableStateOf("")}
    val heads=remember(tab,query){
        if(tab==0)book.index.filter{it.latin.contains(query,true)||plain(it.name).contains(plain(query))||it.id.toString()==query}.map{book.all[it.start-1]}
        else book.all.distinctBy{when(tab){1->it.juz;2->it.hizb;3->it.quarter;else->it.page}}
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=18.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        item {
            Hero(Sky.ASR) {
                Text(tr("Reprendre la lecture","متابعة القراءة","Continue reading"),style=fonts.labelMedium)
                Hafs(book.index[verse.s-1].name,24)
                Text(verse.ref+" · p. "+verse.page)
                TextButton({go("read$last")}){Text(tr("Lire","اقرأ","Read"),color=Color.White)}
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceAround){
                listOf("search","goto","marks","khatm","hifz","readerSettings").forEachIndexed{i,k->
                    IconButton({go(k)}){Icon(listOf(Icons.Outlined.Search,Icons.Outlined.MyLocation,Icons.Outlined.Bookmark,Icons.Outlined.EventNote,Icons.Outlined.Psychology,Icons.Outlined.Settings)[i],listOf(tr("Rechercher","بحث","Search"),tr("Aller à","انتقال إلى","Go to"),tr("Marque-pages","العلامات","Bookmarks"),tr("Khatm","الختمة","Khatm"),tr("Mémorisation","الحفظ","Hifz"),tr("Lecture","القراءة","Reading"))[i])}
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                names.forEachIndexed{i,label->FilterChip(i==tab,{tab=i;query=""},{Text(label)})}
            }
            if(tab==0)OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text(tr("Nom ou numéro","الاسم أو الرقم","Name or number"))},singleLine=true)
            Source()
        }
        itemsIndexed(heads){i,v->
            val surah=book.index[v.s-1]
            Surface(onClick={go("read${v.id}")},shape=MaterialTheme.shapes.large,color=colors.surface){
                Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Pill((if(tab==0)surah.id else i+1).toString())
                    Column(Modifier.weight(1f)){
                        Text(if(tab==0)surah.latin else names[tab]+" "+(i+1),style=fonts.titleSmall)
                        Text(if(tab==0)(if(surah.meccan)tr("Mecquoise","مكية","Meccan") else tr("Médinoise","مدنية","Medinan"))+" · "+amount(surah.count,"versets","آيات","verses") else v.ref,color=colors.onSurfaceVariant,style=fonts.bodySmall)
                    }
                    Box(Modifier.width(115.dp)){Hafs(surah.name,22)}
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun Reading(vm:PreferencesModel,p:Preferences,first:Int,go:(String)->Unit) {
    val book=vm.book
    val all by produceState<List<Verse>>(emptyList()){value=withContext(Dispatchers.IO){book.index;book.all}}
    if(all.isEmpty()){CircularProgressIndicator();return}
    val ctx=LocalContext.current
    val window=(ctx as Activity).window
    DisposableEffect(p.value("awake")){
        if(p.value("awake")=="true")window.addFlags(128)
        onDispose{window.clearFlags(128)}
    }
    val playback by Audio.state.collectAsState()
    val bookmarks by remember { vm.db.quranUser().bookmarks() }.collectAsState(emptyList())
    val bookmarkedMap = remember(bookmarks) { bookmarks.associateBy { it.verseId } }
    val scope = rememberCoroutineScope()
    val state=rememberLazyListState(initialFirstVisibleItemIndex=first-1)
    var menu by remember{mutableStateOf<Verse?>(null)}
    var tafsirVerse by remember{mutableStateOf<Verse?>(null)}
    val theme=p.value("paper","auto")
    val size=p.value("size","28").toInt()
    val pages=p.value("pages")=="true"
    val palette=when(theme){"light"->Day;"sepia"->Day.copy(surface=Color(0xfffbefcf),background=Color(0xfff4e4bb));"night"->Night;else->colors}
    MaterialTheme(colorScheme=palette){
        Surface(Modifier.fillMaxSize(),color=colors.background){
            Column{
                val current by remember{derivedStateOf{all[state.firstVisibleItemIndex]}}
                val pager=rememberPagerState(initialPage=all[first-1].page-1){604}
                val visible=if(pages)all.first{it.page==pager.currentPage+1} else current
                LaunchedEffect(playback.id){
                    if(playback.id>0){
                        if(pages)pager.scrollToPage(all[playback.id-1].page-1)
                        else state.scrollToItem(playback.id-1)
                    }
                }
                LaunchedEffect(visible.id){
                    vm.db.quranUser().savePosition(ReadingPosition(1, visible.id, System.currentTimeMillis()))
                    vm.db.quranUser().saveReadingLog(ReadingLog(LocalDate.now().toString(), visible.page))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=15.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(book.index[visible.s-1].name,style=fonts.titleMedium)
                        Text(tr("Juz","الجزء","Juz")+" "+visible.juz+" · "+tr("Hizb","الحزب","Hizb")+" "+visible.hizb+" · "+visible.page,style=fonts.bodySmall)
                    }
                    IconButton({go("audio")}){Icon(Icons.Outlined.Headphones,tr("Écoute","الاستماع","Listening"))}
                    IconButton({go("readerSettings")}){Icon(Icons.Outlined.Settings,tr("Lecture","القراءة","Reading"))}
                    IconButton({go("marks")}){Icon(Icons.Outlined.Bookmarks,tr("Marque-pages","العلامات","Bookmarks"))}
                }
                if(pages) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
                    val frameGold = Color(0xffbe9858)
                    HorizontalPager(pager,Modifier.weight(1f)){j->
                        val pageNum = j + 1
                        val verses=remember(j){all.filter{it.page==pageNum}}
                        val isLeft = pageNum % 2 == 0
                        Surface(
                            Modifier.fillMaxSize().padding(horizontal=12.dp, vertical=6.dp)
                                .border(1.5.dp, frameGold, RoundedCornerShape(10.dp)),
                            shape=RoundedCornerShape(10.dp),
                            color=colors.surface
                        ) {
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp, vertical=16.dp),
                                verticalArrangement=Arrangement.spacedBy(8.dp)
                            ) {
                                verses.forEach { v->
                                    if(v.n==1) {
                                        Ornament(book.index[v.s-1].name)
                                    }
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .background(if(playback.id==v.id) colors.primaryContainer else Color.Transparent, RoundedCornerShape(8.dp))
                                            .clickable{menu=v}
                                            .padding(vertical=4.dp)
                                    ) {
                                        Hafs(v.text + " ﴿${v.n}﴾", size)
                                        if(v.sajda) {
                                            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                                                Pill(tr("Sajda · ${v.ref}","سجدة · ${v.ref}","Sajda · ${v.ref}"), true)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "$pageNum",
                                    Modifier.fillMaxWidth(),
                                    textAlign=TextAlign.Center,
                                    style=fonts.titleSmall,
                                    color=colors.primary
                                )
                            }
                        }
                    }
                }else LazyColumn(Modifier.weight(1f),state,contentPadding=PaddingValues(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    items(all,key={it.id}){v->
                        Column {
                            if(v.n==1)Ornament(book.index[v.s-1].name)
                            Panel(Modifier.combinedClickable(onClick={},onLongClick={menu=v})){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Pill(v.ref)
                                    if(v.sajda)Pill(tr("Sajda","سجدة","Sajda"),true)
                                    Spacer(Modifier.weight(1f))
                                    if(bookmarkedMap.containsKey(v.id))Icon(Icons.Outlined.Bookmark,null,tint=Color(listOf(0xff117665,0xffb96527,0xff4960bc)[(bookmarkedMap[v.id]?.color ?: 0).coerceIn(0,2)]))
                                    IconButton({menu=v}){Icon(Icons.Outlined.MoreHoriz,tr("Options","خيارات","Options"))}
                                }
                                if(playback.id==v.id)Surface(color=colors.primaryContainer){Hafs(v.text,size)}else Hafs(v.text,size)
                            }
                        }
                    }
                }
                PlayerControls(vm,p,go,true)
                Source()
            }
        }
    }
    menu?.let { v->
        val existing = bookmarkedMap[v.id]
        Dialog(onDismissRequest={menu=null}){
            Panel {
                Text(v.ref,style=fonts.titleLarge)
                Row(horizontalArrangement=Arrangement.SpaceEvenly,modifier=Modifier.fillMaxWidth()){
                    listOf(0xff117665,0xffb96527,0xff4960bc).forEachIndexed{i,c->
                        IconButton({scope.launch{vm.db.quranUser().saveBookmark(Bookmark(v.id, i, LocalDate.now().toString()))};menu=null}){Icon(Icons.Outlined.Bookmark,tr("Marquer","حفظ","Bookmark")+" "+(i+1),tint=Color(c))}
                    }
                }
                if(existing!=null)Action(tr("Retirer","إزالة","Remove"),soft=true){scope.launch{vm.db.quranUser().removeBookmark(v.id)};menu=null}
                Item(Icons.Outlined.Headphones,tr("Écouter ici","استمع من هنا","Play here"),click={Audio.command(ctx,"play",v.id,p.voice());menu=null})
                Item(Icons.Outlined.Repeat,tr("Répéter","تكرار","Repeat"),click={menu=null;go("repeat${v.id}")})
                Item(Icons.Outlined.Psychology,tr("Mémoriser (Hifz)","إضافة للحفظ","Add to Hifz"),click={
                    scope.launch{vm.db.hifz().save(HifzItem(v.id, v.s, v.n, 0, LocalDate.now().toString()))}
                    menu=null; go("hifz")
                })
                Item(Icons.Outlined.AutoStories,tr("Tafsir (Al-Muyassar)","التفسير الميسر","Tafsir (Al-Muyassar)"),click={tafsirVerse=v;menu=null})
                Item(Icons.Outlined.ContentCopy,tr("Copier","نسخ","Copy"),click={
                    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(v.ref,v.text+"\n"+v.ref+" · Tanzil Project · https://tanzil.net"))
                    menu=null
                })
                Item(Icons.Outlined.Share,tr("Partager une image","مشاركة صورة","Share image"),click={shareVerse(ctx,v);menu=null})
            }
        }
    }
    tafsirVerse?.let { v ->
        val tafsirText by produceState<String?>(null, v.id) {
            value = withContext(Dispatchers.IO) { vm.book.tafsir(v.id) }
        }
        Dialog(onDismissRequest = { tafsirVerse = null }) {
            Panel {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Pill("${vm.book.index[v.s - 1].name} · ${v.ref}")
                        Spacer(Modifier.weight(1f))
                        TextButton({ tafsirVerse = null }) { Text(tr("Fermer","إغلاق","Close")) }
                    }
                    Hafs(v.text, 22)
                    HorizontalDivider()
                    Text(
                        tafsirText ?: tr("Chargement…","جارٍ التحميل…","Loading…"),
                        Modifier.fillMaxWidth(),
                        style = fonts.bodyLarge.copy(textDirection = TextDirection.Rtl, lineHeight = 30.sp),
                        textAlign = TextAlign.Right
                    )
                    Text(
                        "التفسير الميسر · مجمع الملك فهد (quranenc.com)",
                        Modifier.fillMaxWidth(),
                        style = fonts.labelSmall.copy(textDirection = TextDirection.Rtl),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Right
                    )
                }
            }
        }
    }
}
private fun shareVerse(ctx:Context,v:Verse) {
    val paint=android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{
        typeface=ctx.resources.getFont(R.font.hafs); textSize=60f;color=0xff153934.toInt()
    }
    val layout=android.text.StaticLayout.Builder.obtain(v.text,0,v.text.length,paint,940)
        .setTextDirection(android.text.TextDirectionHeuristics.RTL).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setLineSpacing(24f,1f).build()
    val bmp=android.graphics.Bitmap.createBitmap(1080,layout.height+260,android.graphics.Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(bmp).apply{
        drawColor(0xfff9f8f2.toInt());translate(70f,85f);layout.draw(this)
        drawText(v.ref+"   ·   Tanzil Project   ·   https://tanzil.net",0f,layout.height+90f,android.graphics.Paint(1).apply{textSize=31f;color=0xff056859.toInt()})
    }
    val file=java.io.File(java.io.File(ctx.cacheDir,"share").apply{mkdirs()},"verse.png")
    file.outputStream().use{bmp.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    val uri=androidx.core.content.FileProvider.getUriForFile(ctx,"com.tsouli.salat.files",file)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),null))
}


