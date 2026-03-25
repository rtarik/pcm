package io.github.rtarik.pcm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.data.PaletteRepository.MAX_PALETTE_SIZE
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.ui.ads.AdBanner
import io.github.rtarik.pcm.mixing.toHexString
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.ui.components.ColorPickerSheet
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.cd_back
import pcm.composeapp.generated.resources.cd_remove_color
import pcm.composeapp.generated.resources.editor_add_color
import pcm.composeapp.generated.resources.editor_colors
import pcm.composeapp.generated.resources.editor_exit_without_saving
import pcm.composeapp.generated.resources.editor_max_colors_reached
import pcm.composeapp.generated.resources.editor_required
import pcm.composeapp.generated.resources.editor_save
import pcm.composeapp.generated.resources.editor_save_and_exit
import pcm.composeapp.generated.resources.editor_unsaved_changes
import pcm.composeapp.generated.resources.editor_unsaved_changes_message
import pcm.composeapp.generated.resources.ic_arrow_back
import pcm.composeapp.generated.resources.ic_close

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaletteEditorScreen(
    paletteId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PaletteRepository.palettes.find { it.id == paletteId }
    if (palette == null) {
        onBack()
        return
    }

    // Local editable copy of the colour list.
    var localColors by remember { mutableStateOf(palette.colors) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    val hasChanges = localColors != palette.colors

    fun save() {
        PaletteRepository.updatePaletteColors(paletteId, localColors)
    }

    fun handleBack() {
        if (hasChanges) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(palette.name) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.shadow(2.dp),
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_arrow_back),
                            contentDescription = stringResource(Res.string.cd_back),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            save()
                            onBack()
                        },
                        enabled = hasChanges,
                    ) {
                        Text(stringResource(Res.string.editor_save))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Section header.
                item(key = "colors_header") {
                    Text(
                        text = stringResource(Res.string.editor_colors),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                // Colour rows.
                itemsIndexed(localColors, key = { index, _ -> "color_$index" }) { index, paletteColor ->
                    ColorRow(
                        paletteColor = paletteColor,
                        isMandatory = index < 2,
                        onRemove = {
                            localColors = localColors.toMutableList().apply { removeAt(index) }
                        },
                    )
                }

                // Add colour button.
                item(key = "add_color") {
                    val isFull = localColors.size >= MAX_PALETTE_SIZE
                    OutlinedButton(
                        onClick = { showColorPicker = true },
                        enabled = !isFull,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (isFull) 0.dp else 16.dp),
                    ) {
                        Text(stringResource(Res.string.editor_add_color))
                    }
                    if (isFull) {
                        Text(
                            text = stringResource(Res.string.editor_max_colors_reached, MAX_PALETTE_SIZE),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                        )
                    }
                }
            }

            // Fixed ad at bottom.
            if (!TubeRepository.isPro) {
                AdBanner(modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }

    if (showColorPicker) {
        ColorPickerSheet(
            onDismiss = { showColorPicker = false },
            onColorSelected = { color ->
                localColors = localColors + PaletteColor(color)
                showColorPicker = false
            },
        )
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(Res.string.editor_unsaved_changes)) },
            text = { Text(stringResource(Res.string.editor_unsaved_changes_message)) },
            confirmButton = {
                TextButton(onClick = {
                    save()
                    showUnsavedDialog = false
                    onBack()
                }) {
                    Text(stringResource(Res.string.editor_save_and_exit))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showUnsavedDialog = false
                    onBack()
                }) {
                    Text(stringResource(Res.string.editor_exit_without_saving))
                }
            },
        )
    }
}

@Composable
private fun ColorRow(
    paletteColor: PaletteColor,
    isMandatory: Boolean,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(paletteColor.color)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        )

        Text(
            text = paletteColor.color.toHexString(),
            style = MaterialTheme.typography.bodyMedium,
        )

        Spacer(Modifier.weight(1f))

        if (isMandatory) {
            Text(
                text = stringResource(Res.string.editor_required),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            IconButton(onClick = onRemove) {
                Icon(
                    painter = painterResource(Res.drawable.ic_close),
                    contentDescription = stringResource(Res.string.cd_remove_color),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
