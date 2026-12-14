package com.example.ui.adaptive

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.crypto.QrCodeEngine
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Deep green self-healing studio cutting-mat backdrop with precision dual-scale grid,
 * registration crosshairs, edge ruler ticks, tactile micro-grain, and slow drifting
 * organic leaf shadows with gentle scroll-linked parallax.
 */
@Composable
fun CuttingMatStudioBackground(
    modifier: Modifier = Modifier,
    matCenter: Color = CuttingMatCenter,
    matEdge: Color = CuttingMatDeep,
    gridMajorColor: Color = CuttingMatGridMajor,
    gridMinorColor: Color = CuttingMatGridMinor,
    leafShadowColor: Color = LeafShadowCore,
    showLeafShadows: Boolean = true,
    isDark: Boolean = true,
    parallaxOffsetPx: Float = 0f,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "cutting_mat_foliage")
    val driftPhaseA by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 19000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "leaf_drift_a"
    )
    val driftPhaseB by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 27000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "leaf_drift_b"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Studio desk lighting gradient over self-healing mat
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(matCenter, matEdge),
                    center = Offset(size.width * 0.42f, size.height * 0.24f),
                    radius = hypot(size.width, size.height) * 0.88f
                )
            )

            // 2. Dual-scale cutting-mat grid with subtle vertical scroll parallax
            val minorStep = 16.dp.toPx()
            val majorStep = 64.dp.toPx()
            val gridParallaxY = -(parallaxOffsetPx * 0.18f) % majorStep

            var x = 0f
            var colIndex = 0
            while (x <= size.width) {
                val isMajor = colIndex % 4 == 0
                drawLine(
                    color = if (isMajor) gridMajorColor else gridMinorColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 1.15f else 0.7f
                )
                x += minorStep
                colIndex++
            }

            var y = gridParallaxY - majorStep
            var rowIndex = -4
            while (y <= size.height + majorStep) {
                val isMajor = ((rowIndex % 4) + 4) % 4 == 0
                drawLine(
                    color = if (isMajor) gridMajorColor else gridMinorColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isMajor) 1.15f else 0.7f
                )
                y += minorStep
                rowIndex++
            }

            // 3. Registration crosshairs (+) at major intersections & subtle left-edge ruler ticks
            val crossHalf = 3.5.dp.toPx()
            val crossColor = gridMajorColor.copy(alpha = (gridMajorColor.alpha * 1.55f).coerceAtMost(0.75f))
            var mx = majorStep
            while (mx < size.width) {
                var my = gridParallaxY
                while (my < size.height) {
                    if (my > 0f) {
                        drawLine(crossColor, Offset(mx - crossHalf, my), Offset(mx + crossHalf, my), strokeWidth = 1.4f)
                        drawLine(crossColor, Offset(mx, my - crossHalf), Offset(mx, my + crossHalf), strokeWidth = 1.4f)
                    }
                    my += majorStep
                }
                mx += majorStep
            }

            // Ruler edge ticks along left margin
            var ry = gridParallaxY
            while (ry < size.height) {
                if (ry > 0f) {
                    drawLine(crossColor, Offset(0f, ry), Offset(9.dp.toPx(), ry), strokeWidth = 1.4f)
                    drawLine(gridMajorColor, Offset(0f, ry + minorStep * 2), Offset(5.dp.toPx(), ry + minorStep * 2), strokeWidth = 1f)
                }
                ry += majorStep
            }

            // 4. Tactile matte grain stippling
            val grainColor = if (isDark) Color.White.copy(alpha = 0.032f) else Color.Black.copy(alpha = 0.028f)
            val rng = Random(7331)
            for (i in 0 until 210) {
                val gx = rng.nextFloat() * size.width
                val gy = rng.nextFloat() * size.height
                drawCircle(grainColor, radius = if (i % 5 == 0) 1.5f else 0.85f, center = Offset(gx, gy))
            }

            // 5. Slow drifting botanical leaf shadows with layered scroll parallax
            if (showLeafShadows) {
                val leafParallaxY = -(parallaxOffsetPx * 0.36f)
                val swayX1 = sin(driftPhaseA) * 18.dp.toPx()
                val swayY1 = cos(driftPhaseA * 0.7f) * 11.dp.toPx()
                val rot1 = -24f + sin(driftPhaseA) * 4.5f

                // Top-right overhanging botanical frond shadow
                drawBotanicalFrondShadow(
                    origin = Offset(size.width * 0.94f + swayX1, size.height * 0.06f + swayY1 + leafParallaxY * 0.35f),
                    scale = size.minDimension * 0.0029f,
                    rotationDeg = rot1,
                    coreColor = leafShadowColor
                )

                // Mid-left slow drifting monstera/fern shadow
                val swayX2 = cos(driftPhaseB) * 22.dp.toPx()
                val swayY2 = sin(driftPhaseB) * 14.dp.toPx()
                val rot2 = 132f + cos(driftPhaseB) * 5.2f
                drawBotanicalFrondShadow(
                    origin = Offset(-size.width * 0.05f + swayX2, size.height * 0.48f + swayY2 + leafParallaxY * 0.5f),
                    scale = size.minDimension * 0.0026f,
                    rotationDeg = rot2,
                    coreColor = leafShadowColor.copy(alpha = leafShadowColor.alpha * 0.82f)
                )

                // Lower-right soft drifting leaf cluster
                val swayX3 = sin(driftPhaseB + 1.4f) * 16.dp.toPx()
                val swayY3 = cos(driftPhaseA + 0.9f) * 10.dp.toPx()
                val rot3 = -58f + sin(driftPhaseB) * 3.8f
                drawBotanicalFrondShadow(
                    origin = Offset(size.width * 0.86f + swayX3, size.height * 0.88f + swayY3 + leafParallaxY * 0.25f),
                    scale = size.minDimension * 0.0022f,
                    rotationDeg = rot3,
                    coreColor = leafShadowColor.copy(alpha = leafShadowColor.alpha * 0.7f)
                )
            }
        }

        content()
    }
}

