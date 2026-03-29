package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.paintmixer.MixPortion
import io.github.rtarik.paintmixer.SrgbColor
import io.github.rtarik.pcm.model.PaletteColor

internal fun PaletteColor.toPaintMixerColor(): SrgbColor =
    color.toPaintMixerColor()

internal fun Color.toPaintMixerColor(): SrgbColor =
    SrgbColor.fromUnitRgb(
        red = red,
        green = green,
        blue = blue,
    )

internal fun SrgbColor.toComposeColor(): Color =
    Color(
        red = red,
        green = green,
        blue = blue,
        alpha = 1f,
    )

internal fun List<PaletteColor>.toPaintMixPortions(parts: List<Int>): List<MixPortion> {
    require(size == parts.size) { "colors and parts must have equal size" }
    return indices
        .asSequence()
        .filter { parts[it] > 0 }
        .map { index ->
            MixPortion(
                color = this[index].toPaintMixerColor(),
                parts = parts[index],
            )
        }
        .toList()
}
