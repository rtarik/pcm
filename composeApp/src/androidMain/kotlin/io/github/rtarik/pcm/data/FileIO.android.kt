package io.github.rtarik.pcm.data

import java.io.File

internal actual fun writeFile(path: String, content: String) {
    File(path).writeText(content)
}

internal actual fun readFile(path: String): String? {
    val file = File(path)
    return if (file.exists()) file.readText() else null
}
