package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.system.CrosshairStyle
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ShieldCrimson
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.ThermalAmber

fun crosshairPaletteColor(index: Int): Color = when (index) {
    1 -> CyberCyan
    2 -> ThermalAmber
    3 -> ShieldCrimson
    4 -> InkPrimary
    else -> ElectricLime
}

@Composable
fun BoostScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 7.dp
) {
    val targetFraction = (score / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "boostScoreSweep"
    )
    val accent = when {
        score >= 78 -> ElectricLime
        score >= 52 -> CyberCyan
        score >= 35 -> ThermalAmber
        else -> ShieldCrimson
    }

    Canvas(modifier = modifier.semantics { contentDescription = "Readiness score $score percent" }) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)
        drawArc(
            color = TacticalBorder.copy(alpha = 0.65f),
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(CyberCyan, accent, ElectricLime, accent)
            ),
            startAngle = 140f,
            sweepAngle = 260f * animatedFraction,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun FpsSparklineChart(
    history: List<Int>,
    maxScaleFps: Int = 120,
    lineColor: Color = ElectricLime,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val gridLines = 3
        for (i in 1..gridLines) {
            val y = height * (i / (gridLines + 1f))
            drawLine(
                color = TacticalBorder.copy(alpha = 0.45f),
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )
        }
        val samples = if (history.size >= 2) history else listOf(60, 60)
        val topFps = maxOf(maxScaleFps, samples.maxOrNull() ?: 60).toFloat()
        val minFps = 0f
        val range = (topFps - minFps).coerceAtLeast(1f)

        val linePath = Path()
        val fillPath = Path()
        val stepX = width / (samples.size - 1).coerceAtLeast(1)

        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = ((value - minFps) / range).coerceIn(0.02f, 0.98f)
            val y = height * (1f - normalized)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                val prevX = (idx - 1) * stepX
                val midX = (prevX + x) / 2f
                val prevNorm = ((samples[idx - 1] - minFps) / range).coerceIn(0.02f, 0.98f)
                val prevY = height * (1f - prevNorm)
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            }
        }
        fillPath.lineTo(width, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val lastValue = samples.last()
        val lastNorm = ((lastValue - minFps) / range).coerceIn(0.02f, 0.98f)
        val dotY = height * (1f - lastNorm)
        drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = Offset(width, dotY))
        drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(width, dotY))
    }
}

@Composable
fun MetricProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "metricBar"
    )
    Canvas(modifier = modifier) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = TacticalBorder.copy(alpha = 0.55f),
            size = size,
            cornerRadius = radius
        )
        if (animated > 0.01f) {
            drawRoundRect(
                color = color,
                size = Size(size.width * animated, size.height),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun TacticalCrosshairOverlay(
    style: CrosshairStyle,
    color: Color,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(sizeDp.dp)
                .semantics { contentDescription = "Tactical crosshair overlay" }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f
            val stroke = 2.dp.toPx()
            val gap = r * 0.28f

            // Subtle dark outline for contrast over any bright UI
            val outline = Color.Black.copy(alpha = 0.55f)

            when (style) {
                CrosshairStyle.DOT -> {
                    drawCircle(color = outline, radius = 4.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = color, radius = 2.6.dp.toPx(), center = Offset(cx, cy))
                }
                CrosshairStyle.CROSS -> {
                    listOf(outline to (stroke + 1.5.dp.toPx()), color to stroke).forEach { (c, w) ->
                        drawLine(c, Offset(cx - r, cy), Offset(cx - gap, cy), w, StrokeCap.Round)
                        drawLine(c, Offset(cx + gap, cy), Offset(cx + r, cy), w, StrokeCap.Round)
                        drawLine(c, Offset(cx, cy - r), Offset(cx, cy - gap), w, StrokeCap.Round)
                        drawLine(c, Offset(cx, cy + gap), Offset(cx, cy + r), w, StrokeCap.Round)
                    }
                    drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(cx, cy))
                }
                CrosshairStyle.RING -> {
                    drawCircle(outline, r * 0.78f, Offset(cx, cy), style = Stroke(stroke + 1.5.dp.toPx()))
                    drawCircle(color, r * 0.78f, Offset(cx, cy), style = Stroke(stroke))
                    drawCircle(color, 2.dp.toPx(), Offset(cx, cy))
                }
                CrosshairStyle.APEX -> {
                    val wing = r * 0.85f
                    listOf(outline to (stroke + 1.5.dp.toPx()), color to stroke).forEach { (c, w) ->
                        drawLine(c, Offset(cx - wing, cy + r * 0.45f), Offset(cx, cy - r * 0.35f), w, StrokeCap.Round)
                        drawLine(c, Offset(cx + wing, cy + r * 0.45f), Offset(cx, cy - r * 0.35f), w, StrokeCap.Round)
                        drawLine(c, Offset(cx - r, cy), Offset(cx - gap * 1.4f, cy), w, StrokeCap.Round)
                        drawLine(c, Offset(cx + gap * 1.4f, cy), Offset(cx + r, cy), w, StrokeCap.Round)
                    }
                    drawCircle(color = color, radius = 1.8.dp.toPx(), center = Offset(cx, cy + r * 0.05f))
                }
            }
        }
    }
}
