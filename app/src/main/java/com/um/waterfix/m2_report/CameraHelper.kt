package com.um.waterfix.m2_report

import android.content.Context
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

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
}
