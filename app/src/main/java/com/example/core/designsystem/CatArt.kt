package com.example.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.model.CatSkin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class CatPalette(
    val face: Color,
    val faceShadow: Color,
    val cheek: Color,
    val blush: Color,
    val earOuter: Color,
    val earInner: Color,
    val nose: Color,
    val eyes: Color,
    val whisker: Color,
    val stripe: Color,
    val patch: Color? = null
)

private fun paletteForSkin(skin: CatSkin): CatPalette = when (skin) {
    CatSkin.GINGER -> CatPalette(
        face = Color(0xFFF4B47B),
        faceShadow = Color(0xFFE79D5E),
        cheek = Color(0xFFFDE5CC),
        blush = Color(0xFFEA8E7E),
        earOuter = Color(0xFFD68147),
        earInner = Color(0xFFF7C3B7),
        nose = Color(0xFFB85A38),
        eyes = Color(0xFF38261C),
        whisker = Color(0xFF7D5236),
        stripe = Color(0xFFD8894B)
    )
    CatSkin.CALICO -> CatPalette(
        face = Color(0xFFFFF6E8),
        faceShadow = Color(0xFFF2E2CA),
        cheek = Color(0xFFF7E7D0),
        blush = Color(0xFFEB9B8D),
        earOuter = Color(0xFF3E322B),
        earInner = Color(0xFFF4B8AC),
        nose = Color(0xFFD27664),
        eyes = Color(0xFF2B201A),
        whisker = Color(0xFF6B574B),
        stripe = Color(0xFF53433B),
        patch = Color(0xFFD98047)
    )
    CatSkin.TUXEDO -> CatPalette(
        face = Color(0xFF3A322F),
        faceShadow = Color(0xFF2A2422),
        cheek = Color(0xFFF8F1E7),
        blush = Color(0xFFDE9B95),
        earOuter = Color(0xFF231D1B),
        earInner = Color(0xFFE5AEA5),
        nose = Color(0xFFE29B8E),
        eyes = Color(0xFFF4CD6E),
        whisker = Color(0xFFF2EADF),
        stripe = Color(0xFF4D423E)
    )
    CatSkin.SIAMESE -> CatPalette(
        face = Color(0xFFF5E9D6),
        faceShadow = Color(0xFFE4D1B8),
        cheek = Color(0xFFDEC8AC),
        blush = Color(0xFFDBA094),
        earOuter = Color(0xFF664B3B),
        earInner = Color(0xFFD9B2A8),
        nose = Color(0xFF4E3529),
        eyes = Color(0xFF4985B2),
        whisker = Color(0xFF7D6352),
        stripe = Color(0xFF8C6B57)
    )
    CatSkin.MATCHA -> CatPalette(
        face = Color(0xFFBDD4BC),
        faceShadow = Color(0xFFA2C1A1),
        cheek = Color(0xFFE5F0E3),
        blush = Color(0xFFE8A49B),
        earOuter = Color(0xFF648D6D),
        earInner = Color(0xFFF3C6BB),
        nose = Color(0xFF496B54),
        eyes = Color(0xFF243A2B),
        whisker = Color(0xFF4B6955),
        stripe = Color(0xFF7AA382)
    )
    CatSkin.MIDNIGHT -> CatPalette(
        face = Color(0xFF433C5C),
        faceShadow = Color(0xFF332D47),
        cheek = Color(0xFF5D5380),
        blush = Color(0xFFBF809F),
        earOuter = Color(0xFF262136),
        earInner = Color(0xFFC794AB),
        nose = Color(0xFFEAB77A),
        eyes = Color(0xFFF8D86B),
        whisker = Color(0xFFDDD6F0),
        stripe = Color(0xFF5A517B)
    )
}

/**
 * Polished flat 2D low-poly-adjacent vector cat face with faceted shading,
 * rosy cheeks, forehead tabby stripes, smiling mouth, and optional idle sway.
 */
