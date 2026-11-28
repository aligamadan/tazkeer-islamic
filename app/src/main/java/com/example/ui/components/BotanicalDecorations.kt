package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Modern Islamic 8-point Rub el Hizb star ornament divider.
 * Keeps the BotanicalDivider name so all existing screens inherit the upgraded Islamic ornament.
 */
@Composable
fun BotanicalDivider(
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
    starColor: Color = MaterialTheme.colorScheme.secondary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.width(200.dp).height(22.dp)) {
            val midY = size.height / 2f
            val midX = size.width / 2f

            // Left tapered decorative line
            drawLine(
                color = lineColor,
                start = Offset(12f, midY),
                end = Offset(midX - 18f, midY),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Right tapered decorative line
            drawLine(
                color = lineColor,
                start = Offset(midX + 18f, midY),
                end = Offset(size.width - 12f, midY),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Side diamond accents
            drawDiamond(Offset(midX - 24f, midY), 3.dp.toPx(), lineColor)
            drawDiamond(Offset(midX + 24f, midY), 3.dp.toPx(), lineColor)

            // Center 8-point Rub el Hizb star
            drawRubElHizb(
                center = Offset(midX, midY),
                radius = 7.dp.toPx(),
                color = starColor,
                strokeWidth = 1.4.dp.toPx()
            )
            drawCircle(
                color = starColor,
                radius = 2.dp.toPx(),
                center = Offset(midX, midY)
            )
        }
    }
}

/**
 * Subtle procedural Islamic geometric star lattice overlay for hero banners, Mushaf headers,
 * and the lock-screen Adhan alert.
 */
@Composable
fun IslamicGeometricPatternCanvas(
    modifier: Modifier = Modifier,
    patternColor: Color = Color.White.copy(alpha = 0.08f),
    tileSizeDp: Dp = 56.dp
) {
    Canvas(modifier = modifier) {
        val tilePx = tileSizeDp.toPx().coerceAtLeast(24f)
        val cols = ceil(size.width / tilePx).toInt() + 1
        val rows = ceil(size.height / tilePx).toInt() + 1
        val starRadius = tilePx * 0.34f
        val stroke = 1.dp.toPx()

        for (r in 0..rows) {
            for (c in 0..cols) {
                val cx = c * tilePx + (if (r % 2 == 1) tilePx / 2f else 0f)
                val cy = r * tilePx
                drawRubElHizb(
                    center = Offset(cx, cy),
                    radius = starRadius,
                    color = patternColor,
                    strokeWidth = stroke
                )
            }
        }
    }
}

/**
 * 8-pointed Rub el Hizb medallion for Surah/Ayah numbers.
 */
@Composable
fun IslamicStarMedallion(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    borderColor: Color = MaterialTheme.colorScheme.secondary,
    fillColor: Color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = (this.size.minDimension / 2f) * 0.86f
            val side = r * 1.414f
            val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)

            drawRect(color = fillColor, topLeft = topLeft, size = Size(side, side))
            rotate(45f, pivot = center) {
                drawRect(color = fillColor, topLeft = topLeft, size = Size(side, side))
            }
            drawRubElHizb(
                center = center,
                radius = r,
                color = borderColor,
                strokeWidth = 1.4.dp.toPx()
            )
        }
        content()
    }
}

private fun DrawScope.drawRubElHizb(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float
) {
    val side = radius * 1.414f
    val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
    val rectSize = Size(side, side)
    val stroke = Stroke(width = strokeWidth)
    drawRect(color = color, topLeft = topLeft, size = rectSize, style = stroke)
    rotate(degrees = 45f, pivot = center) {
        drawRect(color = color, topLeft = topLeft, size = rectSize, style = stroke)
    }
}

private fun DrawScope.drawDiamond(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    drawPath(path = path, color = color)
}
