package io.github.rtarik.pcm

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.rtarik.pcm.navigation.Screen
import io.github.rtarik.pcm.ui.components.BottomNavBar
import io.github.rtarik.pcm.ui.screens.DecomposeScreen
import io.github.rtarik.pcm.ui.screens.MixScreen
import io.github.rtarik.pcm.ui.screens.MyPalettesScreen

@Composable
fun App() {
    MaterialTheme {
        var currentScreen: Screen by remember { mutableStateOf(Screen.Mix) }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                BottomNavBar(
                    currentScreen = currentScreen,
                    onScreenSelected = { currentScreen = it },
                )
            },
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
            when (currentScreen) {
                Screen.Mix -> MixScreen(contentModifier)
                Screen.Decompose -> DecomposeScreen(contentModifier)
                Screen.MyPalettes -> MyPalettesScreen(contentModifier)
            }
        }
    }
}
