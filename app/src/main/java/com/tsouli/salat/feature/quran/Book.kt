package com.tsouli.salat.feature

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.Preferences
import com.tsouli.salat.core.datastore.value
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.*
import kotlin.math.abs

data class Surah(val id: Int, val name: String, val latin: String, val count: Int, val meccan: Boolean, val start: Int, val firstPage: Int = 1)
data class Verse(val id: Int, val s: Int, val n: Int, val page: Int, val juz: Int, val hizb: Int, val quarter: Int, val sajda: Boolean, val text: String) {
    val ref get() = "$s:$n"
}
data class MushafLine(val page: Int, val lineNo: Int, val kind: String, val surah: Int, val firstVerseId: Int, val text: String)
data class LineSpan(val start: Int, val end: Int, val verseId: Int)

fun Preferences.riwaya(): String = if (value("riwaya", "warsh") == "hafs") "hafs" else "warsh"
fun Preferences.isMushafMode(): Boolean = value("pages", "true") != "false"
fun Preferences.useWesternDigits(): Boolean = value("numerals", "western") != "arabic"

fun formatMushafNumber(n: Int, western: Boolean): String =
    if (western) n.toString()
    else n.toString().map { ch -> if (ch in '0'..'9') ('\u0660'.code + (ch - '0')).toChar() else ch }.joinToString("")

fun formatLineDigits(text: String, western: Boolean): String {
    if (!western) return text
    return buildString(text.length) {
        for (ch in text) {
            if (ch in '\u0660'..'\u0669') append(('0'.code + (ch.code - 0x0660)).toChar())
            else append(ch)
        }
    }
}

