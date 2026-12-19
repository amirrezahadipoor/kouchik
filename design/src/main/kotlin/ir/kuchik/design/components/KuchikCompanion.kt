package ir.kuchik.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.kuchik.design.LocalHaptics
import ir.kuchik.design.LocalKuchikAccents
import ir.kuchik.design.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * کوچی — the procedural mascot of the app.
 *
 * Everything here is vector work inside a single [Canvas]: no bitmaps, no
 * layout changes, no allocation-heavy recomposition. Animated values are read
 * only inside the draw pass, so a running animation invalidates the drawing of
 * these few paths and nothing else — the cost stays far below a frame budget.
 */
/** Face ink: maximum contrast on the cream plate, in every theme. */
private val InkColor = Color(0xFF2A1B4A)

enum class CompanionMood {
    Idle,
    Curious,
    Working,
    Happy,
    Oops,
    Sleepy,
}

@Composable
fun KuchikCompanion(
    mood: CompanionMood,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    size: Dp = 132.dp,
    interactive: Boolean = true,
    description: String? = null,
    onPoke: (() -> Unit)? = null,
) {
    val reduce = LocalReduceMotion.current
    val haptics = LocalHaptics.current
    val colors = MaterialTheme.colorScheme
    val accents = LocalKuchikAccents.current

    // Two shared clocks drive every idle beat; both are frozen for reduced motion.
    val clock = rememberInfiniteTransition(label = "companion")
    val breathRaw by clock.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )
    val orbitRaw by clock.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
        ),
        label = "orbit",
    )
    val breath = if (reduce) 0.5f else breathRaw
    val orbit = if (reduce) 40f else orbitRaw

    // Blink on a human-ish rhythm, only when the character has eyes to close.
    var blinking by remember { mutableStateOf(false) }
    LaunchedEffect(mood, reduce) {
        blinking = false
        if (reduce) return@LaunchedEffect
        if (mood == CompanionMood.Happy || mood == CompanionMood.Sleepy) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(2600, 6200))
            blinking = true
            delay(150)
            blinking = false
        }
    }
    val lid by animateFloatAsState(
        targetValue = if (blinking) 0f else 1f,
        animationSpec = tween(durationMillis = 130),
        label = "lid",
    )

    // The character squeezes when poked — the whole idea of the app in one gesture.
    val squash = remember { Animatable(0f) }
    // A tiny hop whenever the mood changes, so state changes are felt, not read.
    val hop = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(mood, reduce) {
        if (reduce) return@LaunchedEffect
        hop.snapTo(0f)
        hop.animateTo(1f, tween(durationMillis = 150))
        hop.animateTo(0f, tween(durationMillis = 420))
        if (mood == CompanionMood.Happy) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(durationMillis = 900))
            pulse.snapTo(0f)
        }
    }
    val burst = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    var lookX by remember { mutableFloatStateOf(0f) }
    var lookY by remember { mutableFloatStateOf(0f) }

    val moodTilt = when (mood) {
        CompanionMood.Curious -> -6f
        CompanionMood.Oops -> 8f
        CompanionMood.Happy -> 0f
        else -> 0f
    }

    fun poke() {
        if (!interactive) return
        haptics.press()
        onPoke?.invoke()
        scope.launch {
            squash.snapTo(0f)
            squash.animateTo(1f, tween(durationMillis = 180))
            squash.animateTo(0f, tween(durationMillis = 460))
        }
        if (!reduce) {
            scope.launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(durationMillis = 780, easing = LinearEasing))
            }
        }
    }

    val a11y = description
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (interactive) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { poke() }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { lookX = it.x; lookY = it.y },
                                onDrag = { change, _ -> lookX = change.position.x; lookY = change.position.y },
                                onDragEnd = { lookX = size.toPx() / 2f; lookY = size.toPx() / 2f },
                            )
                        }
                } else {
                    Modifier
                }
            )
            .then(if (a11y != null) Modifier.semantics { contentDescription = a11y } else Modifier),
    ) {
        val gold = if (accents.isDark) accents.gold else accents.goldText
        val danger = colors.error
        Canvas(Modifier.fillMaxSize()) {
            drawCompanion(
                mood = mood,
                progress = progress,
                breath = breath,
                orbit = orbit,
                lid = lid,
                squash = squash.value,
                burst = burst.value,
                hop = hop.value,
                pulse = pulse.value,
                tilt = moodTilt,
                look = normalizeLook(lookX, lookY, this.size.width),
                bodyTop = blend(colors.primary, accents.glow, 0.15f),
                bodyBottom = colors.primary,
                glow = accents.glow,
                eye = colors.onPrimary,
                accent = gold,
                danger = danger,
                hairline = accents.hairline,
            )
        }
    }
}

