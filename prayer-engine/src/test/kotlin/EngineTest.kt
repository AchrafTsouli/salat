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
}
