package io.github.rtarik.pcm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.data.defaultPalettes
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor

@Composable
fun MyPalettesScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(defaultPalettes) { palette ->
            PaletteCard(palette)
        }
    }
}

@Composable
private fun PaletteCard(palette: Palette) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = palette.name,
                style = MaterialTheme.typography.titleMedium,
            )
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
        colors.forEach { paletteColor ->
            ColorSwatch(paletteColor)
        }
    }
}

@Composable
private fun ColorSwatch(paletteColor: PaletteColor) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(paletteColor.color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}
