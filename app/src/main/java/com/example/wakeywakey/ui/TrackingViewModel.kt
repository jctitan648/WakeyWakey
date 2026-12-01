package com.example.wakeywakey.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wakeywakey.repository.TrackingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

class TrackingViewModel : ViewModel() {

    private val _currentLocation = MutableStateFlow<LocationCoordinates?>(null)
    val currentLocation: StateFlow<LocationCoordinates?> = _currentLocation.asStateFlow()

    private val _selectedLocation = MutableStateFlow<LocationCoordinates?>(null)
    val selectedLocation: StateFlow<LocationCoordinates?> = _selectedLocation.asStateFlow()

    private val _lockedTargetLocation = MutableStateFlow<LocationCoordinates?>(null)
    val lockedTargetLocation: StateFlow<LocationCoordinates?> = _lockedTargetLocation.asStateFlow()

    private val _isTrackingActive = MutableStateFlow(false)
    val isTrackingActive: StateFlow<Boolean> = _isTrackingActive.asStateFlow()

    private val _isAlarmRinging = MutableStateFlow(false)
    val isAlarmRinging: StateFlow<Boolean> = _isAlarmRinging.asStateFlow()

    private val _isRouteShowing = MutableStateFlow(false)
    val isRouteShowing: StateFlow<Boolean> = _isRouteShowing.asStateFlow()

    private val _currentRoutePoints = MutableStateFlow<List<GeoPoint>>(emptyList())
    val currentRoutePoints: StateFlow<List<GeoPoint>> = _currentRoutePoints.asStateFlow()

    private val _favoritesList = MutableStateFlow<List<FavoriteLocation>>(emptyList())
    val favoritesList: StateFlow<List<FavoriteLocation>> = _favoritesList.asStateFlow()

    private val _isShowAllFavoritesOnMap = MutableStateFlow(false)
    val isShowAllFavoritesOnMap: StateFlow<Boolean> = _isShowAllFavoritesOnMap.asStateFlow()

    init {
        viewModelScope.launch {
            TrackingRepository.currentLocation.collect { repoLoc ->
                if (repoLoc != null) {
                    _currentLocation.value = repoLoc
                }
            }
        }
        viewModelScope.launch {
            TrackingRepository.isTrackingActive.collect { active ->
                _isTrackingActive.value = active
            }
        }
        viewModelScope.launch {
            TrackingRepository.lockedTargetLocation.collect { target ->
                if (target != null) {
                    _lockedTargetLocation.value = target
                    if (_selectedLocation.value == null) {
                        _selectedLocation.value = target
                    }
                }
            }
        }
    }

    fun syncStateWithContext(context: Context) {
        TrackingRepository.restoreStateFromPrefs(context)
    }

    fun updateCurrentLocation(coords: LocationCoordinates?) {
        _currentLocation.value = coords
        if (coords != null) {
            TrackingRepository.updateCurrentLocation(coords)
        }
    }

    fun updateSelectedLocation(coords: LocationCoordinates?) {
        _selectedLocation.value = coords
    }

    fun startTracking(context: Context, target: LocationCoordinates?) {
        val effectiveTarget = target ?: _selectedLocation.value
        _selectedLocation.value = effectiveTarget
        _lockedTargetLocation.value = effectiveTarget
        _isTrackingActive.value = true
        if (effectiveTarget != null) {
            TrackingRepository.setTrackingActive(context, true, effectiveTarget)
        }
    }

    fun stopTracking(context: Context) {
        _isTrackingActive.value = false
        _isAlarmRinging.value = false
        _lockedTargetLocation.value = null
        TrackingRepository.setTrackingActive(context, false)
    }

    fun setAlarmRinging(ringing: Boolean) {
        _isAlarmRinging.value = ringing
    }

    fun setRouteShowing(showing: Boolean) {
        _isRouteShowing.value = showing
    }

    fun updateRoutePoints(points: List<GeoPoint>) {
        _currentRoutePoints.value = points
    }

    fun updateFavoritesList(list: List<FavoriteLocation>) {
        _favoritesList.value = list
    }

    fun setShowAllFavoritesOnMap(show: Boolean) {
        _isShowAllFavoritesOnMap.value = show
    }
}