private fun DrawScope.drawBotanicalFrondShadow(
    origin: Offset,
    scale: Float,
    rotationDeg: Float,
    coreColor: Color
) {
    val softColor = coreColor.copy(alpha = coreColor.alpha * 0.45f)
    withTransform({
        translate(left = origin.x, top = origin.y)
        rotate(degrees = rotationDeg, pivot = Offset.Zero)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
        // Soft diffused penumbra layer (slightly enlarged and offset)
        withTransform({
            translate(left = 10f, top = 14f)
            scale(scaleX = 1.07f, scaleY = 1.07f, pivot = Offset.Zero)
        }) {
            drawSingleFrondGeometry(softColor)
        }
        // Core shadow layer
        drawSingleFrondGeometry(coreColor)
    }
}

private fun DrawScope.drawSingleFrondGeometry(color: Color) {
    // Graceful curved stem
    val stem = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-75f, 38f, -155f, 92f, -245f, 165f)
    }
    drawPath(stem, color = color, style = Stroke(width = 7f))

    // Paired organic leaflets along the stem
    val pairs = listOf(
        Triple(Offset(-36f, 20f), -58f, 1.0f),
        Triple(Offset(-82f, 48f), -52f, 1.18f),
        Triple(Offset(-132f, 82f), -48f, 1.08f),
        Triple(Offset(-182f, 118f), -44f, 0.88f),
        Triple(Offset(-222f, 148f), -36f, 0.65f)
    )

    pairs.forEach { (pos, baseAngle, s) ->
        drawLeafBlade(pos, baseAngle - 36f, 96f * s, 28f * s, color)
        drawLeafBlade(pos, baseAngle + 52f, 86f * s, 25f * s, color)
    }
}

