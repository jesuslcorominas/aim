package com.jesuslcorominas.aim.ui.tickets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max

/**
 * Keeps the photos in `files/ticket-photos/`, outside the Android backup (androidApp's backup rules).
 * Each one is a JPEG of at most [MAX_SIDE] px on its longer side, upright and without the metadata of the
 * original (its location included).
 */
class AndroidTicketPhotoStore(
    context: Context,
) : TicketPhotoStore {
    private val context = context.applicationContext

    /**
     * The file of the photo [name], or null if [name] is not one this store gives (it comes from the stored
     * state). Sharing goes through the FileProvider path of [DIRECTORY] (TicketSharer.android.kt).
     */
    fun fileFor(name: String): File? = ticketPhotoFile(context, name)

    override suspend fun import(source: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(source)
                val bitmap = decode(uri) ?: return@withContext null
                val name = "${UUID.randomUUID()}.jpg"
                val target = fileFor(name) ?: return@withContext null
                target.parentFile?.mkdirs()
                // Written aside and renamed, so a half written photo is never taken for a kept one.
                val partial = File(target.parentFile, "$name$PARTIAL")
                partial.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                bitmap.recycle()
                if (partial.renameTo(target)) name else null.also { partial.delete() }
            } catch (
                @Suppress("SwallowedException") e: IOException,
            ) {
                null
            } catch (
                @Suppress("SwallowedException") e: SecurityException,
            ) {
                // The permission to read a picked photo did not last.
                null
            }
        }

    override fun exists(name: String): Boolean = fileFor(name)?.isFile == true

    override suspend fun retainOnly(names: Set<String>) {
        withContext(Dispatchers.IO) {
            File(context.filesDir, DIRECTORY).listFiles()?.filter { it.name !in names }?.forEach { it.delete() }
        }
    }

    private fun decode(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // Reading only the bounds gives back no bitmap: the size goes in the options.
        (resolver.openInputStream(uri) ?: return null).use { BitmapFactory.decodeStream(it, null, bounds) }
        val longer = max(bounds.outWidth, bounds.outHeight)
        if (longer <= 0) return null
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(longer, MAX_SIDE) }
        val sampled =
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val orientation =
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        val scale = MAX_SIDE.toFloat() / max(sampled.width, sampled.height)
        val matrix = orientationMatrix(orientation)
        if (scale < 1f) matrix.preScale(scale, scale)
        if (matrix.isIdentity) return sampled
        val upright = Bitmap.createBitmap(sampled, 0, 0, sampled.width, sampled.height, matrix, true)
        if (upright != sampled) sampled.recycle()
        return upright
    }

    companion object {
        const val DIRECTORY = "ticket-photos"
        const val MAX_SIDE = 1600
        private const val JPEG_QUALITY = 85
        private const val PARTIAL = ".partial"

        @Suppress("MagicNumber")
        private fun orientationMatrix(orientation: Int) =
            Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        postRotate(90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        postRotate(-90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                }
            }
    }
}

// Only the names import gives: nothing in the stored state can point outside the photos directory.
private val PHOTO_NAME = Regex("^[0-9a-f-]{36}\\.jpg$")

internal fun ticketPhotoFile(
    context: Context,
    name: String,
): File? =
    name
        .takeIf { PHOTO_NAME.matches(it) }
        ?.let { File(File(context.filesDir, AndroidTicketPhotoStore.DIRECTORY), it) }

/** The largest power of two that still leaves the [longer] side at [target] px or more. */
internal fun sampleSizeFor(
    longer: Int,
    target: Int,
): Int {
    var sample = 1
    while (longer / (sample * 2) >= target) sample *= 2
    return sample
}
