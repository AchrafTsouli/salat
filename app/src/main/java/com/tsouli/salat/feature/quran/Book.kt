package com.tsouli.salat.feature

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.*
import java.io.File

data class Surah(val id:Int,val name:String,val latin:String,val count:Int,val meccan:Boolean,val start:Int)
data class Verse(val id:Int,val s:Int,val n:Int,val page:Int,val juz:Int,val hizb:Int,val quarter:Int,val sajda:Boolean,val text:String){
    val ref get()="$s:$n"
}
fun plain(text:String)=text.replace(Regex("[\u0640\u064b-\u065f\u0670\u06d6-\u06ed]"),"").replace(Regex("[ٱإأآ]"),"ا").replace('ى','ي').trim()

@Singleton class Book @Inject constructor(@ApplicationContext private val context:Context) {
    private val db by lazy {
        val f=File(context.noBackupFilesDir,"tanzil-1.sqlite")
        if(!f.exists()){
            val tmp=File(f.parent,"tanzil.tmp")
            context.assets.open("quran.sqlite").use{src->tmp.outputStream().use{src.copyTo(it)}}
            check(tmp.renameTo(f))
        }
        SQLiteDatabase.openDatabase(f.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
    }
    private val tafsirDb by lazy {
        val f=File(context.noBackupFilesDir,"muyassar-1.sqlite")
        if(!f.exists()){
            val tmp=File(f.parent,"muyassar.tmp")
            context.assets.open("tafsir_muyassar.sqlite").use{src->tmp.outputStream().use{src.copyTo(it)}}
            check(tmp.renameTo(f))
        }
        SQLiteDatabase.openDatabase(f.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
    }
    val index:List<Surah> by lazy {
        db.rawQuery("SELECT * FROM surah ORDER BY id",null).use { c->
            buildList{while(c.moveToNext())add(Surah(c.getInt(0),c.getString(1),c.getString(2),c.getInt(3),c.getInt(4)==1,c.getInt(5)))}
        }
    }
    fun verses(where:String="1",vararg params:Any):List<Verse> =
        db.rawQuery("SELECT * FROM ayah WHERE $where ORDER BY id",params.map{it.toString()}.toTypedArray()).use{c->
            buildList {while(c.moveToNext())add(Verse(c.getInt(0),c.getInt(1),c.getInt(2),c.getInt(3),c.getInt(4),c.getInt(5),c.getInt(6),c.getInt(7)==1,c.getString(8)))}
        }
    val all by lazy { verses() }
    fun search(term:String):List<Verse>{
        val words=plain(term).split(Regex("[^ء-ي]+")).filter{it.isNotBlank()}
        if(words.isEmpty())return emptyList()
        return verses("id IN (SELECT docid FROM ayah_fts WHERE ayah_fts MATCH ?)",words.joinToString(" "){"$it*"})
    }
    fun tafsir(verseId:Int):String? =
        tafsirDb.rawQuery("SELECT text FROM tafsir WHERE id = ?", arrayOf(verseId.toString())).use { c ->
            if(c.moveToFirst()) c.getString(0) else null
        }
}
