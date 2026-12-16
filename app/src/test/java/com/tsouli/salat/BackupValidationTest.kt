package com.tsouli.salat

import com.tsouli.salat.feature.invalidBackupPreference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackupValidationTest {
    /** Preferences as the app itself writes them: every one must be accepted. */
    private val valid = mapOf(
        "setup" to "true", "city" to "gps", "gpsLabel" to "Casablanca",
        "lat" to "33.5731", "lon" to "-7.5898", "zone" to "Africa/Casablanca",
        "adj0" to "0", "adj3" to "-2", "shift" to "1", "method" to "MA",
        "loops" to "3", "gap" to "2", "size" to "28", "verse" to "255",
        "duration" to "20", "fridayDuration" to "40", "lead2" to "10", "volume4" to "60",
        "fav1061" to "true", "last_backup" to "16/12/2026 · 21:00",
    )

    @Test
    fun appBackupIsAccepted() {
        assertNull(invalidBackupPreference(valid))
        // A city instead of GPS: no coordinates needed
        assertNull(invalidBackupPreference(mapOf("city" to "1", "setup" to "true")))
    }

    @Test
    fun valuesThatWouldCrashTheAppAreRefused() {
        assertEquals("lat", invalidBackupPreference(valid + ("lat" to "abc")))
        assertEquals("lon", invalidBackupPreference(valid + ("lon" to "200")))
        assertEquals("zone", invalidBackupPreference(valid + ("zone" to "Mars/Base")))
        assertEquals("adj3", invalidBackupPreference(valid + ("adj3" to "2.5")))
        assertEquals("shift", invalidBackupPreference(valid + ("shift" to "")))
        assertEquals("duration", invalidBackupPreference(valid + ("duration" to "vingt")))
        assertEquals("volume4", invalidBackupPreference(valid + ("volume4" to "fort")))
        assertEquals("lat/lon", invalidBackupPreference(valid - "lat"))
    }
}
