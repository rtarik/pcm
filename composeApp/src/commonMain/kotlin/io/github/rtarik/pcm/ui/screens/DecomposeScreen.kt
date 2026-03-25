package io.github.rtarik.pcm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rtarik.pcm.data.PaletteRepository
import io.github.rtarik.pcm.mixing.DecompositionResult
import io.github.rtarik.pcm.mixing.DecompositionSolution
import io.github.rtarik.pcm.mixing.toHexString
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import io.github.rtarik.pcm.data.TubeRepository
import io.github.rtarik.pcm.ui.components.ColorPickerSheet
import io.github.rtarik.pcm.ui.components.TubesSheet
import io.github.rtarik.pcm.ui.viewmodel.DecomposeViewModel
import io.github.rtarik.pcm.ui.viewmodel.DecomposeViewModelFactory
import io.github.rtarik.pcm.ui.displayName
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.cd_collapse
import pcm.composeapp.generated.resources.cd_expand
import pcm.composeapp.generated.resources.decompose_arrow
import pcm.composeapp.generated.resources.decompose_best_match
import pcm.composeapp.generated.resources.decompose_more_practical
import pcm.composeapp.generated.resources.decompose_change
import pcm.composeapp.generated.resources.decompose_clear
import pcm.composeapp.generated.resources.decompose_match_percent
import pcm.composeapp.generated.resources.decompose_no_color_selected
import pcm.composeapp.generated.resources.decompose_palette
import pcm.composeapp.generated.resources.decompose_parts_plural
import pcm.composeapp.generated.resources.decompose_parts_singular
import pcm.composeapp.generated.resources.decompose_percentage
import pcm.composeapp.generated.resources.decompose_pick
import pcm.composeapp.generated.resources.decompose_result
import pcm.composeapp.generated.resources.decompose_solve
import pcm.composeapp.generated.resources.decompose_solving
import pcm.composeapp.generated.resources.decompose_target
import pcm.composeapp.generated.resources.decompose_target_color
import pcm.composeapp.generated.resources.decompose_tip
import pcm.composeapp.generated.resources.ic_arrow_down
import pcm.composeapp.generated.resources.ic_arrow_up
import pcm.composeapp.generated.resources.ic_info

@Composable
fun DecomposeScreen(
    modifier: Modifier = Modifier,
    viewModel: DecomposeViewModel = viewModel(factory = DecomposeViewModelFactory),
) {
    var showColorPicker by remember { mutableStateOf(false) }
    var showTubesSheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        // Scrollable content area.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Palette selector.
            PaletteSelector(
                palettes = PaletteRepository.palettes,
                selected = viewModel.selectedPalette,
                onSelected = { viewModel.selectPalette(it) },
            )

            // Target color strip + pick button.
            TargetColorRow(
                color = viewModel.inputColor,
                onPickColor = { showColorPicker = true },
                onClear = { viewModel.clearColor() },
            )

            // Solve button.
            SolveButton(
                enabled = viewModel.inputColor != null && viewModel.isDirty,
                isComputing = viewModel.isComputing,
                onSolve = {
                    if (TubeRepository.isPro || TubeRepository.canSpend) {
                        viewModel.solve()
                    } else {
                        showTubesSheet = true
                    }
                },
            )

            // Results — expandable cards.
            if (viewModel.decompositionResult != null && viewModel.inputColor != null) {
                DecompositionResults(
                    result = viewModel.decompositionResult!!,
                    palette = viewModel.selectedPalette,
                    targetColor = viewModel.inputColor!!,
                )
            }
        }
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

    if (showTubesSheet) {
        TubesSheet(onDismiss = { showTubesSheet = false })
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

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selected.displayName(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.decompose_palette)) },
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

// ─── Target Color Row ──────────────────────────────────────────────────────

@Composable
private fun TargetColorRow(
    color: Color?,
    onPickColor: () -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.decompose_target_color),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Color preview strip.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color ?: MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (color != null) {
                    Text(
                        text = color.toHexString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contrastTextColor(color),
                    )
                } else {
                    Text(
                        text = stringResource(Res.string.decompose_no_color_selected),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Pick / Change button.
            if (color == null) {
                Button(onClick = onPickColor) {
                    Text(stringResource(Res.string.decompose_pick))
                }
            } else {
                OutlinedButton(onClick = onPickColor) {
                    Text(stringResource(Res.string.decompose_change))
                }
            }

            // Clear button.
            if (color != null) {
                TextButton(onClick = onClear) {
                    Text(stringResource(Res.string.decompose_clear))
                }
            }
        }
    }
}

// ─── Solve Button ──────────────────────────────────────────────────────────

@Composable
private fun SolveButton(
    enabled: Boolean,
    isComputing: Boolean,
    onSolve: () -> Unit,
) {
    Button(
        onClick = onSolve,
        enabled = enabled && !isComputing,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (isComputing) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.decompose_solving))
        } else {
            Text(stringResource(Res.string.decompose_solve))
        }
    }
}

// ─── Decomposition Results ─────────────────────────────────────────────────

@Composable
private fun DecompositionResults(
    result: DecompositionResult,
    palette: Palette,
    targetColor: Color,
) {
    // Best Match — always shown.
    ExpandableSolutionCard(
        label = stringResource(Res.string.decompose_best_match),
        solution = result.mostAccurate,
        paletteColors = palette.colors,
        targetColor = targetColor,
    )

    // Best Practical — only if different.
    val practical = result.bestPractical
    if (practical != null) {
        ExpandableSolutionCard(
            label = stringResource(Res.string.decompose_more_practical),
            solution = practical,
            paletteColors = palette.colors,
            targetColor = targetColor,
        )
    }

    // Tip when match is poor — palette limitation, not a bug.
    if (result.mostAccurate.matchPercentage < 90.0) {
        LowMatchTip()
    }
}

@Composable
private fun LowMatchTip() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_info),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(Res.string.decompose_tip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExpandableSolutionCard(
    label: String,
    solution: DecompositionSolution,
    paletteColors: List<PaletteColor>,
    targetColor: Color,
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Collapsed: summary row with badge, color swatches, ratio bar.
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MatchBadge(matchPercentage = solution.matchPercentage)
                    Icon(
                        painter = painterResource(
                            if (expanded) Res.drawable.ic_arrow_up else Res.drawable.ic_arrow_down,
                        ),
                        contentDescription = if (expanded) stringResource(Res.string.cd_collapse) else stringResource(Res.string.cd_expand),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Color comparison: target vs result.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorSwatch(
                    label = stringResource(Res.string.decompose_target),
                    color = targetColor,
                    modifier = Modifier.weight(1f),
                )
                Text(stringResource(Res.string.decompose_arrow), style = MaterialTheme.typography.titleMedium)
                ColorSwatch(
                    label = stringResource(Res.string.decompose_result),
                    color = solution.mixedColor,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(8.dp))

            // Ratio bar — always visible.
            if (solution.parts.any { it > 0 }) {
                RatioBar(
                    parts = solution.parts,
                    paletteColors = paletteColors,
                )
            }

            // Expanded detail: color breakdown rows.
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
    }
}

// ─── Shared Components ─────────────────────────────────────────────────────

@Composable
private fun ColorSwatch(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = color.toHexString(),
                style = MaterialTheme.typography.labelSmall,
                color = contrastTextColor(color),
            )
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
            text = stringResource(Res.string.decompose_match_percent, matchPercentage.toInt()),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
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
            text = if (parts == 1) stringResource(Res.string.decompose_parts_singular, parts)
                else stringResource(Res.string.decompose_parts_plural, parts),
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(Res.string.decompose_percentage, percentage),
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
