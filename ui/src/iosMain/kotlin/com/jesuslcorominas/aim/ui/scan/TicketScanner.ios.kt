package com.jesuslcorominas.aim.ui.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.jesuslcorominas.aim.core.scan.TextBox
import com.jesuslcorominas.aim.core.scan.TextLines
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGImageRef
import platform.ImageIO.CGImagePropertyOrientation
import platform.ImageIO.kCGImagePropertyOrientationDown
import platform.ImageIO.kCGImagePropertyOrientationDownMirrored
import platform.ImageIO.kCGImagePropertyOrientationLeft
import platform.ImageIO.kCGImagePropertyOrientationLeftMirrored
import platform.ImageIO.kCGImagePropertyOrientationRight
import platform.ImageIO.kCGImagePropertyOrientationRightMirrored
import platform.ImageIO.kCGImagePropertyOrientationUp
import platform.ImageIO.kCGImagePropertyOrientationUpMirrored
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageOrientation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import platform.posix.QOS_CLASS_USER_INITIATED

/** UIImagePickerController takes or picks the photo; Vision reads its text on the device. */
@Composable
actual fun rememberTicketScanner(onEvent: (ScanEvent) -> Unit): TicketScanner {
    val emit by rememberUpdatedState(onEvent)
    return remember { IosTicketScanner { emit(it) } }
}

private class IosTicketScanner(
    private val onEvent: (ScanEvent) -> Unit,
) : TicketScanner {
    // UIKit keeps the delegate weakly: the scanner holds it.
    private val delegate =
        PickerDelegate { image ->
            if (image == null) {
                onEvent(ScanEvent.Cancelled)
            } else {
                onEvent(ScanEvent.Reading)
                readText(image, onEvent)
            }
        }

    override val canTakePhoto =
        UIImagePickerController.isSourceTypeAvailable(
            UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera,
        )

    override fun takePhoto() = present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

    override fun pickImage() = present(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary)

    private fun present(source: UIImagePickerControllerSourceType) {
        val presenter = topViewController() ?: return onEvent(ScanEvent.Failed)
        val picker =
            UIImagePickerController().apply {
                sourceType = source
                delegate = this@IosTicketScanner.delegate
            }
        presenter.presentViewController(picker, animated = true, completion = null)
    }

    @Suppress("DEPRECATION") // keyWindow: one window, one scene.
    private fun topViewController(): UIViewController? {
        var top = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (top?.presentedViewController != null) top = top.presentedViewController
        return top
    }
}

private class PickerDelegate(
    private val onImage: (UIImage?) -> Unit,
) : NSObject(),
    UIImagePickerControllerDelegateProtocol,
    UINavigationControllerDelegateProtocol {
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true) { onImage(image) }
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true) { onImage(null) }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun readText(
    image: UIImage,
    onEvent: (ScanEvent) -> Unit,
) {
    val cgImage: CGImageRef = image.CGImage ?: return onEvent(ScanEvent.Failed)
    val orientation = image.imageOrientation.toCg()
    dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED.toLong(), 0u)) {
        val request = VNRecognizeTextRequest()
        request.recognitionLevel = VNRequestTextRecognitionLevelAccurate
        request.recognitionLanguages = listOf("es-ES")
        // Language correction would "fix" lottery numbers into words.
        request.usesLanguageCorrection = false
        val handler =
            VNImageRequestHandler(cGImage = cgImage, orientation = orientation, options = emptyMap<Any?, Any>())
        val ok = handler.performRequests(listOf(request), error = null)
        val boxes =
            request.results.orEmpty().mapNotNull { result ->
                val observation = result as? VNRecognizedTextObservation ?: return@mapNotNull null
                val text =
                    (observation.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string ?: return@mapNotNull null
                // Vision boxes are normalised with the origin at the bottom left.
                observation.boundingBox.useContents {
                    TextBox(
                        text,
                        origin.x.toFloat(),
                        (1 - origin.y - size.height).toFloat(),
                        (origin.x + size.width).toFloat(),
                        (1 - origin.y).toFloat(),
                    )
                }
            }
        val event = if (ok) ScanEvent.Text(TextLines.merge(boxes)) else ScanEvent.Failed
        dispatch_async(dispatch_get_main_queue()) { onEvent(event) }
    }
}

private fun UIImageOrientation.toCg(): CGImagePropertyOrientation =
    when (this) {
        UIImageOrientation.UIImageOrientationDown -> kCGImagePropertyOrientationDown
        UIImageOrientation.UIImageOrientationLeft -> kCGImagePropertyOrientationLeft
        UIImageOrientation.UIImageOrientationRight -> kCGImagePropertyOrientationRight
        UIImageOrientation.UIImageOrientationUpMirrored -> kCGImagePropertyOrientationUpMirrored
        UIImageOrientation.UIImageOrientationDownMirrored -> kCGImagePropertyOrientationDownMirrored
        UIImageOrientation.UIImageOrientationLeftMirrored -> kCGImagePropertyOrientationLeftMirrored
        UIImageOrientation.UIImageOrientationRightMirrored -> kCGImagePropertyOrientationRightMirrored
        else -> kCGImagePropertyOrientationUp
    }
