package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.paintmixer.PaintMixer
import io.github.rtarik.paintmixer.PaintMixers
import io.github.rtarik.pcm.model.PaletteColor

object SubtractiveMixer {

    /** Small guard value to avoid 0^p issues. */
    internal const val EPSILON = 1e-12

    private val delegate: PaintMixer = PaintMixers.default()

    /**
     * App-facing compatibility wrapper over the extracted paint-mixer library.
     */
    fun mix(colors: List<PaletteColor>, parts: List<Int>): Color? {
        require(colors.size == parts.size) { "colors and parts must have equal size" }
        return delegate
            .mixOrNull(colors.toPaintMixPortions(parts))
            ?.toComposeColor()
    }
}
