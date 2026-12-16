package com.tsouli.engine

import java.time.*
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoUnit

data class CalendarEvent(
    val id: String,
    val hijriMonth: Int,
    val hijriDay: Int,
    val fr: String,
    val ar: String,
    val en: String,
    val major: Boolean = true
)

data class NationalHoliday(
    val month: Int,
    val day: Int,
    val fr: String,
    val ar: String,
    val en: String
)

data class UpcomingItem(
    val date: LocalDate,
    val lunar: Lunar,
    val daysUntil: Long,
    val fr: String,
    val ar: String,
    val en: String,
    val isNational: Boolean = false,
    val major: Boolean = true
)

data class RamadanStatus(
    val inRamadan: Boolean,
    val hijriYear: Int,
    val dayOfMonth: Int,
    val lengthOfMonth: Int,
    val daysUntilStart: Long,
    val startDate: LocalDate,
    val isLastTenNights: Boolean,
    val isOddNight: Boolean
)

val islamicEvents = listOf(
    CalendarEvent("newyear", 1, 1, "Nouvel an hégirien", "رأس السنة الهجرية", "Islamic New Year", true),
    CalendarEvent("ashura", 1, 10, "Achoura", "عاشوراء", "Ashura", true),
    CalendarEvent("mawlid", 3, 12, "Mawlid an-Nabawi", "المولد النبوي", "Mawlid an-Nabawi", true),
    CalendarEvent("isra", 7, 27, "Isra wal-Miraj", "الإسراء والمعراج", "Isra and Mi'raj", false),
    CalendarEvent("ramadan", 9, 1, "Début du Ramadan", "بداية رمضان", "Start of Ramadan", true),
    CalendarEvent("qadr", 9, 27, "Laylat al-Qadr (nuit du 27)", "ليلة القدر (ليلة 27)", "Laylat al-Qadr (27th night)", true),
    CalendarEvent("fitr", 10, 1, "Aïd al-Fitr", "عيد الفطر", "Eid al-Fitr", true),
    CalendarEvent("arafat", 12, 9, "Jour de Arafat", "يوم عرفة", "Day of Arafat", true),
    CalendarEvent("adha", 12, 10, "Aïd al-Adha", "عيد الأضحى", "Eid al-Adha", true)
)

val moroccanHolidays = listOf(
    NationalHoliday(1, 1, "Nouvel an", "رأس السنة الميلادية", "New Year's Day"),
    NationalHoliday(1, 11, "Manifeste de l’Indépendance", "تقديم وثيقة الاستقلال", "Independence Manifesto"),
    NationalHoliday(1, 14, "Nouvel an amazigh", "رأس السنة الأمازيغية", "Amazigh New Year"),
    NationalHoliday(5, 1, "Fête du Travail", "عيد الشغل", "Labour Day"),
    NationalHoliday(7, 30, "Fête du Trône", "عيد العرش", "Throne Day"),
    NationalHoliday(8, 14, "Allégeance Oued Eddahab", "ذكرى استرجاع وادي الذهب", "Oued Ed-Dahab Day"),
    NationalHoliday(8, 20, "Révolution du Roi et du Peuple", "ثورة الملك والشعب", "Revolution Day"),
    NationalHoliday(8, 21, "Fête de la Jeunesse", "عيد الشباب", "Youth Day"),
    NationalHoliday(11, 6, "Marche Verte", "المسيرة الخضراء", "Green March"),
    NationalHoliday(11, 18, "Fête de l’Indépendance", "عيد الاستقلال", "Independence Day")
)

fun Lunar.monthLength(): Int = HijrahDate.of(year, month, 1).lengthOfMonth()

fun Lunar.isForbiddenFast(): Boolean =
    (month == 10 && day == 1) || (month == 12 && day in 10..13)

fun islamicEventsOn(date: LocalDate, shift: Int = 0): List<CalendarEvent> {
    val l = date.lunar(shift)
    return islamicEvents.filter { it.hijriMonth == l.month && it.hijriDay == l.day }
}

