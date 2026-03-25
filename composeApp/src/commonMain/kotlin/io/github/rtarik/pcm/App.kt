package io.github.rtarik.pcm

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.navigation.Screen
import io.github.rtarik.pcm.ui.theme.PcmTheme
import io.github.rtarik.pcm.ui.components.BottomNavBar
import io.github.rtarik.pcm.ui.components.TubesSheet
import io.github.rtarik.pcm.ui.screens.DecomposeScreen
import io.github.rtarik.pcm.ui.screens.MixScreen
import io.github.rtarik.pcm.ui.screens.MyPalettesScreen
import io.github.rtarik.pcm.ui.screens.PaletteEditorScreen
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.app_title
import pcm.composeapp.generated.resources.cd_create_palette
import pcm.composeapp.generated.resources.cd_tubes
import pcm.composeapp.generated.resources.ic_add
import pcm.composeapp.generated.resources.ic_app_logo
import pcm.composeapp.generated.resources.ic_tube
import pcm.composeapp.generated.resources.snackbar_pro_unlocked

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    PcmTheme {
        var currentScreen: Screen by remember { mutableStateOf<Screen>(Screen.Tab.Mix) }
        var currentTab: Screen.Tab by remember { mutableStateOf(Screen.Tab.Mix) }
        val snackbarHostState = remember { SnackbarHostState() }
        var onFabClick by remember { mutableStateOf<(() -> Unit)?>(null) }
        var showTubesSheet by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        /** Tracks whether the user just upgraded during this session (for animation + snackbar). */
        var justUpgraded by remember { mutableStateOf(false) }
        val chipScale = remember { Animatable(1f) }
        val proUnlockedMessage = stringResource(Res.string.snackbar_pro_unlocked)

        // Pulse animation + snackbar after upgrade.
        LaunchedEffect(justUpgraded) {
            if (!justUpgraded) return@LaunchedEffect
            // Bounce the chip: scale up then spring back.
            chipScale.animateTo(
                targetValue = 1.3f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            chipScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            snackbarHostState.showSnackbar(proUnlockedMessage)
            justUpgraded = false
        }

        when (val screen = currentScreen) {
            is Screen.Tab -> {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(
                            title = { Text(stringResource(Res.string.app_title)) },
                            navigationIcon = {
                                Image(
                                    painter = painterResource(Res.drawable.ic_app_logo),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(44.dp),
                                )
                            },
                            actions = {
                                val tubeBlue = Color(0xFF5B92BD)
                                val isPro = TubeRepository.isPro
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .graphicsLayer {
                                            scaleX = chipScale.value
                                            scaleY = chipScale.value
                                        }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(tubeBlue.copy(alpha = 0.15f))
                                        .then(
                                            if (isPro) Modifier
                                            else Modifier.clickable { showTubesSheet = true }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = if (isPro) "\u221E" else TubeRepository.tubes.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Icon(
                                        painter = painterResource(Res.drawable.ic_tube),
                                        contentDescription = stringResource(Res.string.cd_tubes),
                                        modifier = Modifier.size(width = 10.dp, height = 18.dp),
                                        tint = tubeBlue,
                                    )
                                }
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
                                    contentDescription = stringResource(Res.string.cd_create_palette),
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

        if (showTubesSheet) {
            val wasProBefore = TubeRepository.isPro
            TubesSheet(onDismiss = {
                showTubesSheet = false
                if (!wasProBefore && TubeRepository.isPro) {
                    justUpgraded = true
                }
            })
        }
    }
}
