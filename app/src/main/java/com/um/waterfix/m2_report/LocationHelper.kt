package com.um.waterfix.m2_report

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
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

        // Prefer the fused provider (better accuracy/battery on devices with Google Play
        // services). Fall back to the platform LocationManager when Play services is absent
        // (e.g. AOSP emulators) or the fused request fails.
        val location = tryGetFusedLocation(timeoutMs) ?: tryGetPlatformLocation(timeoutMs)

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

    @SuppressLint("MissingPermission")
    private suspend fun tryGetFusedLocation(timeoutMs: Long): Location? {
        val client = try {
            LocationServices.getFusedLocationProviderClient(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        val cancellationTokenSource = CancellationTokenSource()
        return try {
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            cancellationTokenSource.cancel()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryGetPlatformLocation(timeoutMs: Long): Location? {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { provider ->
                runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
            }
        if (providers.isEmpty()) return null

        val lastKnown = providers
            .mapNotNull { provider ->
                runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            }
            .maxByOrNull { it.time }

        var activeListener: LocationListener? = null
        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (continuation.isActive) {
                            continuation.resume(location)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                activeListener = listener
                providers.forEach { provider ->
                    runCatching {
                        locationManager.requestLocationUpdates(
                            provider,
                            0L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                    }
                }
                continuation.invokeOnCancellation {
                    runCatching { locationManager.removeUpdates(listener) }
                }
            }
        }
        activeListener?.let { listener ->
            runCatching { locationManager.removeUpdates(listener) }
        }
        return fresh ?: lastKnown
    }
}
