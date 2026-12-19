package ir.kuchik.core.model

import java.time.Instant
import java.time.ZoneId

data class PersianDate(val year: Int, val month: Int, val day: Int)

object PersianCalendar {

    private val GregorianMonthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    val monthNamesFa = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    val monthNamesEn = listOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand",
    )

    fun fromMillis(millis: Long, zone: ZoneId = ZoneId.systemDefault()): PersianDate {
        val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return fromGregorian(date.year, date.monthValue, date.dayOfMonth)
    }

    fun fromGregorian(year: Int, month: Int, day: Int): PersianDate {
        val shiftedYear = if (month > 2) year + 1 else year
        var days = 355666L + (365L * year) + ((shiftedYear + 3) / 4) -
            ((shiftedYear + 99) / 100) + ((shiftedYear + 399) / 400) + day
        for (index in 0 until month - 1) days += GregorianMonthDays[index]
        var persianYear = (-1595 + 33 * (days / 12053)).toInt()
        days %= 12053
        persianYear += (4 * (days / 1461)).toInt()
        days %= 1461
        if (days > 365) {
            persianYear += ((days - 1) / 365).toInt()
            days = (days - 1) % 365
        }
        return if (days < 186) {
            PersianDate(persianYear, 1 + (days / 31).toInt(), 1 + (days % 31).toInt())
        } else {
            PersianDate(persianYear, 7 + ((days - 186) / 30).toInt(), 1 + ((days - 186) % 30).toInt())
        }
    }

    fun format(millis: Long, fa: Boolean): String {
        val date = fromMillis(millis)
        val month = if (fa) monthNamesFa[date.month - 1] else monthNamesEn[date.month - 1]
        return "${date.day} $month ${date.year}"
    }

    fun short(millis: Long): String {
        val date = fromMillis(millis)
        return "${date.year}/${date.month.toString().padStart(2, '0')}/${date.day.toString().padStart(2, '0')}"
    }
}
