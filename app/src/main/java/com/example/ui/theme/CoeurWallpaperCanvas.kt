package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Renders any of the 5 curated default Wallpapers paired with any of the 15 crisp vector
 * Doodle overlays tinted delicately in the user's selected 2-color White + Accent palette.
 */
@Composable
fun CoeurChatBackdrop(
    config: CoeurAppearanceConfig,
    modifier: Modifier = Modifier,
    tileScale: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawWallpaperBase(config.wallpaper, config.accent)
            if (config.doodle != CoeurDoodle.NONE) {
                val baseAlpha = (0.045f + config.doodleIntensity * 0.095f).coerceIn(0.04f, 0.16f)
                val lineColor = config.accent.deep.copy(alpha = baseAlpha)
                val accentDotColor = config.accent.soft.copy(alpha = (baseAlpha * 2.2f).coerceAtMost(0.32f))
                drawDoodlePattern(
                    doodle = config.doodle,
                    lineColor = lineColor,
                    accentFill = accentDotColor,
                    scale = tileScale
                )
            }
        }
        content()
    }
}

private fun DrawScope.drawWallpaperBase(
    wallpaper: CoeurWallpaper,
    accent: CoeurAccentPalette
) {
    when (wallpaper) {
        CoeurWallpaper.PORCELAIN_PURE -> {
            drawRect(color = Color(0xFFFAF9F6))
        }

        CoeurWallpaper.SUNLIT_LINEN -> {
            drawRect(color = Color(0xFFFFFEFC))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.soft.copy(alpha = 0.22f),
                        accent.soft.copy(alpha = 0.06f),
                        Color(0xFFFAF9F6)
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.14f),
                    radius = hypot(size.width, size.height) * 0.85f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.soft.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.86f),
                    radius = hypot(size.width, size.height) * 0.6f
                )
            )
        }

        CoeurWallpaper.SILK_PARCHMENT -> {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        accent.surfaceTint,
                        accent.soft.copy(alpha = 0.18f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
        }

        CoeurWallpaper.ATELIER_HORIZON -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        accent.surfaceTint,
                        accent.soft.copy(alpha = 0.20f),
                        Color(0xFFFFFDF9)
                    )
                )
            )
        }

        CoeurWallpaper.IVORY_GALLERY -> {
            drawRect(color = Color(0xFFFFFFFF))
            val step = 28.dp.toPx()
            val weaveColor = accent.deep.copy(alpha = 0.03f)
            var x = 0f
            while (x <= size.width) {
                drawLine(weaveColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.7f)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(weaveColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.7f)
                y += step
            }
        }
    }
}

