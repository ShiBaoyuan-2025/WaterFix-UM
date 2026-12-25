package com.um.waterfix.m2_report

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val isWithinUmCampus: Boolean,
    val distanceFromCenterMeters: Double
)

class LocationHelper(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    fun isLocationEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(timeoutMs: Long = 10_000L): CapturedLocation {
        if (!hasLocationPermission()) {
            throw SecurityException("Location permission is not granted.")
        }

        val client = LocationServices.getFusedLocationProviderClient(context)
        val cancellationTokenSource = CancellationTokenSource()

        val location: Location? = try {
            val freshLocation = withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine<Location?> { continuation ->
                    client.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        cancellationTokenSource.token
                    )
                        .addOnSuccessListener { result ->
                            if (continuation.isActive) {
                                continuation.resume(result)
                            }
                        }
                        .addOnFailureListener { error ->
                            if (continuation.isActive) {
                                continuation.resumeWithException(error)
                            }
                        }
                    continuation.invokeOnCancellation {
                        cancellationTokenSource.cancel()
                    }
                }
            }
            freshLocation ?: client.lastLocation.await()
        } finally {
            cancellationTokenSource.cancel()
        }

        if (location == null) {
            throw IllegalStateException("Unable to determine current location.")
        }

        val latitude = location.latitude
        val longitude = location.longitude
        return CapturedLocation(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            isWithinUmCampus = UmCampusBounds.isWithinCampus(latitude, longitude),
            distanceFromCenterMeters = UmCampusBounds.distanceFromCampusCenterMeters(latitude, longitude)
        )
    }
}
