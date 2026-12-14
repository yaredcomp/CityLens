package com.example.data.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.domain.model.LatLngPoint
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides device coordinates via Google Play Services FusedLocationProviderClient
 * when location permission is granted.
 */
@Singleton
class LocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val fusedClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(): LatLngPoint? {
        if (!hasLocationPermission()) return null
        return try {
            val cts = CancellationTokenSource()
            val fresh = withTimeoutOrNull(8_000L) {
                fusedClient.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    cts.token
                ).await()
            }
            if (fresh != null) {
                return LatLngPoint(fresh.latitude, fresh.longitude)
            }
            val last = withTimeoutOrNull(3_000L) {
                fusedClient.lastLocation.await()
            }
            last?.let { LatLngPoint(it.latitude, it.longitude) }
        } catch (e: Exception) {
            Timber.w(e, "Failed to retrieve device coordinates")
            null
        }
    }
}
