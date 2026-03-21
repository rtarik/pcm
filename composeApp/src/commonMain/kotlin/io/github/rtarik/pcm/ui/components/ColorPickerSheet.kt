package io.github.rtarik.pcm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.rtarik.pcm.mixing.toHexString
import io.github.rtarik.pcm.platform.decodeToImageBitmap
import io.github.rtarik.pcm.platform.rememberImagePickerLauncher

private enum class InputMethod { HEX, RGB, IMAGE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(
    onDismiss: () -> Unit,
    onColorSelected: (Color) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var inputMethod by rememberSaveable { mutableStateOf(InputMethod.HEX) }
    var hexInput by rememberSaveable { mutableStateOf("") }
    var redInput by rememberSaveable { mutableStateOf("") }
    var greenInput by rememberSaveable { mutableStateOf("") }
    var blueInput by rememberSaveable { mutableStateOf("") }

    var capturedImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var capturedImageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var showPermissionDeniedMessage by remember { mutableStateOf(false) }
    var pickedImageColor by remember { mutableStateOf<Color?>(null) }

    val imagePickerLauncher = rememberImagePickerLauncher(
        onResult = { bytes ->
            capturedImageBytes = bytes
            capturedImageBitmap = bytes?.let { decodeToImageBitmap(it) }
        },
        onCameraPermissionDenied = {
            showPermissionDeniedMessage = true
        },
    )

    val parsedColor = when (inputMethod) {
        InputMethod.HEX -> parseHex(hexInput)
        InputMethod.RGB -> parseRgb(redInput, greenInput, blueInput)
        InputMethod.IMAGE -> pickedImageColor
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Pick a Color",
                style = MaterialTheme.typography.titleLarge,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                InputMethod.entries.forEachIndexed { index, method ->
                    SegmentedButton(
                        selected = inputMethod == method,
                        onClick = { inputMethod = method },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = InputMethod.entries.size,
                        ),
                    ) {
                        Text(method.name)
                    }
                }
            }

            when (inputMethod) {
                InputMethod.HEX -> {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it },
                        label = { Text("HEX (e.g. #FF5733)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                InputMethod.RGB -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = redInput,
                            onValueChange = { redInput = it },
                            label = { Text("R") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = greenInput,
                            onValueChange = { greenInput = it },
                            label = { Text("G") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = blueInput,
                            onValueChange = { blueInput = it },
                            label = { Text("B") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                InputMethod.IMAGE -> {
                    ImageInputContent(
                        imageBitmap = capturedImageBitmap,
                        onCameraClick = {
                            showPermissionDeniedMessage = false
                            imagePickerLauncher.launchCamera()
                        },
                        onGalleryClick = { imagePickerLauncher.launchGallery() },
                        showPermissionDenied = showPermissionDeniedMessage,
                        onColorPicked = { pickedImageColor = it },
                    )
                }
            }

            // Color preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(parsedColor ?: Color.LightGray)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = parsedColor?.toHexString() ?: "Enter a color",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (parsedColor != null) contrastTextColor(parsedColor) else Color.Gray,
                    textAlign = TextAlign.Center,
                )
            }

            Button(
                onClick = { parsedColor?.let(onColorSelected) },
                enabled = parsedColor != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Confirm")
            }
        }
    }
}

@Composable
private fun ImageInputContent(
    imageBitmap: ImageBitmap?,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    showPermissionDenied: Boolean,
    onColorPicked: (Color) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onCameraClick,
                modifier = Modifier.weight(1f),
            ) {
                Text("Camera")
            }
            OutlinedButton(
                onClick = onGalleryClick,
                modifier = Modifier.weight(1f),
            ) {
                Text("Gallery")
            }
        }

        if (showPermissionDenied) {
            Text(
                text = "Camera permission is required. Please grant it in your device settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }

        if (imageBitmap != null) {
            ImageColorPicker(
                imageBitmap = imageBitmap,
                onColorPicked = onColorPicked,
            )
            Text(
                text = "Tap or drag on the image to pick a color",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Take a photo or select from gallery",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Return White or Black text depending on which contrasts better with [background]. */
private fun contrastTextColor(background: Color): Color {
    val luminance = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
    return if (luminance > 0.5f) Color.Black else Color.White
}

private fun parseHex(hex: String): Color? {
    val cleaned = hex.removePrefix("#").trim()
    if (cleaned.length != 6) return null
    val value = cleaned.toLongOrNull(16) ?: return null
    val r = ((value shr 16) and 0xFF).toInt()
    val g = ((value shr 8) and 0xFF).toInt()
    val b = (value and 0xFF).toInt()
    return Color(r, g, b)
}

private fun parseRgb(r: String, g: String, b: String): Color? {
    val ri = r.trim().toIntOrNull() ?: return null
    val gi = g.trim().toIntOrNull() ?: return null
    val bi = b.trim().toIntOrNull() ?: return null
    if (ri !in 0..255 || gi !in 0..255 || bi !in 0..255) return null
    return Color(ri, gi, bi)
}

