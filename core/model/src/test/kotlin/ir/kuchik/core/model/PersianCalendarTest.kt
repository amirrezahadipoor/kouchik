package ir.kuchik.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PersianCalendarTest {

    @Test
    fun `known reference dates`() {
        assertEquals(PersianDate(1405, 1, 1), PersianCalendar.fromGregorian(2026, 3, 21))
        assertEquals(PersianDate(1357, 11, 22), PersianCalendar.fromGregorian(1979, 2, 11))
        assertEquals(PersianDate(1378, 10, 11), PersianCalendar.fromGregorian(2000, 1, 1))
        assertEquals(PersianDate(1403, 12, 30), PersianCalendar.fromGregorian(2025, 3, 20))
    }

    @Test
    fun `leap year adds the sixth esfand day`() {
        assertEquals(30, PersianCalendar.fromGregorian(2025, 3, 20).day)
        assertEquals(PersianDate(1404, 1, 1), PersianCalendar.fromGregorian(2025, 3, 21))
    }

    @Test
    fun `short form is zero padded and stable`() {
        val date = PersianCalendar.fromGregorian(2026, 12, 18)
        assertEquals("1405/09/27", PersianCalendar.short(dateToMillis(2026, 12, 18)))
        assertEquals(9, date.month)
        assertEquals(27, date.day)
    }

    private fun dateToMillis(year: Int, month: Int, day: Int): Long =
        java.time.LocalDate.of(year, month, day)
            .atStartOfDay(java.time.ZoneId.of("UTC"))
            .toInstant()
            .toEpochMilli()
}
