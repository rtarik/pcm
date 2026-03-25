package io.github.rtarik.pcm.ui

import androidx.compose.runtime.Composable
import io.github.rtarik.pcm.model.Palette
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.palette_modern_colors
import pcm.composeapp.generated.resources.palette_primary_colors

/**
 * Returns the localised display name for a palette.
 * Default palettes are mapped to string resources; user palettes use their stored name.
 */
@Composable
fun Palette.displayName(): String = when (id) {
    "default_ryb" -> stringResource(Res.string.palette_primary_colors)
    "default_cmyk" -> stringResource(Res.string.palette_modern_colors)
    else -> name
}
