package io.github.rtarik.pcm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.mixing.DecompositionResult
import io.github.rtarik.pcm.mixing.DecompositionSolution
import io.github.rtarik.pcm.mixing.toHexString
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.ui.components.ColorPickerSheet
import io.github.rtarik.pcm.ui.viewmodel.DecomposeViewModel
import io.github.rtarik.pcm.ui.viewmodel.DecomposeViewModelFactory

@Composable
fun DecomposeScreen(
    modifier: Modifier = Modifier,
    viewModel: DecomposeViewModel = viewModel(factory = DecomposeViewModelFactory),
) {
    var showColorPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaletteSelector(
            palettes = PaletteRepository.palettes,
            selected = viewModel.selectedPalette,
            onSelected = { viewModel.selectPalette(it) },
        )

        TargetColorSection(
            color = viewModel.inputColor,
            onPickColor = { showColorPicker = true },
            onClear = { viewModel.clearColor() },
        )

        DecompositionResults(
            result = viewModel.decompositionResult,
            isComputing = viewModel.isComputing,
            palette = viewModel.selectedPalette,
            targetColor = viewModel.inputColor,
        )
    }

    if (showColorPicker) {
        ColorPickerSheet(
            onDismiss = { showColorPicker = false },
            onColorSelected = { color ->
                viewModel.setColor(color)
                showColorPicker = false
            },
        )
    }
}

// ─── Palette Selector ───────────────────────────────────────────────────────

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

// ─── Target Color Section ───────────────────────────────────────────────────

@Composable
private fun TargetColorSection(
    color: Color?,
    onPickColor: () -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Target Color",
                style = MaterialTheme.typography.titleMedium,
            )
            if (color != null) {
                OutlinedButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color ?: Color.LightGray)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = color?.toHexString() ?: "",
                style = MaterialTheme.typography.bodyLarge,
                color = if (color != null) contrastTextColor(color) else Color.Unspecified,
                textAlign = TextAlign.Center,
            )
        }

        OutlinedButton(
            onClick = onPickColor,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (color == null) "Pick Color" else "Change Color")
        }
    }
}

// ─── Decomposition Results ──────────────────────────────────────────────────

@Composable
private fun DecompositionResults(
    result: DecompositionResult?,
    isComputing: Boolean,
    palette: Palette,
    targetColor: Color?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Decomposition",
            style = MaterialTheme.typography.titleMedium,
        )

        when {
            isComputing -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Finding best decomposition\u2026",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            result == null || targetColor == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Pick a color to see its decomposition",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                // Best Match (always shown first).
                SolutionCard(
                    label = "Best Match",
                    solution = result.mostAccurate,
                    paletteColors = palette.colors,
                    targetColor = targetColor,
                )

                // Best Practical (only if different and within 5% of most accurate).
                val practical = result.bestPractical
                if (practical != null) {
                    SolutionCard(
                        label = "Best Practical",
                        solution = practical,
                        paletteColors = palette.colors,
                        targetColor = targetColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun SolutionCard(
    label: String,
    solution: DecompositionSolution,
    paletteColors: List<PaletteColor>,
    targetColor: Color,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header: label + match badge.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                MatchBadge(matchPercentage = solution.matchPercentage)
            }

            // Target vs Result colour swatches.
            ColorComparison(
                targetColor = targetColor,
                resultColor = solution.mixedColor,
            )

            // Ratio bar.
            if (solution.parts.any { it > 0 }) {
                RatioBar(
                    parts = solution.parts,
                    paletteColors = paletteColors,
                )
            }

            // Colour breakdown list.
            val totalParts = solution.parts.sum()
            for (i in solution.parts.indices) {
                if (solution.parts[i] > 0) {
                    ColorBreakdownRow(
                        color = paletteColors[i],
                        parts = solution.parts[i],
                        totalParts = totalParts,
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchBadge(matchPercentage: Double) {
    val bgColor = when {
        matchPercentage >= 98 -> Color(0xFF4CAF50)
        matchPercentage >= 90 -> Color(0xFFFFC107)
        else -> Color(0xFFFF5722)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = "${matchPercentage.toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ColorComparison(
    targetColor: Color,
    resultColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Target",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(targetColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = targetColor.toHexString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = contrastTextColor(targetColor),
                )
            }
        }

        Text(
            text = "\u2192",
            style = MaterialTheme.typography.titleMedium,
        )

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Result",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(resultColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = resultColor.toHexString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = contrastTextColor(resultColor),
                )
            }
        }
    }
}

@Composable
private fun RatioBar(
    parts: List<Int>,
    paletteColors: List<PaletteColor>,
) {
    val totalParts = parts.sum()
    if (totalParts == 0) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)),
    ) {
        for (i in parts.indices) {
            if (parts[i] > 0) {
                val weight = parts[i].toFloat() / totalParts
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(12.dp)
                        .background(paletteColors[i].color),
                )
            }
        }
    }
}

@Composable
private fun ColorBreakdownRow(
    color: PaletteColor,
    parts: Int,
    totalParts: Int,
) {
    val percentage = if (totalParts > 0) (parts.toFloat() / totalParts * 100).toInt() else 0

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(color.color)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        )
        Text(
            text = color.color.toHexString(),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(72.dp),
        )
        Text(
            text = "$parts part${if (parts != 1) "s" else ""}",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "$percentage%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Return White or Black text depending on which contrasts better with [background]. */
private fun contrastTextColor(background: Color): Color {
    val luminance = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
    return if (luminance > 0.5f) Color.Black else Color.White
}
