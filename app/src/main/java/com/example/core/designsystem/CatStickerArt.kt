package com.example.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import com.example.core.model.AvatarFrame
import com.example.core.model.CatSticker

fun frameBackgroundColors(frame: AvatarFrame): Pair<Color, Color> = when (frame) {
    AvatarFrame.TERRACOTTA -> Color(0xFFF6D4C2) to Color(0xFFD98761)
    AvatarFrame.LINEN -> Color(0xFFFFFCF6) to Color(0xFFE7D8C3)
    AvatarFrame.MATCHA -> Color(0xFFDDEEE2) to Color(0xFF7CA78B)
    AvatarFrame.HONEY -> Color(0xFFFFF0C9) to Color(0xFFE4AA49)
    AvatarFrame.TWILIGHT -> Color(0xFFE2DAF4) to Color(0xFF72649B)
}

fun frameBorderColor(frame: AvatarFrame): Color = when (frame) {
    AvatarFrame.TERRACOTTA -> Color(0xFFC86D4A)
    AvatarFrame.LINEN -> Color(0xFFD5C1A7)
    AvatarFrame.MATCHA -> Color(0xFF53826B)
    AvatarFrame.HONEY -> Color(0xFFD49234)
    AvatarFrame.TWILIGHT -> Color(0xFF5A4E82)
}

/**
 * Framed die-cut vinyl cat avatar sticker used on Home, Daily, and Profile screens.
 */
@Composable
fun FramedAvatarSticker(
    sticker: CatSticker,
    frame: AvatarFrame,
    size: Dp,
    modifier: Modifier = Modifier,
    animateIdle: Boolean = false,
    reduceMotion: Boolean = false
) {
    val (bgTop, bgBottom) = frameBackgroundColors(frame)
    val borderColor = frameBorderColor(frame)

    Surface(
        shape = CircleShape,
        color = bgTop,
        border = BorderStroke(width = (size * 0.055f).coerceIn(2.dp, 5.dp), color = borderColor),
        shadowElevation = if (size >= 72.dp) 4.dp else 1.dp,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Soft gradient circle interior
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.verticalGradient(listOf(bgTop, bgBottom.copy(alpha = 0.55f))),
                    radius = this.size.minDimension / 2f
                )
            }
            CatStickerBadge(
                sticker = sticker,
                size = size * 0.84f,
                animateIdle = animateIdle,
                reduceMotion = reduceMotion,
                modifier = Modifier.padding(2.dp)
            )
        }
    }
}

/**
 * Renders any of the 10 original cute die-cut cat avatar stickers with crisp white rim & props.
 */
@Composable
fun CatStickerBadge(
    sticker: CatSticker,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    animateIdle: Boolean = false,
    reduceMotion: Boolean = false
) {
    val tilt = if (animateIdle && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "sticker_tilt")
        val v by transition.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "tilt_deg"
        )
        v
    } else 0f

    Canvas(modifier = modifier.size(size)) {
        rotate(degrees = tilt, pivot = Offset(this.size.width / 2f, this.size.height * 0.62f)) {
            drawStickerCanvas(sticker)
        }
    }
}

