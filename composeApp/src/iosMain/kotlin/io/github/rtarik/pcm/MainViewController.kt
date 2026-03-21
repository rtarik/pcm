package io.github.rtarik.pcm

import androidx.compose.ui.window.ComposeUIViewController
import io.github.rtarik.pcm.data.PaletteRepository

fun MainViewController(): platform.UIKit.UIViewController {
    PaletteRepository.init()
    return ComposeUIViewController { App() }
}
