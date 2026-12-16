package com.tsouli.salat

import java.io.File
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.json.JSONObject

/**
 * The library must never show invented text: every evidence of guides.json has to exist in the
 * bundled Quran / hadith databases, and each hadith must contain the keyword the step relies on.
 */
class LibraryIntegrityTest {
    private val assets = File("src/main/assets")
    private fun strip(s:String) = s.replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "").replace(Regex("[أإآٱ]"), "ا")

    @Test
    fun hadithCollectionsAreComplete() {
        DriverManager.getConnection("jdbc:sqlite:" + File(assets, "hadith.sqlite").path).use { c ->
            val counts = c.createStatement().executeQuery("SELECT key, count FROM book").let { r -> buildMap { while(r.next()) put(r.getString(1), r.getInt(2)) } }
            assertEquals(setOf("nawawi","qudsi","bukhari","muslim","malik","abudawud","tirmidhi","nasai","ibnmajah"), counts.keys)
            assertTrue(counts.getValue("bukhari") > 7000 && counts.getValue("muslim") > 7000, "Sahihayn complete: $counts")
            val empty = c.createStatement().executeQuery("SELECT count(*) FROM hadith WHERE length(trim(text)) < 10").let { it.next(); it.getInt(1) }
            assertEquals(0, empty, "no empty hadith")
        }
    }

    @Test
    fun everyGuideEvidenceExists() {
        val guides = JSONObject(File(assets, "guides.json").readText()).getJSONArray("guides")
        DriverManager.getConnection("jdbc:sqlite:" + File(assets, "hadith.sqlite").path).use { h ->
        DriverManager.getConnection("jdbc:sqlite:" + File(assets, "quran.sqlite").path).use { q ->
            val hq = h.prepareStatement("SELECT h.text FROM hadith h JOIN book b ON b.id = h.book WHERE b.key = ? AND h.ref = ? ORDER BY h.id LIMIT 1")
            val qq = q.prepareStatement("SELECT count(*) FROM ayah WHERE s = ? AND n = ?")
            var checked = 0
            for(i in 0 until guides.length()) {
                val steps = guides.getJSONObject(i).getJSONArray("steps")
                for(j in 0 until steps.length()) {
                    val ev = steps.getJSONObject(j).getJSONArray("ev")
                    for(k in 0 until ev.length()) {
                        val e = ev.getJSONObject(k)
                        if(e.has("h")) {
                            val (book, num) = e.getString("h").split(':')
                            hq.setString(1, book); hq.setString(2, num)
                            val r = hq.executeQuery()
                            assertTrue(r.next(), "missing hadith ${e.getString("h")}")
                            assertTrue(strip(r.getString(1)).contains(strip(e.getString("k"))), "${e.getString("h")} lacks “${e.getString("k")}”")
                        }
                        if(e.has("q")) {
                            val (s, n) = e.getString("q").split(':').map(String::toInt)
                            qq.setInt(1, s); qq.setInt(2, n)
                            assertEquals(1, qq.executeQuery().let { it.next(); it.getInt(1) }, "missing ayah ${e.getString("q")}")
                        }
                        checked++
                    }
                }
            }
            assertTrue(checked > 60, "checked $checked evidences")
        }}
    }

    @Test
    fun classicalBooksArePresent() {
        DriverManager.getConnection("jdbc:sqlite:" + File(assets, "texts.sqlite").path).use { c ->
            val books = c.createStatement().executeQuery("SELECT key FROM book").let { r -> buildList { while(r.next()) add(r.getString(1)) } }
            assertEquals(listOf("fusul","hisham","qisas"), books)
            val r = c.createStatement().executeQuery("SELECT book, count(*), sum(length(body)) FROM chapter GROUP BY book")
            while(r.next()) assertTrue(r.getInt(2) > 40 && r.getLong(3) > 150_000, "book ${r.getInt(1)}: ${r.getInt(2)} chapters")
        }
    }
}
