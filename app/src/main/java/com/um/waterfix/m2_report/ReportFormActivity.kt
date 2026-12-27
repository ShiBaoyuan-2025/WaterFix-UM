package com.um.waterfix.m2_report

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.um.waterfix.R
import com.um.waterfix.core.Constants
import com.um.waterfix.data.ReportRepository
import com.um.waterfix.data.UserRepository
import com.um.waterfix.m3_ai.ImageClassificationActivity
import com.um.waterfix.m4_map.TrackingActivity
import com.um.waterfix.model.Report
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * M2 Report Form: captures a photo (CameraX or gallery), GPS location with a UM campus
 * perimeter check, and fault details, then uploads the report and opens live tracking.
 */
class ReportFormActivity : AppCompatActivity() {

    private val userRepository = UserRepository()
    private val reportRepository = ReportRepository()

    private lateinit var locationHelper: LocationHelper
    private lateinit var cameraHelper: CameraHelper

    // Views
    private lateinit var photoContainer: View
    private lateinit var previewView: PreviewView
    private lateinit var ivPhotoPreview: ImageView
    private lateinit var tvPhotoError: TextView
    private lateinit var btnCapturePhoto: MaterialButton
    private lateinit var btnPickGallery: MaterialButton
    private lateinit var btnRetakePhoto: MaterialButton

    private lateinit var tvLocationStatus: TextView
    private lateinit var tvCampusBadge: TextView
    private lateinit var btnRefreshLocation: MaterialButton

    private lateinit var tilTitle: TextInputLayout
    private lateinit var etTitle: TextInputEditText
    private lateinit var tilCategory: TextInputLayout
    private lateinit var actvCategory: AutoCompleteTextView
    private lateinit var tilSeverity: TextInputLayout
    private lateinit var actvSeverity: AutoCompleteTextView
    private lateinit var tilLocationName: TextInputLayout
    private lateinit var etLocationName: TextInputEditText
    private lateinit var tilDescription: TextInputLayout
    private lateinit var etDescription: TextInputEditText

    private lateinit var progressUpload: LinearProgressIndicator
    private lateinit var tvSubmitStatus: TextView
    private lateinit var btnSubmitReport: MaterialButton

    // State
    private var pendingImageBytes: ByteArray? = null
    private var pendingPhotoFile: File? = null
    private var isPreviewing = false
    private var isSubmitting = false
    private var isFetchingLocation = false

    private var capturedLatitude: Double? = null
    private var capturedLongitude: Double? = null
    private var capturedAccuracy: Double? = null
    private var capturedWithinCampus: Boolean? = null

    private var defaultLocationTextColors: ColorStateList? = null
    private var defaultSubmitTextColors: ColorStateList? = null

