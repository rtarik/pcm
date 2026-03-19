package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Format a Compose [Color] as an uppercase hex string, e.g. "#4CAF50". */
fun Color.toHexString(): String {
    val argb = toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return "#" + r.toHexPair() + g.toHexPair() + b.toHexPair()
}

private fun Int.toHexPair(): String {
    val hex = toString(16).uppercase()
    return if (hex.length == 1) "0$hex" else hex
}
