package io.github.rtarik.pcm.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.mixing.ColorDecomposer
import io.github.rtarik.pcm.mixing.DecompositionResult
import io.github.rtarik.pcm.model.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.reflect.KClass

class DecomposeViewModel : ViewModel() {

    var selectedPalette by mutableStateOf(PaletteRepository.palettes.first())
        private set

    var inputColor: Color? by mutableStateOf(null)
        private set

    var decompositionResult: DecompositionResult? by mutableStateOf(null)
        private set

    var isComputing by mutableStateOf(false)
        private set

    /** True when input has changed since the last solve. */
    var isDirty by mutableStateOf(false)
        private set

    private var computeJob: Job? = null

    fun selectPalette(palette: Palette) {
        selectedPalette = palette
        computeJob?.cancel()
        decompositionResult = null
        isComputing = false
        isDirty = inputColor != null
    }

    fun setColor(color: Color) {
        inputColor = color
        computeJob?.cancel()
        decompositionResult = null
        isComputing = false
        isDirty = true
    }

    fun clearColor() {
        computeJob?.cancel()
        inputColor = null
        decompositionResult = null
        isComputing = false
        isDirty = false
    }

    fun solve() {
        val color = inputColor ?: return
        if (!TubeRepository.isPro && !TubeRepository.spend()) return

        computeJob?.cancel()
        isComputing = true
        decompositionResult = null
        isDirty = false

        computeJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                ColorDecomposer.decompose(color, selectedPalette)
            }
            decompositionResult = result
            isComputing = false
        }
    }
}

object DecomposeViewModelFactory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
        return DecomposeViewModel() as T
    }
}
