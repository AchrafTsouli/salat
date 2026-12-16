package com.tsouli.engine

import java.time.*
import kotlin.test.*
import kotlin.math.*

class EngineTest {
    @Test fun casablanca(){
        val q=cities.first().direction()
        assertEquals(93.7,q.degrees,0.1)
        assertEquals(4824.0,q.km,1.0)
        val today=LocalDate.of(2026,12,16)
        assertEquals(today,today.lunar(2).gregorian(2))
        val times=Schedule(cities.first()).times(today)
        assertEquals(times.first(),times.imsak().plusMinutes(10))
        assertTrue(times.morning(times.first().toInstant()))
        assertFalse(times.morning(times[3].toInstant()))
    }
    @Test fun ministry(){
        val rows=javaClass.getResourceAsStream("/habous.csv")!!.bufferedReader().readLines()
        assertEquals(644,rows.size)
        val errors=rows.map { line ->
            val v=line.split(',')
            val city=cities.single{it.code==v[1].toInt()}
            val times=Schedule(city).times(LocalDate.parse(v[0]))
            city.code to times.mapIndexed { i,t -> Duration.between(t.toLocalTime(),LocalTime.parse(v[i+2])).toMinutes().toInt() }
        }
        errors.groupBy{it.first}.forEach{(code,group)->
            println("$code "+(0..5).map{i->group.map{it.second[i]}.let{"${it.min()}..${it.max()}"}})
        }
        assertTrue(errors.all { e->e.second.all{abs(it)<=1} })
    }
    @Test fun calendarAndRamadan() {
        val sample = LocalDate.of(2026, 12, 16)
        for (s in -2..2) {
            assertEquals(sample, sample.lunar(s).gregorian(s), "Roundtrip shift=$s")
        }
        val upcoming = upcomingIslamicEvents(sample, 0)
        assertEquals(islamicEvents.size, upcoming.size)
        assertTrue(upcoming.all { it.daysUntil >= 0 })
        val national = upcomingMoroccanHolidays(sample, 0)
        assertEquals(moroccanHolidays.size, national.size)
        // Eid al-Fitr (10/1) and Eid al-Adha (12/10) must never be recommended fasts
        val fitr = Lunar(1448, 10, 1).gregorian(0)
        assertTrue(recommendedFasts(fitr, 0).isEmpty())
        val adha = Lunar(1448, 12, 10).gregorian(0)
        assertTrue(recommendedFasts(adha, 0).isEmpty())
        // Arafat (12/9) must recommend ARAFAT
        val arafat = Lunar(1448, 12, 9).gregorian(0)
        assertTrue(FastKind.ARAFAT in recommendedFasts(arafat, 0))
        // Ramadan detection
        val ramDay27 = Lunar(1448, 9, 27).gregorian(0)
        val r = ramadanStatus(ramDay27, 0)
        assertTrue(r.inRamadan && r.isLastTenNights && r.isOddNight && r.dayOfMonth == 27)
        val beforeRam = ramadanStatus(ramDay27.minusDays(40), 0)
        assertFalse(beforeRam.inRamadan)
        assertTrue(beforeRam.daysUntilStart > 0)
    }
}
