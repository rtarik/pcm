package io.github.rtarik.pcm.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.rtarik.pcm.platform.readPixelColor
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.cd_down
import pcm.composeapp.generated.resources.cd_image_color_picking
import pcm.composeapp.generated.resources.cd_left
import pcm.composeapp.generated.resources.cd_right
import pcm.composeapp.generated.resources.cd_up
import pcm.composeapp.generated.resources.editor_save
import pcm.composeapp.generated.resources.ic_chevron_down
import pcm.composeapp.generated.resources.ic_chevron_left
import pcm.composeapp.generated.resources.ic_chevron_right
import pcm.composeapp.generated.resources.ic_chevron_up
import pcm.composeapp.generated.resources.picker_calibrate
import pcm.composeapp.generated.resources.picker_calibration_prompt
import pcm.composeapp.generated.resources.picker_reset_calibration
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

/** Magnifier radius in dp (visual size on screen). */
private const val MAGNIFIER_RADIUS_DP = 60f

/** How many pixels around the center to show in each direction. */
private const val MAGNIFIER_PIXEL_RADIUS = 8

/**
 * Upward offset (in dp) applied to the raw touch coordinate before mapping to
 * a bitmap pixel. Compensates for the finger physically sitting above the
 * reported touch point on a capacitive screen.
 */
private const val TOUCH_OFFSET_Y_DP = -100f

/** Radius (dp) of the crosshair drawn on the image at the sampling point. */
private const val CROSSHAIR_RADIUS_DP = 8f

/** Initial delay (ms) before repeating starts when holding a D-pad button. */
private const val REPEAT_INITIAL_DELAY_MS = 200L

/** Minimum delay (ms) between repeats at max acceleration. */
private const val REPEAT_MIN_DELAY_MS = 30L

/** How many repeat ticks before reaching max speed. */
private const val REPEAT_ACCEL_TICKS = 8

/**
 * Displays an [imageBitmap] that the user can tap and drag on to pick a color.
 *
 * A fixed magnifier circle is shown above the image (on the left) so it never
 * obscures the content. A D-pad on the right allows pixel-level nudging with
 * hold-to-accelerate. A small crosshair is drawn on the image at the exact
 * sampling point. The crosshair starts at the center of the image.
 *
 * @param onColorPicked called with the sampled [Color] whenever the touch position changes.
 */
@Composable
fun ImageColorPicker(
    imageBitmap: ImageBitmap,
    onColorPicked: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    // Pixel coordinate currently being sampled (in bitmap space).
    // Default to the center of the image.
    var sampledPixel by remember(imageBitmap) {
        mutableStateOf(
            IntOffset(imageBitmap.width / 2, imageBitmap.height / 2),
        )
    }

    var isCalibrating by remember { mutableStateOf(false) }
    var whiteReference by remember { mutableStateOf<Color?>(null) }

    // Emit the initial center color.
    LaunchedEffect(imageBitmap) {
        val color = readPixelColor(imageBitmap, sampledPixel.x, sampledPixel.y)
        if (color != null) onColorPicked(calibrateColor(color, whiteReference))
    }

    // Compute the drawn image rect inside the view (ContentScale.Fit).
    val imageRect = remember(viewSize, imageBitmap.width, imageBitmap.height) {
        computeFitRect(viewSize.toSize(), imageBitmap.width, imageBitmap.height)
    }

    /** Map the current [sampledPixel] back to view-space for the crosshair. */
    fun pixelToView(pixel: IntOffset): Offset? {
        if (imageRect.width == 0f || imageRect.height == 0f) return null
        val relX = pixel.x.toFloat() / imageBitmap.width
        val relY = pixel.y.toFloat() / imageBitmap.height
        return Offset(
            x = imageRect.left + relX * imageRect.width,
            y = imageRect.top + relY * imageRect.height,
        )
    }

    fun updateFromPixel(pixel: IntOffset) {
        sampledPixel = pixel
        val color = readPixelColor(imageBitmap, pixel.x, pixel.y) ?: return
        
        if (isCalibrating) {
            whiteReference = color
            onColorPicked(Color.White)
        } else {
            onColorPicked(calibrateColor(color, whiteReference))
        }
    }

    fun processTouch(rawPosition: Offset) {
        val adjusted = Offset(rawPosition.x, rawPosition.y + TOUCH_OFFSET_Y_DP.dp.value)
        val pixelCoord = viewToPixel(adjusted, imageRect, imageBitmap.width, imageBitmap.height)
            ?: return
        updateFromPixel(pixelCoord)
    }

    fun nudge(dx: Int, dy: Int) {
        val current = sampledPixel
        val newPixel = IntOffset(
            (current.x + dx).coerceIn(0, imageBitmap.width - 1),
            (current.y + dy).coerceIn(0, imageBitmap.height - 1),
        )
        updateFromPixel(newPixel)
    }

    val outlineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Calibration Controls ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isCalibrating) {
                Text(
                    text = stringResource(Res.string.picker_calibration_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.TextButton(onClick = { 
                    isCalibrating = false 
                    updateFromPixel(sampledPixel)
                }) {
                    Text(stringResource(Res.string.editor_save))
                }
            } else {
                androidx.compose.material3.OutlinedButton(
                    onClick = { 
                        isCalibrating = true 
                        updateFromPixel(sampledPixel)
                    },
                ) {
                    Text(stringResource(Res.string.picker_calibrate))
                }
                if (whiteReference != null) {
                    androidx.compose.material3.TextButton(
                        onClick = { 
                            whiteReference = null
                            updateFromPixel(sampledPixel)
                        }
                    ) {
                        Text(stringResource(Res.string.picker_reset_calibration))
                    }
                }
            }
        }
        // ── Magnifier (left) + D-Pad (right) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Magnifier circle
            Box(
                modifier = Modifier
                    .size((MAGNIFIER_RADIUS_DP * 2).dp)
                    .clip(CircleShape)
                    .border(2.dp, outlineColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawMagnifierContent(
                        bitmap = imageBitmap,
                        pixelCoord = sampledPixel,
                    )
                }
            }

            // D-Pad
            DPad(
                onNudge = { dx, dy -> nudge(dx, dy) },
            )
        }

        // ── Image with touch handling ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, outlineColor, RoundedCornerShape(12.dp))
                .onSizeChanged { viewSize = it }
                .pointerInput(imageBitmap) {
                    detectTapGestures { offset -> processTouch(offset) }
                }
                .pointerInput(imageBitmap) {
                    detectDragGestures(
                        onDragStart = { offset -> processTouch(offset) },
                        onDrag = { change, _ ->
                            change.consume()
                            processTouch(change.position)
                        },
                        onDragEnd = {},
                        onDragCancel = {},
                    )
                },
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = stringResource(Res.string.cd_image_color_picking),
                contentScale = ContentScale.Fit,
                modifier = Modifier.matchParentSize(),
            )

            // Draw crosshair at the sampling point.
            val crosshairPos = pixelToView(sampledPixel)
            if (crosshairPos != null) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCrosshair(crosshairPos, outlineColor)
                }
            }
        }
    }
}

