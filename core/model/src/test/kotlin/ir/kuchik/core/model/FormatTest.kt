package ir.kuchik.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun `bytes rolls up to the next unit instead of printing 1000`() {
        assertEquals("1.0 MB", Format.bytes(999_700))
        assertEquals("1.00 GB", Format.bytes(999_700_000))
        assertEquals("995 KB", Format.bytes(994_900))
        assertEquals("1.0 MB", Format.bytes(995_200))
    }

    @Test
    fun `bytes never shows a negative size`() {
        assertEquals("0 B", Format.bytes(-5))
        assertEquals("0 B", Format.bytes(0))
    }

    @Test
    fun `bytes picks a readable unit`() {
        assertEquals("1.42 GB", Format.bytes(1_420_000_000))
        assertEquals("8.2 MB", Format.bytes(8_200_000))
        assertEquals("12 B", Format.bytes(12))
    }

    @Test
    fun `saved percent is clamped and survives a zero baseline`() {
        assertEquals(0, Format.savedPercent(0, 0))
        assertEquals(0, Format.savedPercent(-10, 5))
        assertEquals(50, Format.savedPercent(100, 50))
        // a result bigger than the source must not surface as -20%
        assertEquals(0, Format.savedPercent(100, 120))
        assertEquals(100, Format.savedPercent(100, 0))
    }

    @Test
    fun `duration grows into hours`() {
        assertEquals("1:15:00", Format.duration(4_500_000))
        assertEquals("2:14", Format.duration(134_000))
        assertEquals("1.5s", Format.duration(1_500))
        assertEquals("0ms", Format.duration(-3))
    }
}
