package ir.kuchik.core.model

import androidx.compose.ui.geometry.Rect
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SerializerTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `rect round trips`() {
        val source = Rect(0.1f, 0.2f, 0.9f, 0.8f)
        val encoded = json.encodeToString(RectSerializer, source)
        val decoded = json.decodeFromString(RectSerializer, encoded)
        assertEquals(source.left, decoded.left, 0.0001f)
        assertEquals(source.bottom, decoded.bottom, 0.0001f)
    }

    @Test
    fun `corrupt rect strings never throw`() {
        listOf("", "1", "1,2", "1,2,3", "a,b,c,d", "NaN,NaN,NaN,NaN", "1,2,3,4,5").forEach { raw ->
            val decoded = runCatching { json.decodeFromString(RectSerializer, "\"$raw\"") }
            assertTrue("threw on: $raw", decoded.isSuccess)
        }
    }

    @Test
    fun `rect is clamped into the unit square`() {
        val decoded = json.decodeFromString(RectSerializer, "\"-5,0.5,9,0.2\"")
        assertTrue(decoded.left >= 0f)
        assertTrue(decoded.right <= 1f)
        assertTrue(decoded.bottom >= decoded.top)
    }

    @Test
    fun `long ranges normalise order and survive garbage`() {
        val reversed = json.decodeFromString(LongRangeSerializer, "\"900..100\"")
        assertEquals(100L, reversed.first)
        assertEquals(900L, reversed.last)

        assertEquals(0L..0L, json.decodeFromString(LongRangeSerializer, "\"nonsense\""))
        assertEquals(0L..0L, json.decodeFromString(LongRangeSerializer, "\"10\""))
    }
}
