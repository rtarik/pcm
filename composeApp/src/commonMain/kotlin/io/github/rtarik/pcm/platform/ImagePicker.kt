package io.github.rtarik.pcm.platform

import androidx.compose.runtime.Composable

class ImagePickerLauncher(
    private val onLaunchCamera: () -> Unit,
    private val onLaunchGallery: () -> Unit,
) {
    fun launchCamera() = onLaunchCamera()
    fun launchGallery() = onLaunchGallery()
}

@Composable
expect fun rememberImagePickerLauncher(
    onResult: (ByteArray?) -> Unit,
    onCameraPermissionDenied: () -> Unit = {},
): ImagePickerLauncher
