package ir.kuchik.core.model

import androidx.compose.ui.geometry.Rect
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object RectSerializer : KSerializer<Rect> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Rect", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Rect) {
        encoder.encodeString("${value.left},${value.top},${value.right},${value.bottom}")
    }

    override fun deserialize(decoder: Decoder): Rect {
        // Stored data can be truncated or come from an older build: never let a
        // bad string escape as IndexOutOfBoundsException / NumberFormatException.
        val parts = decoder.decodeString().split(',')
        if (parts.size != 4) return Rect.Zero
        val values = FloatArray(4) { index ->
            parts[index].trim().toFloatOrNull()?.takeIf { it.isFinite() } ?: Float.NaN
        }
        if (values.any { it.isNaN() }) return Rect.Zero
        val left = values[0].coerceIn(0f, 1f)
        val top = values[1].coerceIn(0f, 1f)
        val right = values[2].coerceIn(left, 1f)
        val bottom = values[3].coerceIn(top, 1f)
        return Rect(left, top, right, bottom)
    }
}

object LongRangeSerializer : KSerializer<LongRange> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LongRange", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LongRange) {
        encoder.encodeString("${value.first}..${value.last}")
    }

    override fun deserialize(decoder: Decoder): LongRange {
        val parts = decoder.decodeString().split("..")
        if (parts.size != 2) return 0L..0L
        val a = parts[0].trim().toLongOrNull() ?: return 0L..0L
        val b = parts[1].trim().toLongOrNull() ?: return 0L..0L
        return if (b >= a) a..b else b..a
    }
}
