package io.github.rtarik.pcm.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap

actual fun readPixelColor(bitmap: ImageBitmap, x: Int, y: Int): Color? {
    if (x < 0 || y < 0 || x >= bitmap.width || y >= bitmap.height) return null
    val androidBitmap = bitmap.asAndroidBitmap()
    val pixel = androidBitmap.getPixel(x, y)
    return Color(
        red = android.graphics.Color.red(pixel) / 255f,
        green = android.graphics.Color.green(pixel) / 255f,
        blue = android.graphics.Color.blue(pixel) / 255f,
        alpha = android.graphics.Color.alpha(pixel) / 255f,
    )
}
