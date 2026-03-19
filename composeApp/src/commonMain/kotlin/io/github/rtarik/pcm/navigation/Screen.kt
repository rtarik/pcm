package io.github.rtarik.pcm.navigation

import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.ic_mix
import pcm.composeapp.generated.resources.ic_decompose
import pcm.composeapp.generated.resources.ic_palettes
import pcm.composeapp.generated.resources.tab_mix
import pcm.composeapp.generated.resources.tab_decompose
import pcm.composeapp.generated.resources.tab_palettes

sealed class Screen(
    val labelRes: StringResource,
    val iconRes: DrawableResource,
) {
    data object Mix : Screen(Res.string.tab_mix, Res.drawable.ic_mix)
    data object Decompose : Screen(Res.string.tab_decompose, Res.drawable.ic_decompose)
    data object MyPalettes : Screen(Res.string.tab_palettes, Res.drawable.ic_palettes)

    companion object {
        val all: List<Screen> get() = listOf(Mix, Decompose, MyPalettes)
    }
}
