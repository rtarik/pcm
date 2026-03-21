package io.github.rtarik.pcm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.mixing.toHexString
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.ui.viewmodel.MixViewModel
import io.github.rtarik.pcm.ui.viewmodel.MixViewModelFactory

@Composable
fun MixScreen(
    modifier: Modifier = Modifier,
    viewModel: MixViewModel = viewModel(factory = MixViewModelFactory),
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaletteSelector(
            palettes = PaletteRepository.palettes,
            selected = viewModel.selectedPalette,
            onSelected = { viewModel.selectPalette(it) },
        )

        MixedColorBlock(
            color = viewModel.mixedColor,
            onReset = { viewModel.reset() },
        )

        ColorsBlock(
            colors = viewModel.selectedPalette.colors,
            amounts = viewModel.amounts,
            onIncrement = { viewModel.increment(it) },
            onDecrement = { viewModel.decrement(it) },
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaletteSelector(
    palettes: List<Palette>,
    selected: Palette,
    onSelected: (Palette) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column {
        Text(
            text = "Select Palette",
            style = MaterialTheme.typography.titleMedium,
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.padding(top = 8.dp),
        ) {
            OutlinedTextField(
                value = selected.name,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                palettes.forEach { palette ->
                    DropdownMenuItem(
                        text = { Text(palette.name) },
                        onClick = {
                            onSelected(palette)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MixedColorBlock(color: Color?, onReset: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Mixed Color",
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(
                onClick = onReset,
                enabled = color != null,
            ) {
                Text("Reset")
            }
        }
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .height(80.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color ?: Color.LightGray)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = color?.toHexString() ?: "",
                style = MaterialTheme.typography.titleMedium,
                color = if (color != null) contrastTextColor(color) else Color.Unspecified,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Return White or Black text depending on which contrasts better with [background]. */
private fun contrastTextColor(background: Color): Color {
    val luminance = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
    return if (luminance > 0.5f) Color.Black else Color.White
}

@Composable
private fun ColorsBlock(
    colors: List<PaletteColor>,
    amounts: List<Int>,
    onIncrement: (index: Int) -> Unit,
    onDecrement: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = "Colors",
            style = MaterialTheme.typography.titleMedium,
        )
        LazyColumn(
            modifier = Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(colors) { index, paletteColor ->
                ColorAmountRow(
                    paletteColor = paletteColor,
                    amount = amounts[index],
                    onDecrement = { onDecrement(index) },
                    onIncrement = { onIncrement(index) },
                )
            }
        }
    }
}

@Composable
private fun ColorAmountRow(
    paletteColor: PaletteColor,
    amount: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(paletteColor.color)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledIconButton(
                onClick = onDecrement,
                modifier = Modifier.size(36.dp),
            ) {
                Text("−")
            }

            Text(
                text = amount.toString(),
                style = MaterialTheme.typography.bodyLarge,
            )

            FilledIconButton(
                onClick = onIncrement,
                modifier = Modifier.size(36.dp),
            ) {
                Text("+")
            }
        }
    }
}
