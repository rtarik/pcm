package io.github.rtarik.pcm.data

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor

val defaultPalettes: List<Palette> = listOf(
    Palette(
        name = "RYB",
        colors = listOf(
            PaletteColor(Color(0xFFED1C24)),
            PaletteColor(Color(0xFFFFF200)),
            PaletteColor(Color(0xFF1F75FE)),
            PaletteColor(Color.White),
            PaletteColor(Color.Black),
        ),
    ),
    Palette(
        name = "CMYK",
        colors = listOf(
            PaletteColor(Color(0xFF00FFFF)),
            PaletteColor(Color(0xFFFF00FF)),
            PaletteColor(Color(0xFFFFFF00)),
            PaletteColor(Color.White),
            PaletteColor(Color.Black),
        ),
    ),
)
