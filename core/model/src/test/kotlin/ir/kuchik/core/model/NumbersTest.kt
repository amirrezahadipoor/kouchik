package ir.kuchik.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NumbersTest {

    @Test
    fun `converts latin digits and separators to persian`() {
        assertEquals("\u06F1\u066B\u06F4\u06F2", Numbers.toPersian("1.42"))
        assertEquals("\u06F1\u066C\u06F0\u06F0\u06F0", Numbers.toPersian("1,000"))
    }

    @Test
    fun `survives a round trip`() {
        val source = "128.5 MB / 1,024 B"
        assertEquals(source, Numbers.toLatin(Numbers.toPersian(source)))
    }

    @Test
    fun `leaves non numeric text alone`() {
        assertEquals("کوچیک", Numbers.toPersian("کوچیک"))
        assertEquals("Kuchik 42", Numbers.toLatin("Kuchik \u06F4\u06F2"))
    }
}
