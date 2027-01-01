package com.um.waterfix.m3_ai

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.R
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/**
 * WaterFix M3 — image selection, AI analysis, and M2 result hand-off.
 *
 * Copy the picked image immediately while the picker grants URI read access.
 * Analysis then reads our own cached file, not a transient gallery URI.
 */
class ImageClassificationActivity : AppCompatActivity() {

    private lateinit var preview: ImageView
    private lateinit var status: TextView
    private lateinit var result: TextView
    private lateinit var timing: TextView
    private lateinit var analyze: Button
    private lateinit var selectPhoto: Button
    private lateinit var useResult: Button
    private lateinit var loading: ProgressBar

    private var selectedImage: Uri? = null
    private var lastClassification: ClassificationResult? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            stageSelectedPhoto(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai_classification)

        preview = findViewById(R.id.m3ImagePreview)
        status = findViewById(R.id.m3Status)
        result = findViewById(R.id.m3Result)
        timing = findViewById(R.id.m3Timing)
        loading = findViewById(R.id.m3Progress)
        analyze = findViewById(R.id.m3Analyze)
        selectPhoto = findViewById(R.id.m3SelectPhoto)
        useResult = findViewById(R.id.m3UseResult)

        selectPhoto.setOnClickListener { pickImage.launch("image/*") }
        analyze.setOnClickListener { runAnalysis() }
        useResult.setOnClickListener { returnToReportingForm() }
        resetResult()

        // Keep a previously cached image on device rotation, if it still exists.
        val restored = savedInstanceState?.getString(STATE_CACHED_IMAGE)?.let(Uri::parse)
        if (restored != null && restored.scheme == "file" &&
            restored.path?.let { File(it).isFile } == true
        ) {
            selectedImage = restored
            preview.setImageURI(restored)
            status.setText(R.string.m3_image_ready)
        } else {
            // M2 may launch M3 with intent.data containing a photo URI.
            intent.data?.let { stageSelectedPhoto(it) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedImage?.let { outState.putString(STATE_CACHED_IMAGE, it.toString()) }
        super.onSaveInstanceState(outState)
    }

    private fun stageSelectedPhoto(sourceUri: Uri) {
        lifecycleScope.launch {
            setBusy(true)
            selectedImage = null
            resetResult()
            status.text = "Preparing selected photo..."
            try {
                val cachedUri = withContext(Dispatchers.IO) {
                    copyPickedImageToCache(sourceUri)
                }
                selectedImage = cachedUri
                preview.setImageURI(cachedUri)
                status.setText(R.string.m3_image_ready)
                Log.d(TAG, "Selected photo copied to private cache")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to copy selected photo", e)
                preview.setImageDrawable(null)
                status.text = "Unable to open the selected photo. Please choose a JPG or PNG again."
            } finally {
                setBusy(false)
            }
        }
    }

    /** Run on Dispatchers.IO. Never expose cache files to other apps. */
    private fun copyPickedImageToCache(sourceUri: Uri): Uri {
        val destination = File(cacheDir, "m3_photo_${System.nanoTime()}.img")
        try {
            val input = contentResolver.openInputStream(sourceUri)
                ?: throw IOException("No readable stream for selected photo")
            input.use { source ->
                destination.outputStream().use { target ->
                    source.copyTo(target)
                }
            }
            if (destination.length() == 0L) {
                throw IOException("The selected photo is empty")
            }
            return Uri.fromFile(destination)
        } catch (e: Exception) {
            destination.delete()
            throw e
        }
    }

    private fun runAnalysis() {
        val image = selectedImage
        if (image == null) {
            status.setText(R.string.m3_select_first)
            return
        }

        resetResult()
        setBusy(true)
        status.setText(R.string.m3_analyzing)
        val start = SystemClock.elapsedRealtime()

        lifecycleScope.launch {
            try {
                // Direct Gemini mode is for controlled coursework testing only.
                val answer = ImageClassificationRepository()
                    .classify(this@ImageClassificationActivity, image)
                showClassification(answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                Log.e(TAG, "Gemini request failed: HTTP ${e.code()}", e)
                status.text = httpErrorMessage(e.code())
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                status.text = when (e) {
                    is IllegalStateException -> e.message ?: "AI configuration error."
                    is UnknownHostException, is ConnectException, is SocketTimeoutException ->
                        getString(R.string.m3_offline_error)
                    is IOException -> e.message?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.m3_offline_error)
                    else -> "Could not analyze the image. Please retry or report manually."
                }
            } finally {
                timing.text = "Total elapsed: ${SystemClock.elapsedRealtime() - start} ms (includes image processing and network)"
                setBusy(false)
            }
        }
    }

    private fun httpErrorMessage(code: Int): String = when (code) {
        400 -> "Gemini rejected the request (HTTP 400). Check GEMINI_MODEL in local.properties."
        401, 403 -> "Gemini API key is invalid or restricted (HTTP $code). Check GEMINI_API_KEY and its API/app restrictions."
        404 -> "Gemini model not found (HTTP 404). Set GEMINI_MODEL in local.properties to an available model."
        429 -> "Gemini quota reached (HTTP 429). Try again later or report manually."
        in 500..599 -> "Gemini service is temporarily unavailable (HTTP $code). Retry shortly or report manually."
        else -> "Gemini request failed (HTTP $code). Please retry or report manually."
    }

    private fun setBusy(busy: Boolean) {
        loading.visibility = if (busy) View.VISIBLE else View.GONE
        selectPhoto.isEnabled = !busy
        analyze.isEnabled = !busy
    }

    private fun resetResult() {
        lastClassification = null
        useResult.isEnabled = false
        result.setText(R.string.m3_no_result)
        timing.text = ""
    }

    private fun showClassification(answer: ClassificationResult) {
        lastClassification = answer
        status.text = "AI suggestion received"
        result.text = "Category: ${answer.category}\nSeverity: ${answer.severity}\n" +
            "Suggested unit (verify): ${answer.department}\n\n${answer.explanation}\n" +
            (if (answer.needsManualReview) "\nManual review required." else "")
        useResult.isEnabled = answer.canAutoFillReport()
    }

    private fun returnToReportingForm() {
        val answer = lastClassification ?: return
        if (!answer.canAutoFillReport()) return
        val data = Intent().apply {
            putExtra("m3_category", answer.category)
            putExtra("m3_severity", answer.severity)
            putExtra("m3_department", answer.department)
            putExtra("m3_explanation", answer.explanation)
            putExtra("m3_manual_review", answer.needsManualReview)
        }
        setResult(Activity.RESULT_OK, data)
        finish()
    }

    private companion object {
        const val TAG = "WaterFixM3"
        const val STATE_CACHED_IMAGE = "m3_cached_image"
    }
}
