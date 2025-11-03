package com.tracktrails.service

import android.content.Context
import android.location.Location
import android.util.Log
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class LocationTracker(private val context: Context) {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation

    private var locationCallback: LocationCallback? = null
    private var isTracking = false

    private var onLocationUpdate: ((Double, Double) -> Unit)? = null

    fun setOnLocationUpdate(callback: (Double, Double) -> Unit) {
        this.onLocationUpdate = callback
    }

    private fun createLocationCallback(): LocationCallback {
        return object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                super.onLocationResult(locationResult)
                locationResult.lastLocation?.let { location ->
                    _currentLocation.value = location
                    onLocationUpdate?.invoke(location.latitude, location.longitude)
                    Log.d(
                        "LocationTracker",
                        "New location: ${location.latitude}, ${location.longitude}"
                    )
                }
            }
        }
    }

    fun startLocationTracking() {
        if (isTracking) return

        // ✅ INTERVALOS OPTIMIZADOS para batería
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY, // ✅ Menos consumo de batería
            10000L // 10 seconds interval (más largo para ahorrar batería)
        ).apply {
            setMinUpdateIntervalMillis(5000L) // 5 seconds minimum
            setWaitForAccurateLocation(true)
            setMinUpdateDistanceMeters(10.0f) // ✅ Solo actualizar si se movió 10m
        }.build()

        locationCallback = createLocationCallback()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                null
            )
            isTracking = true
            Log.d("LocationTracker", "Location tracking started - OPTIMIZED")
        } catch (e: SecurityException) {
            Log.e("LocationTracker", "Location permission denied", e)
        }
    }

    fun stopLocationTracking() {
        locationCallback?.let { callback ->
            fusedLocationClient.removeLocationUpdates(callback)
        }
        locationCallback = null
        isTracking = false
        _currentLocation.value = null
        Log.d("LocationTracker", "Location tracking stopped")
    }

    fun isTracking(): Boolean = isTracking
}