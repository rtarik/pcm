package io.github.rtarik.pcm.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.mixing.SubtractiveMixer
import io.github.rtarik.pcm.model.Palette
import kotlin.reflect.KClass

class MixViewModel : ViewModel() {

    var selectedPalette by mutableStateOf(PaletteRepository.palettes.first())
        private set

    var amounts by mutableStateOf(List(PaletteRepository.palettes.first().colors.size) { 0 })
        private set

    val mixedColor: Color?
        get() = SubtractiveMixer.mix(selectedPalette.colors, amounts)

    fun selectPalette(palette: Palette) {
        selectedPalette = palette
        amounts = List(palette.colors.size) { 0 }
    }

    fun updateAmount(index: Int, newAmount: Int) {
        amounts = amounts.toMutableList().apply { set(index, newAmount) }
    }

    fun increment(index: Int) {
        updateAmount(index, amounts[index] + 1)
    }

    fun decrement(index: Int) {
        if (amounts[index] > 0) {
            updateAmount(index, amounts[index] - 1)
        }
    }

    fun reset() {
        amounts = List(selectedPalette.colors.size) { 0 }
    }
}

object MixViewModelFactory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
        return MixViewModel() as T
    }
}
