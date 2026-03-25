package io.github.rtarik.pcm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.mixing.toHexString
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.ui.ads.AdBanner
import io.github.rtarik.pcm.ui.viewmodel.MixViewModel
import io.github.rtarik.pcm.ui.viewmodel.MixViewModelFactory
import io.github.rtarik.pcm.ui.displayName
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.mix_no_colors_added
import pcm.composeapp.generated.resources.mix_palette
import pcm.composeapp.generated.resources.mix_reset
import pcm.composeapp.generated.resources.mix_tap_colors_to_mix
import pcm.composeapp.generated.resources.mix_tap_to_add
import pcm.composeapp.generated.resources.mix_tap_to_remove

@Composable
fun MixScreen(
    modifier: Modifier = Modifier,
    viewModel: MixViewModel = viewModel(factory = MixViewModelFactory),
) {
    Column(modifier = modifier) {
        // Scrollable content area.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Palette selector.
            PaletteSelector(
                palettes = PaletteRepository.palettes,
                selected = viewModel.selectedPalette,
                onSelected = { viewModel.selectPalette(it) },
            )

            // Palette color grid — tap to add.
            PaletteGrid(
                colors = viewModel.selectedPalette.colors,
                onColorTap = { viewModel.increment(it) },
            )

            // Mixed color result.
            MixedColorBlock(
                color = viewModel.mixedColor,
            )

            // Recipe row — tap to remove.
            RecipeRow(
                colors = viewModel.selectedPalette.colors,
                amounts = viewModel.amounts,
                onColorTap = { viewModel.decrement(it) },
                onReset = { viewModel.reset() },
            )
        }

        // Fixed ad at bottom with padding away from interactive content.
        if (!TubeRepository.isPro) {
            AdBanner(modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}

// ── Palette Selector ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaletteSelector(
    palettes: List<Palette>,
    selected: Palette,
    onSelected: (Palette) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selected.displayName(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.mix_palette)) },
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
                    text = { Text(palette.displayName()) },
                    onClick = {
                        onSelected(palette)
                        expanded = false
                    },
                )
            }
        }
    }
}

// ── Palette Grid ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteGrid(
    colors: List<PaletteColor>,
    onColorTap: (index: Int) -> Unit,
) {
    val swatchShape = RoundedCornerShape(8.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            colors.forEachIndexed { index, paletteColor ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(swatchShape)
                        .background(paletteColor.color)
                        .border(1.dp, MaterialTheme.colorScheme.outline, swatchShape)
                        .clickable { onColorTap(index) },
                )
            }
        }
        Text(
            text = stringResource(Res.string.mix_tap_to_add),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ── Mixed Color Block ────────────────────────────────────────────────────────

@Composable
private fun MixedColorBlock(color: Color?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(color ?: MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (color != null) {
            Text(
                text = color.toHexString(),
                style = MaterialTheme.typography.headlineSmall,
                color = contrastTextColor(color),
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = stringResource(Res.string.mix_tap_colors_to_mix),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ── Recipe Row ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeRow(
    colors: List<PaletteColor>,
    amounts: List<Int>,
    onColorTap: (index: Int) -> Unit,
    onReset: () -> Unit,
) {
    val hasAny = amounts.any { it > 0 }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasAny) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onReset) {
                    Text(stringResource(Res.string.mix_reset))
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                colors.forEachIndexed { index, paletteColor ->
                    val amount = amounts[index]
                    if (amount > 0) {
                        RecipeDot(
                            color = paletteColor.color,
                            count = amount,
                            onClick = { onColorTap(index) },
                        )
                    }
                }
            }
            Text(
                text = stringResource(Res.string.mix_tap_to_remove),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(Res.string.mix_no_colors_added),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecipeDot(
    color: Color,
    count: Int,
    onClick: () -> Unit,
) {
    BadgedBox(
        badge = {
            Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .clickable(onClick = onClick),
        )
    }
}

// ── Utilities ────────────────────────────────────────────────────────────────

/** Return White or Black text depending on which contrasts better with [background]. */
private fun contrastTextColor(background: Color): Color {
    val luminance = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
    return if (luminance > 0.5f) Color.Black else Color.White
}
