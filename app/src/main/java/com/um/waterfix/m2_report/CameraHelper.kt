package com.um.waterfix.m2_report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.core.Constants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class CameraHelper(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    private val processingExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile
    private var cameraProvider: ProcessCameraProvider? = null

    @Volatile
    private var imageCapture: ImageCapture? = null

    private var previewJob: Job? = null

    fun startPreview(previewView: PreviewView, onError: (Throwable) -> Unit = {}) {
        previewJob?.cancel()
        previewJob = lifecycleOwner.lifecycleScope.launch {
            try {
                val provider = ProcessCameraProvider.awaitInstance(context)
                bindUseCases(provider, previewView)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(unwrapException(e))
            }
        }
    }

    private fun bindUseCases(provider: ProcessCameraProvider, previewView: PreviewView) {
        val preview = Preview.Builder()
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }

        val captureBuilder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        previewView.display?.rotation?.let { rotation ->
            captureBuilder.setTargetRotation(rotation)
        }
        val capture = captureBuilder.build()

        provider.unbindAll()
        provider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            capture
        )

        cameraProvider = provider
        imageCapture = capture
    }

    fun capturePhotoBytes(
        onSuccess: (ByteArray, Bitmap) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val capture = imageCapture
        if (capture == null) {
            runOnMain { onError(IllegalStateException("Camera is not initialized.")) }
            return
        }

        val tempFile: File = try {
            File.createTempFile("capture_", ".jpg", context.cacheDir)
        } catch (t: Throwable) {
            runOnMain { onError(t) }
            return
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        try {
            capture.takePicture(
                outputOptions,
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        try {
                            processingExecutor.execute {
                                try {
                                    val (bytes, bitmap) = processImageFile(tempFile)
                                    runOnMain { onSuccess(bytes, bitmap) }
                                } catch (t: Throwable) {
                                    runOnMain { onError(t) }
                                } finally {
                                    tempFile.delete()
                                }
                            }
                        } catch (t: Throwable) {
                            tempFile.delete()
                            runOnMain { onError(t) }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        tempFile.delete()
                        runOnMain { onError(exception) }
                    }
                }
            )
        } catch (t: Throwable) {
            tempFile.delete()
            runOnMain { onError(t) }
        }
    }

    fun loadAndCompressUri(uri: Uri): Pair<ByteArray, Bitmap> {
        val resolver = context.contentResolver

        val orientation = try {
            resolver.openInputStream(uri)?.use { readExifOrientation(it) }
                ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri)
            ?: throw IOException("Unable to open image: $uri")
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Unable to decode image dimensions: $uri")
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                Constants.MAX_IMAGE_DIMENSION_PX
            )
        }
        val decodeStream = resolver.openInputStream(uri)
            ?: throw IOException("Unable to open image: $uri")
        val decoded = decodeStream.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: throw IOException("Unable to decode image: $uri")

        return finalizeImage(decoded, orientation)
    }

    fun shutdown() {
        previewJob?.cancel()
        previewJob = null
        imageCapture = null
        val provider = cameraProvider
        cameraProvider = null
        if (provider != null) {
            runOnMain {
                try {
                    provider.unbindAll()
                } catch (_: Exception) {
                    // Ignore teardown failures.
                }
            }
        }
        processingExecutor.shutdown()
    }

    private fun processImageFile(file: File): Pair<ByteArray, Bitmap> {
        val orientation = readExifOrientation(file.absolutePath)
        val path = file.absolutePath

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Unable to decode captured image.")
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                Constants.MAX_IMAGE_DIMENSION_PX
            )
        }
        val decoded = BitmapFactory.decodeFile(path, decodeOptions)
            ?: throw IOException("Unable to decode captured image.")

        return finalizeImage(decoded, orientation)
    }

    private fun finalizeImage(decoded: Bitmap, orientation: Int): Pair<ByteArray, Bitmap> {
        var current: Bitmap = decoded
        try {
            current = applyExifOrientation(current, orientation)
            current = scaleToMaxDimension(current)
            val bytes = compressToJpeg(current)
            return bytes to current
        } catch (t: Throwable) {
            if (!current.isRecycled) {
                current.recycle()
            }
            throw t
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        val maxSide = maxOf(width, height)
        while (maxSide / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }

        val transformed = Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
        if (transformed !== source) {
            source.recycle()
        }
        return transformed
    }

    private fun scaleToMaxDimension(source: Bitmap): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= Constants.MAX_IMAGE_DIMENSION_PX) {
            return source
        }
        val scale = Constants.MAX_IMAGE_DIMENSION_PX.toFloat() / maxSide
        val targetWidth = maxOf(1, (source.width * scale).roundToInt())
        val targetHeight = maxOf(1, (source.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        if (scaled !== source) {
            source.recycle()
        }
        return scaled
    }

    private fun compressToJpeg(bitmap: Bitmap): ByteArray {
        var quality = Constants.JPEG_QUALITY.coerceIn(1, 100)
        var scaled: Bitmap? = null
        var current = bitmap
        try {
            while (true) {
                val output = ByteArrayOutputStream()
                val compressed = current.compress(Bitmap.CompressFormat.JPEG, quality, output)
                if (!compressed) {
                    throw IOException("Failed to compress image to JPEG.")
                }
                val bytes = output.toByteArray()
                if (bytes.size.toLong() <= Constants.MAX_IMAGE_SIZE_BYTES) {
                    return bytes
                }

                if (quality > MIN_JPEG_QUALITY) {
                    quality = maxOf(MIN_JPEG_QUALITY, quality - QUALITY_STEP)
                } else {
                    val nextWidth = maxOf(1, current.width / 2)
                    val nextHeight = maxOf(1, current.height / 2)
                    if (nextWidth == current.width && nextHeight == current.height) {
                        return bytes
                    }
                    val next = Bitmap.createScaledBitmap(current, nextWidth, nextHeight, true)
                    if (scaled != null && !scaled.isRecycled) {
                        scaled.recycle()
                    }
                    scaled = next
                    current = next
                    quality = Constants.JPEG_QUALITY.coerceIn(1, 100)
                }
            }
        } finally {
            if (scaled != null && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    private fun readExifOrientation(path: String): Int = try {
        ExifInterface(path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun readExifOrientation(stream: InputStream): Int = try {
        ExifInterface(stream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun unwrapException(error: Exception): Throwable = when (error) {
        is ExecutionException -> error.cause ?: error
        else -> error
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainExecutor.execute { action() }
        }
    }

    private companion object {
        const val MIN_JPEG_QUALITY = 20
        const val QUALITY_STEP = 10
    }
}
