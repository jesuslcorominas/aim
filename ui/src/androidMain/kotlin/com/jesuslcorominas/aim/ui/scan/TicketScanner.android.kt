package com.jesuslcorominas.aim.ui.scan

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jesuslcorominas.aim.core.scan.TextBox
import com.jesuslcorominas.aim.core.scan.TextLines
import java.io.File
import java.io.IOException

/**
 * The system camera app takes the photo (no camera permission needed) into a cache file shared through
 * the FileProvider `<package>.scanfiles` that androidApp declares; ML Kit reads it with its bundled model.
 * The read text goes with the photo, for the screen to keep a copy of it.
 */
@Composable
actual fun rememberTicketScanner(onEvent: (ScanEvent) -> Unit): TicketScanner {
    val context = LocalContext.current
    val emit by rememberUpdatedState(onEvent)
    var photo by rememberSaveable { mutableStateOf<String?>(null) }

    val recognize = { uri: Uri ->
        emit(ScanEvent.Reading)
        readText(context, uri) { emit(it) }
    }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            val uri = photo?.toUri()
            if (taken && uri != null) recognize(uri) else emit(ScanEvent.Cancelled)
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) recognize(uri) else emit(ScanEvent.Cancelled)
        }

    return remember(context) {
        object : TicketScanner {
            override val canTakePhoto = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

            override fun takePhoto() {
                val uri = newPhotoUri(context)
                photo = uri.toString()
                camera.launch(uri)
            }

            override fun pickImage() {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
    }
}

/** A new file for the camera app in the scans cache, deleting the previous ones. */
internal fun newPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "ticket-${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.scanfiles", file)
}

private fun readText(
    context: Context,
    uri: Uri,
    onEvent: (ScanEvent) -> Unit,
) {
    val image =
        try {
            InputImage.fromFilePath(context, uri)
        } catch (e: IOException) {
            onEvent(ScanEvent.Failed)
            return
        }
    TextRecognition
        .getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        .process(image)
        .addOnSuccessListener { text ->
            val boxes =
                text.textBlocks.flatMap { block ->
                    block.lines.mapNotNull { line ->
                        val box = line.boundingBox ?: return@mapNotNull null
                        TextBox(
                            line.text,
                            box.left.toFloat(),
                            box.top.toFloat(),
                            box.right.toFloat(),
                            box.bottom.toFloat(),
                        )
                    }
                }
            onEvent(ScanEvent.Text(TextLines.merge(boxes), uri.toString()))
        }.addOnFailureListener { onEvent(ScanEvent.Failed) }
}
