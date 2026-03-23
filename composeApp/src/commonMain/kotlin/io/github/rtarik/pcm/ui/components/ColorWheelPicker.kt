package io.github.rtarik.pcm.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A circular HSV color-wheel picker with a brightness slider underneath.
 *
 * Hue is mapped around the circle (0-360), saturation from centre (0) to
 * edge (1). A separate slider controls value/brightness.
 */
@Composable
fun ColorWheelPicker(
    onColorPicked: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    // HSV state
    var hue by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var brightness by remember { mutableFloatStateOf(1f) }

    /** Convert current HSV → Color and notify. */
    fun emitColor() {
        onColorPicked(hsvToColor(hue, saturation, brightness))
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ── Colour wheel (compact) ──────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val radius = min(cx, cy)
                            updateFromOffset(offset, cx, cy, radius)?.let { (h, s) ->
                                hue = h; saturation = s; emitColor()
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val radius = min(cx, cy)
                            updateFromOffset(change.position, cx, cy, radius)?.let { (h, s) ->
                                hue = h; saturation = s; emitColor()
                            }
                        }
                    },
            ) {
                drawColorWheel(brightness)
                // Indicator
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = min(cx, cy)
                val angle = hue * PI.toFloat() / 180f
                val dist = saturation * radius
                val ix = cx + dist * cos(angle)
                val iy = cy - dist * sin(angle)
                drawCircle(Color.White, 12.dp.toPx(), Offset(ix, iy), style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black, 12.dp.toPx(), Offset(ix, iy), style = Stroke(1.dp.toPx()))
            }
        }

        val sliderColors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            activeTrackColor = MaterialTheme.colorScheme.onSurfaceVariant,
            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
        )

        // ── Hue slider ───────────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Hue",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(72.dp),
            )
            Slider(
                value = hue,
                onValueChange = { hue = it; emitColor() },
                valueRange = 0f..360f,
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                colors = sliderColors,
            )
        }

        // ── Saturation slider ────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Saturation",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(72.dp),
            )
            Slider(
                value = saturation,
                onValueChange = { saturation = it; emitColor() },
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                colors = sliderColors,
            )
        }

        // ── Brightness slider ───────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Brightness",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(72.dp),
            )
            Slider(
                value = brightness,
                onValueChange = { brightness = it; emitColor() },
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                colors = sliderColors,
            )
        }
    }
}

// ── Helpers ──────────────────────────────────────────────────────────────

/**
 * Given a pointer [offset] inside the wheel, return (hue 0-360, saturation 0-1)
 * or `null` when the touch is outside the wheel radius.
 */
private fun updateFromOffset(
    offset: Offset,
    cx: Float,
    cy: Float,
    radius: Float,
): Pair<Float, Float>? {
    val dx = offset.x - cx
    val dy = -(offset.y - cy) // flip Y so up = positive
    val dist = sqrt(dx * dx + dy * dy)
    if (dist > radius) return null
    val angle = (atan2(dy, dx) * 180f / PI.toFloat()).let { if (it < 0) it + 360f else it }
    val sat = (dist / radius).coerceIn(0f, 1f)
    return angle to sat
}

/**
 * Draws the HSV colour wheel into the canvas.
 * Each pixel is coloured by its (hue, saturation) with the given [brightness].
 */
private fun DrawScope.drawColorWheel(brightness: Float) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = min(cx, cy)

    // Draw concentric rings of hue-gradient arcs for a smooth result.
    val ringCount = 64
    for (ring in ringCount downTo 0) {
        val sat = ring.toFloat() / ringCount
        val r = radius * sat
        val strokeWidth = (radius / ringCount) + 1f // slight overlap avoids gaps

        val segmentCount = 128
        val sweepAngle = 360f / segmentCount
        for (seg in 0 until segmentCount) {
            val hue = seg * sweepAngle
            val color = hsvToColor(hue, sat, brightness)
            val angleRad = hue * PI.toFloat() / 180f
            val startX = cx + r * cos(angleRad)
            val startY = cy - r * sin(angleRad)
            val endAngleRad = (hue + sweepAngle) * PI.toFloat() / 180f
            val endX = cx + r * cos(endAngleRad)
            val endY = cy - r * sin(endAngleRad)
            drawLine(color, Offset(startX, startY), Offset(endX, endY), strokeWidth = strokeWidth)
        }
    }

    // Centre dot (full white at sat=0)
    drawCircle(hsvToColor(0f, 0f, brightness), radius / ringCount, Offset(cx, cy))
}

/** Standard HSV → RGB conversion. */
internal fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
    val h = (hue % 360f).let { if (it < 0) it + 360f else it }
    val c = value * saturation
    val x = c * (1 - kotlin.math.abs((h / 60f) % 2 - 1))
    val m = value - c
    val (r, g, b) = when {
        h < 60f  -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else     -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m)
}
