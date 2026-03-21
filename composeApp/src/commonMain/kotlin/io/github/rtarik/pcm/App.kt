package io.github.rtarik.pcm

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.rtarik.pcm.navigation.Screen
import io.github.rtarik.pcm.ui.theme.PcmTheme
import io.github.rtarik.pcm.ui.components.BottomNavBar
import io.github.rtarik.pcm.ui.screens.DecomposeScreen
import io.github.rtarik.pcm.ui.screens.MixScreen
import io.github.rtarik.pcm.ui.screens.MyPalettesScreen
import io.github.rtarik.pcm.ui.screens.PaletteEditorScreen
import org.jetbrains.compose.resources.painterResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.ic_add
import pcm.composeapp.generated.resources.ic_app_logo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    PcmTheme {
        var currentScreen: Screen by remember { mutableStateOf<Screen>(Screen.Tab.Mix) }
        var currentTab: Screen.Tab by remember { mutableStateOf(Screen.Tab.Mix) }
        val snackbarHostState = remember { SnackbarHostState() }
        var onFabClick by remember { mutableStateOf<(() -> Unit)?>(null) }

        when (val screen = currentScreen) {
            is Screen.Tab -> {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(
                            title = { Text("Paint Mixer") },
                            navigationIcon = {
                                Image(
                                    painter = painterResource(Res.drawable.ic_app_logo),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(44.dp),
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier.shadow(2.dp),
                        )
                    },
                    snackbarHost = { /* hosted manually in content area */ },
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        val contentModifier = Modifier.fillMaxSize()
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
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(end = if (screen == Screen.Tab.MyPalettes) 80.dp else 0.dp),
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