private fun DrawScope.drawDoodlePattern(
    doodle: CoeurDoodle,
    lineColor: Color,
    accentFill: Color,
    scale: Float
) {
    val cell = (68.dp.toPx() * scale).coerceAtLeast(28f)
    val stroke = Stroke(width = (1.35.dp.toPx() * scale).coerceAtLeast(0.8f), cap = StrokeCap.Round, join = StrokeJoin.Round)

    if (doodle == CoeurDoodle.KINTSUGI) {
        drawKintsugiVeins(lineColor, accentFill, stroke)
        return
    }

    val cols = (size.width / cell).toInt() + 2
    val rows = (size.height / cell).toInt() + 2

    for (r in 0..rows) {
        for (c in 0..cols) {
            val offsetX = c * cell + if (r % 2 == 1) cell * 0.5f else 0f
            val offsetY = r * cell
            val variant = (r * 7 + c * 3) % 4
            val tilt = when ((r + c) % 4) {
                0 -> -14f
                1 -> 12f
                2 -> -6f
                else -> 18f
            }

            translate(left = offsetX, top = offsetY) {
                rotate(degrees = if (doodle == CoeurDoodle.SEIGAIHA || doodle == CoeurDoodle.BAUHAUS) 0f else tilt, pivot = Offset.Zero) {
                    val u = cell * 0.23f
                    when (doodle) {
                        CoeurDoodle.CLASSIC_CHAT -> drawClassicMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.BOTANICAL -> drawBotanicalMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.CELESTIAL -> drawCelestialMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.ORIGAMI -> drawOrigamiMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.PARISIAN -> drawParisianMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.BAUHAUS -> drawBauhausMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.SEIGAIHA -> drawWaveMotif(u, lineColor, stroke)
                        CoeurDoodle.MONOGRAM_OE -> drawCoeurMonogramMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.BRUSHSTROKES -> drawBrushstrokeMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.FLORAL_PETALS -> drawFloralMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.ARCH_LINEWORK -> drawArchMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.ACOUSTIC -> drawAcousticMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.VOYAGE -> drawVoyageMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.STARDUST -> drawStardustMotif(variant, u, lineColor, accentFill, stroke)
                        CoeurDoodle.KINTSUGI, CoeurDoodle.NONE -> Unit
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawHeartPath(u: Float, color: Color, stroke: Stroke) {
    val p = Path().apply {
        moveTo(0f, u * 0.72f)
        cubicTo(-u * 1.15f, u * 0.05f, -u * 0.95f, -u * 0.92f, 0f, -u * 0.30f)
        cubicTo(u * 0.95f, -u * 0.92f, u * 1.15f, u * 0.05f, 0f, u * 0.72f)
        close()
    }
    drawPath(p, color, style = stroke)
}

private fun DrawScope.drawFourPointStar(u: Float, color: Color, stroke: Stroke) {
    val p = Path().apply {
        moveTo(0f, -u)
        quadraticTo(0f, 0f, u, 0f)
        quadraticTo(0f, 0f, 0f, u)
        quadraticTo(0f, 0f, -u, 0f)
        quadraticTo(0f, 0f, 0f, -u)
        close()
    }
    drawPath(p, color, style = stroke)
}

private fun DrawScope.drawClassicMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> { // Chat bubble
            drawRoundRect(c, Offset(-u, -u * 0.7f), Size(u * 2f, u * 1.3f), CornerRadius(u * 0.45f), style = st)
            drawLine(c, Offset(-u * 0.45f, -u * 0.15f), Offset(u * 0.45f, -u * 0.15f), st.width)
            drawLine(c, Offset(-u * 0.45f, u * 0.2f), Offset(u * 0.2f, u * 0.2f), st.width)
        }
        1 -> drawHeartPath(u * 0.85f, c, st)
        2 -> { // Paper plane
            val p = Path().apply {
                moveTo(-u, 0f); lineTo(u, -u * 0.7f); lineTo(u * 0.2f, u * 0.85f); lineTo(-u * 0.15f, u * 0.15f); close()
            }
            drawPath(p, c, style = st)
            drawLine(c, Offset(-u * 0.15f, u * 0.15f), Offset(u, -u * 0.7f), st.width)
        }
        else -> {
            drawCircle(fill, u * 0.35f, Offset(u * 0.7f, -u * 0.6f))
            drawFourPointStar(u * 0.82f, c, st)
        }
    }
}

private fun DrawScope.drawBotanicalMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0, 2 -> {
            val leaf = Path().apply {
                moveTo(-u, u * 0.6f)
                quadraticTo(-u * 0.2f, -u * 0.9f, u, -u * 0.6f)
                quadraticTo(u * 0.2f, u * 0.9f, -u, u * 0.6f)
            }
            drawPath(leaf, c, style = st)
            drawLine(c, Offset(-u, u * 0.6f), Offset(u * 0.75f, -u * 0.45f), st.width * 0.85f)
        }
        1 -> {
            drawLine(c, Offset(0f, u), Offset(0f, -u), st.width)
            drawOval(c, Offset(0f, -u * 0.8f), Size(u * 0.75f, u * 0.45f), style = st)
            drawOval(c, Offset(-u * 0.75f, -u * 0.15f), Size(u * 0.75f, u * 0.45f), style = st)
        }
        else -> {
            drawCircle(fill, u * 0.45f, Offset.Zero)
            drawCircle(c, u * 0.45f, Offset.Zero, style = st)
            drawLine(c, Offset(0f, u * 0.45f), Offset(0f, u * 1.1f), st.width)
        }
    }
}

private fun DrawScope.drawCelestialMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> { // Crescent moon
            val p = Path().apply {
                moveTo(u * 0.3f, -u * 0.9f)
                cubicTo(-u * 0.9f, -u * 0.7f, -u * 0.9f, u * 0.7f, u * 0.3f, u * 0.9f)
                cubicTo(-u * 0.35f, u * 0.45f, -u * 0.35f, -u * 0.45f, u * 0.3f, -u * 0.9f)
            }
            drawPath(p, c, style = st)
        }
        1 -> drawFourPointStar(u * 0.95f, c, st)
        2 -> { // Ringed planet
            drawCircle(c, u * 0.55f, Offset.Zero, style = st)
            drawOval(c, Offset(-u * 1.15f, -u * 0.25f), Size(u * 2.3f, u * 0.5f), style = st)
        }
        else -> {
            drawCircle(fill, u * 0.3f, Offset.Zero)
            drawCircle(c, u * 0.85f, Offset.Zero, style = st)
            drawCircle(c, u * 0.18f, Offset(u * 0.85f, 0f))
        }
    }
}

