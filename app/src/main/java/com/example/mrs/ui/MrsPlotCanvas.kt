package com.example.mrs.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.mrs.model.MrsResult
import com.example.mrs.model.Point2D
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

private data class PlotTransform(
    val cx: Double,
    val cy: Double,
    val scale: Double,
    val width: Float,
    val height: Float
) {
    fun toScreen(x: Double, y: Double): Offset = Offset(
        x = (width * 0.5 + (x - cx) * scale).toFloat(),
        y = (height * 0.5 - (y - cy) * scale).toFloat()
    )

    fun toWorld(offset: Offset): Point2D = Point2D(
        x = cx + (offset.x - width * 0.5) / scale,
        y = cy - (offset.y - height * 0.5) / scale
    )
}

private fun computeTransform(
    points: List<Point2D>,
    result: MrsResult?,
    width: Float,
    height: Float
): PlotTransform {
    var minX = -10.0
    var maxX = 10.0
    var minY = -10.0
    var maxY = 10.0

    if (points.isNotEmpty()) {
        minX = Double.POSITIVE_INFINITY
        maxX = Double.NEGATIVE_INFINITY
        minY = Double.POSITIVE_INFINITY
        maxY = Double.NEGATIVE_INFINITY
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        if (result != null && result.rOuter.isFinite() && result.rOuter > 0.0) {
            val ptsSpan = max(max(maxX - minX, maxY - minY), 1.0)
            if (result.rOuter < ptsSpan * 5.0) {
                minX = min(minX, result.center.x - result.rOuter)
                maxX = max(maxX, result.center.x + result.rOuter)
                minY = min(minY, result.center.y - result.rOuter)
                maxY = max(maxY, result.center.y + result.rOuter)
            }
        }
    }

    val dx = max(maxX - minX, 1e-3)
    val dy = max(maxY - minY, 1e-3)
    val pad = 0.16
    val worldW = dx * (1.0 + 2.0 * pad)
    val worldH = dy * (1.0 + 2.0 * pad)
    val margin = 48.0
    val drawW = max(40.0, width - margin * 2.0)
    val drawH = max(40.0, height - margin * 2.0)
    val scale = min(drawW / worldW, drawH / worldH)

    return PlotTransform(
        cx = 0.5 * (minX + maxX),
        cy = 0.5 * (minY + maxY),
        scale = scale,
        width = width,
        height = height
    )
}

private fun niceStep(range: Double): Double {
    val rough = max(range / 6.0, 1e-9)
    val mag = 10.0.pow(floor(log10(rough)))
    val norm = rough / mag
    return when {
        norm < 1.5 -> mag
        norm < 3.5 -> 2.0 * mag
        norm < 7.5 -> 5.0 * mag
        else -> 10.0 * mag
    }
}

private fun formatTick(value: Double): String {
    val rounded = round(value * 10000.0) / 10000.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}