fun moroccanHolidaysOn(date: LocalDate): List<NationalHoliday> =
    moroccanHolidays.filter { it.month == date.monthValue && it.day == date.dayOfMonth }

enum class FastKind { MON_THU, WHITE_DAYS, SHAWWAL, ARAFAT, ASHURA, RAMADAN }

fun recommendedFasts(date: LocalDate, shift: Int = 0): List<FastKind> {
    val l = date.lunar(shift)
    if (l.isForbiddenFast()) return emptyList()
    if (l.month == 9) return listOf(FastKind.RAMADAN)
    val out = mutableListOf<FastKind>()
    if (l.month == 12 && l.day == 9) out.add(FastKind.ARAFAT)
    if (l.month == 1 && l.day in 9..10) out.add(FastKind.ASHURA)
    if (l.month == 10 && l.day >= 2) out.add(FastKind.SHAWWAL)
    if (l.day in 13..15) out.add(FastKind.WHITE_DAYS)
    if (date.dayOfWeek == DayOfWeek.MONDAY || date.dayOfWeek == DayOfWeek.THURSDAY) out.add(FastKind.MON_THU)
    return out
}

fun upcomingIslamicEvents(from: LocalDate, shift: Int = 0): List<UpcomingItem> {
    val cur = from.lunar(shift)
    return islamicEvents.mapNotNull { ev ->
        val candidateYear = listOf(cur.year, cur.year + 1).firstNotNullOfOrNull { y ->
            runCatching {
                val g = Lunar(y, ev.hijriMonth, ev.hijriDay).gregorian(shift)
                if (!g.isBefore(from)) g to Lunar(y, ev.hijriMonth, ev.hijriDay) else null
            }.getOrNull()
        } ?: return@mapNotNull null
        UpcomingItem(
            date = candidateYear.first,
            lunar = candidateYear.second,
            daysUntil = ChronoUnit.DAYS.between(from, candidateYear.first),
            fr = ev.fr, ar = ev.ar, en = ev.en,
            isNational = false, major = ev.major
        )
    }.sortedBy { it.date }
}

fun upcomingMoroccanHolidays(from: LocalDate, shift: Int = 0): List<UpcomingItem> {
    return moroccanHolidays.map { h ->
        var g = LocalDate.of(from.year, h.month, h.day)
        if (g.isBefore(from)) g = g.plusYears(1)
        UpcomingItem(
            date = g,
            lunar = g.lunar(shift),
            daysUntil = ChronoUnit.DAYS.between(from, g),
            fr = h.fr, ar = h.ar, en = h.en,
            isNational = true, major = false
        )
    }.sortedBy { it.date }
}

fun ramadanStatus(today: LocalDate, shift: Int = 0): RamadanStatus {
    val l = today.lunar(shift)
    if (l.month == 9) {
        val start = Lunar(l.year, 9, 1).gregorian(shift)
        val len = l.monthLength()
        return RamadanStatus(
            inRamadan = true,
            hijriYear = l.year,
            dayOfMonth = l.day,
            lengthOfMonth = len,
            daysUntilStart = 0,
            startDate = start,
            isLastTenNights = l.day >= 21,
            isOddNight = l.day in setOf(21, 23, 25, 27, 29)
        )
    }
    val targetYear = if (l.month < 9) l.year else l.year + 1
    val start = Lunar(targetYear, 9, 1).gregorian(shift)
    val len = Lunar(targetYear, 9, 1).monthLength()
    val days = ChronoUnit.DAYS.between(today, start).coerceAtLeast(0)
    return RamadanStatus(
        inRamadan = false,
        hijriYear = targetYear,
        dayOfMonth = 0,
        lengthOfMonth = len,
        daysUntilStart = days,
        startDate = start,
        isLastTenNights = false,
        isOddNight = false
    )
}
