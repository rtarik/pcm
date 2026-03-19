package io.github.rtarik.pcm.platform

import androidx.compose.ui.graphics.ImageBitmap

expect fun decodeToImageBitmap(bytes: ByteArray): ImageBitmap?