private fun DrawScope.drawOrigamiMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    val p = Path()
    when (v) {
        0, 2 -> {
            p.moveTo(0f, -u); p.lineTo(u * 0.9f, 0f); p.lineTo(0f, u); p.lineTo(-u * 0.9f, 0f); p.close()
            drawPath(p, c, style = st)
            drawLine(c, Offset(-u * 0.9f, 0f), Offset(u * 0.9f, 0f), st.width * 0.8f)
        }
        1 -> {
            p.moveTo(-u, u * 0.5f); p.lineTo(0f, -u); p.lineTo(u, u * 0.5f); p.close()
            drawPath(p, fill)
            drawPath(p, c, style = st)
        }
        else -> {
            p.moveTo(-u, -u * 0.2f); p.lineTo(u, -u * 0.7f); p.lineTo(0f, u * 0.8f); p.close()
            drawPath(p, c, style = st)
            drawLine(c, Offset(0f, u * 0.8f), Offset(0f, -u * 0.45f), st.width * 0.8f)
        }
    }
}

private fun DrawScope.drawParisianMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> { // Espresso cup
            drawRoundRect(c, Offset(-u * 0.7f, -u * 0.3f), Size(u * 1.3f, u * 0.95f), CornerRadius(u * 0.25f), style = st)
            drawArc(c, -90f, 180f, false, Offset(u * 0.4f, -u * 0.1f), Size(u * 0.55f, u * 0.55f), style = st)
            drawLine(c, Offset(-u * 0.9f, u * 0.85f), Offset(u * 0.85f, u * 0.85f), st.width)
        }
        1 -> drawHeartPath(u * 0.8f, c, st)
        2 -> { // Croissant curve
            drawArc(c, 200f, 140f, false, Offset(-u, -u * 0.6f), Size(u * 2f, u * 1.4f), style = st)
            drawArc(c, 210f, 120f, false, Offset(-u * 0.65f, -u * 0.25f), Size(u * 1.3f, u * 0.9f), style = st)
        }
        else -> {
            drawCircle(fill, u * 0.42f, Offset.Zero)
            drawFourPointStar(u * 0.72f, c, st)
        }
    }
}

private fun DrawScope.drawBauhausMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> {
            drawArc(c, 180f, 90f, false, Offset(-u, -u), Size(u * 2f, u * 2f), style = st)
            drawArc(c, 180f, 90f, false, Offset(-u * 0.55f, -u * 0.55f), Size(u * 1.1f, u * 1.1f), style = st)
        }
        1 -> {
            drawCircle(fill, u * 0.55f, Offset.Zero)
            drawCircle(c, u * 0.78f, Offset.Zero, style = st)
        }
        2 -> {
            drawRect(c, Offset(-u * 0.65f, -u * 0.65f), Size(u * 1.3f, u * 1.3f), style = st)
            drawLine(c, Offset(-u * 0.65f, u * 0.65f), Offset(u * 0.65f, -u * 0.65f), st.width)
        }
        else -> {
            val tri = Path().apply {
                moveTo(0f, -u * 0.8f); lineTo(u * 0.8f, u * 0.65f); lineTo(-u * 0.8f, u * 0.65f); close()
            }
            drawPath(tri, c, style = st)
        }
    }
}

