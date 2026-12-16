package com.tsouli.engine

import com.batoulapps.adhan2.*
import com.batoulapps.adhan2.data.DateComponents
import java.time.*
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.math.*

data class Place(val code:Int,val name:String,val arabic:String,val lat:Double,val lon:Double,val zone:String="Africa/Casablanca") {
    init { require(lat in -90.0..90.0 && lon in -180.0..180.0) }
    fun zoneAt(date:LocalDate):ZoneId =
        if(zone=="Africa/Casablanca" && date>=LocalDate.of(2026,9,20)) ZoneOffset.UTC else ZoneId.of(zone)
}
val cities=listOf(
    Place(58,"Casablanca","الدار البيضاء",33.5731,-7.5898),
    Place(1,"Rabat","الرباط",34.0209,-6.8416),
    Place(81,"Fès","فاس",34.0331,-5.0003),
    Place(104,"Marrakech","مراكش",31.6295,-7.9811),
    Place(14,"Tanger","طنجة",35.7595,-5.8340),
    Place(117,"Agadir","أكادير",30.4278,-9.5981),
    Place(31,"Oujda","وجدة",34.6814,-1.9086)
)
val prayers=listOf(0,2,3,4,5)
data class Direction(val degrees:Double,val km:Double)
fun Place.direction(targetLat:Double=21.4225,targetLon:Double=39.8262):Direction {
    val a=Math.toRadians(lat)
    val b=Math.toRadians(targetLat)
    val d=Math.toRadians(targetLon-lon)
    val bearing=Math.toDegrees(atan2(sin(d),cos(a)*tan(b)-sin(a)*cos(d)))
    return Direction((bearing+360)%360,6371.0*acos((sin(a)*sin(b)+cos(a)*cos(b)*cos(d)).coerceIn(-1.0,1.0)))
}
data class Lunar(val year:Int,val month:Int,val day:Int) {
    fun gregorian(shift:Int=0)=LocalDate.from(HijrahDate.of(year,month,day)).minusDays(shift.toLong())
}
fun LocalDate.lunar(shift:Int=0):Lunar {
    val h=HijrahDate.from(plusDays(shift.toLong()))
    return Lunar(h.get(ChronoField.YEAR),h.get(ChronoField.MONTH_OF_YEAR),h.get(ChronoField.DAY_OF_MONTH))
}

data class Schedule(val place:Place,val offsets:List<Int> = List(6){0},val method:String="MA",val hanafi:Boolean=false) {
    // Écarts minimax par ville sur les trois grilles GMT des Habous, octobre à décembre 2026.
    private val calibration:List<Int> get() {
        if(method!="MA") return List(6){0}
        val (rise,set)=when(place.code) {
            1 -> -3 to 4
            104 -> -5 to 6
            31 -> -5 to 6
            else -> -4 to 5
        }
        return listOf(0,rise,5,1,set,0)
    }
    fun times(date:LocalDate):List<ZonedDateTime> {
        val params=when(method) {
            "MWL"->CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
            "SA"->CalculationMethod.UMM_AL_QURA.parameters
            "EG"->CalculationMethod.EGYPTIAN.parameters
            "PK"->CalculationMethod.KARACHI.parameters
            "DU"->CalculationMethod.DUBAI.parameters
            "KW"->CalculationMethod.KUWAIT.parameters
            "QA"->CalculationMethod.QATAR.parameters
            "SG"->CalculationMethod.SINGAPORE.parameters
            "TR"->CalculationMethod.TURKEY.parameters
            "NA"->CalculationMethod.NORTH_AMERICA.parameters
            "MC"->CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters
            else->CalculationMethod.OTHER.parameters.copy(fajrAngle=19.0,ishaAngle=17.0)
        }.copy(madhab=if(hanafi)Madhab.HANAFI else Madhab.SHAFI)
        val pt=PrayerTimes(Coordinates(place.lat,place.lon),DateComponents(date.year,date.monthValue,date.dayOfMonth),params)
        return listOf(pt.fajr,pt.sunrise,pt.dhuhr,pt.asr,pt.maghrib,pt.isha).mapIndexed { i,x ->
            Instant.ofEpochMilli(x.toEpochMilliseconds()).atZone(place.zoneAt(date)).plusMinutes((offsets[i]+calibration[i]).toLong())
        }
    }
    fun period(now:Instant):List<Pair<Int,ZonedDateTime>> {
        val date=now.atZone(place.zoneAt(now.atZone(ZoneOffset.UTC).toLocalDate())).toLocalDate()
        return (-1L..1L).flatMap { delta ->
            val t=times(date.plusDays(delta))
            prayers.map { it to t[it] }
        }.sortedBy { it.second.toInstant() }
    }
}
fun List<ZonedDateTime>.imsak()=first().minusMinutes(10)
fun List<ZonedDateTime>.morning(now:Instant)=now>=first().toInstant() && now<this[3].toInstant()

