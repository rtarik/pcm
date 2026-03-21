package io.github.rtarik.pcm

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import io.github.rtarik.pcm.ui.screens.PaletteEditorScreen
import org.jetbrains.compose.resources.painterResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.ic_add

@Composable
fun App() {
    MaterialTheme {
        var currentScreen: Screen by remember { mutableStateOf<Screen>(Screen.Tab.Mix) }
        var currentTab: Screen.Tab by remember { mutableStateOf(Screen.Tab.Mix) }
        val snackbarHostState = remember { SnackbarHostState() }
        var onFabClick by remember { mutableStateOf<(() -> Unit)?>(null) }

        when (val screen = currentScreen) {
            is Screen.Tab -> {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        BottomNavBar(
                            currentTab = currentTab,
                            onTabSelected = {
                                currentTab = it
                                currentScreen = it
                            },
                        )
                    },
                    floatingActionButton = {
                        if (screen == Screen.Tab.MyPalettes && onFabClick != null) {
                            FloatingActionButton(
                                onClick = { onFabClick?.invoke() },
                            ) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_add),
                                    contentDescription = "Create palette",
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                    when (screen) {
                        Screen.Tab.Mix -> {
                            onFabClick = null
                            MixScreen(contentModifier)
                        }
                        Screen.Tab.Decompose -> {
                            onFabClick = null
                            DecomposeScreen(contentModifier)
                        }
                        Screen.Tab.MyPalettes -> MyPalettesScreen(
                            modifier = contentModifier,
                            snackbarHostState = snackbarHostState,
                            onEditPalette = { paletteId ->
                                currentScreen = Screen.PaletteEditor(paletteId)
                            },
                            onFabClickChanged = { onFabClick = it },
                        )
                    }
                }
            }

            is Screen.PaletteEditor -> {
                PaletteEditorScreen(
                    paletteId = screen.paletteId,
                    onBack = { currentScreen = currentTab },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
