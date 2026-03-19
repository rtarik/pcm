package io.github.rtarik.pcm.data

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor

val defaultPalettes: List<Palette> = listOf(
    Palette(
        name = "RYB",
        colors = listOf(
            PaletteColor(Color(0xFFE53935)), // Cadmium Red Medium
            PaletteColor(Color(0xFFFDD835)), // Cadmium Yellow Medium
            PaletteColor(Color(0xFF283593)), // Ultramarine Blue
            PaletteColor(Color(0xFFFFFFFF)), // Titanium White
            PaletteColor(Color(0xFF1A1A1A)), // Ivory Black
        ),
    ),
    Palette(
        name = "CMYK",
        colors = listOf(
            PaletteColor(Color(0xFF00AEEF)), // Process Cyan
            PaletteColor(Color(0xFFEC008C)), // Process Magenta
            PaletteColor(Color(0xFFFFF200)), // Process Yellow
            PaletteColor(Color(0xFF000000)), // Process Black
            PaletteColor(Color(0xFFFFFFFF)), // Paper White
        ),
    ),
)
