package com.tsouli.salat.feature

import com.tsouli.salat.*
import com.tsouli.salat.core.database.*
import com.tsouli.salat.core.datastore.*
import com.tsouli.salat.core.designsystem.*
import com.tsouli.engine.*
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
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.work.*

fun Preferences.voice():Int {
    val saved = value("voice", "")
    if(saved.isEmpty()) return if(riwaya()=="warsh") 0 else 3
    return (saved.toIntOrNull() ?: 0).coerceIn(voices.indices)
}
@Composable fun Voice.label()=if(Language.current=="ar")ar else name
@Composable fun PlayerControls(vm:PreferencesModel,p:Preferences,go:(String)->Unit,short:Boolean=false) {
    val state by Audio.state.collectAsState()
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val ctx=LocalContext.current
    val id=(if(state.id==0)(pos?.verseId ?: 1) else state.id).coerceIn(1, allVerses.size)
    val v=allVerses[id-1]
    fun command(action:String)=Audio.command(ctx,action,riwaya=riwaya)
    if(short){
        if(state.id!=0)MiniPlayer(v.ref,voices[state.voice].label(),state.playing,{command("toggle")},{command("next")},{command("close")})
        return
    }
    Page {
        Hero(Sky.ISHA){
            Text(surahList[v.s-1].name,style=fonts.titleLarge)
            Text(v.ref)
            Text(voices[if(state.id==0)p.voice() else state.voice].label())
        }
        if(state.loading)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(state.error)Text(tr("Lecture impossible. Vérifiez le réseau.","تحقق من الاتصال.","Cannot play. Check the network."),color=colors.error)
        QuranText(v.text, riwaya = riwaya)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            TextButton({command("speed")}){Text(amount(state.speed,"×"))}
            IconButton({command("prev")}){Icon(Icons.Outlined.SkipPrevious,tr("Précédent","السابق","Previous"))}
            IconButton({if(state.id==0||state.error)Audio.command(ctx,"play",id,p.voice(),riwaya=riwaya)else command("toggle")}){
                Icon(if(state.playing)Icons.Outlined.Pause else Icons.Outlined.PlayArrow,if(state.playing)"Pause" else tr("Écouter","استماع","Play"))
            }
            IconButton({command("next")}){Icon(Icons.Outlined.SkipNext,tr("Suivant","التالي","Next"))}
            IconButton({command("close")}){Icon(Icons.Outlined.Close,tr("Arrêter","إيقاف","Stop"))}
        }
        Panel {
            Item(Icons.Outlined.Mic,tr("Récitateur","القارئ","Reciter"),voices[p.voice()].label(),{go("voices")})
            Item(Icons.Outlined.Repeat,tr("Répétition","التكرار","Repeat"),click={go("repeat$id")})
            Item(Icons.Outlined.Download,tr("Téléchargements","التنزيلات","Downloads"),click={go("downloads")})
        }
        Source(riwaya)
        Text("Audio · everyayah.com",style=fonts.bodySmall)
    }
}
@Composable fun Voices(vm:PreferencesModel,p:Preferences) {
    val ctx=LocalContext.current
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val id=(pos?.verseId ?: 1).coerceIn(1, allVerses.size)
    val group=surahList[allVerses[id-1].s-1]
    val state by Audio.state.collectAsState()
    var filter by remember { mutableIntStateOf(0) } // 0=All, 1=Warsh, 2=Hafs
    Page {
        Text(group.name,style=fonts.headlineMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(tr("Tous","الكل","All"), tr("Warsh","ورش","Warsh"), tr("Hafs","حفص","Hafs")).forEachIndexed { idx, lbl ->
                FilterChip(filter==idx, { filter=idx }, { Text(lbl) })
            }
        }
        voices.forEachIndexed{i,voice->
            if(filter==1 && voice.riwaya!="warsh") return@forEachIndexed
            if(filter==2 && voice.riwaya!="hafs") return@forEachIndexed
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically){
                    RadioButton(p.voice()==i,{vm.save("voice",i)})
                    Text(voice.label(),Modifier.weight(1f))
                    Pill(if(voice.riwaya=="warsh") tr("Warsh","ورش","Warsh") else tr("Hafs","حفص","Hafs"), voice.riwaya=="warsh")
                    val active=state.voice==i&&state.playing
                    IconButton({if(active)Audio.command(ctx,"close") else Audio.command(ctx,"play",id,i,id,riwaya=riwaya)}){
                        Icon(if(active)Icons.Outlined.Pause else Icons.Outlined.PlayArrow,tr("Extrait","مقطع","Preview"))
                    }
                }
                GetSurah(group,i)
            }
        }
    }
}
@Composable fun GetSurah(surah:Surah,i:Int){
    val ctx=LocalContext.current
    val work=WorkManager.getInstance(ctx)
    val key="surah-$i-${surah.id}"
    val info by remember(key){work.getWorkInfosForUniqueWorkFlow(key)}.collectAsState(emptyList())
    val current=info.firstOrNull{!it.state.isFinished}
    val count=remember(info){ctx.dir(i,surah.id).listFiles()?.count{it.extension=="mp3"}?:0}
    if(current!=null){
        val n=current.progress.getInt("n",count)
        LinearProgressIndicator({n.toFloat()/surah.count},Modifier.fillMaxWidth())
        TextButton({work.cancelUniqueWork(key)}){Text(tr("Annuler","إلغاء","Cancel")+" $n / ${surah.count}")}
    }else if(count>=surah.count)Pill(tr("Téléchargé","تم التنزيل","Downloaded"))
    else {
        if(info.firstOrNull()?.state==WorkInfo.State.FAILED)Text(tr("Échec du téléchargement","فشل التنزيل","Download failed"),color=colors.error)
        TextButton({
            val task=OneTimeWorkRequestBuilder<CacheSurah>().addTag("audio-cache").setInputData(workDataOf("voice" to i,"s" to surah.id,"count" to surah.count))
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            work.enqueueUniqueWork(key,ExistingWorkPolicy.KEEP,task)
        }){Text(tr("Télécharger","تنزيل","Download")+" · "+surah.name)}
    }
}
@Composable fun Downloads(vm:PreferencesModel,p:Preferences){
    val ctx=LocalContext.current
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    var tick by remember{mutableIntStateOf(0)}
    val jobs by remember{WorkManager.getInstance(ctx).getWorkInfosByTagFlow("audio-cache")}.collectAsState(emptyList())
    val files by produceState<List<Pair<Int,Surah>>>(emptyList(),tick,jobs,riwaya){
        value=withContext(Dispatchers.IO){voices.indices.flatMap{i->surahList.filter{ctx.dir(i,it.id).listFiles()?.any{file->file.extension=="mp3"}==true}.map{i to it}}}
    }
    var remove by remember{mutableStateOf<Pair<Int,Surah>?>(null)}
    val pos by remember { vm.db.quranUser().position() }.collectAsState(null)
    val group=surahList[allVerses[(pos?.verseId ?: 1).coerceIn(1, allVerses.size)-1].s-1]
    LazyColumn(Modifier.padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        item{key(tick){Panel{Text(voices[p.voice()].label());GetSurah(group,p.voice())}}}
        if(files.isEmpty()&&jobs.none{!it.state.isFinished})item{Notice(tr("Aucun fichier","لا ملفات","No files"))}
        items(files){(i,s)->
            val bytes=ctx.dir(i,s.id).listFiles()?.sumOf{it.length()}?:0
            Panel {
                Item(Icons.Outlined.MusicNote,s.name,voices[i].label()+" · "+amount(bytes/1048576.0,"Mo","م.ب","MB"),{Audio.command(ctx,"play",s.start,i,riwaya=riwaya)}){
                    IconButton({remove=i to s}){Icon(Icons.Outlined.Delete,tr("Supprimer","حذف","Delete"))}
                }
            }
        }
    }
    remove?.let{(i,s)->
        Dialog({remove=null}){
            Panel {
                Text(s.name+" · "+voices[i].label())
                Action(tr("Supprimer","حذف","Delete"),danger=true){
                    WorkManager.getInstance(ctx).cancelUniqueWork("surah-$i-${s.id}")
                    ctx.dir(i,s.id).listFiles()?.filter{it.extension=="mp3"}?.forEach{it.delete()}
                    tick++;remove=null
                }
            }
        }
    }
}
@Composable fun Repeat(vm:PreferencesModel,p:Preferences,id:Int,go:(String)->Unit){
    val ctx=LocalContext.current
    val riwaya = p.riwaya()
    val allVerses = remember(riwaya) { vm.book.versesAll(riwaya) }
    val surahList = remember(riwaya) { vm.book.surahs(riwaya) }
    val v=allVerses[id.coerceIn(1, allVerses.size)-1]
    val group=surahList[v.s-1]
    var from by remember{mutableIntStateOf(v.n)}
    var end by remember{mutableIntStateOf(v.n)}
    Page {
        Text(group.name,style=fonts.headlineMedium)
        Panel {
            PairLine(tr("Début","البداية","Start"),amount(from))
            Slider(from.toFloat(),{from=it.toInt();end=maxOf(end,from)},valueRange=1f..group.count.toFloat(),steps=(group.count-2).coerceAtLeast(0))
            PairLine(tr("Fin","النهاية","End"),amount(end))
            Slider(end.toFloat(),{end=maxOf(from,it.toInt())},valueRange=1f..group.count.toFloat(),steps=(group.count-2).coerceAtLeast(0))
            RangeSetting(vm,p,"loops",tr("Répétitions","التكرار","Repeats"),3,1,20,"×")
            RangeSetting(vm,p,"gap",tr("Pause","الفاصل","Pause"),2,0,15,"s")
        }
        Action(tr("Écouter","استماع","Play")){
            Audio.command(ctx,"play",group.start+from-1,p.voice(),group.start+end-1,p.value("loops","3").toInt(),p.value("gap","2").toInt(),riwaya=riwaya)
            go("audio")
        }
    }
}
