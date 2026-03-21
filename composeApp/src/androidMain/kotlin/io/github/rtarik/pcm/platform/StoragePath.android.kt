package io.github.rtarik.pcm.platform

actual fun appStoragePath(): String =
    AndroidContext.appContext.filesDir.absolutePath
