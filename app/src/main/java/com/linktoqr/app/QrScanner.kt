package com.linktoqr.app

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal data class DecodedQr(val text: String?, val byteCount: Int?)

private val qrOptions = BarcodeScannerOptions.Builder()
    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
    .build()

private fun Barcode.toResult() = DecodedQr(rawValue, rawBytes?.size)

internal suspend fun decodePhoto(context: Context, uri: Uri): DecodedQr? {
    val bitmap = withContext(Dispatchers.IO) { readPhoto(context.contentResolver, uri) }
    return decodeImage(InputImage.fromBitmap(bitmap, 0))
}

internal suspend fun decodeImage(input: InputImage): DecodedQr? {
    val scanner = BarcodeScanning.getClient(qrOptions)
    try {
        return suspendCancellableCoroutine { continuation ->
            scanner.process(input)
                .addOnSuccessListener { results -> continuation.resume(results.firstOrNull()?.toResult()) }
                .addOnFailureListener { error -> continuation.resumeWithException(error) }
                .addOnCanceledListener { continuation.cancel() }
        }
    } finally {
        scanner.close()
    }
}

private fun readPhoto(resolver: ContentResolver, uri: Uri): Bitmap {
    val maxEdge = 4096
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > maxEdge) {
                decoder.setTargetSize(
                    (info.size.width * maxEdge.toDouble() / longest).toInt().coerceAtLeast(1),
                    (info.size.height * maxEdge.toDouble() / longest).toInt().coerceAtLeast(1),
                )
            }
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Invalid photo")
    var sampleSize = 1
    while (max(bounds.outWidth, bounds.outHeight) / sampleSize > maxEdge) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw IOException("Cannot read photo")
    val orientation = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it) } }.getOrNull()
    if (orientation == null || (!orientation.isFlipped && orientation.rotationDegrees == 0)) return bitmap
    val matrix = Matrix().apply {
        if (orientation.isFlipped) setScale(-1f, 1f)
        postRotate(orientation.rotationDegrees.toFloat())
    }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
internal fun QrCamera(
    modifier: Modifier = Modifier,
    onDecoded: (DecodedQr) -> Unit,
    onFailure: () -> Unit,
    onTorchAvailable: (Boolean) -> Unit,
    torch: Boolean,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val decoded by rememberUpdatedState(onDecoded)
    val failed by rememberUpdatedState(onFailure)
    val torchAvailable by rememberUpdatedState(onTorchAvailable)
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    AndroidView(factory = { previewView }, modifier = modifier)

    DisposableEffect(lifecycleOwner, previewView) {
        val executor = ContextCompat.getMainExecutor(context)
        val provider = ProcessCameraProvider.getInstance(context)
        val scanner = BarcodeScanning.getClient(qrOptions)
        val preview = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        var boundProvider: ProcessCameraProvider? = null
        var active = true
        var delivered = false

        analysis.setAnalyzer(executor) { frame ->
            val image = frame.image
            if (image == null || !active || delivered) {
                frame.close()
                return@setAnalyzer
            }
            try {
                val input = InputImage.fromMediaImage(image, frame.imageInfo.rotationDegrees)
                scanner.process(input)
                    .addOnSuccessListener(executor) { results ->
                        val match = results.firstOrNull()
                        if (active && !delivered && match != null) {
                            delivered = true
                            decoded(match.toResult())
                        }
                    }
                    .addOnCompleteListener(executor) { frame.close() }
            } catch (_: IllegalStateException) {
                frame.close()
                if (active) failed()
            }
        }
        provider.addListener({
            if (active) {
                try {
                    val cameraProvider = provider.get()
                    boundProvider = cameraProvider
                    preview.surfaceProvider = previewView.surfaceProvider
                    val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    val next = cameraProvider.bindToLifecycle(
                        lifecycleOwner, selector, preview, analysis,
                    )
                    camera = next
                    torchAvailable(next.cameraInfo.hasFlashUnit())
                } catch (_: Exception) {
                    failed()
                }
            }
        }, executor)

        onDispose {
            active = false
            analysis.clearAnalyzer()
            boundProvider?.unbind(preview, analysis)
            scanner.close()
        }
    }

    androidx.compose.runtime.LaunchedEffect(camera, torch) {
        camera?.let { current ->
            if (current.cameraInfo.hasFlashUnit()) current.cameraControl.enableTorch(torch)
        }
    }
}
