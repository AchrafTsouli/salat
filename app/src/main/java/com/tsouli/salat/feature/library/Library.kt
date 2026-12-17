package com.tsouli.salat.feature.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.tsouli.salat.feature.openAssetDb
import com.tsouli.salat.feature.plain
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class HBook(val id:Int, val key:String, val ar:String, val fr:String, val en:String, val count:Int)
data class HSection(val book:Int, val id:Int, val title:String, val first:Int, val last:Int)
data class Hadith(val id:Int, val book:Int, val num:String, val ref:String, val section:Int, val text:String, val grade:String)

data class Evidence(val quran:String?, val hadith:String?, val keyword:String?)
data class GuideStep(val fr:String, val ar:String, val en:String, val evidence:List<Evidence>, val pose:String? = null)
data class Guide(val id:String, val fr:String, val ar:String, val en:String, val steps:List<GuideStep>, val category:String = "faraid", val icon:String = "mosque")

/**
 * Read-only Islamic library bundled in assets:
 * - hadith.sqlite: nine Arabic collections from hadith-api (Unlicense), built by data-tools/hadith.js;
 * - guides.json: step-by-step rulings whose evidence is only referenced (texts come from the
 *   Quran and hadith databases), checked by data-tools/check-guides.js and LibraryIntegrityTest;
 * - texts.sqlite (optional): classical books (sira, stories of the prophets), data-tools/texts.js.
 */
@Singleton class Library @Inject constructor(@ApplicationContext private val context:Context) {
    private val db by lazy { context.openAssetDb("hadith.sqlite", "hadith-1.sqlite") }
    private val texts by lazy { runCatching { context.openAssetDb("texts.sqlite", "texts-1.sqlite") }.getOrNull() }

    val books:List<HBook> by lazy {
        db.rawQuery("SELECT id, key, ar, fr, en, count FROM book ORDER BY id", null).use { c ->
            buildList { while(c.moveToNext()) add(HBook(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getInt(5))) }
        }
    }

    fun sections(book:Int):List<HSection> =
        db.rawQuery("SELECT book, id, title, first, last FROM section WHERE book = ? ORDER BY id", arrayOf(book.toString())).use { c ->
            buildList { while(c.moveToNext()) add(HSection(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3), c.getInt(4))) }
        }

    private fun read(where:String, vararg args:String):List<Hadith> =
        db.rawQuery("SELECT id, book, num, ref, section, text, grade FROM hadith WHERE $where", args).use { c ->
            buildList { while(c.moveToNext()) add(Hadith(c.getInt(0), c.getInt(1), c.getString(2), c.getString(3), c.getInt(4), c.getString(5), c.getString(6) ?: "")) }
        }

    fun hadiths(book:Int, section:Int):List<Hadith> = read("book = ? AND section = ? ORDER BY id", book.toString(), section.toString())
    fun all(book:Int):List<Hadith> = read("book = ? ORDER BY id", book.toString())
    fun byId(id:Int):Hadith? = read("id = ?", id.toString()).firstOrNull()

    /** "bukhari:159" → the hadith as it is usually cited (Muslim: Fuad Abd al-Baqi numbering). */
    fun byRef(ref:String):Hadith? {
        val (key, num) = ref.split(':').takeIf { it.size == 2 } ?: return null
        val book = books.find { it.key == key } ?: return null
        return read("book = ? AND ref = ? ORDER BY id LIMIT 1", book.id.toString(), num).firstOrNull()
    }

    /** Full-text search without diacritics; every word must appear (prefix match). */
    fun search(query:String, limit:Int = 150):List<Hadith> {
        val words = plain(query).split(Regex("\\s+")).filter { it.length >= 2 }
        if(words.isEmpty()) return emptyList()
        val match = words.joinToString(" ") { "$it*" }
        return read("id IN (SELECT docid FROM hadith_fts WHERE hadith_fts MATCH ? LIMIT $limit) ORDER BY id", match)
    }

    /** Same hadith all day, a new one each day, from the short collections first. */
    fun ofTheDay(epochDay:Long):Hadith? {
        val pool = read("book IN (1, 2) ORDER BY id")
        return pool.getOrNull((epochDay % pool.size.coerceAtLeast(1)).toInt())
    }

    val guides:List<Guide> by lazy {
        val root = JSONObject(context.assets.open("guides.json").bufferedReader().use { it.readText() })
        val arr = root.getJSONArray("guides")
        List(arr.length()) { i ->
            val g = arr.getJSONObject(i)
            val steps = g.getJSONArray("steps")
            Guide(
                g.getString("id"), g.getString("fr"), g.getString("ar"), g.getString("en"),
                List(steps.length()) { j ->
                    val s = steps.getJSONObject(j)
                    val ev = s.getJSONArray("ev")
                    GuideStep(
                        s.getString("fr"), s.getString("ar"), s.getString("en"),
                        List(ev.length()) { k ->
                            val e = ev.getJSONObject(k)
                            Evidence(e.optString("q").ifEmpty { null }, e.optString("h").ifEmpty { null }, e.optString("k").ifEmpty { null })
                        },
                        s.optString("pose").ifEmpty { null }
                    )
                },
                g.optString("category", "faraid"),
                g.optString("icon", "mosque")
            )
        }
    }
    val guideNote:Triple<String,String,String> by lazy {
        val n = JSONObject(context.assets.open("guides.json").bufferedReader().use { it.readText() }).getJSONObject("note")
        Triple(n.getString("fr"), n.getString("ar"), n.getString("en"))
    }

    // Classical books (optional asset).
    data class TextBook(val id:Int, val key:String, val ar:String, val fr:String, val en:String, val author:String, val source:String)
    data class Chapter(val book:Int, val id:Int, val title:String, val level:Int)
    val textBooks:List<TextBook> by lazy {
        texts?.rawQuery("SELECT id, key, ar, fr, en, author, source FROM book ORDER BY id", null)?.use { c ->
            buildList { while(c.moveToNext()) add(TextBook(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.getString(6))) }
        } ?: emptyList()
    }
    fun chapters(book:Int):List<Chapter> =
        texts?.rawQuery("SELECT book, id, title, level FROM chapter WHERE book = ? ORDER BY id", arrayOf(book.toString()))?.use { c ->
            buildList { while(c.moveToNext()) add(Chapter(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3))) }
        } ?: emptyList()
    fun chapterText(book:Int, chapter:Int):String =
        texts?.rawQuery("SELECT body FROM chapter WHERE book = ? AND id = ?", arrayOf(book.toString(), chapter.toString()))?.use { c ->
            if(c.moveToFirst()) c.getString(0) else ""
        } ?: ""
}
