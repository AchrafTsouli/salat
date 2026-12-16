package com.tsouli.salat.feature

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.core.datastore.value
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.*
import java.io.File

data class Surah(val id:Int,val name:String,val latin:String,val count:Int,val meccan:Boolean,val start:Int,val firstPage:Int=1)
data class Verse(val id:Int,val s:Int,val n:Int,val page:Int,val juz:Int,val hizb:Int,val quarter:Int,val sajda:Boolean,val text:String){
    val ref get()="$s:$n"
}
data class MushafLine(val page:Int,val lineNo:Int,val kind:String,val surah:Int,val firstVerseId:Int,val text:String)

fun Preferences.riwaya():String = if(value("riwaya","warsh")=="hafs") "hafs" else "warsh"
fun Preferences.isMushafMode():Boolean = value("pages","true") != "false"

fun plain(text:String):String = buildString(text.length) {
    for(ch in text) {
        val o = ch.code
        when {
            o in 0x0870..0x0879 -> append('ا')
            ch in "ٱإأآ" -> append('ا')
            ch == 'ى' || ch == 'ے' -> append('ي')
            o in 0x064b..0x065f || o in 0x06d6..0x06ed || o in 0x0880..0x08ff || o == 0x0670 || o == 0x0640 -> Unit
            else -> append(ch)
        }
    }
}.trim()

/** Quran database file names, shared by the reader and the verse widget. */
const val HAFS_DB = "tanzil-1.sqlite"

/**
 * Copies a bundled read-only database out of the assets once, then opens it. The copy goes to a
 * temporary file of its own, so the app and a widget copying at the same time cannot mix bytes.
 */
fun Context.openAssetDb(assetName:String, fileName:String):SQLiteDatabase {
    val f=File(noBackupFilesDir, fileName)
    if(!f.exists()){
        val tmp=File.createTempFile(fileName, ".tmp", noBackupFilesDir)
        try {
            assets.open(assetName).use{src->tmp.outputStream().use{src.copyTo(it)}}
            check(tmp.renameTo(f))
        } finally { tmp.delete() }
    }
    return SQLiteDatabase.openDatabase(f.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
}

@Singleton class Book @Inject constructor(@ApplicationContext private val context:Context) {
    private fun copyAndOpen(assetName:String, fileName:String) = context.openAssetDb(assetName, fileName)

    private val hafsDb by lazy { copyAndOpen("quran.sqlite", HAFS_DB) }
    private val hafsPagesDb by lazy { copyAndOpen("hafs_pages.sqlite", "hafs-pages-1.sqlite") }
    private val warshDb by lazy { copyAndOpen("warsh.sqlite", "warsh-2.sqlite") }
    private val tafsirDb by lazy { copyAndOpen("tafsir_muyassar.sqlite", "muyassar-1.sqlite") }

    private val hafsIndex:List<Surah> by lazy {
        val firstPages = hafsDb.rawQuery("SELECT s, MIN(page) FROM ayah GROUP BY s", null).use { c ->
            buildMap { while(c.moveToNext()) put(c.getInt(0), c.getInt(1)) }
        }
        hafsDb.rawQuery("SELECT * FROM surah ORDER BY id",null).use { c->
            buildList{
                while(c.moveToNext()) {
                    val id = c.getInt(0)
                    add(Surah(id,c.getString(1),c.getString(2),c.getInt(3),c.getInt(4)==1,c.getInt(5), firstPages[id] ?: 1))
                }
            }
        }
    }
    private val warshIndex:List<Surah> by lazy {
        warshDb.rawQuery("SELECT * FROM surah ORDER BY id",null).use { c->
            buildList{while(c.moveToNext())add(Surah(c.getInt(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4)==1,c.getInt(5),c.getInt(6)))}
        }
    }

    private fun readVerses(db:SQLiteDatabase, where:String="1", vararg params:Any):List<Verse> =
        db.rawQuery("SELECT * FROM ayah WHERE $where ORDER BY id",params.map{it.toString()}.toTypedArray()).use{c->
            buildList {while(c.moveToNext())add(Verse(c.getInt(0),c.getInt(1),c.getInt(2),c.getInt(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getInt(7)==1,c.getString(8)))}
        }

    private val hafsAll:List<Verse> by lazy { readVerses(hafsDb) }
    private val warshAll:List<Verse> by lazy { readVerses(warshDb) }

    // Default properties (kept compatible with Hafs callers)
    val index:List<Surah> get() = hafsIndex
    val all:List<Verse> get() = hafsAll

    fun surahs(riwaya:String):List<Surah> = if(riwaya=="warsh") warshIndex else hafsIndex
    fun versesAll(riwaya:String):List<Verse> = if(riwaya=="warsh") warshAll else hafsAll

    fun pageLines(riwaya:String, page:Int):List<MushafLine> {
        val db = if(riwaya=="warsh") warshDb else hafsPagesDb
        return db.rawQuery(
            "SELECT page, lineNo, kind, surah, firstVerseId, text FROM page_line WHERE page = ? ORDER BY lineNo ASC",
            arrayOf(page.coerceIn(1, 604).toString())
        ).use { c ->
            buildList {
                while(c.moveToNext()) {
                    add(MushafLine(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3), c.getInt(4), c.getString(5)))
                }
            }
        }
    }

    fun search(term:String, riwaya:String="warsh"):List<Verse> {
        val words=plain(term).split(Regex("[^ء-ي]+")).filter{it.isNotBlank()}
        if(words.isEmpty())return emptyList()
        val db = if(riwaya=="warsh") warshDb else hafsDb
        return readVerses(db, "id IN (SELECT docid FROM ayah_fts WHERE ayah_fts MATCH ?)", words.joinToString(" "){"$it*"})
    }

    fun tafsir(verseId:Int):String? =
        tafsirDb.rawQuery("SELECT text FROM tafsir WHERE id = ?", arrayOf(verseId.toString())).use { c ->
            if(c.moveToFirst()) c.getString(0) else null
        }

    fun tafsirFor(surah:Int, ayah:Int):String? {
        val hafsSurah = hafsIndex.getOrNull(surah - 1) ?: return null
        val clampedAyah = ayah.coerceIn(1, hafsSurah.count)
        val hafsId = hafsSurah.start + clampedAyah - 1
        return tafsir(hafsId)
    }
}
