package com.jesuslcorominas.aim.ui.tickets

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.jesuslcorominas.aim.ui.scan.newPhotoUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val CACHE_BYTES = 16 * 1024 * 1024
private const val BYTES_PER_PIXEL = 4

// The decoded photos, up to a size in bytes, so scrolling the list back does not read them again.
private val decoded =
    object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(
            key: String,
            value: ImageBitmap,
        ) = value.width * value.height * BYTES_PER_PIXEL
    }

@Composable
actual fun TicketPhoto(
    photo: String,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale,
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier) {
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
        val side = max(width, height)
        val key = "$photo@$side"
        // Keyed by the photo: a new one (taken or picked while the ticket is turned) never shows the old one.
        var bitmap by remember(key) { mutableStateOf(decoded.get(key)) }
        LaunchedEffect(key) {
            if (bitmap == null && side > 0) {
                bitmap =
                    withContext(Dispatchers.IO) { decodeAtSize(context, photo, side) }?.also { decoded.put(key, it) }
            }
        }
        bitmap?.let { Image(it, contentDescription, Modifier.fillMaxSize(), contentScale = contentScale) }
    }
}

/** Decodes [photo] subsampled so that its longer side is not much more than [side] px. */
private fun decodeAtSize(
    context: Context,
    photo: String,
    side: Int,
): ImageBitmap? {
    val file = ticketPhotoFile(context, photo)?.takeIf { it.isFile } ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val longer = max(bounds.outWidth, bounds.outHeight)
    if (longer <= 0) return null
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(longer, side) }
    return BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
}

/**
 * The camera app takes the photo into the scans cache shared through `<package>.scanfiles` (no camera
 * permission needed); the system photo picker chooses one from the gallery (no storage permission).
 */
@Composable
actual fun rememberPhotoPicker(
    onPicked: (String) -> Unit,
    onCancelled: () -> Unit,
): PhotoPicker {
    val context = LocalContext.current
    val picked by rememberUpdatedState(onPicked)
    val cancelled by rememberUpdatedState(onCancelled)
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            val uri = photo
            if (taken && uri != null) picked(uri) else cancelled()
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) picked(uri.toString()) else cancelled()
        }
    return remember(context) {
        object : PhotoPicker {
            override val canTakePhoto = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
            override val canPickImage = true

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
