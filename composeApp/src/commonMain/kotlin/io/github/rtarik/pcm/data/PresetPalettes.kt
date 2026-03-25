package io.github.rtarik.pcm.data

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.PaletteColor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.preset_acrylics
import pcm.composeapp.generated.resources.preset_oils
import pcm.composeapp.generated.resources.preset_watercolors
import pcm.composeapp.generated.resources.preset_miniatures
import pcm.composeapp.generated.resources.preset_industrial
import pcm.composeapp.generated.resources.preset_wall_paints

/**
 * A preset palette template that can be copied into the user's palette list.
 */
data class PresetPalette(
    val nameRes: StringResource,
    val colors: List<PaletteColor>,
) {
    @Composable
    fun displayName(): String = stringResource(nameRes)
}

/**
 * All available preset palettes.
 * Each contains real-world paint colours (max 16), starting with white & black.
 */
val presetPalettes: List<PresetPalette> = listOf(
    // Acrylics
    PresetPalette(
        nameRes = Res.string.preset_acrylics,
        colors = listOf(
            PaletteColor(Color(0xFFFFFFFF)), // Titanium White
            PaletteColor(Color(0xFF18191A)), // Mars Black
            PaletteColor(Color(0xFFD72828)), // Cadmium Red Medium Hue
            PaletteColor(Color(0xFFF8C300)), // Cadmium Yellow Medium Hue
            PaletteColor(Color(0xFF1B3481)), // Ultramarine Blue
            PaletteColor(Color(0xFF005A3B)), // Hooker's Green Hue Permanent
            PaletteColor(Color(0xFF6F3B28)), // Burnt Sienna
            PaletteColor(Color(0xFF402922)), // Burnt Umber
            PaletteColor(Color(0xFFF5D130)), // Cadmium Yellow Light Hue
            PaletteColor(Color(0xFFED6B23)), // Cadmium Orange Hue
            PaletteColor(Color(0xFF442A5C)), // Dioxazine Purple
            PaletteColor(Color(0xFF006EB8)), // Cerulean Blue Hue
        ),
    ),

    // Oils
    PresetPalette(
        nameRes = Res.string.preset_oils,
        colors = listOf(
            PaletteColor(Color(0xFFFFFFFF)), // Titanium White
            PaletteColor(Color(0xFF151515)), // Midnight Black
            PaletteColor(Color(0xFF8D0001)), // Alizarin Crimson
            PaletteColor(Color(0xFFF7E309)), // Cadmium Yellow
            PaletteColor(Color(0xFF000F89)), // Phthalo Blue
            PaletteColor(Color(0xFF107463)), // Phthalo Green
            PaletteColor(Color(0xFFC6781A)), // Yellow Ochre
            PaletteColor(Color(0xFF6A3D1F)), // Burnt Sienna
            PaletteColor(Color(0xFF4E342E)), // Van Dyke Brown
            PaletteColor(Color(0xFF5C2C16)), // Dark Sienna
            PaletteColor(Color(0xFFD52924)), // Bright Red
            PaletteColor(Color(0xFF1C2D5A)), // Prussian Blue
            PaletteColor(Color(0xFF509B45)), // Sap Green
        ),
    ),

    // Watercolors
    PresetPalette(
        nameRes = Res.string.preset_watercolors,
        colors = listOf(
            PaletteColor(Color(0xFFFFFFFF)), // Chinese White
            PaletteColor(Color(0xFF141518)), // Ivory Black
            PaletteColor(Color(0xFFFBE42E)), // Lemon Yellow Hue
            PaletteColor(Color(0xFFF7B511)), // Cadmium Yellow Hue
            PaletteColor(Color(0xFFEA3522)), // Cadmium Red Pale Hue
            PaletteColor(Color(0xFF9E1F30)), // Alizarin Crimson Hue
            PaletteColor(Color(0xFF243B71)), // Ultramarine
            PaletteColor(Color(0xFF006199)), // Cerulean Blue Hue
            PaletteColor(Color(0xFF00664B)), // Viridian Hue
            PaletteColor(Color(0xFFC29033)), // Yellow Ochre
            PaletteColor(Color(0xFF6C3922)), // Burnt Sienna
            PaletteColor(Color(0xFF4B235E)), // Dioxazine Purple
        ),
    ),

    // Miniatures
    PresetPalette(
        nameRes = Res.string.preset_miniatures,
        colors = listOf(
            PaletteColor(Color(0xFFFFFFFF)), // Base White
            PaletteColor(Color(0xFF231F20)), // Deep Black
            PaletteColor(Color(0xFF9A1115)), // Base Red
            PaletteColor(Color(0xFFFDB825)), // Base Yellow
            PaletteColor(Color(0xFF0D407F)), // Base Blue
            PaletteColor(Color(0xFF00401F)), // Base Green
            PaletteColor(Color(0xFF640909)), // Base Brown
            PaletteColor(Color(0xFF9F9174)), // Sand Dust
            PaletteColor(Color(0xFF3D3354)), // Deep Purple
            PaletteColor(Color(0xFF888D8F)), // Gunmetal
            PaletteColor(Color(0xFFC39E81)), // Base Gold
            PaletteColor(Color(0xFFEE3823)), // Base Orange
        ),
    ),

    // Industrial
    PresetPalette(
        nameRes = Res.string.preset_industrial,
        colors = listOf(
            PaletteColor(Color(0xFFF1F0EA)), // Pure White
            PaletteColor(Color(0xFF0A0A0A)), // Jet Black
            PaletteColor(Color(0xFFCC0605)), // Traffic Red
            PaletteColor(Color(0xFFF2A900)), // Traffic Yellow
            PaletteColor(Color(0xFF004F7C)), // Gentian Blue
            PaletteColor(Color(0xFF008754)), // Traffic Green
            PaletteColor(Color(0xFFE25303)), // Pure Orange
            PaletteColor(Color(0xFF8D9295)), // Traffic Grey A
            PaletteColor(Color(0xFF9C6B30)), // Ochre Brown
            PaletteColor(Color(0xFF6C7C98)), // Pigeon Blue
            PaletteColor(Color(0xFF8B8C89)), // Stone Grey
            PaletteColor(Color(0xFF383E42)), // Anthracite Grey
        ),
    ),

    // Wall Paints
    PresetPalette(
        nameRes = Res.string.preset_wall_paints,
        colors = listOf(
            PaletteColor(Color(0xFFEDEAE0)), // Warm White
            PaletteColor(Color(0xFF2F2F30)), // Matte Black
            PaletteColor(Color(0xFFB12028)), // Accent Red
            PaletteColor(Color(0xFFE4C471)), // Honey Yellow
            PaletteColor(Color(0xFF2F3D4C)), // Navy Blue
            PaletteColor(Color(0xFF95978A)), // Sage Green
            PaletteColor(Color(0xFFB4A697)), // Warm Beige
            PaletteColor(Color(0xFFD1C7B8)), // Greige
            PaletteColor(Color(0xFF768A96)), // Dusty Blue
            PaletteColor(Color(0xFF4A554D)), // Forest Green
            PaletteColor(Color(0xFFD2BCA8)), // Toasted Almond
            PaletteColor(Color(0xFF9B9D9F)), // Cool Gray
        ),
    ),
)