fun plain(text: String): String = buildString(text.length) {
    for (ch in text) {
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

private fun alignNorm(text: String): String = buildString(text.length) {
    for (ch in text) {
        val o = ch.code
        when {
            o in 0x0870..0x0879 -> append('ا')
            ch in "ٱإأآ" -> append('ا')
            ch == 'ى' || ch == 'ے' -> append('ي')
            ch == 'ة' -> append('ه')
            ch == 'ؤ' -> append('و')
            ch == 'ئ' -> append('ي')
            o in 0x064b..0x065f || o in 0x06d6..0x06ed || o in 0x0880..0x08ff || o == 0x0670 || o == 0x0640 || ch == 'ء' || ch == '\u06dd' -> Unit
            o in 0x0621..0x064a -> append(ch)
        }
    }
}

private const val NORM_BASMALA = "بسماللهالرحمنالرحيم"

/**
 * Computes the exact mapping from each Warsh verse ID (Madani count, 6214 verses) to the
 * corresponding Hafs ayah number(s) (Kufi count, 6236 verses) in the same surah. EveryAyah.com
 * indexes all reciters (including Warsh reciters) using Hafs 6236 file numbering, and Tafsir
 * al-Muyassar is also Hafs-indexed.
 */
internal fun buildWarshToHafsMap(warshAll: List<Verse>, hafsAll: List<Verse>): Map<Int, List<Int>> {
    val wBySurah = warshAll.groupBy { it.s }
    val hBySurah = hafsAll.groupBy { it.s }
    val result = HashMap<Int, List<Int>>(warshAll.size)
    for (s in 1..114) {
        val wv = wBySurah[s] ?: continue
        val hv = hBySurah[s] ?: continue
        val wt = wv.map { alignNorm(it.text) }
        val ht = hv.map { v ->
            val t = alignNorm(v.text)
            if (s != 1 && s != 9 && v.n == 1 && t.startsWith(NORM_BASMALA)) t.removePrefix(NORM_BASMALA) else t
        }
        val wCum = IntArray(wt.size + 1)
        for (i in wt.indices) wCum[i + 1] = wCum[i] + wt[i].length
        val hCum = IntArray(ht.size + 1)
        for (i in ht.indices) hCum[i + 1] = hCum[i] + ht[i].length
        val hOffset = if (s == 1) ht[0].length else 0
        val wTotal = wCum.last().coerceAtLeast(1).toDouble()
        val hTotal = (hCum.last() - hOffset).coerceAtLeast(1).toDouble()
        val scale = hTotal / wTotal
        val jStart = if (s == 1) 1 else 0
        for (i in wv.indices) {
            val wStart = wCum[i] * scale + hOffset
            val wEnd = wCum[i + 1] * scale + hOffset
            val matched = ArrayList<Int>(2)
            for (j in jStart until hv.size) {
                val hStart = hCum[j].toDouble()
                val hEnd = hCum[j + 1].toDouble()
                val overlap = minOf(wEnd, hEnd) - maxOf(wStart, hStart)
                val minLen = minOf(wEnd - wStart, hEnd - hStart)
                if (overlap > maxOf(1.5, minLen * 0.35)) matched.add(hv[j].n)
            }
            if (matched.isEmpty()) {
                val mid = (wStart + wEnd) / 2.0
                var best = hv[jStart].n
                var bestDist = Double.MAX_VALUE
                for (j in jStart until hv.size) {
                    val d = abs(((hCum[j] + hCum[j + 1]) / 2.0) - mid)
                    if (d < bestDist) {
                        bestDist = d
                        best = hv[j].n
                    }
                }
                matched.add(best)
            }
            result[wv[i].id] = matched
        }
    }
    return result
}

internal fun buildHafsToWarshMap(
    warshAll: List<Verse>,
    hafsAll: List<Verse>,
    warshToHafs: Map<Int, List<Int>>
): Map<Int, List<Int>> {
    val hafsIdBySN = hafsAll.associate { surahAyahKey(it.s, it.n) to it.id }
    val buckets = HashMap<Int, MutableList<Int>>(hafsAll.size)
    for (wv in warshAll) {
        val hNums = warshToHafs[wv.id] ?: continue
        for (hn in hNums) {
            val hid = hafsIdBySN[surahAyahKey(wv.s, hn)] ?: continue
            val list = buckets.getOrPut(hid) { ArrayList(2) }
            if (wv.n !in list) list.add(wv.n)
        }
    }
    // Hafs 1:1 is Basmala (not a numbered ayah in Warsh); map to Warsh 1:1 as graceful fallback.
    hafsIdBySN[surahAyahKey(1, 1)]?.let { buckets.putIfAbsent(it, mutableListOf(1)) }
    return buckets
}

private val arabicDigits = mapOf('٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4', '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9')
private val ayahMarkerRegex = Regex("\u06dd([٠-٩]+)")

fun surahAyahKey(surah: Int, ayah: Int): Long = (surah.toLong() shl 16) or ayah.toLong()

/**
 * Splits a Mushaf line into exact character spans, each tagged with the exact verse ID it belongs to.
 * Standalone Basmala lines in hafs_pages (surah != 1) return an empty list so they are never
 * erroneously highlighted as ayah 1.
 */
internal fun parseMushafLineSpans(
    line: MushafLine,
    riwaya: String,
    verseIdBySN: Map<Long, Int>,
    maxVerseId: Int
): List<LineSpan> {
    if (line.kind != "line") return emptyList()
    if (riwaya == "hafs" && line.surah != 1 && '\u06dd' !in line.text && line.text.startsWith("بِسۡمِ ٱللَّهِ")) {
        return emptyList()
    }
    val spans = ArrayList<LineSpan>(3)
    var curId = line.firstVerseId
    var pos = 0
    for (m in ayahMarkerRegex.findAll(line.text)) {
        val end = m.range.last + 1
        val num = m.groupValues[1].map { arabicDigits[it] ?: it }.joinToString("").toIntOrNull()
        val id = if (num != null) verseIdBySN[surahAyahKey(line.surah, num)] ?: curId else curId
        if (end > pos) spans.add(LineSpan(pos, end, id))
        curId = id + 1
        pos = end
    }
    val trimmedLen = line.text.trimEnd().length
    if (pos < trimmedLen && curId in 1..maxVerseId) {
        var start = pos
        while (start < trimmedLen && line.text[start].isWhitespace()) start++
        if (start < trimmedLen) spans.add(LineSpan(start, trimmedLen, curId))
    }
    return spans
}

/**
 * Resolves the exact Mushaf page (1..604) where each verse actually renders in `page_line`.
 * SQLite `ayah.page` metadata can differ by ±1 page from the rendered Mushaf lines (e.g., 686
 * Warsh verses and 56 Hafs verses). Using `page_line` as the source of truth keeps audio
 * auto-page-turns, Surah headers, and `ReaderPlayer` 100% synced with the rendered Mushaf.
 */
internal fun resolveActualPages(
    verses: List<Verse>,
    lines: List<MushafLine>,
    riwaya: String
): Map<Int, Int> {
    val bySN = verses.associate { surahAyahKey(it.s, it.n) to it.id }
    val maxId = verses.size
    val out = HashMap<Int, Int>(verses.size)
    for (line in lines) {
        for (sp in parseMushafLineSpans(line, riwaya, bySN, maxId)) {
            out.putIfAbsent(sp.verseId, line.page)
        }
    }
    return out
}

/** Quran database file names, shared by the reader and the verse widget. */
const val HAFS_DB = "tanzil-1.sqlite"

/**
 * Copies a bundled read-only database out of the assets once, then opens it. The copy goes to a
 * temporary file of its own, so the app and a widget copying at the same time cannot mix bytes.
 */
fun Context.openAssetDb(assetName: String, fileName: String): SQLiteDatabase {
    val f = File(noBackupFilesDir, fileName)
    if (!f.exists()) {
        val tmp = File.createTempFile(fileName, ".tmp", noBackupFilesDir)
        try {
            assets.open(assetName).use { src -> tmp.outputStream().use { src.copyTo(it) } }
            check(tmp.renameTo(f))
        } finally {
            tmp.delete()
        }
    }
    return SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
}

@Singleton class Book @Inject constructor(@ApplicationContext private val context: Context) {
    private fun copyAndOpen(assetName: String, fileName: String) = context.openAssetDb(assetName, fileName)

    private val hafsDb by lazy { copyAndOpen("quran.sqlite", HAFS_DB) }
    private val hafsPagesDb by lazy { copyAndOpen("hafs_pages.sqlite", "hafs-pages-1.sqlite") }
    private val warshDb by lazy { copyAndOpen("warsh.sqlite", "warsh-2.sqlite") }
    private val tafsirDb by lazy { copyAndOpen("tafsir_muyassar.sqlite", "muyassar-1.sqlite") }

    private val hafsIndex: List<Surah> by lazy {
        hafsDb.rawQuery("SELECT * FROM surah ORDER BY id", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getInt(0)
                    val start = c.getInt(5)
                    val firstPage = hafsAll.getOrNull(start - 1)?.page ?: 1
                    add(Surah(id, c.getString(1), c.getString(2), c.getInt(3), c.getInt(4) == 1, start, firstPage))
                }
            }
        }
    }
    private val warshIndex: List<Surah> by lazy {
        warshDb.rawQuery("SELECT * FROM surah ORDER BY id", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val start = c.getInt(5)
                    val firstPage = warshAll.getOrNull(start - 1)?.page ?: c.getInt(6)
                    add(Surah(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3), c.getInt(4) == 1, start, firstPage))
                }
            }
        }
    }

    private fun readVerses(db: SQLiteDatabase, where: String = "1", vararg params: Any): List<Verse> =
        db.rawQuery("SELECT * FROM ayah WHERE $where ORDER BY id", params.map { it.toString() }.toTypedArray()).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7) == 1, c.getString(8))
                )
            }
        }

    private fun readAllPageLines(db: SQLiteDatabase): List<MushafLine> =
        db.rawQuery("SELECT page, lineNo, kind, surah, firstVerseId, text FROM page_line ORDER BY page ASC, lineNo ASC", null).use { c ->
            buildList(9200) {
                while (c.moveToNext()) {
                    add(MushafLine(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3), c.getInt(4), c.getString(5)))
                }
            }
        }

    private fun applyActualPages(verses: List<Verse>, pageDb: SQLiteDatabase, riwaya: String): List<Verse> {
        val actual = resolveActualPages(verses, readAllPageLines(pageDb), riwaya)
        return verses.map { v ->
            val pg = actual[v.id]
            if (pg != null && pg != v.page) v.copy(page = pg) else v
        }
    }

    private val hafsAll: List<Verse> by lazy { applyActualPages(readVerses(hafsDb), hafsPagesDb, "hafs") }
    private val warshAll: List<Verse> by lazy { applyActualPages(readVerses(warshDb), warshDb, "warsh") }
    private val warshToHafs: Map<Int, List<Int>> by lazy { buildWarshToHafsMap(warshAll, hafsAll) }
    private val hafsToWarsh: Map<Int, List<Int>> by lazy { buildHafsToWarshMap(warshAll, hafsAll, warshToHafs) }
    private val hafsIdBySN: Map<Long, Int> by lazy { hafsAll.associate { surahAyahKey(it.s, it.n) to it.id } }
    private val warshIdBySN: Map<Long, Int> by lazy { warshAll.associate { surahAyahKey(it.s, it.n) to it.id } }

    // Default properties (kept compatible with Hafs callers)
    val index: List<Surah> get() = hafsIndex
    val all: List<Verse> get() = hafsAll

    fun surahs(riwaya: String): List<Surah> = if (riwaya == "warsh") warshIndex else hafsIndex
    fun versesAll(riwaya: String): List<Verse> = if (riwaya == "warsh") warshAll else hafsAll
    fun verseIdMap(riwaya: String): Map<Long, Int> = if (riwaya == "warsh") warshIdBySN else hafsIdBySN

    fun surahCountFor(surah: Int, numbering: String): Int =
        (if (numbering == "warsh") warshIndex else hafsIndex).getOrNull(surah - 1)?.count ?: 0

    fun audioNumbersFor(displayRiwaya: String, audioNumbering: String, verse: Verse): List<Int> = when {
        displayRiwaya == audioNumbering -> listOf(verse.n)
        displayRiwaya == "warsh" && audioNumbering == "hafs" -> warshToHafs[verse.id] ?: listOf(verse.n)
        displayRiwaya == "hafs" && audioNumbering == "warsh" -> hafsToWarsh[verse.id] ?: listOf(verse.n)
        else -> listOf(verse.n)
    }

    fun pageLines(riwaya: String, page: Int): List<MushafLine> {
        val db = if (riwaya == "warsh") warshDb else hafsPagesDb
        return db.rawQuery(
            "SELECT page, lineNo, kind, surah, firstVerseId, text FROM page_line WHERE page = ? ORDER BY lineNo ASC",
            arrayOf(page.coerceIn(1, 604).toString())
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(MushafLine(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3), c.getInt(4), c.getString(5)))
                }
            }
        }
    }

    fun search(term: String, riwaya: String = "warsh"): List<Verse> {
        val words = plain(term).split(Regex("[^ء-ي]+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val db = if (riwaya == "warsh") warshDb else hafsDb
        return readVerses(db, "id IN (SELECT docid FROM ayah_fts WHERE ayah_fts MATCH ?)", words.joinToString(" ") { "$it*" })
    }

    fun tafsir(verseId: Int): String? =
        tafsirDb.rawQuery("SELECT text FROM tafsir WHERE id = ?", arrayOf(verseId.toString())).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    fun tafsirFor(surah: Int, ayah: Int, riwaya: String = "hafs"): String? {
        val hafsSurah = hafsIndex.getOrNull(surah - 1) ?: return null
        val hafsAyahs = if (riwaya == "warsh") {
            val wid = warshIdBySN[surahAyahKey(surah, ayah)]
            if (wid != null) warshToHafs[wid] ?: listOf(ayah) else listOf(ayah)
        } else {
            listOf(ayah)
        }
        val texts = hafsAyahs.mapNotNull { hn ->
            val clamped = hn.coerceIn(1, hafsSurah.count)
            tafsir(hafsSurah.start + clamped - 1)
        }.distinct()
        return if (texts.isEmpty()) null else texts.joinToString("\n\n")
    }
}