    // M3 AI suggestion (FR3.1-FR3.3); the user always confirms form fields.
    private var aiDepartment: String = ""
    private var aiExplanation: String = ""
    private var aiNeedsManualReview: Boolean = false

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCameraPreview()
            } else {
                showPhotoError(getString(R.string.m2_error_camera_permission))
            }
        }

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val anyGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (anyGranted && locationHelper.hasLocationPermission()) {
                fetchCurrentLocation()
            } else {
                showLocationPermissionDenied()
            }
        }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                loadGalleryPhoto(uri)
            }
        }

    private val classifyLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { response ->
            if (response.resultCode != Activity.RESULT_OK) return@registerForActivityResult
            val result = response.data ?: return@registerForActivityResult
            val category = result.getStringExtra("m3_category") ?: return@registerForActivityResult
            if (category !in Constants.REPORT_CATEGORIES) return@registerForActivityResult
            val severity = result.getStringExtra("m3_severity")
                ?.takeIf { it in Constants.REPORT_SEVERITIES }
                ?: Constants.SEVERITY_MEDIUM

            aiDepartment = result.getStringExtra("m3_department").orEmpty()
            aiExplanation = result.getStringExtra("m3_explanation").orEmpty()
            aiNeedsManualReview = result.getBooleanExtra("m3_manual_review", false)
            actvCategory.setText(category, false)
            actvSeverity.setText(severity, false)
            tilCategory.error = null
            tilSeverity.error = null
            Toast.makeText(
                this,
                "AI suggestion applied. Please review all fields before submitting.",
                Toast.LENGTH_LONG
            ).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report_form)

        bindViews()
        defaultLocationTextColors = tvLocationStatus.textColors
        defaultSubmitTextColors = tvSubmitStatus.textColors

        locationHelper = LocationHelper(this)
        cameraHelper = CameraHelper(this, this)

        setupDropdowns()
        setupListeners()
        styleCampusBadge(getString(R.string.m2_location_unavailable_badge), BADGE_UNAVAILABLE)

        restoreState(savedInstanceState)

        // Automatically check / request location permission, or fetch immediately if granted.
        // When the activity is recreated we keep the location captured before the change.
        if (savedInstanceState == null) {
            if (locationHelper.hasLocationPermission()) {
                fetchCurrentLocation()
            } else {
                requestLocationPermission()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PHOTO_PATH, pendingPhotoFile?.takeIf { it.exists() }?.absolutePath)
        outState.putBoolean(KEY_IS_PREVIEWING, isPreviewing)

        val lat = capturedLatitude
        val lng = capturedLongitude
        if (lat != null && lng != null) {
            outState.putBoolean(KEY_HAS_LOCATION, true)
            outState.putDouble(KEY_LATITUDE, lat)
            outState.putDouble(KEY_LONGITUDE, lng)
            capturedAccuracy?.let { outState.putDouble(KEY_ACCURACY, it) }
            capturedWithinCampus?.let { outState.putBoolean(KEY_WITHIN_CAMPUS, it) }
        }
        outState.putString(KEY_LOCATION_STATUS, tvLocationStatus.text?.toString())
        outState.putString(KEY_AI_DEPARTMENT, aiDepartment)
        outState.putString(KEY_AI_EXPLANATION, aiExplanation)
        outState.putBoolean(KEY_AI_MANUAL_REVIEW, aiNeedsManualReview)
    }

    override fun onResume() {
        super.onResume()
        // If the user grants location permission from system settings and returns, fetch now.
        if (::locationHelper.isInitialized &&
            locationHelper.hasLocationPermission() &&
            capturedLatitude == null &&
            !isFetchingLocation
        ) {
            fetchCurrentLocation()
        }
    }

    override fun onDestroy() {
        if (::cameraHelper.isInitialized) {
            cameraHelper.shutdown()
        }
        // Drop the cached photo only when the screen is really closing; on a
        // configuration change the cache copy is needed to restore the form.
        if (isFinishing) {
            pendingPhotoFile?.delete()
            pendingPhotoFile = null
        }
        super.onDestroy()
    }

    /** Restores photo, location and AI metadata after a configuration change. */
    private fun restoreState(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) return

        // Photo (restored from the cache copy, no re-classification).
        val photoPath = savedInstanceState.getString(KEY_PHOTO_PATH)
        if (!photoPath.isNullOrBlank()) {
            val file = File(photoPath)
            val bitmap = BitmapFactory.decodeFile(photoPath)
            val bytes = try {
                if (file.exists()) file.readBytes() else null
            } catch (e: IOException) {
                null
            }
            if (bitmap != null && bytes != null && bytes.isNotEmpty()) {
                pendingImageBytes = bytes
                pendingPhotoFile = file
                renderPhoto(bitmap)
            } else {
                file.delete()
            }
        }

        // Location captured before the change.
        if (savedInstanceState.getBoolean(KEY_HAS_LOCATION, false)) {
            capturedLatitude = savedInstanceState.getDouble(KEY_LATITUDE)
            capturedLongitude = savedInstanceState.getDouble(KEY_LONGITUDE)
            capturedAccuracy = if (savedInstanceState.containsKey(KEY_ACCURACY)) {
                savedInstanceState.getDouble(KEY_ACCURACY)
            } else {
                null
            }
            capturedWithinCampus = savedInstanceState.getBoolean(KEY_WITHIN_CAMPUS, false)
            savedInstanceState.getString(KEY_LOCATION_STATUS)?.let { setLocationStatusNormal(it) }
            if (capturedWithinCampus == true) {
                styleCampusBadge(getString(R.string.m2_badge_inside_campus), BADGE_INSIDE)
            } else {
                styleCampusBadge(getString(R.string.m2_badge_outside_campus), BADGE_OUTSIDE)
            }
        }

        // AI metadata attached to the report.
        aiDepartment = savedInstanceState.getString(KEY_AI_DEPARTMENT).orEmpty()
        aiExplanation = savedInstanceState.getString(KEY_AI_EXPLANATION).orEmpty()
        aiNeedsManualReview = savedInstanceState.getBoolean(KEY_AI_MANUAL_REVIEW, false)

        // Camera preview was active when the activity was destroyed.
        if (savedInstanceState.getBoolean(KEY_IS_PREVIEWING, false) && pendingImageBytes == null) {
            startCameraPreview()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Setup
    // ---------------------------------------------------------------------------------------------

    private fun bindViews() {
        photoContainer = findViewById(R.id.photoContainer)
        previewView = findViewById(R.id.previewView)
        ivPhotoPreview = findViewById(R.id.ivPhotoPreview)
        tvPhotoError = findViewById(R.id.tvPhotoError)
        btnCapturePhoto = findViewById(R.id.btnCapturePhoto)
        btnPickGallery = findViewById(R.id.btnPickGallery)
        btnRetakePhoto = findViewById(R.id.btnRetakePhoto)

        tvLocationStatus = findViewById(R.id.tvLocationStatus)
        tvCampusBadge = findViewById(R.id.tvCampusBadge)
        btnRefreshLocation = findViewById(R.id.btnRefreshLocation)

        tilTitle = findViewById(R.id.tilTitle)
        etTitle = findViewById(R.id.etTitle)
        tilCategory = findViewById(R.id.tilCategory)
        actvCategory = findViewById(R.id.actvCategory)
        tilSeverity = findViewById(R.id.tilSeverity)
        actvSeverity = findViewById(R.id.actvSeverity)
        tilLocationName = findViewById(R.id.tilLocationName)
        etLocationName = findViewById(R.id.etLocationName)
        tilDescription = findViewById(R.id.tilDescription)
        etDescription = findViewById(R.id.etDescription)

        progressUpload = findViewById(R.id.progressUpload)
        tvSubmitStatus = findViewById(R.id.tvSubmitStatus)
        btnSubmitReport = findViewById(R.id.btnSubmitReport)
    }

    private fun setupDropdowns() {
        val categoryAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            Constants.REPORT_CATEGORIES.toList()
        )
        actvCategory.setAdapter(categoryAdapter)
        actvCategory.threshold = 0
        actvCategory.setOnClickListener { actvCategory.showDropDown() }
        actvCategory.setOnItemClickListener { _, _, _, _ -> tilCategory.error = null }

        val severityAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            Constants.REPORT_SEVERITIES.toList()
        )
        actvSeverity.setAdapter(severityAdapter)
        actvSeverity.threshold = 0
        actvSeverity.setOnClickListener { actvSeverity.showDropDown() }
        actvSeverity.setText(Constants.SEVERITY_MEDIUM, false)
        actvSeverity.setOnItemClickListener { _, _, _, _ -> tilSeverity.error = null }
    }

    private fun setupListeners() {
        btnSubmitReport.setOnClickListener { submitReport() }
        btnCapturePhoto.setOnClickListener { onCameraButtonClicked() }
        btnRetakePhoto.setOnClickListener { startCameraPreview() }
        btnPickGallery.setOnClickListener { galleryLauncher.launch("image/*") }
        btnRefreshLocation.setOnClickListener { requestLocationPermission() }

        etTitle.doAfterTextChanged { tilTitle.error = null }
        etLocationName.doAfterTextChanged { tilLocationName.error = null }
        etDescription.doAfterTextChanged { tilDescription.error = null }
    }

    // ---------------------------------------------------------------------------------------------
    // Photo capture / gallery
    // ---------------------------------------------------------------------------------------------

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun onCameraButtonClicked() {
        if (isPreviewing) {
            capturePhoto()
        } else {
            startCameraPreview()
        }
    }

    private fun startCameraPreview() {
        if (!hasCameraPermission()) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }

        // Entering preview mode: clear any previously selected photo.
        pendingImageBytes = null
        pendingPhotoFile?.delete()
        pendingPhotoFile = null
        ivPhotoPreview.setImageDrawable(null)
        ivPhotoPreview.visibility = View.GONE
        previewView.visibility = View.VISIBLE
        photoContainer.visibility = View.VISIBLE
        tvPhotoError.visibility = View.GONE
        btnRetakePhoto.visibility = View.GONE
        btnCapturePhoto.isEnabled = true
        btnCapturePhoto.text = getString(R.string.m2_action_capture_photo)
        isPreviewing = true

        try {
            cameraHelper.startPreview(previewView) { error ->
                runOnUiThread {
                    isPreviewing = false
                    previewView.visibility = View.GONE
                    photoContainer.visibility = View.GONE
                    btnCapturePhoto.text = getString(R.string.m2_action_open_camera)
                    btnRetakePhoto.visibility = View.GONE
                    showPhotoError(
                        getString(
                            R.string.m2_error_camera_preview,
                            error.message ?: getString(R.string.m2_unknown_error)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            isPreviewing = false
            previewView.visibility = View.GONE
            photoContainer.visibility = View.GONE
            btnCapturePhoto.text = getString(R.string.m2_action_open_camera)
            showPhotoError(
                getString(
                    R.string.m2_error_camera_preview,
                    e.message ?: getString(R.string.m2_unknown_error)
                )
            )
        }
    }

    private fun capturePhoto() {
        if (!hasCameraPermission()) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        if (!isPreviewing) {
            startCameraPreview()
            return
        }

        btnCapturePhoto.isEnabled = false
        try {
            cameraHelper.capturePhotoBytes(
                onSuccess = { bytes, bitmap ->
                    runOnUiThread {
                        btnCapturePhoto.isEnabled = true
                        pendingImageBytes = bytes
                        showCapturedPhoto(bitmap)
                    }
                },
                onError = { error ->
                    runOnUiThread {
                        btnCapturePhoto.isEnabled = true
                        showPhotoError(
                            getString(
                                R.string.m2_error_capture,
                                error.message ?: getString(R.string.m2_unknown_error)
                            )
                        )
                    }
                }
            )
        } catch (e: Exception) {
            btnCapturePhoto.isEnabled = true
            showPhotoError(
                getString(
                    R.string.m2_error_capture,
                    e.message ?: getString(R.string.m2_unknown_error)
                )
            )
        }
    }

    private fun showCapturedPhoto(bitmap: Bitmap) {
        renderPhoto(bitmap)

        // Keep a cache copy so the selected photo survives a configuration change
        // (e.g. rotation) without asking the user to pick it again.
        cachePendingPhoto()

        // FR3.1: analyze the uploaded photo with M3; returning without a result
        // leaves the form untouched so the user can still report manually.
        classifyPhoto()
    }

    private fun renderPhoto(bitmap: Bitmap) {
        isPreviewing = false
        previewView.visibility = View.GONE
        photoContainer.visibility = View.VISIBLE
        ivPhotoPreview.visibility = View.VISIBLE
        ivPhotoPreview.setImageBitmap(bitmap)
        tvPhotoError.visibility = View.GONE
        btnCapturePhoto.text = getString(R.string.m2_action_open_camera)
        btnCapturePhoto.isEnabled = true
        btnRetakePhoto.visibility = View.VISIBLE
    }

    /** Mirror the selected photo bytes into cache so state restore can read them back. */
    private fun cachePendingPhoto(): File? {
        val bytes = pendingImageBytes ?: return null
        return try {
            val file = File(cacheDir, PENDING_PHOTO_FILE_NAME)
            file.writeBytes(bytes)
            pendingPhotoFile = file
            file
        } catch (e: IOException) {
            pendingPhotoFile = null
            null
        }
    }

    /** Stage the captured bytes in our private cache and hand the URI to M3. */
    private fun classifyPhoto() {
        if (pendingImageBytes == null) return
        val photoFile = pendingPhotoFile ?: cachePendingPhoto()
        if (photoFile == null) {
            Toast.makeText(
                this,
                "Unable to prepare the photo for AI analysis. You can still submit manually.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val intent = Intent(this, ImageClassificationActivity::class.java).apply {
            data = Uri.fromFile(photoFile)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        classifyLauncher.launch(intent)
    }

    private fun loadGalleryPhoto(uri: Uri) {
        tvPhotoError.visibility = View.GONE
        btnPickGallery.isEnabled = false
        btnCapturePhoto.isEnabled = false

        lifecycleScope.launch {
            try {
                val (bytes, bitmap) = withContext(Dispatchers.IO) {
                    cameraHelper.loadAndCompressUri(uri)
                }
                pendingImageBytes = bytes
                showCapturedPhoto(bitmap)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showPhotoError(
                    getString(
                        R.string.m2_error_gallery,
                        e.message ?: getString(R.string.m2_unknown_error)
                    )
                )
            } finally {
                btnPickGallery.isEnabled = !isSubmitting
                btnCapturePhoto.isEnabled = !isSubmitting
            }
        }
    }

    private fun showPhotoError(message: String) {
        tvPhotoError.text = message
        tvPhotoError.visibility = View.VISIBLE
    }

    // ---------------------------------------------------------------------------------------------
    // Location
    // ---------------------------------------------------------------------------------------------

    private fun requestLocationPermission() {
        if (locationHelper.hasLocationPermission()) {
            fetchCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun fetchCurrentLocation() {
        if (isFetchingLocation) return
        if (!locationHelper.hasLocationPermission()) {
            requestLocationPermission()
            return
        }

        isFetchingLocation = true
        btnRefreshLocation.isEnabled = false

        setLocationStatusNormal(getString(R.string.m2_location_loading))
        styleCampusBadge(getString(R.string.m2_location_checking_badge), BADGE_UNAVAILABLE)

        lifecycleScope.launch {
            try {
                if (!locationHelper.isLocationEnabled()) {
                    clearCapturedLocation()
                    setLocationStatusError(getString(R.string.m2_location_disabled))
                    return@launch
                }

                val location = locationHelper.getCurrentLocation()
                val lat = location.latitude.toDouble()
                val lng = location.longitude.toDouble()
                val accuracy = location.accuracyMeters?.toDouble()
                val distance = location.distanceFromCenterMeters.toDouble()
                val withinCampus = location.isWithinUmCampus

                capturedLatitude = lat
                capturedLongitude = lng
                capturedAccuracy = accuracy
                capturedWithinCampus = withinCampus

                val statusText = if (accuracy != null) {
                    getString(R.string.m2_location_format, lat, lng, accuracy, distance)
                } else {
                    getString(R.string.m2_location_format_no_accuracy, lat, lng, distance)
                }
                setLocationStatusNormal(statusText)
                if (withinCampus) {
                    styleCampusBadge(getString(R.string.m2_badge_inside_campus), BADGE_INSIDE)
                } else {
                    styleCampusBadge(getString(R.string.m2_badge_outside_campus), BADGE_OUTSIDE)
                }
            } catch (e: TimeoutCancellationException) {
                clearCapturedLocation()
                setLocationStatusError(getString(R.string.m2_location_timeout))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                clearCapturedLocation()
                showLocationError(e.message)
            } finally {
                isFetchingLocation = false
                btnRefreshLocation.isEnabled = !isSubmitting
            }
        }
    }

    private fun showLocationError(detail: String?) {
        val message = getString(
            R.string.m2_location_error,
            detail?.takeIf { it.isNotBlank() } ?: getString(R.string.m2_unknown_error)
        )
        setLocationStatusError(message)
    }

    private fun showLocationPermissionDenied() {
        clearCapturedLocation()
        setLocationStatusError(getString(R.string.m2_location_permission_denied))
    }

    private fun clearCapturedLocation() {
        capturedLatitude = null
        capturedLongitude = null
        capturedAccuracy = null
        capturedWithinCampus = null
    }

    private fun setLocationStatusNormal(message: String) {
        tvLocationStatus.text = message
        defaultLocationTextColors?.let { tvLocationStatus.setTextColor(it) }
    }

    private fun setLocationStatusError(message: String) {
        tvLocationStatus.text = message
        tvLocationStatus.setTextColor(Color.parseColor("#D32F2F"))
        styleCampusBadge(getString(R.string.m2_location_unavailable_badge), BADGE_UNAVAILABLE)
    }

    private fun styleCampusBadge(text: String, color: Int) {
        tvCampusBadge.text = text
        tvCampusBadge.setTextColor(Color.WHITE)
        tvCampusBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 10f * resources.displayMetrics.density
            setColor(color)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Validation & submit
    // ---------------------------------------------------------------------------------------------

    private fun submitReport() {
        if (isSubmitting) return

        val title = etTitle.text?.toString()?.trim().orEmpty()
        val category = actvCategory.text?.toString()?.trim().orEmpty()
        val severity = actvSeverity.text?.toString()?.trim()
            .takeUnless { it.isNullOrEmpty() } ?: Constants.SEVERITY_MEDIUM
        val description = etDescription.text?.toString()?.trim().orEmpty()
        val locationName = etLocationName.text?.toString()?.trim().orEmpty()
        val latitude = capturedLatitude
        val longitude = capturedLongitude
        val hasPhoto = pendingImageBytes != null

        // Clear previous field-level errors before validating again.
        clearValidationErrors()

        val validation = ReportValidator.validate(
            title = title,
            category = category,
            severity = severity,
            description = description,
            latitude = latitude,
            longitude = longitude,
            hasPhoto = hasPhoto
        )

        if (!validation.isValid) {
            val errors = validation.errors
            errors[ReportValidator.KEY_TITLE]?.let { tilTitle.error = it }
            errors[ReportValidator.KEY_CATEGORY]?.let { tilCategory.error = it }
            errors[ReportValidator.KEY_SEVERITY]?.let { tilSeverity.error = it }
            errors[ReportValidator.KEY_DESCRIPTION]?.let { tilDescription.error = it }
            errors[ReportValidator.KEY_LOCATION]?.let { setLocationStatusError(it) }
            errors[ReportValidator.KEY_PHOTO]?.let { showPhotoError(it) }

            if (errors.isEmpty()) {
                Toast.makeText(this, R.string.m2_validation_fix_errors, Toast.LENGTH_SHORT).show()
            }
            return
        }

        // Verify a signed-in user before uploading.
        val firebaseUser = userRepository.currentFirebaseUser
        if (firebaseUser == null) {
            Toast.makeText(this, R.string.m2_error_not_signed_in, Toast.LENGTH_LONG).show()
            return
        }

        setSubmitting(true)

        lifecycleScope.launch {
            try {
                val profile = userRepository.getCurrentProfile()
                if (profile == null) {
                    setSubmitting(false)
                    progressUpload.visibility = View.GONE
                    tvSubmitStatus.visibility = View.GONE
                    Toast.makeText(
                        this@ReportFormActivity,
                        R.string.m2_error_profile_missing,
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                val now = System.currentTimeMillis()
                val report = Report(
                    id = "",
                    userId = profile.uid.ifBlank { firebaseUser.uid },
                    userName = profile.name,
                    userEmail = profile.email.ifBlank { firebaseUser.email.orEmpty() },
                    title = title,
                    category = category,
                    severity = severity,
                    description = description,
                    locationName = locationName,
                    latitude = latitude ?: 0.0,
                    longitude = longitude ?: 0.0,
                    gpsAccuracyMeters = capturedAccuracy,
                    isWithinUmCampus = capturedWithinCampus ?: false,
                    imageUrl = "",
                    imageStoragePath = "",
                    status = Constants.STATUS_PENDING,
                    timestamp = null,
                    createdAt = now,
                    updatedAt = now,
                    aiDepartment = aiDepartment,
                    aiExplanation = aiExplanation,
                    aiNeedsManualReview = aiNeedsManualReview
                )

                val saved = reportRepository.submitReport(report, pendingImageBytes) { percent ->
                    runOnUiThread {
                        val clamped = percent.coerceIn(0, 100)
                        progressUpload.progress = clamped
                        tvSubmitStatus.text = getString(R.string.m2_submit_progress, clamped)
                    }
                }

                progressUpload.visibility = View.GONE
                tvSubmitStatus.visibility = View.GONE
                Toast.makeText(
                    this@ReportFormActivity,
                    R.string.m2_submit_success,
                    Toast.LENGTH_SHORT
                ).show()

                val intent = Intent(this@ReportFormActivity, TrackingActivity::class.java)
                    .putExtra(Constants.EXTRA_REPORT_ID, saved.id)
                startActivity(intent)
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setSubmitting(false)
                progressUpload.visibility = View.GONE
                val detail = e.message?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.m2_unknown_error)
                val message = getString(R.string.m2_submit_error, detail)
                tvSubmitStatus.text = message
                tvSubmitStatus.setTextColor(Color.parseColor("#D32F2F"))
                tvSubmitStatus.visibility = View.VISIBLE
                Toast.makeText(this@ReportFormActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun clearValidationErrors() {
        tilTitle.error = null
        tilCategory.error = null
        tilSeverity.error = null
        tilLocationName.error = null
        tilDescription.error = null
        tvPhotoError.visibility = View.GONE
    }

    private fun setSubmitting(submitting: Boolean) {
        isSubmitting = submitting
        btnSubmitReport.isEnabled = !submitting
        btnSubmitReport.text = getString(
            if (submitting) R.string.m2_action_submitting else R.string.m2_action_submit
        )
        btnCapturePhoto.isEnabled = !submitting
        btnPickGallery.isEnabled = !submitting
        btnRetakePhoto.isEnabled = !submitting
        btnRefreshLocation.isEnabled = !submitting && !isFetchingLocation

        if (submitting) {
            progressUpload.progress = 0
            progressUpload.visibility = View.VISIBLE
            tvSubmitStatus.text = getString(R.string.m2_submit_preparing)
            defaultSubmitTextColors?.let { tvSubmitStatus.setTextColor(it) }
            tvSubmitStatus.visibility = View.VISIBLE
        }
    }

    private companion object {
        const val BADGE_INSIDE = 0xFF2E7D32.toInt()
        const val BADGE_OUTSIDE = 0xFFF57C00.toInt()
        const val BADGE_UNAVAILABLE = 0xFF757575.toInt()

        const val PENDING_PHOTO_FILE_NAME = "m2_pending_photo.jpg"
        const val KEY_PHOTO_PATH = "m2_photo_path"
        const val KEY_IS_PREVIEWING = "m2_is_previewing"
        const val KEY_HAS_LOCATION = "m2_has_location"
        const val KEY_LATITUDE = "m2_latitude"
        const val KEY_LONGITUDE = "m2_longitude"
        const val KEY_ACCURACY = "m2_accuracy"
        const val KEY_WITHIN_CAMPUS = "m2_within_campus"
        const val KEY_LOCATION_STATUS = "m2_location_status"
        const val KEY_AI_DEPARTMENT = "m2_ai_department"
        const val KEY_AI_EXPLANATION = "m2_ai_explanation"
        const val KEY_AI_MANUAL_REVIEW = "m2_ai_manual_review"
    }
}
