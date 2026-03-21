package io.github.rtarik.pcm.data

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class)
internal actual fun writeFile(path: String, content: String) {
    @Suppress("CAST_NEVER_SUCCEEDS")
    (content as NSString).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun readFile(path: String): String? {
    return NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
}
