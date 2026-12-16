package com.tsouli.salat

import com.tsouli.salat.core.designsystem.AccentPalettes
import com.tsouli.salat.core.designsystem.Day
import com.tsouli.salat.core.designsystem.Night
import com.tsouli.salat.core.designsystem.OledNight
import androidx.compose.ui.graphics.Color
import java.io.File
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
    }
}