private fun DrawScope.drawWaveMotif(u: Float, c: Color, st: Stroke) {
    for (i in 1..3) {
        val r = u * (0.45f * i)
        drawArc(c, 180f, 180f, false, Offset(-r, -r * 0.5f), Size(r * 2f, r * 2f), style = st)
    }
}

private fun DrawScope.drawCoeurMonogramMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0, 2 -> { // Sculpted œ ligature silhouette
            drawOval(c, Offset(-u * 1.05f, -u * 0.55f), Size(u * 1.05f, u * 1.1f), style = st)
            drawArc(c, -20f, 310f, false, Offset(-u * 0.1f, -u * 0.55f), Size(u * 1.1f, u * 1.1f), style = st)
            drawLine(c, Offset(-u * 0.05f, 0f), Offset(u * 0.95f, 0f), st.width)
        }
        1 -> drawHeartPath(u * 0.78f, c, st)
        else -> {
            drawCircle(fill, u * 0.3f, Offset.Zero)
            drawFourPointStar(u * 0.65f, c, st)
        }
    }
}

private fun DrawScope.drawBrushstrokeMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    val p = Path().apply {
        moveTo(-u, u * 0.4f)
        cubicTo(-u * 0.35f, -u * 0.9f, u * 0.35f, u * 0.9f, u, -u * 0.4f)
    }
    drawPath(p, c, style = st)
    if (v % 2 == 0) {
        drawCircle(fill, u * 0.32f, Offset(0f, -u * 0.65f))
    }
}

private fun DrawScope.drawFloralMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0, 2 -> {
            for (i in 0 until 5) {
                val angle = i * (2.0 * PI / 5.0)
                val cx = (cos(angle) * u * 0.55f).toFloat()
                val cy = (sin(angle) * u * 0.55f).toFloat()
                drawCircle(c, u * 0.34f, Offset(cx, cy), style = st)
            }
            drawCircle(fill, u * 0.26f, Offset.Zero)
        }
        else -> {
            drawOval(c, Offset(-u * 0.3f, -u * 0.8f), Size(u * 0.6f, u * 1.1f), style = st)
            drawLine(c, Offset(0f, u * 0.3f), Offset(0f, u * 1.0f), st.width)
        }
    }
}

private fun DrawScope.drawArchMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0, 2 -> {
            val arch = Path().apply {
                moveTo(-u * 0.65f, u * 0.85f)
                lineTo(-u * 0.65f, -u * 0.15f)
                cubicTo(-u * 0.65f, -u * 0.95f, u * 0.65f, -u * 0.95f, u * 0.65f, -u * 0.15f)
                lineTo(u * 0.65f, u * 0.85f)
                close()
            }
            drawPath(arch, c, style = st)
        }
        1 -> {
            drawLine(c, Offset(-u * 0.7f, 0f), Offset(u * 0.7f, 0f), st.width)
            drawLine(c, Offset(0f, -u * 0.7f), Offset(0f, u * 0.7f), st.width)
            drawCircle(fill, u * 0.3f, Offset.Zero)
        }
        else -> {
            drawRoundRect(c, Offset(-u * 0.5f, -u * 0.8f), Size(u, u * 1.6f), CornerRadius(u * 0.5f), style = st)
        }
    }
}

