package com.tsouli.salat

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HisnIntegrityTest {
    @Test
    fun hisnAndSequenceAssetsAreIntact() {
        val assetsDir = File("src/main/assets")
        val hisnFile = File(assetsDir, "hisn.json")
        val seqFile = File(assetsDir, "sequence.json")
        assertTrue(hisnFile.exists(), "hisn.json must exist")
        assertTrue(seqFile.exists(), "sequence.json must exist")

        val hisnText = hisnFile.readText(Charsets.UTF_8)
        val seqText = seqFile.readText(Charsets.UTF_8)

        assertTrue(hisnText.contains("binwahaf.com"), "Source URL must be present")
        assertTrue(hisnText.contains("\"category\": 27") || hisnText.contains("\"category\":27"), "Morning/evening adhkar present")
        assertTrue(hisnText.contains("\"category\": 25") || hisnText.contains("\"category\":25"), "After prayer adhkar present")
        assertTrue(hisnText.contains("\"category\": 28") || hisnText.contains("\"category\":28"), "Sleep adhkar present")
        assertTrue(hisnText.contains("\"category\": 1") || hisnText.contains("\"category\":1"), "Waking up adhkar present")
        assertTrue(hisnText.contains("\"category\": 15") || hisnText.contains("\"category\":15"), "Adhan adhkar present")
        assertTrue(hisnText.contains("\"category\": 68") || hisnText.contains("\"category\":68"), "Iftar dua present")
        assertTrue(hisnText.contains("\"id\": 1061") || hisnText.contains("\"id\":1061"), "Post-adhan dua 1061 present")
        assertTrue(hisnText.contains("\"refs\""), "Hadith refs must be present")
        assertTrue(hisnText.contains("\"repeats\""), "Repeat counts must be present")

        // Verify sequence.json contains 3 entries
        val items = Regex("\"([^\"]+)\"").findAll(seqText).map { it.groupValues[1] }.toList()
        assertEquals(3, items.size, "Tasbih sequence must have 3 entries")
        items.forEach { assertTrue(hisnText.contains(it), "Sequence item must come verbatim from hisn.json") }
    }
}
