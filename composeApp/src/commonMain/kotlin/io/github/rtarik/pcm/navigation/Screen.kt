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

sealed interface Screen {

    /** Screens shown in the bottom navigation bar. */
    sealed class Tab(
        val labelRes: StringResource,
        val iconRes: DrawableResource,
    ) : Screen {
        data object Mix : Tab(Res.string.tab_mix, Res.drawable.ic_mix)
        data object Decompose : Tab(Res.string.tab_decompose, Res.drawable.ic_decompose)
        data object MyPalettes : Tab(Res.string.tab_palettes, Res.drawable.ic_palettes)

        companion object {
            val all: List<Tab> get() = listOf(Mix, Decompose, MyPalettes)
        }
    }

    /** Full-screen palette editor (no bottom bar). */
    data class PaletteEditor(val paletteId: String) : Screen
}
