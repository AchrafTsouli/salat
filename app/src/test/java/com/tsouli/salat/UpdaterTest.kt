package com.tsouli.salat

import com.tsouli.salat.core.update.AppUpdater
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UpdaterTest {
    @Test
    fun semVerComparisonHandlesTagsAndUpdates() {
        assertTrue(AppUpdater.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.1.1", "1.1.0"))
        assertTrue(AppUpdater.isNewerVersion("v2.0", "1.9.9"))
        assertTrue(AppUpdater.isNewerVersion("1.1.0", "1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.9", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0", "1.1.0"))
    }

    @Test
    fun releaseJsonParserExtractsApkAsset() {
        val sample = """
            {
              "tag_name": "v1.2.0",
              "name": "Salat v1.2.0",
              "body": "تحسينات جديدة",
              "draft": false,
              "html_url": "https://github.com/AchrafTsouli/salat/releases/tag/v1.2.0",
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt", "size": 100},
                {"name": "salat-v1.2.0.apk", "browser_download_url": "https://example.com/salat-v1.2.0.apk", "size": 45000000}
              ]
            }
        """.trimIndent()
        val parsed = AppUpdater.parseReleaseJson(sample)
        assertNotNull(parsed)
        assertEquals("v1.2.0", parsed.tag)
        assertEquals("salat-v1.2.0.apk", parsed.apkName)
        assertEquals("https://example.com/salat-v1.2.0.apk", parsed.apkUrl)
        assertEquals(45000000L, parsed.apkSize)
    }
}