@Composable
fun VectorCatBadge(
    skin: CatSkin,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    spooked: Boolean = false,
    happyWideEyes: Boolean = false,
    animateIdle: Boolean = false,
    reduceMotion: Boolean = false
) {
    val palette = remember(skin) { paletteForSkin(skin) }

    val swayDegrees = if (animateIdle && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "cat_sway")
        val angle by transition.animateFloat(
            initialValue = -2.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sway_angle"
        )
        angle
    } else 0f

    val breatheY = if (animateIdle && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "cat_breathe")
        val shift by transition.animateFloat(
            initialValue = -0.02f,
            targetValue = 0.02f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe_y"
        )
        shift
    } else 0f

    Canvas(modifier = modifier.size(size)) {
        rotate(degrees = swayDegrees, pivot = Offset(this.size.width / 2f, this.size.height * 0.72f)) {
            drawCatFace(palette, spooked, happyWideEyes, breatheY)
        }
    }
}

private fun DrawScope.drawCatFace(
    p: CatPalette,
    spooked: Boolean,
    happyWideEyes: Boolean,
    breatheY: Float
) {
    val w = size.width
    val h = size.height
    val yOff = h * breatheY

    // Soft grounding chin shadow for subtle depth
    drawOval(
        color = Color.Black.copy(alpha = 0.07f),
        topLeft = Offset(w * 0.18f, h * 0.80f),
        size = Size(w * 0.64f, h * 0.12f)
    )

    // Left ear
    val leftEar = Path().apply {
        moveTo(w * 0.15f, h * 0.44f + yOff)
        lineTo(w * 0.21f, h * 0.10f + yOff)
        lineTo(w * 0.43f, h * 0.30f + yOff)
        close()
    }
    drawPath(leftEar, p.earOuter)
    val leftInner = Path().apply {
        moveTo(w * 0.21f, h * 0.38f + yOff)
        lineTo(w * 0.25f, h * 0.19f + yOff)
        lineTo(w * 0.37f, h * 0.31f + yOff)
        close()
    }
    drawPath(leftInner, p.earInner)

    // Right ear
    val rightEar = Path().apply {
        moveTo(w * 0.85f, h * 0.44f + yOff)
        lineTo(w * 0.79f, h * 0.10f + yOff)
        lineTo(w * 0.57f, h * 0.30f + yOff)
        close()
    }
    drawPath(rightEar, p.patch ?: p.earOuter)
    val rightInner = Path().apply {
        moveTo(w * 0.79f, h * 0.38f + yOff)
        lineTo(w * 0.75f, h * 0.19f + yOff)
        lineTo(w * 0.63f, h * 0.31f + yOff)
        close()
    }
    drawPath(rightInner, p.earInner)

    // Main faceted head
    val head = Path().apply {
        moveTo(w * 0.50f, h * 0.25f + yOff)
        lineTo(w * 0.82f, h * 0.38f + yOff)
        lineTo(w * 0.89f, h * 0.63f + yOff)
        lineTo(w * 0.71f, h * 0.86f + yOff)
        lineTo(w * 0.29f, h * 0.86f + yOff)
        lineTo(w * 0.11f, h * 0.63f + yOff)
        lineTo(w * 0.18f, h * 0.38f + yOff)
        close()
    }
    drawPath(head, p.face)

    // Subtle right-side low-poly facet shade for handcrafted warmth
    val rightFacet = Path().apply {
        moveTo(w * 0.50f, h * 0.25f + yOff)
        lineTo(w * 0.82f, h * 0.38f + yOff)
        lineTo(w * 0.89f, h * 0.63f + yOff)
        lineTo(w * 0.71f, h * 0.86f + yOff)
        lineTo(w * 0.50f, h * 0.86f + yOff)
        close()
    }
    drawPath(rightFacet, p.faceShadow.copy(alpha = 0.38f))

    // Optional calico patch
    if (p.patch != null) {
        val patchPath = Path().apply {
            moveTo(w * 0.50f, h * 0.25f + yOff)
            lineTo(w * 0.82f, h * 0.38f + yOff)
            lineTo(w * 0.86f, h * 0.57f + yOff)
            lineTo(w * 0.59f, h * 0.48f + yOff)
            close()
        }
        drawPath(patchPath, p.patch)
    }

    // Subtle forehead stripes (only on larger render sizes for crispness)
    if (w >= 48f) {
        val stripeStroke = (w * 0.036f).coerceAtLeast(1.8f)
        drawLine(
            p.stripe.copy(alpha = 0.55f),
            Offset(w * 0.50f, h * 0.29f + yOff),
            Offset(w * 0.50f, h * 0.41f + yOff),
            stripeStroke,
            StrokeCap.Round
        )
        drawLine(
            p.stripe.copy(alpha = 0.45f),
            Offset(w * 0.42f, h * 0.31f + yOff),
            Offset(w * 0.44f, h * 0.40f + yOff),
            stripeStroke * 0.85f,
            StrokeCap.Round
        )
        drawLine(
            p.stripe.copy(alpha = 0.45f),
            Offset(w * 0.58f, h * 0.31f + yOff),
            Offset(w * 0.56f, h * 0.40f + yOff),
            stripeStroke * 0.85f,
            StrokeCap.Round
        )
    }

    // Geometric cheek muzzle
    val muzzle = Path().apply {
        moveTo(w * 0.50f, h * 0.53f + yOff)
        lineTo(w * 0.78f, h * 0.63f + yOff)
        lineTo(w * 0.66f, h * 0.85f + yOff)
        lineTo(w * 0.34f, h * 0.85f + yOff)
        lineTo(w * 0.22f, h * 0.63f + yOff)
        close()
    }
    drawPath(muzzle, p.cheek)

    // Rosy geometric cheeks
    drawOval(
        color = p.blush.copy(alpha = 0.36f),
        topLeft = Offset(w * 0.17f, h * 0.56f + yOff),
        size = Size(w * 0.14f, h * 0.08f)
    )
    drawOval(
        color = p.blush.copy(alpha = 0.36f),
        topLeft = Offset(w * 0.69f, h * 0.56f + yOff),
        size = Size(w * 0.14f, h * 0.08f)
    )

    // Eyes
    if (spooked) {
        val r = w * 0.088f
        drawCircle(p.eyes, r, Offset(w * 0.34f, h * 0.49f + yOff))
        drawCircle(p.eyes, r, Offset(w * 0.66f, h * 0.49f + yOff))
        drawCircle(Color.White, r * 0.40f, Offset(w * 0.315f, h * 0.46f + yOff))
        drawCircle(Color.White, r * 0.40f, Offset(w * 0.635f, h * 0.46f + yOff))
        drawCircle(Color.White.copy(alpha = 0.7f), r * 0.18f, Offset(w * 0.37f, h * 0.525f + yOff))
        drawCircle(Color.White.copy(alpha = 0.7f), r * 0.18f, Offset(w * 0.69f, h * 0.525f + yOff))
    } else if (happyWideEyes) {
        val r = w * 0.068f
        drawCircle(p.eyes, r, Offset(w * 0.34f, h * 0.49f + yOff))
        drawCircle(p.eyes, r, Offset(w * 0.66f, h * 0.49f + yOff))
        drawCircle(Color.White, r * 0.42f, Offset(w * 0.32f, h * 0.465f + yOff))
        drawCircle(Color.White, r * 0.42f, Offset(w * 0.64f, h * 0.465f + yOff))
    } else {
        val stroke = (w * 0.052f).coerceAtLeast(1.8f)
        val leftEye = Path().apply {
            moveTo(w * 0.26f, h * 0.51f + yOff)
            quadraticTo(w * 0.34f, h * 0.415f + yOff, w * 0.41f, h * 0.51f + yOff)
        }
        val rightEye = Path().apply {
            moveTo(w * 0.59f, h * 0.51f + yOff)
            quadraticTo(w * 0.66f, h * 0.415f + yOff, w * 0.74f, h * 0.51f + yOff)
        }
        drawPath(leftEye, p.eyes, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawPath(rightEye, p.eyes, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }

    // Triangular amber nose
    val nose = Path().apply {
        moveTo(w * 0.44f, h * 0.60f + yOff)
        lineTo(w * 0.56f, h * 0.60f + yOff)
        lineTo(w * 0.50f, h * 0.675f + yOff)
        close()
    }
    drawPath(nose, p.nose)

    // Tiny cozy smiling mouth on medium+ sizes
    if (w >= 40f && !spooked) {
        val ms = (w * 0.028f).coerceAtLeast(1.2f)
        val smile = Path().apply {
            moveTo(w * 0.42f, h * 0.72f + yOff)
            quadraticTo(w * 0.46f, h * 0.765f + yOff, w * 0.50f, h * 0.705f + yOff)
            quadraticTo(w * 0.54f, h * 0.765f + yOff, w * 0.58f, h * 0.72f + yOff)
        }
        drawPath(smile, p.nose.copy(alpha = 0.85f), style = Stroke(ms, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    // Whiskers
    val ws = (w * 0.031f).coerceAtLeast(1.2f)
    drawLine(p.whisker, Offset(w * 0.03f, h * 0.59f + yOff), Offset(w * 0.22f, h * 0.625f + yOff), ws, StrokeCap.Round)
    drawLine(p.whisker, Offset(w * 0.06f, h * 0.715f + yOff), Offset(w * 0.22f, h * 0.685f + yOff), ws, StrokeCap.Round)
    drawLine(p.whisker, Offset(w * 0.97f, h * 0.59f + yOff), Offset(w * 0.78f, h * 0.625f + yOff), ws, StrokeCap.Round)
    drawLine(p.whisker, Offset(w * 0.94f, h * 0.715f + yOff), Offset(w * 0.78f, h * 0.685f + yOff), ws, StrokeCap.Round)
}

/**
 * Simple cozy paw icon drawn as crisp vector geometry.
 */
@Composable
fun PawBadge(
    filled: Boolean,
    tint: Color,
    emptyTint: Color = tint.copy(alpha = 0.22f),
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val c = if (filled) tint else emptyTint
        val w = this.size.width
        val h = this.size.height
        drawOval(c, topLeft = Offset(w * 0.22f, h * 0.46f), size = Size(w * 0.56f, h * 0.42f))
        drawCircle(c, radius = w * 0.115f, center = Offset(w * 0.20f, h * 0.36f))
        drawCircle(c, radius = w * 0.12f, center = Offset(w * 0.39f, h * 0.21f))
        drawCircle(c, radius = w * 0.12f, center = Offset(w * 0.61f, h * 0.21f))
        drawCircle(c, radius = w * 0.115f, center = Offset(w * 0.80f, h * 0.36f))
        if (filled) {
            // Subtle specular highlight on main pad
            drawOval(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(w * 0.33f, h * 0.52f),
                size = Size(w * 0.20f, h * 0.11f)
            )
        }
    }
}

/**
 * Cozy yarn ball currency emblem with strand highlight.
 */
@Composable
fun YarnBadge(
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.40f
        val center = Offset(this.size.width * 0.46f, this.size.height * 0.50f)
        drawCircle(tint, radius = r, center = center)
        val strand = Color.White.copy(alpha = 0.58f)
        val sw = (this.size.minDimension * 0.08f).coerceAtLeast(1.4f)
        drawArc(strand, -30f, 140f, false, Offset(center.x - r * 0.7f, center.y - r * 0.7f), Size(r * 1.4f, r * 1.4f), style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(strand, 110f, 150f, false, Offset(center.x - r * 0.5f, center.y - r * 0.9f), Size(r * 1.4f, r * 1.4f), style = Stroke(sw, cap = StrokeCap.Round))
        val tail = Path().apply {
            moveTo(center.x + r * 0.65f, center.y + r * 0.55f)
            quadraticTo(this@Canvas.size.width * 0.88f, this@Canvas.size.height * 0.75f, this@Canvas.size.width * 0.95f, this@Canvas.size.height * 0.58f)
        }
        drawPath(tail, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * Soft warm confetti particle burst for level completion (honors reduceMotion).
 */
@Composable
fun CozyConfettiOverlay(
    active: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (!active || reduceMotion) return
    val particles = remember {
        val rng = Random(42)
        val colors = listOf(
            Color(0xFFC86D4A),
            Color(0xFF53826B),
            Color(0xFFD99A3B),
            Color(0xFFE8A295),
            Color(0xFF7CA9C2),
            Color(0xFFF3D07E)
        )
        List(40) { idx ->
            Triple(
                rng.nextFloat(),
                rng.nextFloat() * 0.5f,
                colors[idx % colors.size]
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_progress"
    )
    Canvas(modifier = modifier) {
        particles.forEachIndexed { idx, (xFrac, startDelay, color) ->
            val t = ((progress + startDelay) % 1f)
            val x = xFrac * size.width + sin(t * 6.28f + idx) * 22f
            val y = -28f + t * (size.height + 70f)
            val angle = t * 390f + idx * 29f
            rotate(degrees = angle, pivot = Offset(x, y)) {
                if (idx % 3 == 0) {
                    drawCircle(
                        color = color.copy(alpha = (1f - t * 0.7f).coerceIn(0f, 1f)),
                        radius = 5.5f,
                        center = Offset(x, y)
                    )
                } else {
                    drawRoundRect(
                        color = color.copy(alpha = (1f - t * 0.65f).coerceIn(0f, 1f)),
                        topLeft = Offset(x - 7f, y - 4f),
                        size = Size(14f, 8f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
            }
        }
    }
}

/**
 * Radiant warm sunburst drawn behind the winning cat mascot.
 */
@Composable
fun WinSunburst(
    color: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val spin = if (!reduceMotion) {
        val transition = rememberInfiniteTransition(label = "sunburst_spin")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "deg"
        )
        deg
    } else 0f

    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.5f
        rotate(degrees = spin, pivot = c) {
            val rays = 10
            for (i in 0 until rays) {
                rotate(degrees = i * (360f / rays), pivot = c) {
                    val rayPath = Path().apply {
                        moveTo(c.x, c.y)
                        lineTo(c.x - radius * 0.17f, c.y - radius)
                        lineTo(c.x + radius * 0.17f, c.y - radius)
                        close()
                    }
                    drawPath(rayPath, color.copy(alpha = 0.12f))
                }
            }
        }
    }
}

/**
 * Warm organic radial glow + subtle diamond grid motif + delicate corner paw prints.
 */
@Composable
fun WarmGridAtmosphere(
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        // Warm sunbeam radial glow from top-right
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.08f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.88f, size.height * 0.08f)
        )
        // Soft sage glow bottom-left
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.06f, size.height * 0.86f),
                radius = size.width * 0.55f
            ),
            radius = size.width * 0.55f,
            center = Offset(size.width * 0.06f, size.height * 0.86f)
        )

        // Subtle linen weave dots
        val step = 44.dp.toPx()
        var y = step * 0.5f
        while (y < size.height) {
            var x = step * 0.5f
            while (x < size.width) {
                val alphaMod = cos(x * 0.005f) * 0.5f + 0.5f
                drawCircle(
                    color = accentColor.copy(alpha = 0.045f * alphaMod),
                    radius = 2.dp.toPx(),
                    center = Offset(x, y)
                )
                x += step
            }
            y += step
        }

        // Faint diagonal pawprint trail in bottom background
        val trail = listOf(
            Triple(0.14f, 0.78f, -18f),
            Triple(0.24f, 0.84f, -10f),
            Triple(0.84f, 0.24f, 22f),
            Triple(0.92f, 0.30f, 15f)
        )
        trail.forEach { (fx, fy, rot) ->
            val cx = size.width * fx
            val cy = size.height * fy
            val s = 18.dp.toPx()
            rotate(degrees = rot, pivot = Offset(cx, cy)) {
                val c = accentColor.copy(alpha = 0.055f)
                drawOval(c, Offset(cx - s * 0.28f, cy), Size(s * 0.56f, s * 0.42f))
                drawCircle(c, s * 0.11f, Offset(cx - s * 0.29f, cy - s * 0.09f))
                drawCircle(c, s * 0.115f, Offset(cx - s * 0.10f, cy - s * 0.22f))
                drawCircle(c, s * 0.115f, Offset(cx + s * 0.10f, cy - s * 0.22f))
                drawCircle(c, s * 0.11f, Offset(cx + s * 0.29f, cy - s * 0.09f))
            }
        }
    }
}
