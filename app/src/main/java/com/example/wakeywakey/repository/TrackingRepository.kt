package com.example.wakeywakey.repository

import android.content.Context
import com.example.wakeywakey.ui.LocationCoordinates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TrackingRepository {
    private val _currentLocation = MutableStateFlow<LocationCoordinates?>(null)
    val currentLocation: StateFlow<LocationCoordinates?> = _currentLocation.asStateFlow()

    private val _distanceToTargetMeters = MutableStateFlow<Float?>(null)
    val distanceToTargetMeters: StateFlow<Float?> = _distanceToTargetMeters.asStateFlow()

    private val _lockedTargetLocation = MutableStateFlow<LocationCoordinates?>(null)
    val lockedTargetLocation: StateFlow<LocationCoordinates?> = _lockedTargetLocation.asStateFlow()

    private val _isTrackingActive = MutableStateFlow(false)
    val isTrackingActive: StateFlow<Boolean> = _isTrackingActive.asStateFlow()

    private val _currentSpeedKmh = MutableStateFlow(0f)
    val currentSpeedKmh: StateFlow<Float> = _currentSpeedKmh.asStateFlow()

    fun updateCurrentLocation(location: LocationCoordinates) {
        _currentLocation.value = location
        _currentSpeedKmh.value = location.speedKmh
    }

    fun updateDistanceToTarget(distance: Float) {
        _distanceToTargetMeters.value = distance
    }

    fun setTrackingActive(context: Context, active: Boolean, target: LocationCoordinates? = null) {
        _isTrackingActive.value = active
        _lockedTargetLocation.value = target
        val prefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
        if (active && target != null) {
            prefs.edit()
                .putBoolean("is_tracking_active", true)
                .putString("target_lat_str", target.latitude.toString())
                .putString("target_lng_str", target.longitude.toString())
                .apply()
        } else {
            prefs.edit()
                .putBoolean("is_tracking_active", false)
                .remove("target_lat_str")
                .remove("target_lng_str")
                .apply()
        }
    }

    fun restoreStateFromPrefs(context: Context) {
        val prefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
        val active = prefs.getBoolean("is_tracking_active", false)
        if (active) {
            val latStr = prefs.getString("target_lat_str", "0.0") ?: "0.0"
            val lngStr = prefs.getString("target_lng_str", "0.0") ?: "0.0"
            val lat = latStr.toDoubleOrNull() ?: 0.0
            val lng = lngStr.toDoubleOrNull() ?: 0.0
            if (lat != 0.0 || lng != 0.0) {
                _isTrackingActive.value = true
                _lockedTargetLocation.value = LocationCoordinates(lat, lng)
            }
        }
    }
}