private fun DrawScope.drawAcousticMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> { // Eighth note
            drawOval(c, Offset(-u * 0.6f, u * 0.25f), Size(u * 0.65f, u * 0.45f), style = st)
            drawLine(c, Offset(u * 0.02f, u * 0.42f), Offset(u * 0.02f, -u * 0.85f), st.width)
            drawLine(c, Offset(u * 0.02f, -u * 0.85f), Offset(u * 0.65f, -u * 0.45f), st.width)
        }
        1 -> { // Soundwave bars
            drawLine(c, Offset(-u * 0.6f, -u * 0.3f), Offset(-u * 0.6f, u * 0.3f), st.width)
            drawLine(c, Offset(0f, -u * 0.75f), Offset(0f, u * 0.75f), st.width)
            drawLine(c, Offset(u * 0.6f, -u * 0.45f), Offset(u * 0.6f, u * 0.45f), st.width)
        }
        2 -> {
            drawCircle(c, u * 0.75f, Offset.Zero, style = st)
            drawCircle(fill, u * 0.25f, Offset.Zero)
        }
        else -> drawHeartPath(u * 0.65f, c, st)
    }
}

private fun DrawScope.drawVoyageMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> { // Globe
            drawCircle(c, u * 0.78f, Offset.Zero, style = st)
            drawOval(c, Offset(-u * 0.38f, -u * 0.78f), Size(u * 0.76f, u * 1.56f), style = st)
            drawLine(c, Offset(-u * 0.78f, 0f), Offset(u * 0.78f, 0f), st.width * 0.85f)
        }
        1 -> { // Map pin
            drawCircle(c, u * 0.55f, Offset(0f, -u * 0.25f), style = st)
            drawCircle(fill, u * 0.22f, Offset(0f, -u * 0.25f))
            drawLine(c, Offset(-u * 0.42f, u * 0.1f), Offset(0f, u * 0.85f), st.width)
            drawLine(c, Offset(u * 0.42f, u * 0.1f), Offset(0f, u * 0.85f), st.width)
        }
        2 -> drawFourPointStar(u * 0.85f, c, st)
        else -> {
            val plane = Path().apply {
                moveTo(-u, 0f); lineTo(u, -u * 0.6f); lineTo(u * 0.15f, u * 0.75f); close()
            }
            drawPath(plane, c, style = st)
        }
    }
}

private fun DrawScope.drawStardustMotif(v: Int, u: Float, c: Color, fill: Color, st: Stroke) {
    when (v) {
        0 -> drawFourPointStar(u * 0.9f, c, st)
        1 -> {
            drawCircle(fill, u * 0.4f, Offset(-u * 0.3f, 0f))
            drawCircle(c, u * 0.22f, Offset(u * 0.55f, -u * 0.45f), style = st)
        }
        2 -> {
            val d = Path().apply {
                moveTo(0f, -u * 0.75f); lineTo(u * 0.55f, 0f); lineTo(0f, u * 0.75f); lineTo(-u * 0.55f, 0f); close()
            }
            drawPath(d, c, style = st)
        }
        else -> {
            drawCircle(c, u * 0.48f, Offset.Zero, style = st)
            drawCircle(c, u * 0.14f, Offset(u * 0.8f, u * 0.5f))
        }
    }
}

private fun DrawScope.drawKintsugiVeins(c: Color, fill: Color, st: Stroke) {
    val veins = listOf(
        listOf(Offset(0f, size.height * 0.14f), Offset(size.width * 0.34f, size.height * 0.22f), Offset(size.width * 0.68f, size.height * 0.12f), Offset(size.width, size.height * 0.26f)),
        listOf(Offset(size.width * 0.34f, size.height * 0.22f), Offset(size.width * 0.46f, size.height * 0.52f), Offset(size.width * 0.18f, size.height * 0.78f), Offset(0f, size.height * 0.92f)),
        listOf(Offset(size.width * 0.46f, size.height * 0.52f), Offset(size.width * 0.78f, size.height * 0.64f), Offset(size.width, size.height * 0.58f)),
        listOf(Offset(size.width * 0.78f, size.height * 0.64f), Offset(size.width * 0.62f, size.height * 0.96f))
    )
    veins.forEach { pts ->
        val p = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                quadraticTo(
                    (prev.x + curr.x) * 0.5f + 16f,
                    (prev.y + curr.y) * 0.5f - 12f,
                    curr.x,
                    curr.y
                )
            }
        }
        drawPath(p, fill, style = Stroke(width = st.width * 2.4f, cap = StrokeCap.Round))
        drawPath(p, c, style = st)
    }
}
