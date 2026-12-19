package ir.kuchik.core.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import ir.kuchik.core.model.Corner
import ir.kuchik.core.model.WatermarkSpec

object WatermarkPainter {

    fun apply(source: Bitmap, spec: WatermarkSpec): Bitmap {
        if (!spec.usable) return source
        val target = source.copy(Bitmap.Config.ARGB_8888, true) ?: return source
        val canvas = Canvas(target)
        val textSize = (minOf(target.width, target.height) * spec.scale).coerceAtLeast(10f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = (spec.opacity.coerceIn(0.05f, 1f) * 255).toInt()
            this.textSize = textSize
            isFakeBoldText = true
            setShadowLayer(textSize * 0.1f, 0f, 0f, Color.BLACK)
        }
        val margin = textSize * 0.6f
        val textWidth = paint.measureText(spec.text)
        val right = spec.corner == Corner.TOP_END || spec.corner == Corner.BOTTOM_END
        val top = spec.corner == Corner.TOP_START || spec.corner == Corner.TOP_END
        val x = if (right) (target.width - textWidth - margin).coerceAtLeast(margin) else margin
        val y = if (top) margin + textSize else target.height - margin
        canvas.drawText(spec.text, x, y, paint)
        return target
    }
}