private fun DrawScope.drawLeafBlade(
    anchor: Offset,
    angleDeg: Float,
    length: Float,
    width: Float,
    color: Color
) {
    withTransform({
        translate(left = anchor.x, top = anchor.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        val leaf = Path().apply {
            moveTo(0f, 0f)
            cubicTo(
                length * 0.28f, -width,
                length * 0.72f, -width * 0.82f,
                length, 0f
            )
            cubicTo(
                length * 0.72f, width * 0.82f,
                length * 0.28f, width,
                0f, 0f
            )
            close()
        }
        drawPath(leaf, color = color)
    }
}

/**
 * Adds subtle tactile paper/charcoal surface grain and optional architectural lines.
 */
fun Modifier.editorialSurfaceGrain(
    grainAlpha: Float,
    isDark: Boolean,
    showGrid: Boolean = false,
    gridAccent: Color = Color.Transparent
): Modifier = this.drawBehind {
    val dotColor = if (isDark) Color.White.copy(alpha = grainAlpha) else Color.Black.copy(alpha = grainAlpha)

    if (showGrid) {
        val step = 36.dp.toPx()
        val lineColor = gridAccent.copy(alpha = 0.08f)
        var x = 0f
        while (x < size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
    }

    val rng = Random(4207)
    val count = 140
    for (i in 0 until count) {
        val px = rng.nextFloat() * size.width
        val py = rng.nextFloat() * size.height
        val radius = if (i % 4 == 0) 1.5f else 0.85f
        drawCircle(color = dotColor, radius = radius, center = Offset(px, py))
    }
}

/**
 * Tactile color-blocked studio card with crisp ink border, hard-offset editorial shadow,
 * subtle paper/charcoal grain, and responsive spring press compression.
 */
@Composable
fun TactileStudioCard(
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color = StudioInk,
    shadowColor: Color = StudioInk,
    cornerRadius: Dp = 14.dp,
    shadowOffset: Dp = 3.5.dp,
    isDarkSurface: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.978f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_press_scale"
    )
    val pressShift by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "card_press_shift"
    )

    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val offsetPx = shadowOffset.toPx() * (1f - pressShift * 0.65f)
                val radiusPx = cornerRadius.toPx()
                drawRoundRect(
                    color = shadowColor.copy(alpha = 0.72f),
                    topLeft = Offset(offsetPx, offsetPx),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            }
            .graphicsLayer {
                val shiftPx = shadowOffset.toPx() * 0.55f * pressShift
                translationX = shiftPx
                translationY = shiftPx
            }
    ) {
        val cardModifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .editorialSurfaceGrain(
                grainAlpha = if (isDarkSurface) 0.055f else 0.042f,
                isDark = isDarkSurface
            )
            .border(1.5.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )

        Column(modifier = cardModifier, content = content)
    }
}

/**
 * Crisp procedural dot-matrix graphic for signal telemetry, decorative corner grids,
 * and rhythm indicators on color-blocked studio cards.
 */
