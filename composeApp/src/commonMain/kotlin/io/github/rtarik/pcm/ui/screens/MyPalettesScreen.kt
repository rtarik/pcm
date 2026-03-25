package io.github.rtarik.pcm.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AssistChip
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.data.PaletteRepository.MAX_PALETTE_SIZE
import io.github.rtarik.pcm.data.presetPalettes
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.ui.displayName
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.cd_delete
import pcm.composeapp.generated.resources.cd_edit_palette
import pcm.composeapp.generated.resources.ic_add
import pcm.composeapp.generated.resources.ic_delete
import pcm.composeapp.generated.resources.ic_edit
import pcm.composeapp.generated.resources.ic_remove
import pcm.composeapp.generated.resources.palettes_cancel
import pcm.composeapp.generated.resources.palettes_create
import pcm.composeapp.generated.resources.palettes_deleted
import pcm.composeapp.generated.resources.palettes_new_palette
import pcm.composeapp.generated.resources.palettes_palette_name
import pcm.composeapp.generated.resources.palettes_undo
import pcm.composeapp.generated.resources.presets_title
import kotlin.math.roundToInt

/** Width of the revealed delete button. */
private val DELETE_BUTTON_WIDTH = 80.dp

@Composable
fun MyPalettesScreen(
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState,
    onEditPalette: (paletteId: String) -> Unit,
    onFabClickChanged: ((() -> Unit)?) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Register FAB click handler with parent.
    LaunchedEffect(Unit) {
        onFabClickChanged { showCreateDialog = true }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Presets row.
        item(key = "presets") {
            PresetsRow()
        }

        items(PaletteRepository.palettes, key = { it.id }) { palette ->
            val canDelete = PaletteRepository.palettes.size > 1
            if (!canDelete) {
                PaletteCard(
                    palette = palette,
                    onEdit = { onEditPalette(palette.id) },
                )
            } else {
                val displayName = palette.displayName()
                val deletedMessage = stringResource(Res.string.palettes_deleted, displayName)
                val undoLabel = stringResource(Res.string.palettes_undo)
                SwipeablePaletteCard(
                    palette = palette,
                    onEdit = { onEditPalette(palette.id) },
                    onDelete = {
                        val deletedPalette = palette.copy()
                        val deletedColors = palette.colors.toList()
                        PaletteRepository.deletePalette(palette.id)
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = deletedMessage,
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                PaletteRepository.restorePalette(deletedPalette, deletedColors)
                            }
                        }
                    },
                )
            }
        }
    }

    // Create palette dialog.
    if (showCreateDialog) {
        CreatePaletteDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name ->
                val palette = PaletteRepository.createPalette(name)
                showCreateDialog = false
                onEditPalette(palette.id)
            },
        )
    }
}

@Composable
private fun PresetsRow() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.presets_title),
            style = MaterialTheme.typography.titleMedium,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(presetPalettes.size) { index ->
                val preset = presetPalettes[index]
                val name = preset.displayName()
                val existingId = PaletteRepository.palettes.find {
                    !it.isDefault && it.name == name
                }?.id
                val isAdded = existingId != null
                AssistChip(
                    onClick = {
                        if (isAdded) {
                            PaletteRepository.deletePalette(existingId!!)
                        } else {
                            PaletteRepository.addPreset(name, preset.colors)
                        }
                    },
                    label = { Text(name) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(
                                if (isAdded) Res.drawable.ic_remove else Res.drawable.ic_add,
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SwipeablePaletteCard(
    palette: Palette,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val density = LocalDensity.current
    val deleteButtonWidthPx = with(density) { DELETE_BUTTON_WIDTH.toPx() }
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var cardWidthPx by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .onSizeChanged { cardWidthPx = it.width.toFloat() },
    ) {
        // Background: delete icon aligned to the right.
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(DELETE_BUTTON_WIDTH)
                .matchParentSize()
                .clickable {
                    scope.launch {
                        offsetX.animateTo(-cardWidthPx)
                        onDelete()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_delete),
                contentDescription = stringResource(Res.string.cd_delete),
                tint = MaterialTheme.colorScheme.error,
            )
        }

        // Foreground: the card, draggable horizontally.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val current = offsetX.value
                                val dismissThreshold = -cardWidthPx * 0.5f
                                when {
                                    current < dismissThreshold -> {
                                        offsetX.animateTo(-cardWidthPx)
                                        onDelete()
                                    }
                                    current < -deleteButtonWidthPx * 0.5f -> {
                                        offsetX.animateTo(-deleteButtonWidthPx)
                                    }
                                    else -> {
                                        offsetX.animateTo(0f)
                                    }
                                }
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            scope.launch {
                                val newOffset = (offsetX.value + dragAmount)
                                    .coerceIn(-cardWidthPx, 0f)
                                offsetX.snapTo(newOffset)
                            }
                        },
                    )
                },
        ) {
            PaletteCard(
                palette = palette,
                onEdit = onEdit,
            )
        }
    }
}

@Composable
private fun CreatePaletteDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.palettes_new_palette)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(Res.string.palettes_palette_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(Res.string.palettes_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.palettes_cancel))
            }
        },
    )
}

@Composable
private fun PaletteCard(
    palette: Palette,
    onEdit: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = palette.displayName(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_edit),
                            contentDescription = stringResource(Res.string.cd_edit_palette),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            ColorSwatchRow(
                colors = palette.colors,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchRow(
    colors: List<PaletteColor>,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Filled slots.
        colors.forEach { paletteColor ->
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(paletteColor.color)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            )
        }
        // Empty slots.
        val emptySlots = MAX_PALETTE_SIZE - colors.size
        repeat(emptySlots) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                    ),
            )
        }
    }
}
