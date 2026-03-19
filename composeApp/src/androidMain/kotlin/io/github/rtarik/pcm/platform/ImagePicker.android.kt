package io.github.rtarik.pcm.platform

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

@Composable
actual fun rememberImagePickerLauncher(
    onResult: (ByteArray?) -> Unit,
    onCameraPermissionDenied: () -> Unit,
): ImagePickerLauncher {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnDenied by rememberUpdatedState(onCameraPermissionDenied)
    var tempUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            currentOnResult(bytes)
        } else {
            currentOnResult(null)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success: Boolean ->
        if (success && tempUri != null) {
            val bytes = readAndCorrectOrientation(context, tempUri!!)
            currentOnResult(bytes)
        } else {
            currentOnResult(null)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted: Boolean ->
        if (granted) {
            launchCamera(context, cameraLauncher) { tempUri = it }
        } else {
            currentOnDenied()
        }
    }

    return remember {
        ImagePickerLauncher(
            onLaunchCamera = {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onLaunchGallery = {
                galleryLauncher.launch("image/*")
            },
        )
    }
}

private fun launchCamera(
    context: Context,
    cameraLauncher: androidx.activity.result.ActivityResultLauncher<Uri>,
    setTempUri: (Uri) -> Unit,
) {
    val file = File.createTempFile("pcm_camera_", ".jpg", context.cacheDir)
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    setTempUri(uri)
    cameraLauncher.launch(uri)
}

/** Read image bytes from [uri], applying EXIF rotation so the image displays upright. */
private fun readAndCorrectOrientation(context: Context, uri: Uri): ByteArray? {
    val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: return null

    val rotation = context.contentResolver.openInputStream(uri)?.use { stream ->
        val exif = ExifInterface(stream)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } ?: 0f

    if (rotation == 0f) return inputBytes

    val original = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size) ?: return inputBytes
    val matrix = Matrix().apply { postRotate(rotation) }
    val rotated = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
    original.recycle()

    val output = ByteArrayOutputStream()
    rotated.compress(Bitmap.CompressFormat.JPEG, 90, output)
    rotated.recycle()
    return output.toByteArray()
}