@Composable
fun DotMatrixGraphic(
    rows: Int,
    columns: Int,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    activeFraction: Float = 1f,
    patternSeed: Int = 11,
    dotSize: Dp = 3.5.dp,
    spacing: Dp = 3.dp
) {
    val totalWidth = (dotSize * columns) + (spacing * (columns - 1).coerceAtLeast(0))
    val totalHeight = (dotSize * rows) + (spacing * (rows - 1).coerceAtLeast(0))

    Canvas(modifier = modifier.size(width = totalWidth, height = totalHeight)) {
        val r = dotSize.toPx() / 2f
        val stepX = (dotSize + spacing).toPx()
        val stepY = (dotSize + spacing).toPx()
        val activeCols = (columns * activeFraction.coerceIn(0f, 1f)).toInt()

        for (c in 0 until columns) {
            for (row in 0 until rows) {
                val cx = r + c * stepX
                val cy = r + row * stepY
                val waveHit = ((c * 7 + row * 13 + patternSeed) % 5) != 0
                val isActive = c < activeCols && (activeFraction >= 0.99f || waveHit)
                drawCircle(
                    color = if (isActive) activeColor else inactiveColor,
                    radius = r,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

/**
 * Crisp stamped monospace status pill (e.g., EPOCH #04 • VERIFIED, 03/04 RELAYS).
 */
@Composable
fun StampedStatusPill(
    text: String,
    accentColor: Color,
    backgroundColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    pulseDot: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pill_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (pulseDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = pulseAlpha))
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CryptoMonoFont,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Tactile die-cut angled sticker tag with crisp border and hard micro-shadow.
 */
@Composable
fun AngledPriorityTag(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    angleDegrees: Float = -2.6f
) {
    Box(
        modifier = modifier
            .rotate(angleDegrees)
            .drawBehind {
                val off = 2.dp.toPx()
                drawRoundRect(
                    color = StudioInk.copy(alpha = 0.65f),
                    topLeft = Offset(off, off),
                    size = size,
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
            .background(backgroundColor, RoundedCornerShape(4.dp))
            .border(1.2.dp, StudioInk, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CryptoMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}

/**
 * Renders a real standard ISO/IEC 18004 scannable QR code using ZXing.
 * Scannable by Ciphera's built-in QR scanner or any standard phone camera.
 */
@Composable
fun CryptographicQrCanvas(
    seedText: String,
    foregroundColor: Color,
    accentColor: Color,
    backgroundColor: Color,
    size: Dp = 188.dp,
    modifier: Modifier = Modifier
) {
    val fgArgb = foregroundColor.toArgb()
    val bgArgb = backgroundColor.toArgb()
    val qrBitmap = remember(seedText, fgArgb, bgArgb) {
        QrCodeEngine.generateQrBitmap(
            content = seedText,
            sizePx = 512,
            darkColor = fgArgb,
            lightColor = bgArgb
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val off = 3.5.dp.toPx()
                drawRoundRect(
                    color = StudioInk.copy(alpha = 0.7f),
                    topLeft = Offset(off, off),
                    size = this.size,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor)
            .border(1.5.dp, accentColor, RoundedCornerShape(14.dp))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Scannable QR code",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Full-screen crisp radial shockwave animation played immediately on Panic Wipe.
 */
@Composable
fun ShockwavePanicOverlay(
    visible: Boolean,
    onAnimationFinished: () -> Unit
) {
    if (!visible) return

    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
        )
        onAnimationFinished()
    }

    val p = progress.value
    val fadeOut = (1f - ((p - 0.65f).coerceAtLeast(0f) / 0.35f)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid.copy(alpha = 0.88f * fadeOut)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxRadius = hypot(size.width, size.height) * 0.75f
            val center = Offset(size.width / 2f, size.height / 2f)

            val r1 = maxRadius * p
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        BurnEmber.copy(alpha = 0.55f * fadeOut),
                        BurnAmber.copy(alpha = 0.9f * fadeOut)
                    ),
                    center = center,
                    radius = r1.coerceAtLeast(1f)
                ),
                radius = r1,
                center = center,
                style = Stroke(width = (34.dp.toPx() * (1f - p * 0.7f)).coerceAtLeast(3f))
            )

            val r2 = (maxRadius * (p - 0.14f).coerceAtLeast(0f)) * 0.9f
            if (r2 > 2f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.75f * fadeOut),
                    radius = r2,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "PANIC ZEROIZE",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = DisplayCondensedFont
                ),
                color = BurnEmber.copy(alpha = fadeOut)
            )
            Text(
                text = "PURGING KEYSTORE • SHREDDING EPHEMERAL ROOMS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CryptoMonoFont
                ),
                color = Color.White.copy(alpha = 0.9f * fadeOut)
            )
        }
    }
}
