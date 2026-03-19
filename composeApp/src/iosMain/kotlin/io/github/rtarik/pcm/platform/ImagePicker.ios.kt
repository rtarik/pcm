package io.github.rtarik.pcm.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.darwin.NSObject
import platform.posix.memcpy

@Composable
actual fun rememberImagePickerLauncher(
    onResult: (ByteArray?) -> Unit,
    onCameraPermissionDenied: () -> Unit,
): ImagePickerLauncher {
    val currentOnResult by rememberUpdatedState(onResult)

    return remember {
        ImagePickerLauncher(
            onLaunchCamera = {
                presentImagePicker(
                    sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera,
                    onResult = currentOnResult,
                )
            },
            onLaunchGallery = {
                presentImagePicker(
                    sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary,
                    onResult = currentOnResult,
                )
            },
        )
    }
}

/**
 * Prevent the delegate from being garbage-collected while the picker is visible.
 * Cleared once the picker is dismissed.
 */
private var retainedDelegate: NSObject? = null

private fun presentImagePicker(
    sourceType: UIImagePickerControllerSourceType,
    onResult: (ByteArray?) -> Unit,
) {
    val picker = UIImagePickerController()
    picker.sourceType = sourceType

    val delegate = object : NSObject(),
        UIImagePickerControllerDelegateProtocol,
        UINavigationControllerDelegateProtocol {

        override fun imagePickerController(
            picker: UIImagePickerController,
            didFinishPickingMediaWithInfo: Map<Any?, *>,
        ) {
            val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
            val bytes = image?.let { uiImage ->
                UIImageJPEGRepresentation(uiImage, compressionQuality = 0.9)?.toByteArray()
            }
            picker.dismissViewControllerAnimated(true, completion = null)
            retainedDelegate = null
            onResult(bytes)
        }

        override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
            picker.dismissViewControllerAnimated(true, completion = null)
            retainedDelegate = null
            onResult(null)
        }
    }

    retainedDelegate = delegate
    picker.delegate = delegate

    val rootViewController = UIApplication.sharedApplication.keyWindow?.rootViewController
    rootViewController?.presentViewController(picker, animated = true, completion = null)
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val length = length.toInt()
    if (length == 0) return ByteArray(0)
    return ByteArray(length).apply {
        usePinned { pinned ->
            memcpy(pinned.addressOf(0), bytes, this@toByteArray.length)
        }
    }
}