private fun normalizeLook(x: Float, y: Float, side: Float): Offset {
    if (side <= 0f) return Offset.Zero
    val cx = side / 2f
    return Offset(
        x = ((x - cx) / cx).coerceIn(-1f, 1f),
        y = ((y - cx) / cx).coerceIn(-1f, 1f),
    )
}

private fun blend(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

private fun DrawScope.drawCompanion(
    mood: CompanionMood,
    progress: Float?,
    breath: Float,
    orbit: Float,
    lid: Float,
    squash: Float,
    burst: Float,
    hop: Float,
    pulse: Float,
    tilt: Float,
    look: Offset,
    bodyTop: Color,
    bodyBottom: Color,
    glow: Color,
    eye: Color,
    accent: Color,
    danger: Color,
    hairline: Color,
) {
    val w = size.width
    val h = size.height
    val unit = minOf(w, h)
    val cx = w / 2f
    val cy = h / 2f

    val breathe = if (mood == CompanionMood.Working) {
        0.5f + sin(breath * PI.toFloat() * 4f) * 0.5f
    } else {
        breath
    }
    val bob = when (mood) {
        CompanionMood.Working -> -unit * 0.012f * breathe
        CompanionMood.Happy -> -unit * 0.02f * breathe
        CompanionMood.Sleepy -> unit * 0.004f * breathe
        else -> -unit * 0.008f * breathe
    } - unit * 0.045f * hop

    // ---- halo: a thin champagne orbit that becomes the progress ring -----------
    val ringR = unit * 0.44f
    drawCircle(
        color = accent.copy(alpha = 0.20f),
        radius = ringR,
        center = Offset(cx, cy + bob),
        style = Stroke(width = unit * 0.007f),
    )
    if (progress != null) {
        drawArc(
            color = accent,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(cx - ringR, cy + bob - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = unit * 0.018f, cap = StrokeCap.Round),
        )
    } else {
        val span = when (mood) {
            CompanionMood.Working -> 98f
            CompanionMood.Happy -> 60f
            CompanionMood.Sleepy -> 23f
            else -> 41f
        }
        drawArc(
            color = accent.copy(alpha = if (mood == CompanionMood.Sleepy) 0.4f else 0.85f),
            startAngle = orbit,
            sweepAngle = span,
            useCenter = false,
            topLeft = Offset(cx - ringR, cy + bob - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = unit * 0.011f, cap = StrokeCap.Round),
        )
    }

    // ---- body: a soft squircle that squashes when poked ------------------------
    val bodyW = unit * 0.60f
    val bodyH = unit * 0.56f
    val sq = squash
    scale(
        scaleX = 1f + sq * 0.11f - (if (mood == CompanionMood.Working) 0.02f else 0f),
        scaleY = 1f - sq * 0.13f,
        pivot = Offset(cx, cy + bob + bodyH * 0.5f),
    ) {
        rotateDegrees(tilt, Offset(cx, cy + bob)) {
            // tight contact shadow: the pebble floats, it does not sit in a puddle
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3D180C34), Color.Transparent),
                    center = Offset(cx, cy + bob + bodyH * 0.45f),
                    radius = bodyW * 0.5f,
                ),
                topLeft = Offset(cx - bodyW * 0.5f, cy + bob + bodyH * 0.35f),
                size = Size(bodyW, bodyH * 0.2f),
            )
            val rect = RoundRect(
                left = cx - bodyW / 2f,
                top = cy + bob - bodyH / 2f,
                right = cx + bodyW / 2f,
                bottom = cy + bob + bodyH / 2f,
                radiusX = bodyW * 0.42f,
                radiusY = bodyH * 0.46f,
            )
            drawPath(Path().apply { addRoundRect(rect) }, brush = Brush.verticalGradient(
                colors = listOf(bodyTop, bodyBottom),
                startY = cy + bob - bodyH / 2f,
                endY = cy + bob + bodyH / 2f,
            ))
            // specular highlight: one soft ellipse, cheap and it sells the volume
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx - bodyW * 0.16f, cy + bob - bodyH * 0.22f),
                    radius = bodyW * 0.34f,
                ),
                topLeft = Offset(cx - bodyW * 0.42f, cy + bob - bodyH * 0.46f),
                size = Size(bodyW * 0.64f, bodyH * 0.5f),
            )

            // ---- face ---------------------------------------------------------
            // A cream plate lifts the features off the body: without it the face is
            // two pale dots on violet and reads at a glance as "no face at all".
            val pw = bodyW * 0.74f
            val ph = bodyH * 0.64f
            val plateX = cx
            val plateY = cy + bob - bodyH * 0.04f
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFAFFFFFF), Color(0xF0E9DEFF)),
                    startY = plateY - ph / 2f,
                    endY = plateY + ph / 2f,
                ),
                topLeft = Offset(plateX - pw / 2f, plateY - ph / 2f),
                size = Size(pw, ph),
            )
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x29482896), Color.Transparent),
                    startY = plateY - ph / 2f,
                    endY = plateY - ph * 0.1f,
                ),
                topLeft = Offset(plateX - pw / 2f, plateY - ph / 2f),
                size = Size(pw, ph),
            )

            val ink = InkColor
            val eyeY = plateY - ph * 0.06f
            val eyeDx = pw * 0.21f
            val eyeW = pw * 0.155f
            val eyeH = ph * 0.34f
            val gazeX = look.x * pw * 0.035f
            val gazeY = look.y * ph * 0.03f
            val browY = eyeY - eyeH * 1.42f

            // brows carry most of the emotion, so they are drawn first
            if (mood != CompanionMood.Happy && mood != CompanionMood.Sleepy) {
                for (side in intArrayOf(-1, 1)) {
                    val bx0 = plateX + side * eyeDx - eyeW * 0.5f
                    val bx1 = plateX + side * eyeDx + eyeW * 0.5f
                    var dy0 = 0f
                    var dy1 = 0f
                    when (mood) {
                        CompanionMood.Curious -> {
                            if (side < 0) dy0 = -eyeH * 0.16f else dy0 = eyeH * 0.1f
                        }

                        CompanionMood.Working -> {
                            dy0 = -eyeH * 0.02f
                            dy1 = eyeH * 0.16f
                        }

                        CompanionMood.Oops -> {
                            dy0 = eyeH * 0.2f
                            dy1 = -eyeH * 0.12f
                        }

                        else -> Unit
                    }
                    val path = Path().apply {
                        moveTo(bx0, browY + dy0)
                        quadraticBezierTo(
                            plateX + side * eyeDx,
                            browY - eyeH * 0.12f + (dy0 + dy1) / 2f,
                            bx1,
                            browY + dy1,
                        )
                    }
                    drawPath(
                        path,
                        color = ink.copy(alpha = 0.78f),
                        style = Stroke(width = unit * 0.014f, cap = StrokeCap.Round),
                    )
                }
            }

            when (mood) {
                CompanionMood.Happy -> {
                    // laughing eyes: two thick ink arcs
                    for (side in intArrayOf(-1, 1)) {
                        val ex = plateX + side * eyeDx
                        drawArc(
                            color = ink,
                            startAngle = 205f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = Offset(ex - eyeW * 0.62f, eyeY - eyeH * 0.3f),
                            size = Size(eyeW * 1.24f, eyeH * 1.3f),
                            style = Stroke(width = unit * 0.022f, cap = StrokeCap.Round),
                        )
                    }
                }

                CompanionMood.Sleepy -> {
                    for (side in intArrayOf(-1, 1)) {
                        val ex = plateX + side * eyeDx
                        drawArc(
                            color = ink.copy(alpha = 0.9f),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(ex - eyeW * 0.5f, eyeY - eyeH * 0.24f),
                            size = Size(eyeW, eyeH * 0.5f),
                            style = Stroke(width = unit * 0.02f, cap = StrokeCap.Round),
                        )
                    }
                }

                CompanionMood.Oops -> {
                    for (side in intArrayOf(-1, 1)) {
                        val ex = plateX + side * eyeDx
                        drawCircle(color = ink, radius = eyeW * 0.52f, center = Offset(ex, eyeY + eyeH * 0.08f))
                        drawCircle(
                            color = Color(0xD9FFFFFF),
                            radius = eyeW * 0.15f,
                            center = Offset(ex + eyeW * 0.16f, eyeY - eyeH * 0.02f),
                        )
                    }
                }

                else -> {
                    val open = 0.5f + 0.5f * lid
                    for (side in intArrayOf(-1, 1)) {
                        val ex = plateX + side * eyeDx + gazeX
                        val ey = eyeY + gazeY
                        val hh = eyeH * open
                        drawOval(
                            color = ink,
                            topLeft = Offset(ex - eyeW / 2f, ey - hh / 2f),
                            size = Size(eyeW, hh),
                        )
                        // catch-light: the detail that makes it feel alive
                        drawCircle(
                            color = Color(0xEBFFFFFF),
                            radius = (eyeW * 0.17f).coerceAtLeast(0.8f),
                            center = Offset(ex + eyeW * 0.16f, ey - hh * 0.2f),
                        )
                    }
                }
            }

            // blush
            if (mood != CompanionMood.Oops) {
                for (side in intArrayOf(-1, 1)) {
                    drawOval(
                        color = Color(0x4CE28E78),
                        topLeft = Offset(
                            plateX + side * pw * 0.33f - pw * 0.1f,
                            plateY + ph * 0.2f - ph * 0.07f,
                        ),
                        size = Size(pw * 0.2f, ph * 0.14f),
                    )
                }
            }

            // ---- mouth --------------------------------------------------------
            val mouthY = plateY + ph * 0.30f
            when (mood) {
                CompanionMood.Happy -> {
                    val p = Path().apply {
                        moveTo(plateX - pw * 0.13f, mouthY - ph * 0.02f)
                        quadraticBezierTo(
                            plateX,
                            mouthY + ph * 0.16f,
                            plateX + pw * 0.13f,
                            mouthY - ph * 0.02f,
                        )
                        quadraticBezierTo(
                            plateX,
                            mouthY + ph * 0.04f,
                            plateX - pw * 0.13f,
                            mouthY - ph * 0.02f,
                        )
                        close()
                    }
                    drawPath(p, color = ink)
                }

                CompanionMood.Working -> {
                    drawCircle(
                        color = ink.copy(alpha = 0.9f),
                        radius = unit * 0.02f,
                        center = Offset(plateX, mouthY),
                        style = Stroke(width = unit * 0.015f),
                    )
                }

                CompanionMood.Oops -> {
                    val p = Path().apply {
                        moveTo(plateX - pw * 0.1f, mouthY + ph * 0.04f)
                        quadraticBezierTo(plateX, mouthY - ph * 0.07f, plateX + pw * 0.1f, mouthY + ph * 0.04f)
                    }
                    drawPath(
                        p,
                        color = danger,
                        style = Stroke(width = unit * 0.019f, cap = StrokeCap.Round),
                    )
                }

                CompanionMood.Sleepy -> {
                    drawLine(
                        color = ink.copy(alpha = 0.5f),
                        start = Offset(plateX - pw * 0.06f, mouthY),
                        end = Offset(plateX + pw * 0.06f, mouthY),
                        strokeWidth = unit * 0.014f,
                        cap = StrokeCap.Round,
                    )
                }

                else -> {
                    val p = Path().apply {
                        moveTo(plateX - pw * 0.09f, mouthY - ph * 0.01f)
                        quadraticBezierTo(plateX, mouthY + ph * 0.07f, plateX + pw * 0.09f, mouthY - ph * 0.01f)
                    }
                    drawPath(
                        p,
                        color = ink.copy(alpha = 0.92f),
                        style = Stroke(width = unit * 0.017f, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }

    // ---- one-shot gold pulse ring on celebrate ---------------------------------
    if (pulse > 0f && pulse < 1f) {
        val eased = 1f - (1f - pulse) * (1f - pulse)
        drawCircle(
            color = accent.copy(alpha = (1f - pulse) * 0.55f),
            radius = ringR * (0.82f + 0.5f * eased),
            center = Offset(cx, cy + bob),
            style = Stroke(width = unit * 0.012f),
        )
    }

    // ---- celebration sparks: a one-shot burst, three gold shards ---------------
    if (burst > 0f && burst < 1f) {
        val eased = 1f - (1f - burst) * (1f - burst)
        val fade = 1f - burst
        repeat(3) { i ->
            val angle = (-PI / 2.0 + (i - 1) * 0.62).toFloat()
            val dist = unit * (0.42f + 0.22f * eased)
            val px = cx + cos(angle) * dist
            val py = cy + bob + sin(angle) * dist
            val r = unit * 0.022f * fade
            if (r > 0.01f) {
                drawSpark(Offset(px, py), r, accent.copy(alpha = fade))
            }
        }
    }

    // ---- ambient dust: two static gold specks, they only pulse with breathing --
    val dust = accent.copy(alpha = 0.35f + 0.25f * breathe)
    drawCircle(dust, radius = unit * 0.012f, center = Offset(w - unit * 0.10f, unit * 0.20f))
    drawCircle(dust, radius = unit * 0.008f, center = Offset(unit * 0.12f, h - unit * 0.22f))
}

private fun DrawScope.rotateDegrees(degrees: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    if (degrees == 0f) {
        block()
        return
    }
    rotate(degrees, pivot) { block() }
}

/** Four-pointed shard: two crossing capsules, the classic "sparkle" of a jewel. */
private fun DrawScope.drawSpark(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticBezierTo(center.x + radius * 0.16f, center.y - radius * 0.16f, center.x + radius, center.y)
        quadraticBezierTo(center.x + radius * 0.16f, center.y + radius * 0.16f, center.x, center.y + radius)
        quadraticBezierTo(center.x - radius * 0.16f, center.y + radius * 0.16f, center.x - radius, center.y)
        quadraticBezierTo(center.x - radius * 0.16f, center.y - radius * 0.16f, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}