private fun DrawScope.drawStickerCanvas(sticker: CatSticker) {
    val w = size.width
    val h = size.height

    // White die-cut vinyl sticker halo
    drawCircle(
        color = Color(0xFFFFFDF9),
        radius = w * 0.45f,
        center = Offset(w * 0.50f, h * 0.53f)
    )

    when (sticker) {
        CatSticker.SUNBEAM_NAP -> {
            drawCircle(Color(0xFFFEE5A8), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            // Soft diagonal sunbeam stripes
            drawLine(Color.White.copy(alpha = 0.55f), Offset(w * 0.25f, h * 0.25f), Offset(w * 0.72f, h * 0.78f), w * 0.08f, StrokeCap.Round)
            drawMiniCatHead(
                face = Color(0xFFF4B47B), ear = Color(0xFFD68147), inner = Color(0xFFF6C2B5),
                nose = Color(0xFFB85A38), cx = w * 0.48f, cy = h * 0.58f, r = w * 0.27f, sleepy = true
            )
            // Cute floating Zzz lines
            drawZzz(Color(0xFF9E5A31), w * 0.71f, h * 0.33f, w * 0.09f)
            drawZzz(Color(0xFF9E5A31).copy(alpha = 0.7f), w * 0.78f, h * 0.24f, w * 0.065f)
        }

        CatSticker.COFFEE_MUG -> {
            drawCircle(Color(0xFFEFDFC8), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            // Steam curls
            drawSteamCurl(Color(0xFFFFFFFF).copy(alpha = 0.9f), w * 0.40f, h * 0.26f, w * 0.09f)
            drawSteamCurl(Color(0xFFFFFFFF).copy(alpha = 0.8f), w * 0.56f, h * 0.23f, w * 0.09f)
            // Cat peeking inside mug
            drawMiniCatHead(
                face = Color(0xFFFFF5E8), ear = Color(0xFF4F3E35), inner = Color(0xFFF2B6AB),
                nose = Color(0xFFC86D4A), cx = w * 0.48f, cy = h * 0.49f, r = w * 0.23f, sleepy = false
            )
            // Mug handle
            drawArc(
                color = Color(0xFFC86D4A), startAngle = -80f, sweepAngle = 160f, useCenter = false,
                topLeft = Offset(w * 0.62f, h * 0.55f), size = Size(w * 0.20f, h * 0.20f),
                style = Stroke(w * 0.065f, cap = StrokeCap.Round)
            )
            // Mug body
            drawRoundRect(
                color = Color(0xFFC86D4A),
                topLeft = Offset(w * 0.25f, h * 0.52f),
                size = Size(w * 0.46f, h * 0.30f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )
            // Mug rim band
            drawRoundRect(
                color = Color(0xFFF7D7C6),
                topLeft = Offset(w * 0.25f, h * 0.52f),
                size = Size(w * 0.46f, h * 0.065f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
        }

        CatSticker.YARN_PLAY -> {
            drawCircle(Color(0xFFF9DCD1), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            // Trailing yarn swirl
            val swirl = Path().apply {
                moveTo(w * 0.22f, h * 0.72f)
                quadraticTo(w * 0.36f, h * 0.87f, w * 0.60f, h * 0.77f)
            }
            drawPath(swirl, Color(0xFFC86D4A), style = Stroke(w * 0.035f, cap = StrokeCap.Round))
            drawMiniCatHead(
                face = Color(0xFF3E3532), ear = Color(0xFF28211E), inner = Color(0xFFE5AFA5),
                nose = Color(0xFFE8A295), cx = w * 0.44f, cy = h * 0.50f, r = w * 0.24f, sleepy = false,
                eyeColor = Color(0xFFF6CE6A), whiskerColor = Color(0xFFF0E6DC)
            )
            // Big yarn ball in foreground
            val yc = Offset(w * 0.66f, h * 0.70f)
            val yr = w * 0.16f
            drawCircle(Color(0xFFC86D4A), yr, yc)
            drawArc(Color.White.copy(alpha = 0.6f), -30f, 150f, false, Offset(yc.x - yr * 0.7f, yc.y - yr * 0.7f), Size(yr * 1.4f, yr * 1.4f), style = Stroke(w * 0.025f))
            drawArc(Color.White.copy(alpha = 0.5f), 115f, 150f, false, Offset(yc.x - yr * 0.5f, yc.y - yr * 0.9f), Size(yr * 1.4f, yr * 1.4f), style = Stroke(w * 0.025f))
        }

        CatSticker.PAPER_BOX -> {
            drawCircle(Color(0xFFE9E2D4), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawMiniCatHead(
                face = Color(0xFFF2BE88), ear = Color(0xFFD68F54), inner = Color(0xFFF5C1B5),
                nose = Color(0xFFB35D3E), cx = w * 0.50f, cy = h * 0.47f, r = w * 0.23f, sleepy = false
            )
            // Cardboard box flaps
            val leftFlap = Path().apply {
                moveTo(w * 0.24f, h * 0.54f)
                lineTo(w * 0.16f, h * 0.47f)
                lineTo(w * 0.42f, h * 0.47f)
                lineTo(w * 0.48f, h * 0.54f)
                close()
            }
            val rightFlap = Path().apply {
                moveTo(w * 0.76f, h * 0.54f)
                lineTo(w * 0.84f, h * 0.47f)
                lineTo(w * 0.58f, h * 0.47f)
                lineTo(w * 0.52f, h * 0.54f)
                close()
            }
            drawPath(leftFlap, Color(0xFFC59666))
            drawPath(rightFlap, Color(0xFFBA8B5B))
            // Box body
            drawRoundRect(
                color = Color(0xFFD3A675),
                topLeft = Offset(w * 0.23f, h * 0.54f),
                size = Size(w * 0.54f, h * 0.28f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Cute tape strip
            drawRect(Color(0xFFF2E2CA), Offset(w * 0.45f, h * 0.54f), Size(w * 0.10f, h * 0.13f))
            // Little peeking paws on rim
            drawCircle(Color(0xFFFDE6CD), w * 0.055f, Offset(w * 0.34f, h * 0.54f))
            drawCircle(Color(0xFFFDE6CD), w * 0.055f, Offset(w * 0.66f, h * 0.54f))
        }

        CatSticker.GLASSES_SLEUTH -> {
            drawCircle(Color(0xFFD9E6EE), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawMiniCatHead(
                face = Color(0xFFF5E8D5), ear = Color(0xFF6B5040), inner = Color(0xFFD9B2A8),
                nose = Color(0xFF5A3E30), cx = w * 0.48f, cy = h * 0.54f, r = w * 0.27f, sleepy = false
            )
            // Round gold detective spectacles
            val gStroke = w * 0.032f
            drawCircle(Color(0xFF423228), w * 0.095f, Offset(w * 0.39f, h * 0.52f), style = Stroke(gStroke))
            drawCircle(Color(0xFF423228), w * 0.095f, Offset(w * 0.57f, h * 0.52f), style = Stroke(gStroke))
            drawLine(Color(0xFF423228), Offset(w * 0.485f, h * 0.52f), Offset(w * 0.475f, h * 0.52f), gStroke)
            // Cute detective beret/cap brim
            drawArc(Color(0xFF5A4537), 180f, 180f, true, Offset(w * 0.28f, h * 0.20f), Size(w * 0.40f, h * 0.22f))
            // Magnifying glass bottom right
            drawLine(Color(0xFF7D5036), Offset(w * 0.72f, h * 0.70f), Offset(w * 0.80f, h * 0.80f), w * 0.05f, StrokeCap.Round)
            drawCircle(Color(0xFFBDE3F2).copy(alpha = 0.75f), w * 0.085f, Offset(w * 0.68f, h * 0.64f))
            drawCircle(Color(0xFFD99A3B), w * 0.085f, Offset(w * 0.68f, h * 0.64f), style = Stroke(w * 0.03f))
        }

        CatSticker.FLOWER_CROWN -> {
            drawCircle(Color(0xFFDCEEE2), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawMiniCatHead(
                face = Color(0xFFBDD4BC), ear = Color(0xFF668E6F), inner = Color(0xFFF3C6BB),
                nose = Color(0xFF4A6D55), cx = w * 0.50f, cy = h * 0.58f, r = w * 0.26f, sleepy = true
            )
            // 3 daisy flowers resting across forehead
            drawDaisy(Offset(w * 0.34f, h * 0.34f), w * 0.08f, Color(0xFFFFFDF8), Color(0xFFEBA93A))
            drawDaisy(Offset(w * 0.50f, h * 0.29f), w * 0.095f, Color(0xFFFFFDF8), Color(0xFFEBA93A))
            drawDaisy(Offset(w * 0.66f, h * 0.34f), w * 0.08f, Color(0xFFFFFDF8), Color(0xFFEBA93A))
        }

        CatSticker.KNIT_SCARF -> {
            drawCircle(Color(0xFFFCE4C9), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawMiniCatHead(
                face = Color(0xFFF3B27A), ear = Color(0xFFD68147), inner = Color(0xFFF6C2B5),
                nose = Color(0xFFB35937), cx = w * 0.50f, cy = h * 0.48f, r = w * 0.25f, sleepy = true
            )
            // Cozy striped knit scarf
            drawRoundRect(Color(0xFF53826B), Offset(w * 0.25f, h * 0.62f), Size(w * 0.50f, h * 0.14f), CornerRadius(w * 0.07f, w * 0.07f))
            drawRoundRect(Color(0xFFD99A3B), Offset(w * 0.33f, h * 0.62f), Size(w * 0.07f, h * 0.14f), CornerRadius(2f, 2f))
            drawRoundRect(Color(0xFFD99A3B), Offset(w * 0.58f, h * 0.62f), Size(w * 0.07f, h * 0.14f), CornerRadius(2f, 2f))
            // Hanging scarf tail
            drawRoundRect(Color(0xFF47725D), Offset(w * 0.55f, h * 0.70f), Size(w * 0.14f, h * 0.16f), CornerRadius(w * 0.04f, w * 0.04f))
        }

        CatSticker.CROWN_ROYALE -> {
            drawCircle(Color(0xFFFCECC2), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawMiniCatHead(
                face = Color(0xFFFFF6E8), ear = Color(0xFFD98047), inner = Color(0xFFF4B8AC),
                nose = Color(0xFFD27664), cx = w * 0.50f, cy = h * 0.60f, r = w * 0.26f, sleepy = false
            )
            // Golden royal crown
            val crown = Path().apply {
                moveTo(w * 0.30f, h * 0.39f)
                lineTo(w * 0.27f, h * 0.21f)
                lineTo(w * 0.41f, h * 0.31f)
                lineTo(w * 0.50f, h * 0.16f)
                lineTo(w * 0.59f, h * 0.31f)
                lineTo(w * 0.73f, h * 0.21f)
                lineTo(w * 0.70f, h * 0.39f)
                close()
            }
            drawPath(crown, Color(0xFFE9AD37))
            drawPath(crown, Color(0xFFB87F16), style = Stroke(w * 0.024f, join = StrokeJoin.Round))
            // Ruby gem dot
            drawCircle(Color(0xFFC94A4A), w * 0.038f, Offset(w * 0.50f, h * 0.33f))
        }

        CatSticker.STAR_WIZARD -> {
            drawCircle(Color(0xFFE0D7F4), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawMiniCatHead(
                face = Color(0xFF433C5C), ear = Color(0xFF28223A), inner = Color(0xFFC794AB),
                nose = Color(0xFFEAB77A), cx = w * 0.50f, cy = h * 0.60f, r = w * 0.25f, sleepy = false,
                eyeColor = Color(0xFFF8D86B), whiskerColor = Color(0xFFDDD6F0)
            )
            // Pointed starry wizard hat
            drawOval(Color(0xFF514380), Offset(w * 0.18f, h * 0.36f), Size(w * 0.64f, h * 0.14f))
            val hatCone = Path().apply {
                moveTo(w * 0.30f, h * 0.40f)
                lineTo(w * 0.54f, h * 0.11f)
                lineTo(w * 0.70f, h * 0.40f)
                close()
            }
            drawPath(hatCone, Color(0xFF6656A3))
            // Tiny golden stars
            drawSparkle(Color(0xFFF9D86B), Offset(w * 0.52f, h * 0.27f), w * 0.06f)
            drawSparkle(Color(0xFFF9D86B), Offset(w * 0.27f, h * 0.27f), w * 0.045f)
            drawSparkle(Color(0xFFF9D86B), Offset(w * 0.76f, h * 0.24f), w * 0.04f)
        }

        CatSticker.MATCHA_TEACUP -> {
            drawCircle(Color(0xFFD5EADB), w * 0.38f, Offset(w * 0.50f, h * 0.53f))
            drawSteamCurl(Color.White.copy(alpha = 0.88f), w * 0.42f, h * 0.26f, w * 0.08f)
            drawSteamCurl(Color.White.copy(alpha = 0.78f), w * 0.58f, h * 0.24f, w * 0.08f)
            drawMiniCatHead(
                face = Color(0xFFFFF8F0), ear = Color(0xFFD4925B), inner = Color(0xFFF6C2B5),
                nose = Color(0xFFB8673F), cx = w * 0.50f, cy = h * 0.48f, r = w * 0.22f, sleepy = true
            )
            // Japanese ceramic matcha bowl
            val cup = Path().apply {
                moveTo(w * 0.22f, h * 0.53f)
                lineTo(w * 0.78f, h * 0.53f)
                quadraticTo(w * 0.75f, h * 0.82f, w * 0.50f, h * 0.82f)
                quadraticTo(w * 0.25f, h * 0.82f, w * 0.22f, h * 0.53f)
                close()
            }
            drawPath(cup, Color(0xFF5D9171))
            drawLine(Color(0xFFAAD2B4), Offset(w * 0.24f, h * 0.56f), Offset(w * 0.76f, h * 0.56f), w * 0.04f, StrokeCap.Round)
            // Tiny bamboo leaf emblem on cup
            drawOval(Color(0xFFEAF5EC), Offset(w * 0.45f, h * 0.65f), Size(w * 0.10f, h * 0.05f))
        }
    }
}

private fun DrawScope.drawMiniCatHead(
    face: Color,
    ear: Color,
    inner: Color,
    nose: Color,
    cx: Float,
    cy: Float,
    r: Float,
    sleepy: Boolean,
    eyeColor: Color = Color(0xFF33251D),
    whiskerColor: Color = Color(0xFF6B5344)
) {
    // Ears
    val lEar = Path().apply {
        moveTo(cx - r * 0.82f, cy - r * 0.18f)
        lineTo(cx - r * 0.68f, cy - r * 1.18f)
        lineTo(cx - r * 0.14f, cy - r * 0.62f)
        close()
    }
    val rEar = Path().apply {
        moveTo(cx + r * 0.82f, cy - r * 0.18f)
        lineTo(cx + r * 0.68f, cy - r * 1.18f)
        lineTo(cx + r * 0.14f, cy - r * 0.62f)
        close()
    }
    drawPath(lEar, ear)
    drawPath(rEar, ear)

    val lIn = Path().apply {
        moveTo(cx - r * 0.68f, cy - r * 0.30f)
        lineTo(cx - r * 0.60f, cy - r * 0.92f)
        lineTo(cx - r * 0.26f, cy - r * 0.58f)
        close()
    }
    val rIn = Path().apply {
        moveTo(cx + r * 0.68f, cy - r * 0.30f)
        lineTo(cx + r * 0.60f, cy - r * 0.92f)
        lineTo(cx + r * 0.26f, cy - r * 0.58f)
        close()
    }
    drawPath(lIn, inner)
    drawPath(rIn, inner)

    // Round cozy head
    drawOval(face, Offset(cx - r, cy - r * 0.78f), Size(r * 2f, r * 1.62f))

    // Eyes
    if (sleepy) {
        val es = (r * 0.11f).coerceAtLeast(1.8f)
        val le = Path().apply {
            moveTo(cx - r * 0.52f, cy - r * 0.02f)
            quadraticTo(cx - r * 0.34f, cy + r * 0.14f, cx - r * 0.16f, cy - r * 0.02f)
        }
        val re = Path().apply {
            moveTo(cx + r * 0.16f, cy - r * 0.02f)
            quadraticTo(cx + r * 0.34f, cy + r * 0.14f, cx + r * 0.52f, cy - r * 0.02f)
        }
        drawPath(le, eyeColor, style = Stroke(es, cap = StrokeCap.Round))
        drawPath(re, eyeColor, style = Stroke(es, cap = StrokeCap.Round))
    } else {
        val er = r * 0.135f
        drawCircle(eyeColor, er, Offset(cx - r * 0.36f, cy - r * 0.04f))
        drawCircle(eyeColor, er, Offset(cx + r * 0.36f, cy - r * 0.04f))
        drawCircle(Color.White, er * 0.42f, Offset(cx - r * 0.40f, cy - r * 0.09f))
        drawCircle(Color.White, er * 0.42f, Offset(cx + r * 0.32f, cy - r * 0.09f))
    }

    // Rosy blush
    drawOval(Color(0xFFEA8E7E).copy(alpha = 0.35f), Offset(cx - r * 0.74f, cy + r * 0.14f), Size(r * 0.28f, r * 0.16f))
    drawOval(Color(0xFFEA8E7E).copy(alpha = 0.35f), Offset(cx + r * 0.46f, cy + r * 0.14f), Size(r * 0.28f, r * 0.16f))

    // Nose & tiny smile
    val nosePath = Path().apply {
        moveTo(cx - r * 0.12f, cy + r * 0.18f)
        lineTo(cx + r * 0.12f, cy + r * 0.18f)
        lineTo(cx, cy + r * 0.32f)
        close()
    }
    drawPath(nosePath, nose)
    val ws = (r * 0.065f).coerceAtLeast(1.2f)
    drawLine(whiskerColor, Offset(cx - r * 1.15f, cy + r * 0.12f), Offset(cx - r * 0.72f, cy + r * 0.18f), ws, StrokeCap.Round)
    drawLine(whiskerColor, Offset(cx - r * 1.10f, cy + r * 0.36f), Offset(cx - r * 0.72f, cy + r * 0.30f), ws, StrokeCap.Round)
    drawLine(whiskerColor, Offset(cx + r * 1.15f, cy + r * 0.12f), Offset(cx + r * 0.72f, cy + r * 0.18f), ws, StrokeCap.Round)
    drawLine(whiskerColor, Offset(cx + r * 1.10f, cy + r * 0.36f), Offset(cx + r * 0.72f, cy + r * 0.30f), ws, StrokeCap.Round)
}

private fun DrawScope.drawZzz(color: Color, x: Float, y: Float, s: Float) {
    val p = Path().apply {
        moveTo(x, y)
        lineTo(x + s, y)
        lineTo(x, y + s)
        lineTo(x + s, y + s)
    }
    drawPath(p, color, style = Stroke(s * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawSteamCurl(color: Color, x: Float, y: Float, s: Float) {
    val p = Path().apply {
        moveTo(x, y + s)
        quadraticTo(x - s * 0.5f, y + s * 0.5f, x, y)
        quadraticTo(x + s * 0.5f, y - s * 0.5f, x, y - s * 0.9f)
    }
    drawPath(p, color, style = Stroke(s * 0.28f, cap = StrokeCap.Round))
}

private fun DrawScope.drawDaisy(center: Offset, r: Float, petal: Color, core: Color) {
    for (i in 0 until 6) {
        val deg = i * 60f
        rotate(degrees = deg, pivot = center) {
            drawOval(petal, Offset(center.x - r * 0.28f, center.y - r * 0.98f), Size(r * 0.56f, r * 0.85f))
        }
    }
    drawCircle(core, r * 0.38f, center)
}

private fun DrawScope.drawSparkle(color: Color, center: Offset, r: Float) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x, center.y, center.x + r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + r)
        quadraticTo(center.x, center.y, center.x - r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(p, color)
}
