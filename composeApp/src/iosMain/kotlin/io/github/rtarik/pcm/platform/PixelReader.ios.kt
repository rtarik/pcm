package io.github.rtarik.pcm.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap

actual fun readPixelColor(bitmap: ImageBitmap, x: Int, y: Int): Color? {
    if (x < 0 || y < 0 || x >= bitmap.width || y >= bitmap.height) return null
    val pixelMap = bitmap.toPixelMap(
        startX = x,
        startY = y,
        width = 1,
        height = 1,
    )
    return pixelMap[0, 0]
}