@Composable
fun MrsPlotCanvas(
    points: List<Point2D>,
    result: MrsResult?,
    showClosestVoronoi: Boolean,
    showFarthestVoronoi: Boolean,
    showPointNumbers: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val innerColor = Color(0xFF10B981)
    val outerColor = Color(0xFFF59E0B)
    val cpColor = Color(0xFF06B6D4)
    val fpColor = Color(0xFF8B5CF6)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(320.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, colors.outline.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
    ) {
        val tf = computeTransform(points, result, size.width, size.height)

        // 1. Grid & axis ticks
        val topLeft = tf.toWorld(Offset(0f, 0f))
        val bottomRight = tf.toWorld(Offset(size.width, size.height))
        val step = niceStep(max(bottomRight.x - topLeft.x, topLeft.y - bottomRight.y))

        val labelPaint = Paint().apply {
            isAntiAlias = true
            color = colors.onSurfaceVariant.toArgb()
            textSize = 11.dp.toPx()
        }
        val ptLabelPaint = Paint().apply {
            isAntiAlias = true
            color = colors.onSurface.toArgb()
            textSize = 11.dp.toPx()
        }

        var x = ceil(topLeft.x / step) * step
        var guard = 0
        while (x <= bottomRight.x && guard++ < 40) {
            val sx = tf.toScreen(x, 0.0).x
            val isAxis = abs(x) < step * 1e-4
            drawLine(
                color = colors.outline.copy(alpha = if (isAxis) 0.7f else 0.28f),
                start = Offset(sx, 0f),
                end = Offset(sx, size.height),
                strokeWidth = if (isAxis) 1.5f else 1f
            )
            if (sx > 28f && sx < size.width - 28f) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(formatTick(x), sx + 4f, size.height - 8f, labelPaint)
                }
            }
            x += step
        }

        var y = ceil(bottomRight.y / step) * step
        guard = 0
        while (y <= topLeft.y && guard++ < 40) {
            val sy = tf.toScreen(0.0, y).y
            val isAxis = abs(y) < step * 1e-4
            drawLine(
                color = colors.outline.copy(alpha = if (isAxis) 0.7f else 0.28f),
                start = Offset(0f, sy),
                end = Offset(size.width, sy),
                strokeWidth = if (isAxis) 1.5f else 1f
            )
            if (sy > 20f && sy < size.height - 20f) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(formatTick(y), 8f, sy - 5f, labelPaint)
                }
            }
            y += step
        }

        // 2. Voronoi overlays & MRS circles
        if (result != null) {
            if (showClosestVoronoi) {
                for (e in result.cpEdges) {
                    drawLine(
                        color = cpColor.copy(alpha = 0.5f),
                        start = tf.toScreen(e.a.x, e.a.y),
                        end = tf.toScreen(e.b.x, e.b.y),
                        strokeWidth = 1.5f
                    )
                }
            }

            if (showFarthestVoronoi) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                for (e in result.fpEdges) {
                    drawLine(
                        color = fpColor.copy(alpha = 0.55f),
                        start = tf.toScreen(e.a.x, e.a.y),
                        end = tf.toScreen(e.b.x, e.b.y),
                        strokeWidth = 1.8f,
                        pathEffect = dash
                    )
                }
            }

            val centerPx = tf.toScreen(result.center.x, result.center.y)
            val rInPx = (result.rInner * tf.scale).toFloat()
            val rOutPx = (result.rOuter * tf.scale).toFloat()
            val rRefPx = (result.rRef * tf.scale).toFloat()

            if (rOutPx > 0f && rOutPx < 50000f) {
                // Shaded MRS annulus
                val annulusPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addOval(
                        Rect(
                            centerPx.x - rOutPx,
                            centerPx.y - rOutPx,
                            centerPx.x + rOutPx,
                            centerPx.y + rOutPx
                        )
                    )
                    if (rInPx > 0f) {
                        addOval(
                            Rect(
                                centerPx.x - rInPx,
                                centerPx.y - rInPx,
                                centerPx.x + rInPx,
                                centerPx.y + rInPx
                            )
                        )
                    }
                }
                drawPath(annulusPath, color = colors.primary.copy(alpha = 0.16f))

                // Outer circumscribed circle
                drawCircle(
                    color = outerColor,
                    radius = rOutPx,
                    center = centerPx,
                    style = Stroke(width = 2.2f)
                )

                // Inner inscribed circle
                if (rInPx > 0f) {
                    drawCircle(
                        color = innerColor,
                        radius = rInPx,
                        center = centerPx,
                        style = Stroke(width = 2.2f)
                    )
                }

                // Reference circle (dashed)
                if (rRefPx > 0f) {
                    drawCircle(
                        color = colors.primary.copy(alpha = 0.85f),
                        radius = rRefPx,
                        center = centerPx,
                        style = Stroke(
                            width = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                        )
                    )
                }
            }

            // Center crosshair
            val arm = 10f
            drawLine(
                color = colors.primary,
                start = Offset(centerPx.x - arm, centerPx.y),
                end = Offset(centerPx.x + arm, centerPx.y),
                strokeWidth = 2.4f
            )
            drawLine(
                color = colors.primary,
                start = Offset(centerPx.x, centerPx.y - arm),
                end = Offset(centerPx.x, centerPx.y + arm),
                strokeWidth = 2.4f
            )
            drawCircle(color = colors.primary, radius = 4f, center = centerPx)
        }

        // 3. Measurement points
        points.forEachIndexed { idx, p ->
            val pos = tf.toScreen(p.x, p.y)
            val isIn = result?.innerContacts?.contains(idx) == true
            val isOut = result?.outerContacts?.contains(idx) == true
            val dotColor = when {
                isOut -> outerColor
                isIn -> innerColor
                else -> colors.onSurface
            }
            val r = if (isIn || isOut) 7.5f else 5.5f
            drawCircle(color = dotColor, radius = r, center = pos)
            if (isIn || isOut) {
                drawCircle(
                    color = colors.onSurface,
                    radius = r,
                    center = pos,
                    style = Stroke(width = 1.6f)
                )
            }
            if (showPointNumbers) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        (idx + 1).toString(),
                        pos.x + 10f,
                        pos.y - 8f,
                        ptLabelPaint
                    )
                }
            }
        }
    }
}
