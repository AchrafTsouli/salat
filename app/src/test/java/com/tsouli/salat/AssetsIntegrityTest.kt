package com.tsouli.salat

import com.tsouli.salat.core.designsystem.AccentPalettes
import com.tsouli.salat.core.designsystem.Day
import com.tsouli.salat.core.designsystem.DeepNightTheme
import com.tsouli.salat.core.designsystem.GlassTheme
import com.tsouli.salat.core.designsystem.Night
import com.tsouli.salat.core.designsystem.OledGoldTheme
import com.tsouli.salat.core.designsystem.OledNight
import com.tsouli.salat.core.designsystem.PaperCreamTheme
import com.tsouli.salat.core.designsystem.SkyMosqueTheme
import com.tsouli.salat.feature.MushafLine
import com.tsouli.salat.feature.Verse
import com.tsouli.salat.feature.buildHafsToWarshMap
import com.tsouli.salat.feature.buildWarshToHafsMap
import com.tsouli.salat.feature.parseMushafLineSpans
import com.tsouli.salat.feature.resolveActualPages
import com.tsouli.salat.feature.surahAyahKey
import com.tsouli.salat.feature.voices
import androidx.compose.ui.graphics.Color
import java.io.File
import java.sql.DriverManager
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AssetsIntegrityTest {
    private fun luminance(c: Color): Double {
        fun lin(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun names99AssetMatchesTirmidhi3507() {
        val file = File("src/main/assets/names99.json")
        assertTrue(file.exists(), "names99.json must exist")
        val text = file.readText(Charsets.UTF_8)
        assertTrue(text.contains("3507"), "Must reference Jami at-Tirmidhi 3507")
        val indices = Regex("\"index\"\\s*:\\s*(\\d+)").findAll(text).map { it.groupValues[1].toInt() }.toList()
        assertEquals((1..99).toList(), indices, "Must contain exact indices 1..99")
    }

    @Test
    fun tafsirMuyassarAssetExistsAndNonEmpty() {
        val file = File("src/main/assets/tafsir_muyassar.sqlite")
        assertTrue(file.exists(), "tafsir_muyassar.sqlite must exist")
        assertTrue(file.length() > 1_500_000L, "tafsir_muyassar.sqlite should contain full 6236 ayahs")
    }

    @Test
    fun warshAndMushafAssetsExistAndIntact() {
        assertTrue(File("src/main/assets/warsh.sqlite").exists(), "warsh.sqlite must exist")
        assertTrue(File("src/main/assets/hafs_pages.sqlite").exists(), "hafs_pages.sqlite must exist")
        assertTrue(File("src/main/res/font/warsh.ttf").exists(), "KFGQPC Warsh V30 font must exist")
        val warshLic = File("src/main/assets/licenses/warsh.txt")
        assertTrue(warshLic.exists() && warshLic.readText().contains("King Fahd"), "Warsh license must exist")
    }

    @Test
    fun allAccentPalettesMeetWcagAAContrast() {
        for (p in AccentPalettes) {
            assertTrue(contrast(p.dayPrimary, Color.White) >= 4.5, "Day primary/onPrimary ${p.id}")
            assertTrue(contrast(p.dayOnContainer, p.dayContainer) >= 4.5, "Day container ${p.id}")
            assertTrue(contrast(p.dayPrimary, Day.surface) >= 4.5, "Day primary/surface ${p.id}")
            assertTrue(contrast(p.nightPrimary, p.nightOnPrimary) >= 4.5, "Night primary/onPrimary ${p.id}")
            assertTrue(contrast(p.nightOnContainer, p.nightContainer) >= 4.5, "Night container ${p.id}")
            assertTrue(contrast(p.nightPrimary, Night.surface) >= 4.5, "Night primary/surface ${p.id}")
        }
        assertTrue(contrast(Day.onSurfaceVariant, Day.surface) >= 4.5, "Day secondary text")
        assertTrue(contrast(Night.onSurfaceVariant, Night.surface) >= 4.5, "Night secondary text")
        assertTrue(contrast(OledNight.onSurfaceVariant, OledNight.surface) >= 4.5, "OLED secondary text")
        assertTrue(contrast(Day.onSecondaryContainer, Day.secondaryContainer) >= 4.5, "Day neutral container")
        assertTrue(contrast(Night.onSecondaryContainer, Night.secondaryContainer) >= 4.5, "Night neutral container")
        assertTrue(contrast(Day.onError, Day.error) >= 4.5, "Day crimson error")
        assertTrue(contrast(Night.onError, Night.error) >= 4.5, "Night crimson error")
        assertTrue(contrast(Color(0xff794217), Color(0xfffff0d9)) >= 4.5, "Day warm gold pill")
        assertTrue(contrast(Color(0xffffd197), Color(0xff3d2f22)) >= 4.5, "Night warm gold pill")
        for ((name, scheme) in listOf(
            "glass" to GlassTheme,
            "oled_gold" to OledGoldTheme,
            "sky" to SkyMosqueTheme,
            "deep_night" to DeepNightTheme,
            "paper" to PaperCreamTheme
        )) {
            assertTrue(contrast(scheme.onSurface, scheme.surface) >= 4.5, "$name text/surface")
            assertTrue(contrast(scheme.onSurfaceVariant, scheme.surface) >= 4.5, "$name muted/surface")
            assertTrue(contrast(scheme.primary, scheme.onPrimary) >= 4.5, "$name primary/onPrimary")
            assertTrue(contrast(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5, "$name container")
        }
    }

    @Test
    fun warshToHafsAudioMappingAndMushafSpansAreExact() {
        fun loadVerses(path: String): List<Verse> = DriverManager.getConnection("jdbc:sqlite:$path").use { c ->
            c.createStatement().executeQuery("SELECT id, s, n, page, juz, hizb, quarter, sajda, text FROM ayah ORDER BY id").use { r ->
                buildList {
                    while (r.next()) add(Verse(r.getInt(1), r.getInt(2), r.getInt(3), r.getInt(4), r.getInt(5), r.getInt(6), r.getInt(7), r.getInt(8) == 1, r.getString(9)))
                }
            }
        }
        val warsh = loadVerses("src/main/assets/warsh.sqlite")
        val hafs = loadVerses("src/main/assets/quran.sqlite")
        val map = buildWarshToHafsMap(warsh, hafs)
        assertEquals(warsh.size, map.size)
        // Al-Fatiha: Warsh 1:1 is Al-Hamdu lillah -> Hafs 1:2; Warsh 1:6 & 1:7 -> Hafs 1:7
        assertEquals(listOf(2), map[1])
        assertEquals(listOf(3), map[2])
        assertEquals(listOf(7), map[6])
        assertEquals(listOf(7), map[7])
        // Al-Baqara: Warsh 2:1 (id 8) merges Hafs 2:1 + 2:2; Warsh 2:2 (id 9) -> Hafs 2:3
        assertEquals(listOf(1, 2), map[8])
        assertEquals(listOf(3), map[9])
        // Every non-Basmala Hafs verse (6235 of 6236) is covered
        val covered = buildSet {
            for (v in warsh) for (hn in map.getValue(v.id)) add(surahAyahKey(v.s, hn))
        }
        assertEquals(6235, covered.size)

        // Reverse Hafs -> Warsh map covers all 6236 Hafs verses
        val reverse = buildHafsToWarshMap(warsh, hafs, map)
        assertEquals(hafs.size, reverse.size)
        // Hafs Al-Baqara 2:1 (id 8) and 2:2 (id 9) -> Warsh 2:1; Hafs 2:3 (id 10) -> Warsh 2:2
        assertEquals(listOf(1), reverse[8])
        assertEquals(listOf(1), reverse[9])
        assertEquals(listOf(2), reverse[10])
        // Hafs 1:7 (id 7) -> Warsh 1:6 & 1:7
        assertEquals(listOf(6, 7), reverse[7])
        // Verify EveryAyah reciter numbering config (Abdul Basit Warsh uses Warsh 6214; Yassin/Dosary/Hafs use Hafs 6236)
        assertEquals("hafs", voices.first { it.folder.contains("yassin") }.numbering)
        assertEquals("hafs", voices.first { it.folder.contains("dosary") }.numbering)
        assertEquals("warsh", voices.first { it.folder.contains("warsh_Abdul_Basit") }.numbering)

        // Verify page_line span parsing and exact Mushaf page resolution on both Warsh & Hafs across all 604 pages
        for ((riwaya, pPath, verses) in listOf(
            Triple("warsh", "src/main/assets/warsh.sqlite", warsh),
            Triple("hafs", "src/main/assets/hafs_pages.sqlite", hafs)
        )) {
            val bySN = verses.associate { surahAyahKey(it.s, it.n) to it.id }
            var spanCount = 0
            val allLines = ArrayList<MushafLine>(9200)
            DriverManager.getConnection("jdbc:sqlite:$pPath").use { c ->
                c.createStatement().executeQuery("SELECT page, lineNo, kind, surah, firstVerseId, text FROM page_line ORDER BY page, lineNo").use { r ->
                    while (r.next()) {
                        val line = MushafLine(r.getInt(1), r.getInt(2), r.getString(3), r.getInt(4), r.getInt(5), r.getString(6))
                        allLines.add(line)
                        val spans = parseMushafLineSpans(line, riwaya, bySN, verses.size)
                        for (sp in spans) {
                            assertTrue(sp.start in 0 until sp.end && sp.end <= line.text.length, "$riwaya p=${line.page} l=${line.lineNo} $sp")
                            assertTrue(sp.verseId in 1..verses.size, "$riwaya bad id ${sp.verseId}")
                            spanCount++
                        }
                    }
                }
            }
            assertTrue(spanCount > 13000, "$riwaya spanCount=$spanCount")
            val actualPages = resolveActualPages(verses, allLines, riwaya)
            assertEquals(verses.size, actualPages.size, "$riwaya actualPages must cover every verse")
            if (riwaya == "warsh") {
                // Warsh 17:105 (id 2139) and 2:16 (id 23) render on pages 293 and 4 respectively
                assertEquals(293, actualPages[bySN[surahAyahKey(17, 105)]])
                assertEquals(4, actualPages[bySN[surahAyahKey(2, 16)]])
            }
        }
    }
}