// ─── D-Pad ──────────────────────────────────────────────────────────────────

/**
 * D-pad with hold-to-repeat and acceleration.
 * A single tap nudges by 1 pixel. Holding down accelerates the step size
 * from 1 up to ~10 pixels per tick, with the tick interval also decreasing.
 */
@Composable
private fun DPad(
    onNudge: (dx: Int, dy: Int) -> Unit,
) {
    val buttonSize = 44.dp
    val iconSize = 26.dp
    val spacing = 2.dp

    @Composable
    fun DPadButton(iconRes: org.jetbrains.compose.resources.DrawableResource, contentDescription: String, dx: Int, dy: Int) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()

        // Hold-to-repeat with acceleration (only for sustained press after initial delay).
        LaunchedEffect(isPressed) {
            if (!isPressed) return@LaunchedEffect
            delay(REPEAT_INITIAL_DELAY_MS)
            var tick = 0
            while (true) {
                val progress = min(tick, REPEAT_ACCEL_TICKS).toFloat() / REPEAT_ACCEL_TICKS
                val step = 1 + (9 * progress).roundToInt() // 1 → 10
                val delayMs = REPEAT_INITIAL_DELAY_MS -
                    ((REPEAT_INITIAL_DELAY_MS - REPEAT_MIN_DELAY_MS) * progress).toLong()
                onNudge(dx * step, dy * step)
                delay(delayMs)
                tick++
            }
        }

        Surface(
            onClick = { onNudge(dx, dy) },
            interactionSource = interactionSource,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(buttonSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        DPadButton(Res.drawable.ic_chevron_up, stringResource(Res.string.cd_up), dx = 0, dy = -1)
        Row(horizontalArrangement = Arrangement.spacedBy(buttonSize)) {
            DPadButton(Res.drawable.ic_chevron_left, stringResource(Res.string.cd_left), dx = -1, dy = 0)
            DPadButton(Res.drawable.ic_chevron_right, stringResource(Res.string.cd_right), dx = 1, dy = 0)
        }
        DPadButton(Res.drawable.ic_chevron_down, stringResource(Res.string.cd_down), dx = 0, dy = 1)
    }
}

// ─── Drawing helpers ────────────────────────────────────────────────────────

/**
 * Draw the zoomed pixel grid inside the magnifier circle.
 */
private fun DrawScope.drawMagnifierContent(
    bitmap: ImageBitmap,
    pixelCoord: IntOffset,
) {
    val gridSize = MAGNIFIER_PIXEL_RADIUS * 2 + 1
    val cellSize = size.width / gridSize

    val centerColor = readPixelColor(bitmap, pixelCoord.x, pixelCoord.y) ?: return

    for (dy in -MAGNIFIER_PIXEL_RADIUS..MAGNIFIER_PIXEL_RADIUS) {
        for (dx in -MAGNIFIER_PIXEL_RADIUS..MAGNIFIER_PIXEL_RADIUS) {
            val px = (pixelCoord.x + dx).coerceIn(0, bitmap.width - 1)
            val py = (pixelCoord.y + dy).coerceIn(0, bitmap.height - 1)
            val color = readPixelColor(bitmap, px, py) ?: continue

            val cellX = (dx + MAGNIFIER_PIXEL_RADIUS) * cellSize
            val cellY = (dy + MAGNIFIER_PIXEL_RADIUS) * cellSize

            drawRect(
                color = color,
                topLeft = Offset(cellX, cellY),
                size = Size(cellSize + 1f, cellSize + 1f),
            )
        }
    }

    // Crosshair on the center cell.
    val centerCellX = size.width / 2 - cellSize / 2
    val centerCellY = size.height / 2 - cellSize / 2
    drawRect(
        color = if (isLight(centerColor)) Color.Black else Color.White,
        topLeft = Offset(centerCellX, centerCellY),
        size = Size(cellSize, cellSize),
        style = Stroke(width = 2.dp.toPx()),
    )
}

/**
 * Draw a small crosshair at [position] on the image overlay.
 */
private fun DrawScope.drawCrosshair(position: Offset, outlineColor: Color) {
    val r = CROSSHAIR_RADIUS_DP.dp.toPx()
    val strokeWidth = 1.5.dp.toPx()

    // White outline for contrast.
    drawCircle(
        color = Color.White,
        radius = r,
        center = position,
        style = Stroke(width = strokeWidth + 1.dp.toPx()),
    )
    drawCircle(
        color = outlineColor,
        radius = r,
        center = position,
        style = Stroke(width = strokeWidth),
    )

    // Crosshair lines.
    val lineLen = r * 0.6f
    val bgWidth = strokeWidth + 1.dp.toPx()
    drawLine(Color.White, Offset(position.x - lineLen, position.y), Offset(position.x + lineLen, position.y), bgWidth)
    drawLine(Color.White, Offset(position.x, position.y - lineLen), Offset(position.x, position.y + lineLen), bgWidth)
    drawLine(outlineColor, Offset(position.x - lineLen, position.y), Offset(position.x + lineLen, position.y), strokeWidth)
    drawLine(outlineColor, Offset(position.x, position.y - lineLen), Offset(position.x, position.y + lineLen), strokeWidth)
}

// ─── Coordinate mapping ─────────────────────────────────────────────────────

private fun computeFitRect(viewSize: Size, imageWidth: Int, imageHeight: Int): Rect {
    if (viewSize.width == 0f || viewSize.height == 0f) return Rect.Zero
    val viewAspect = viewSize.width / viewSize.height
    val imgAspect = imageWidth.toFloat() / imageHeight.toFloat()
    val (drawW, drawH) = if (imgAspect > viewAspect) {
        viewSize.width to viewSize.width / imgAspect
    } else {
        viewSize.height * imgAspect to viewSize.height
    }
    val left = (viewSize.width - drawW) / 2f
    val top = (viewSize.height - drawH) / 2f
    return Rect(left, top, left + drawW, top + drawH)
}

private fun viewToPixel(
    position: Offset,
    imageRect: Rect,
    bitmapWidth: Int,
    bitmapHeight: Int,
): IntOffset? {
    if (imageRect.width == 0f || imageRect.height == 0f) return null
    val relX = (position.x - imageRect.left) / imageRect.width
    val relY = (position.y - imageRect.top) / imageRect.height
    if (relX < 0f || relX > 1f || relY < 0f || relY > 1f) return null
    val px = (relX * bitmapWidth).roundToInt().coerceIn(0, bitmapWidth - 1)
    val py = (relY * bitmapHeight).roundToInt().coerceIn(0, bitmapHeight - 1)
    return IntOffset(px, py)
}

private fun isLight(color: Color): Boolean {
    val luminance = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    return luminance > 0.5f
}

private fun calibrateColor(raw: Color, ref: Color?): Color {
    if (ref == null) return raw
    val scaleR = if (ref.red > 0f) 1f / ref.red else 1f
    val scaleG = if (ref.green > 0f) 1f / ref.green else 1f
    val scaleB = if (ref.blue > 0f) 1f / ref.blue else 1f

    return Color(
        red = (raw.red * scaleR).coerceIn(0f, 1f),
        green = (raw.green * scaleG).coerceIn(0f, 1f),
        blue = (raw.blue * scaleB).coerceIn(0f, 1f),
        alpha = raw.alpha
    )
}
