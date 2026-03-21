package io.github.rtarik.pcm.platform

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

actual fun appStoragePath(): String {
    val paths = NSFileManager.defaultManager.URLsForDirectory(
        NSDocumentDirectory,
        NSUserDomainMask,
    )
    return (paths.first() as platform.Foundation.NSURL).path!!
}
