package com.tsouli.salat

import com.tsouli.engine.Schedule
import com.tsouli.engine.cities
import com.tsouli.salat.scheduling.LiveNotifMode
import com.tsouli.salat.scheduling.liveNotifSign
import com.tsouli.salat.scheduling.resolveLiveNotifState
import java.time.Duration
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveNotifTest {
    private val schedule = Schedule(cities.first(), List(6) { 0 }, "MA", false)
    private val times = schedule.times(LocalDate.of(2026, 12, 17))
    private val asr = times[3].toInstant()
    private val maghrib = times[4].toInstant()

    @Test
    fun normalCountdownBeforeNearWindow() {
        val now = asr.minus(Duration.ofMinutes(45))
        val st = resolveLiveNotifState(schedule, now)
        assertEquals(LiveNotifMode.NORMAL, st.mode)
        assertEquals(3, st.prayerIndex)
        assertTrue(st.countDown)
        assertEquals(Duration.ofMinutes(45).toMillis(), st.offsetMillis)
        assertEquals(asr.minus(Duration.ofMinutes(30)), st.nextTransitionAt)
    }

    @Test
    fun redNearAdhanWithin30Minutes() {
        val now = asr.minus(Duration.ofMinutes(25))
        val st = resolveLiveNotifState(schedule, now)
        assertEquals(LiveNotifMode.NEAR_ADHAN, st.mode)
        assertEquals(3, st.prayerIndex)
        assertTrue(st.countDown)
        assertEquals(Duration.ofMinutes(25).toMillis(), st.offsetMillis)
        assertEquals(asr, st.nextTransitionAt)
    }

    @Test
    fun countUpFor30MinutesAfterAdhan() {
        val now = asr.plus(Duration.ofMinutes(12))
        val st = resolveLiveNotifState(schedule, now)
        assertEquals(LiveNotifMode.AFTER_ADHAN, st.mode)
        assertEquals(3, st.prayerIndex)
        assertFalse(st.countDown)
        assertEquals(Duration.ofMinutes(12).toMillis(), st.offsetMillis)
        assertEquals(asr.plus(Duration.ofMinutes(30)), st.nextTransitionAt)
    }

    @Test
    fun switchesToNextPrayerAfter30Minutes() {
        val now = asr.plus(Duration.ofMinutes(31))
        val st = resolveLiveNotifState(schedule, now)
        assertEquals(LiveNotifMode.NORMAL, st.mode)
        assertEquals(4, st.prayerIndex)
        assertTrue(st.countDown)
        assertEquals(maghrib.minus(Duration.ofMinutes(30)), st.nextTransitionAt)
    }

    @Test
    fun timerSigns() {
        assertEquals("-", liveNotifSign(countDown = true))
        assertEquals("+", liveNotifSign(countDown = false))
    }

    @Test
    fun iqamaCountdownTransitionsToAfterAdhanThenNextPrayer() {
        val iqamaAt5Min = resolveLiveNotifState(schedule, asr.plus(Duration.ofMinutes(5)), iqamaMinutesFor = { 15L })
        assertEquals(LiveNotifMode.IQAMA_COUNTDOWN, iqamaAt5Min.mode)
        assertEquals(3, iqamaAt5Min.prayerIndex)
        assertTrue(iqamaAt5Min.countDown)
        assertEquals(Duration.ofMinutes(10).toMillis(), iqamaAt5Min.offsetMillis)
        assertEquals(asr.plus(Duration.ofMinutes(15)), iqamaAt5Min.nextTransitionAt)

        val afterIqamaAt20Min = resolveLiveNotifState(schedule, asr.plus(Duration.ofMinutes(20)), iqamaMinutesFor = { 15L })
        assertEquals(LiveNotifMode.AFTER_ADHAN, afterIqamaAt20Min.mode)
        assertFalse(afterIqamaAt20Min.countDown)
        assertEquals(Duration.ofMinutes(20).toMillis(), afterIqamaAt20Min.offsetMillis)
        assertEquals(asr.plus(Duration.ofMinutes(30)), afterIqamaAt20Min.nextTransitionAt)
    }
}
