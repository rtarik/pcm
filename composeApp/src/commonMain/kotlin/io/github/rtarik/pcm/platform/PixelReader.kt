package io.github.rtarik.pcm.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Read the color of a single pixel at ([x], [y]) from the [bitmap].
 * Returns null if the coordinates are out of bounds.
 */
expect fun readPixelColor(bitmap: ImageBitmap, x: Int, y: Int): Color?
