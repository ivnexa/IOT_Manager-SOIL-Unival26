package com.unival.iotmanager.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unival.iotmanager.data.model.SensorReading
import com.unival.iotmanager.ui.theme.DangerRed
import com.unival.iotmanager.ui.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lightweight Canvas line chart. It intentionally avoids an extra chart dependency while
 * remaining fully Compose-native, responsive and theme-aware.
 */
@Composable
fun MoistureLineChart(
    readings: List<SensorReading>,
    dryThreshold: Int,
    wetThreshold: Int,
    modifier: Modifier = Modifier,
    timePattern: String = "HH:mm",
) {
    val primary = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val paint = remember(density, labelColor) {
        Paint().apply {
            isAntiAlias = true
            color = labelColor.toArgb()
            textSize = with(density) { 10.sp.toPx() }
        }
    }
    val formatter = remember(timePattern) {
        SimpleDateFormat(timePattern, Locale.forLanguageTag("id-ID"))
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        val left = 34.dp.toPx()
        val right = 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotWidth = size.width - left - right
        val plotHeight = size.height - top - bottom

        fun yFor(value: Double): Float =
            top + plotHeight - (value.coerceIn(0.0, 100.0) / 100.0 * plotHeight).toFloat()

        // Horizontal grid + Y labels (0..100)
        listOf(0, 25, 50, 75, 100).forEach { value ->
            val y = yFor(value.toDouble())
            drawLine(
                color = gridColor,
                start = Offset(left, y),
                end = Offset(size.width - right, y),
                strokeWidth = 1.dp.toPx(),
            )
            paint.textAlign = Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(
                "$value",
                left - 6.dp.toPx(),
                y + 3.dp.toPx(),
                paint,
            )
        }

        if (readings.isEmpty()) {
            paint.textAlign = Paint.Align.CENTER
            drawContext.canvas.nativeCanvas.drawText(
                "Belum ada data kelembapan",
                size.width / 2f,
                size.height / 2f,
                paint,
            )
            return@Canvas
        }

        // Threshold markers
        drawLine(
            color = DangerRed.copy(alpha = 0.65f),
            start = Offset(left, yFor(dryThreshold.toDouble())),
            end = Offset(size.width - right, yFor(dryThreshold.toDouble())),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
        )
        drawLine(
            color = SuccessGreen.copy(alpha = 0.65f),
            start = Offset(left, yFor(wetThreshold.toDouble())),
            end = Offset(size.width - right, yFor(wetThreshold.toDouble())),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
        )

        val sorted = readings.sortedBy { it.timestamp }
        val first = sorted.first().timestamp
        val last = sorted.last().timestamp
        val span = max(last - first, 1L)

        fun xFor(index: Int): Float {
            if (sorted.size == 1 || last == first) return left + plotWidth / 2f
            val fraction = (sorted[index].timestamp - first).toFloat() / span.toFloat()
            return left + fraction * plotWidth
        }

        val points = sorted.mapIndexed { index, reading ->
            Offset(xFor(index), yFor(reading.soilMoisture))
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { point -> lineTo(point.x, point.y) }
        }

        val fillPath = Path().apply {
            moveTo(points.first().x, top + plotHeight)
            lineTo(points.first().x, points.first().y)
            points.drop(1).forEach { point -> lineTo(point.x, point.y) }
            lineTo(points.last().x, top + plotHeight)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                startY = top,
                endY = top + plotHeight,
            ),
        )
        drawPath(
            path = linePath,
            color = primary,
            style = Stroke(width = 2.5.dp.toPx()),
        )

        if (points.size <= 60) {
            points.forEach { point ->
                drawCircle(color = primary, radius = 2.5.dp.toPx(), center = point)
            }
        }
        drawCircle(
            color = primary,
            radius = 4.dp.toPx(),
            center = points.last(),
        )

        // X labels (first and last timestamp)
        paint.textAlign = Paint.Align.LEFT
        drawContext.canvas.nativeCanvas.drawText(
            formatter.format(Date(first)),
            left,
            size.height - 6.dp.toPx(),
            paint,
        )
        if (last != first) {
            paint.textAlign = Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(
                formatter.format(Date(last)),
                size.width - right,
                size.height - 6.dp.toPx(),
                paint,
            )
        }

        // Small value label for the latest point
        paint.textAlign = if (points.last().x > size.width - right - 40.dp.toPx()) {
            Paint.Align.RIGHT
        } else {
            Paint.Align.LEFT
        }
        paint.color = primary.toArgb()
        val latestText = "${sorted.last().soilMoisture.roundToInt()}%"
        val dx = if (paint.textAlign == Paint.Align.RIGHT) -7.dp.toPx() else 7.dp.toPx()
        drawContext.canvas.nativeCanvas.drawText(
            latestText,
            (points.last().x + dx).coerceIn(left, size.width - right),
            (points.last().y - 7.dp.toPx()).coerceAtLeast(top + 10.dp.toPx()),
            paint,
        )
    }
}
