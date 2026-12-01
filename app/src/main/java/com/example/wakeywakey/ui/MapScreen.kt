package com.example.wakeywakey.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wakeywakey.R
import com.example.wakeywakey.service.AlarmPlayer
import com.example.wakeywakey.service.TrackingForegroundService
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.infowindow.InfoWindow
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs

data class LocationCoordinates(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Float = 0f,
)

data class ValhallaRouteResult(
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val hasToll: Boolean = false,
    val instructions: List<String> = emptyList(),
)

data class SearchResultItem(
    val name: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val iconType: String = "place",
) {
    companion object {
        fun loadRecentSearches(context: Context): List<SearchResultItem> {
            val prefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
            val jsonStr = prefs.getString("recent_searches_json", "") ?: ""
            if (jsonStr.isBlank()) return emptyList()
            return try {
                val array = JSONArray(jsonStr)
                val list = mutableListOf<SearchResultItem>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(
                        SearchResultItem(
                            name = obj.getString("name"),
                            subtitle = obj.optString("subtitle", ""),
                            latitude = obj.getDouble("latitude"),
                            longitude = obj.getDouble("longitude"),
                            iconType = obj.optString("iconType", "place")
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun saveRecentSearches(context: Context, searches: List<SearchResultItem>) {
            val prefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
            val array = JSONArray()
            searches.take(10).forEach { item ->
                val obj = JSONObject().apply {
                    put("name", item.name)
                    put("subtitle", item.subtitle)
                    put("latitude", item.latitude)
                    put("longitude", item.longitude)
                    put("iconType", item.iconType)
                }
                array.put(obj)
            }
            prefs.edit().putString("recent_searches_json", array.toString()).apply()
        }
    }
}

sealed class SearchApiResult {
    data class Success(val items: List<SearchResultItem>) : SearchApiResult()
    data class NetworkError(val message: String) : SearchApiResult()
}

// Explicit HTTPS Tile Source for OpenStreetMap (https://tile.openstreetmap.org/{z}/{x}/{y}.png)
private val OSM_HTTPS_TILE_SOURCE = XYTileSource(
    "OpenStreetMapHTTPS",
    0,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors"
)

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: TrackingViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val sharedPrefs = remember(context) {
        context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
    }

    // Synchronously configure OsmDroid user agent before MapView instantiation
    remember(context) {
        val osmdroidPrefs = context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        Configuration.getInstance().load(context, osmdroidPrefs)
        Configuration.getInstance().userAgentValue = "WakeyWakeyApp/1.0 (Android Mobile App; com.example.wakeywakey)"
        true
    }

    var hasLocationPermission by remember {
        mutableStateOf(checkLocationPermission(context))
    }

    // Central state collected from TrackingViewModel
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val selectedLocation by viewModel.selectedLocation.collectAsStateWithLifecycle()
    val lockedTargetLocation by viewModel.lockedTargetLocation.collectAsStateWithLifecycle()
    val isTrackingActive by viewModel.isTrackingActive.collectAsStateWithLifecycle()
    val isAlarmRinging by viewModel.isAlarmRinging.collectAsStateWithLifecycle()
    val isRouteShowing by viewModel.isRouteShowing.collectAsStateWithLifecycle()
    val currentRoutePoints by viewModel.currentRoutePoints.collectAsStateWithLifecycle()
    val favoritesList by viewModel.favoritesList.collectAsStateWithLifecycle()
    val isShowAllFavoritesOnMap by viewModel.isShowAllFavoritesOnMap.collectAsStateWithLifecycle()

    var isLoadingLocation by remember { mutableStateOf(false) }
    var isLoadingRoute by remember { mutableStateOf(false) }
    var isCheckingRoadDistance by remember { mutableStateOf(false) }
    var distanceToNearestRoad by remember { mutableStateOf<Double?>(null) }
    var routeDetailsInfo by remember { mutableStateOf<ValhallaRouteResult?>(null) }
    var locationErrorMessage by remember { mutableStateOf<String?>(null) }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }

    // Landmark Search State
    var isSearchDialogShown by remember { mutableStateOf(false) }
    var searchQueryText by remember { mutableStateOf("") }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var searchErrorMessage by remember { mutableStateOf<String?>(null) }
    var searchResultsList by remember { mutableStateOf<List<SearchResultItem>>(emptyList()) }
    var recentSearchesList by remember { mutableStateOf<List<SearchResultItem>>(emptyList()) }

    // Bookmark / Save Favorite Dialog State
    var isSavingFavoriteDialogShown by remember { mutableStateOf(false) }
    var bookmarkTitleText by remember { mutableStateOf("") }

    // Sync saved favorites and recent searches on init
    LaunchedEffect(Unit) {
        viewModel.updateFavoritesList(FavoriteLocation.loadFromPrefs(context))
        recentSearchesList = SearchResultItem.loadRecentSearches(context)
    }

    // Live Photon Landmark Search Debounce with explicit network error handling
    LaunchedEffect(searchQueryText) {
        if (searchQueryText.isBlank()) {
            searchResultsList = emptyList()
            searchErrorMessage = null
            isSearchingOnline = false
        } else {
            isSearchingOnline = true
            searchErrorMessage = null
            delay(400) // 400ms debounce
            when (val res = fetchPhotonSearchResults(searchQueryText, currentLocation)) {
                is SearchApiResult.Success -> {
                    searchResultsList = res.items
                    searchErrorMessage = null
                }
                is SearchApiResult.NetworkError -> {
                    searchResultsList = emptyList()
                    searchErrorMessage = res.message
                }
            }
            isSearchingOnline = false
        }
    }

    // Continuous Active GPS Location Updates
    var lastFixTime by remember { mutableStateOf(0L) }
    var previousLoc by remember { mutableStateOf<LocationCoordinates?>(null) }

    DisposableEffect(hasLocationPermission) {
        if (!hasLocationPermission) return@DisposableEffect onDispose {}

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000)
            .setMinUpdateIntervalMillis(3000)
            .setMaxUpdateDelayMillis(6000)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val nowTime = System.currentTimeMillis()

                val speedKmh = if (loc.hasSpeed() && loc.speed > 0f) {
                    loc.speed * 3.6f
                } else {
                    val prev = previousLoc
                    if (prev != null && lastFixTime > 0) {
                        val dt = (nowTime - lastFixTime) / 1000.0f
                        if (dt > 0.5f) {
                            val currentCoord = LocationCoordinates(loc.latitude, loc.longitude)
                            val dist = calculateDistanceInMeters(prev, currentCoord).toFloat()
                            (dist / dt) * 3.6f
                        } else 0f
                    } else 0f
                }

                lastFixTime = nowTime
                val coords = LocationCoordinates(loc.latitude, loc.longitude, speedKmh)
                previousLoc = coords
                viewModel.updateCurrentLocation(coords)
                isLoadingLocation = false
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, callback, Looper.getMainLooper())
        } catch (_: Exception) {
        }

        onDispose {
            try {
                fusedLocationClient.removeLocationUpdates(callback)
            } catch (_: Exception) {
            }
        }
    }

    // Read preferences for threshold & privacy
    val alertThresholdMeters = sharedPrefs.getFloat("alert_threshold_meters", 200f)
    var isHideCoordinates by remember {
        mutableStateOf(sharedPrefs.getBoolean("hide_coordinates_enabled", false))
    }

    // Currently inspected target (selected location or locked tracking location)
    val displayedTarget = selectedLocation ?: lockedTargetLocation

    // Check if displayedTarget is currently bookmarked in favorites
    val isDisplayedTargetBookmarked = remember(displayedTarget, favoritesList) {
        if (displayedTarget == null) false
        else favoritesList.any {
            abs(it.latitude - displayedTarget.latitude) < 0.0001 &&
                    abs(it.longitude - displayedTarget.longitude) < 0.0001
        }
    }

    // Distance in meters between current location and displayed target
    val distanceToUserMeters = remember(currentLocation, displayedTarget) {
        if (currentLocation != null && displayedTarget != null) {
            calculateDistanceInMeters(currentLocation!!, displayedTarget)
        } else {
            null
        }
    }

    // Road route button is visible ONLY IF the selected location is at most 50 meters from a reachable road
    val isRouteButtonVisible = remember(distanceToNearestRoad) {
        distanceToNearestRoad != null && distanceToNearestRoad!! <= 50.0
    }

    // Sync tracking state from preferences on launch
    LaunchedEffect(Unit) {
        viewModel.syncStateWithContext(context)
    }

    fun stopAlarm() {
        AlarmPlayer.stopAlarm(context)
        viewModel.stopTracking(context)
        TrackingForegroundService.stopService(context)
    }

    fun triggerArrivalAlarm() {
        if (isAlarmRinging) return
        viewModel.setAlarmRinging(true)
        AlarmPlayer.startAlarm(context)
    }

    fun startTracking() {
        val target = selectedLocation ?: return
        viewModel.startTracking(context, target)
        TrackingForegroundService.startService(context, target.latitude, target.longitude)
    }

    fun selectSearchTarget(item: SearchResultItem) {
        val target = LocationCoordinates(item.latitude, item.longitude)
        viewModel.updateSelectedLocation(target)
        if (isRouteShowing) {
            viewModel.updateRoutePoints(emptyList())
            viewModel.setRouteShowing(false)
            routeDetailsInfo = null
        }

        // Save to recent searches
        val updatedRecent = (listOf(item) + recentSearchesList.filterNot { it.name == item.name }).take(10)
        recentSearchesList = updatedRecent
        SearchResultItem.saveRecentSearches(context, updatedRecent)

        // Animate map view to selected landmark
        mapViewInstance?.let { mapView ->
            mapView.controller.animateTo(GeoPoint(item.latitude, item.longitude))
        }

        isSearchDialogShown = false
        searchQueryText = ""
    }

    fun toggleFavoriteBookmark() {
        val target = displayedTarget ?: return
        if (isDisplayedTargetBookmarked) {
            val updated = favoritesList.filterNot {
                abs(it.latitude - target.latitude) < 0.0001 &&
                        abs(it.longitude - target.longitude) < 0.0001
            }
            FavoriteLocation.saveToPrefs(context, updated)
            viewModel.updateFavoritesList(updated)
        } else {
            bookmarkTitleText = "Saved Location"
            isSavingFavoriteDialogShown = true
        }
    }

    fun confirmSaveFavorite() {
        val target = displayedTarget ?: return
        if (bookmarkTitleText.isNotBlank()) {
            val newFav = FavoriteLocation(
                title = bookmarkTitleText.trim(),
                latitude = target.latitude,
                longitude = target.longitude
            )
            val updated = favoritesList + newFav
            FavoriteLocation.saveToPrefs(context, updated)
            viewModel.updateFavoritesList(updated)
            isSavingFavoriteDialogShown = false
        }
    }

    // Check road reachability using Valhalla locate service whenever displayedTarget changes
    LaunchedEffect(displayedTarget) {
        val target = displayedTarget
        if (target != null) {
            isCheckingRoadDistance = true
            distanceToNearestRoad = fetchValhallaNearestRoad(target)
            isCheckingRoadDistance = false
        } else {
            distanceToNearestRoad = null
            isCheckingRoadDistance = false
            routeDetailsInfo = null
        }
    }

    // Check distance to target whenever currentLocation updates during active tracking
    LaunchedEffect(isTrackingActive, lockedTargetLocation, currentLocation) {
        val target = lockedTargetLocation
        val current = currentLocation
        if (isTrackingActive && target != null && current != null) {
            val dist = calculateDistanceInMeters(current, target)
            if (dist <= alertThresholdMeters) {
                triggerArrivalAlarm()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
                (permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasLocationPermission = granted
        if (granted) {
            fetchCurrentLocation(
                context = context,
                onLocationFetched = { coords ->
                    viewModel.updateCurrentLocation(coords)
                    isLoadingLocation = false
                },
                onError = { error ->
                    locationErrorMessage = error
                    isLoadingLocation = false
                }
            )
        }
    }

    fun updateLocation() {
        if (!hasLocationPermission) return
        isLoadingLocation = true
        locationErrorMessage = null
        fetchCurrentLocation(
            context = context,
            onLocationFetched = { coords ->
                viewModel.updateCurrentLocation(coords)
                isLoadingLocation = false
                mapViewInstance?.let { mapView ->
                    val geoPoint = GeoPoint(coords.latitude, coords.longitude)
                    mapView.controller.animateTo(geoPoint)
                }
            },
            onError = { error ->
                locationErrorMessage = error
                isLoadingLocation = false
            }
        )
    }

    fun toggleRoute() {
        if (isRouteShowing) {
            viewModel.updateRoutePoints(emptyList())
            viewModel.setRouteShowing(false)
            routeDetailsInfo = null
            mapViewInstance?.overlays?.removeAll { it is Polyline }
            mapViewInstance?.invalidate()
            return
        }

        val start = currentLocation ?: return
        val end = displayedTarget ?: return
        val mapView = mapViewInstance ?: return

        isLoadingRoute = true
        coroutineScope.launch {
            val routeResult = fetchValhallaRouteWithDetails(start, end)
            routeDetailsInfo = routeResult
            viewModel.updateRoutePoints(routeResult.points)
            isLoadingRoute = false
            viewModel.setRouteShowing(routeResult.points.isNotEmpty())

            // Update Map Overlays with Polyline
            mapView.overlays.removeAll { it is Polyline }
            if (routeResult.points.isNotEmpty()) {
                val polyline = Polyline(mapView).apply {
                    setPoints(routeResult.points)
                    outlinePaint.color = android.graphics.Color.parseColor("#1E88E5")
                    outlinePaint.strokeWidth = 12f
                }
                mapView.overlays.add(polyline)

                // Zoom to fit both points
                val boundingBox = BoundingBox.fromGeoPoints(routeResult.points)
                mapView.zoomToBoundingBox(boundingBox, true, 120)
                mapView.invalidate()
            }
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            updateLocation()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    )
                }
            }
        }
    }

    // OsmDroid Lifecycle observer
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewInstance?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewInstance?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Landmark & Mall Search Dialog
    if (isSearchDialogShown) {
        Dialog(onDismissRequest = { isSearchDialogShown = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(540.dp),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Search Bar Header Input
                    OutlinedTextField(
                        value = searchQueryText,
                        onValueChange = { searchQueryText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search mall, landmark, station...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                        },
                        trailingIcon = {
                            if (searchQueryText.isNotEmpty()) {
                                IconButton(onClick = { searchQueryText = "" }) {
                                    Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )

                    // Results List or Smart Suggestions (Favorites & Recent Searches)
                    Box(modifier = Modifier.weight(1f)) {
                        if (isSearchingOnline) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Searching landmarks...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (searchErrorMessage != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SignalWifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = searchErrorMessage!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = {
                                        val curText = searchQueryText
                                        searchQueryText = ""
                                        searchQueryText = curText
                                    }
                                ) {
                                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry Search")
                                }
                            }
                        } else if (searchQueryText.isNotBlank()) {
                            if (searchResultsList.isEmpty()) {
                                Text(
                                    text = "No matching landmarks or malls found for \"$searchQueryText\". Try adding city name (e.g. \"SM Bacoor\").",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(searchResultsList) { item ->
                                        SearchResultRow(item = item, onClick = { selectSearchTarget(item) })
                                    }
                                }
                            }
                        } else {
                            // Smart Suggestions when query is blank (Saved Favorites & Recent Searches)
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // 1. Saved Favorites & Common Destinations
                                if (favoritesList.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "⭐ Saved Favorites & Common Destinations",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                        )
                                    }
                                    items(favoritesList) { fav ->
                                        SearchResultRow(
                                            item = SearchResultItem(fav.title, "Saved Favorite Destination", fav.latitude, fav.longitude, "star"),
                                            onClick = {
                                                selectSearchTarget(SearchResultItem(fav.title, "Saved Favorite Destination", fav.latitude, fav.longitude, "star"))
                                            }
                                        )
                                    }
                                }

                                // 2. Recent Searches
                                if (recentSearchesList.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "🕒 Recent Searches",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                        )
                                    }
                                    items(recentSearchesList) { recent ->
                                        SearchResultRow(
                                            item = recent,
                                            onClick = { selectSearchTarget(recent) }
                                        )
                                    }
                                }

                                if (favoritesList.isEmpty() && recentSearchesList.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Type a landmark name (e.g. \"SM Bacoor\", \"Robinsons Imus\", \"Manila Bay\") to search.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dialog Close Action
                    TextButton(
                        onClick = { isSearchDialogShown = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }

    // Bookmark / Save Favorite Dialog
    if (isSavingFavoriteDialogShown) {
        AlertDialog(
            onDismissRequest = { isSavingFavoriteDialogShown = false },
            title = {
                Text("Save to Favorites", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = "Enter a name for this location to save it in your Common Destinations list.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = bookmarkTitleText,
                        onValueChange = { bookmarkTitleText = it },
                        label = { Text("Destination Name (e.g. Home, Work)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { confirmSaveFavorite() }) {
                    Text("Bookmark Location")
                }
            },
            dismissButton = {
                TextButton(onClick = { isSavingFavoriteDialogShown = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Arrival Alarm Triggered Dialog
    if (isAlarmRinging) {
        AlertDialog(
            onDismissRequest = { stopAlarm() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ARRIVED AT DESTINATION!",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Text(
                    text = "You are within ${alertThresholdMeters.toInt()}m of your target location! Wake up and get ready to hop off.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { stopAlarm() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.Directions, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("STOP ALARM", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!hasLocationPermission) {
            LocationPermissionRequestCard(
                onRequestPermission = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            )
        } else {
            // OpenStreetMap View
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(OSM_HTTPS_TILE_SOURCE)
                        setMultiTouchControls(true)
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.ALWAYS)
                        controller.setZoom(16.0)

                        // Map Tap Receiver to select a destination
                        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                InfoWindow.closeAllInfoWindowsOn(this@apply)
                                viewModel.updateSelectedLocation(LocationCoordinates(p.latitude, p.longitude))
                                if (isRouteShowing) {
                                    viewModel.updateRoutePoints(emptyList())
                                    viewModel.setRouteShowing(false)
                                    routeDetailsInfo = null
                                }
                                return true
                            }

                            override fun longPressHelper(p: GeoPoint): Boolean = false
                        })
                        overlays.add(0, eventsOverlay)

                        mapViewInstance = this
                    }
                },
                update = { mapView ->
                    // Close lingering info windows & clear previous markers
                    InfoWindow.closeAllInfoWindowsOn(mapView)
                    mapView.overlays.removeAll { it is Marker }

                    // 1. Current Location Marker
                    currentLocation?.let { coords ->
                        val currentGeo = GeoPoint(coords.latitude, coords.longitude)
                        val currentMarker = Marker(mapView).apply {
                            position = currentGeo
                            title = "My Current Location"
                            snippet = if (isHideCoordinates) "Position Protected (Coordinates Hidden)"
                            else "Lat: ${String.format(Locale.getDefault(), "%.4f", coords.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.4f", coords.longitude)}"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            icon = ContextCompat.getDrawable(context, R.drawable.ic_current_location_pin)
                        }
                        mapView.overlays.add(currentMarker)
                    }

                    // 2. All Saved Favorites Markers (Orange Pins)
                    if (isShowAllFavoritesOnMap) {
                        favoritesList.forEach { fav ->
                            val favGeo = GeoPoint(fav.latitude, fav.longitude)
                            val favMarker = Marker(mapView).apply {
                                position = favGeo
                                title = "⭐ ${fav.title}"
                                snippet = if (isHideCoordinates) "Position Protected (Coordinates Hidden)"
                                else "Lat: ${String.format(Locale.getDefault(), "%.4f", fav.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.4f", fav.longitude)}"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                icon = ContextCompat.getDrawable(context, R.drawable.ic_favorite_location_pin)
                                setOnMarkerClickListener { _, _ ->
                                    viewModel.updateSelectedLocation(LocationCoordinates(fav.latitude, fav.longitude))
                                    true
                                }
                            }
                            mapView.overlays.add(favMarker)
                        }
                    }

                    // 3. Locked Active Tracked Target Marker
                    if (isTrackingActive && lockedTargetLocation != null) {
                        val lockedGeo = GeoPoint(lockedTargetLocation!!.latitude, lockedTargetLocation!!.longitude)
                        val lockedMarker = Marker(mapView).apply {
                            position = lockedGeo
                            title = "Active Tracked Destination"
                            snippet = if (isHideCoordinates) "Position Protected (Coordinates Hidden)"
                            else "Lat: ${String.format(Locale.getDefault(), "%.4f", lockedTargetLocation!!.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.4f", lockedTargetLocation!!.longitude)}"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            icon = ContextCompat.getDrawable(context, R.drawable.ic_target_location_pin)
                        }
                        mapView.overlays.add(lockedMarker)
                    }

                    // 4. Currently Selected Destination Marker
                    if (selectedLocation != null && selectedLocation != lockedTargetLocation) {
                        val targetGeo = GeoPoint(selectedLocation!!.latitude, selectedLocation!!.longitude)
                        val targetMarker = Marker(mapView).apply {
                            position = targetGeo
                            title = "Selected Location"
                            snippet = if (isHideCoordinates) "Position Protected (Coordinates Hidden)"
                            else "Lat: ${String.format(Locale.getDefault(), "%.4f", selectedLocation!!.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.4f", selectedLocation!!.longitude)}"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            icon = ContextCompat.getDrawable(context, R.drawable.ic_target_location_pin)
                        }
                        mapView.overlays.add(targetMarker)
                    }

                    // Update Route Polyline if present
                    mapView.overlays.removeAll { it is Polyline }
                    if (isRouteShowing && currentRoutePoints.isNotEmpty()) {
                        val polyline = Polyline(mapView).apply {
                            setPoints(currentRoutePoints)
                            outlinePaint.color = android.graphics.Color.parseColor("#1E88E5")
                            outlinePaint.strokeWidth = 12f
                        }
                        mapView.overlays.add(polyline)
                    }

                    mapView.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Single Integrated Status Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header Row: Status Title + Search Icon + Active Badge + Refresh
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Location & Alarm Tracker",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { isSearchDialogShown = true }) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search Landmark",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isTrackingActive) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.padding(end = 4.dp)
                                ) {
                                    Text(
                                        text = "TRACKING ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            IconButton(onClick = { updateLocation() }) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Location"
                                )
                            }
                        }
                    }

                    // Section 1: Current Location Info
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "My Current Position",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )

                            IconButton(
                                onClick = {
                                    val newHiddenState = !isHideCoordinates
                                    isHideCoordinates = newHiddenState
                                    sharedPrefs.edit().putBoolean("hide_coordinates_enabled", newHiddenState).apply()
                                },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = if (isHideCoordinates) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isHideCoordinates) "Show Coordinates" else "Hide Coordinates",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        if (isLoadingLocation) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Fetching location...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (currentLocation != null) {
                            val loc = currentLocation!!
                            Text(
                                text = if (isHideCoordinates) "Lat: •••••, Lng: •••••"
                                else "Lat: ${String.format(Locale.getDefault(), "%.5f", loc.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.5f", loc.longitude)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )

                            if (isTrackingActive) {
                                val speedDisplay = if (loc.speedKmh >= 1.0f) {
                                    "⚡ Speed: ${String.format(Locale.getDefault(), "%.1f", loc.speedKmh)} km/h"
                                } else {
                                    "⚡ Speed: 0 km/h (Stationary)"
                                }
                                Text(
                                    text = speedDisplay,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } else if (locationErrorMessage != null) {
                            Text(
                                text = locationErrorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Section 2: Selected Target Location Info
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val matchingFavorite = remember(displayedTarget, favoritesList) {
                                        if (displayedTarget == null) null
                                        else favoritesList.firstOrNull {
                                            abs(it.latitude - displayedTarget.latitude) < 0.0001 &&
                                                    abs(it.longitude - displayedTarget.longitude) < 0.0001
                                        }
                                    }

                                    val headerTitle = when {
                                        isTrackingActive && selectedLocation == lockedTargetLocation -> {
                                            if (matchingFavorite != null) "Active Tracked: ${matchingFavorite.title}" else "Active Tracked Destination"
                                        }
                                        matchingFavorite != null -> "Selected: ${matchingFavorite.title}"
                                        else -> "Selected Location"
                                    }

                                    Icon(
                                        imageVector = Icons.Default.Place,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = headerTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (displayedTarget != null) {
                                        // Bookmark / Save Favorite Button
                                        IconButton(
                                            onClick = { toggleFavoriteBookmark() },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isDisplayedTargetBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = "Save Favorite",
                                                tint = if (isDisplayedTargetBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (displayedTarget != null && distanceToUserMeters != null) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = {
                                                if (selectedLocation != null) {
                                                    viewModel.updateSelectedLocation(null)
                                                } else {
                                                    stopAlarm()
                                                }
                                                viewModel.updateRoutePoints(emptyList())
                                                viewModel.setRouteShowing(false)
                                                routeDetailsInfo = null
                                            },
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Cancel,
                                                contentDescription = "Clear Target",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            if (displayedTarget != null) {
                                val target = displayedTarget
                                Text(
                                    text = if (isHideCoordinates) "Lat: •••••, Lng: •••••"
                                    else "Lat: ${String.format(Locale.getDefault(), "%.5f", target.latitude)}, Lng: ${String.format(Locale.getDefault(), "%.5f", target.longitude)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (distanceToUserMeters != null) {
                                    Text(
                                        text = "Distance to target: ${String.format(Locale.getDefault(), "%.1f", distanceToUserMeters)} meters",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                // Valhalla Live Route Distance, Est Duration & Toll Info
                                if (isRouteShowing && routeDetailsInfo != null) {
                                    val route = routeDetailsInfo!!
                                    val roadDistKm = route.distanceMeters / 1000.0
                                    val durationMins = ((roadDistKm / 15.0) * 60.0).toInt().coerceAtLeast(1)
                                    val tollBadge = if (route.hasToll) " • 🎫 Toll Road" else " • No Tolls"

                                    Text(
                                        text = "🛣️ Valhalla Route: ${String.format(Locale.getDefault(), "%.2f", roadDistKm)} km • Est. $durationMins min drive$tollBadge",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                if (isCheckingRoadDistance) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Checking nearest road...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else if (distanceToNearestRoad != null) {
                                    val roadDist = distanceToNearestRoad!!
                                    if (roadDist <= 50.0) {
                                        Text(
                                            text = "Road reachable (${String.format(Locale.getDefault(), "%.1f", roadDist)}m from nearest road)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    } else {
                                        Text(
                                            text = "Too far from reachable road (${String.format(Locale.getDefault(), "%.1f", roadDist)}m > 50m max)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Tap anywhere on the map to set a destination.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = { isSearchDialogShown = true },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Search Landmark, Mall, or Station", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Section 3: Action Buttons (Toggle Route & Start/Stop Tracking)
                    if (displayedTarget != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isRouteButtonVisible) {
                                OutlinedButton(
                                    onClick = { toggleRoute() },
                                    modifier = Modifier.weight(1f),
                                    enabled = !isLoadingRoute
                                ) {
                                    if (isLoadingRoute) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Directions,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isRouteShowing) "Hide Route" else "Road Route",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (isTrackingActive) {
                                        stopAlarm()
                                    } else {
                                        startTracking()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isTrackingActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(
                                    imageVector = if (isTrackingActive) Icons.Default.Directions else Icons.Default.Alarm,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isTrackingActive) "Stop Tracking" else "Start Tracking",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Bottom-Left OSM License Attribution Badge
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 12.dp)
                    .clickable {
                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                "https://www.openstreetmap.org/copyright".toUri()
                            )
                            context.startActivity(intent)
                        } catch (_: Exception) {
                        }
                    },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = "© OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        textDecoration = TextDecoration.Underline
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Bottom-Right Floating Action Buttons Stack
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.End
            ) {
                // Search Landmark FAB
                FloatingActionButton(
                    onClick = { isSearchDialogShown = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Landmark"
                    )
                }

                // Show All Saved Locations Toggle FAB
                FloatingActionButton(
                    onClick = { viewModel.setShowAllFavoritesOnMap(!isShowAllFavoritesOnMap) },
                    containerColor = if (isShowAllFavoritesOnMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isShowAllFavoritesOnMap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Icon(
                        imageVector = if (isShowAllFavoritesOnMap) Icons.Default.Star else Icons.Default.Bookmark,
                        contentDescription = "Show All Saved Locations"
                    )
                }

                // Center My Location FAB
                FloatingActionButton(
                    onClick = {
                        currentLocation?.let { coords ->
                            mapViewInstance?.let { mapView ->
                                val geoPoint = GeoPoint(coords.latitude, coords.longitude)
                                mapView.controller.animateTo(geoPoint)
                            }
                        } ?: updateLocation()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "My Location"
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    item: SearchResultItem,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (item.iconType) {
                    "mall" -> Icons.Default.ShoppingBag
                    "station" -> Icons.Default.Train
                    "hospital" -> Icons.Default.LocalHospital
                    "star" -> Icons.Default.Star
                    "history" -> Icons.Default.History
                    else -> Icons.Default.Place
                },
                contentDescription = null,
                tint = when (item.iconType) {
                    "star" -> MaterialTheme.colorScheme.primary
                    "history" -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun calculateDistanceInMeters(
    loc1: LocationCoordinates,
    loc2: LocationCoordinates,
): Double {
    val results = FloatArray(1)
    Location.distanceBetween(
        loc1.latitude,
        loc1.longitude,
        loc2.latitude,
        loc2.longitude,
        results
    )
    return results[0].toDouble()
}

private suspend fun fetchPhotonSearchResults(
    query: String,
    currentLocation: LocationCoordinates?,
): SearchApiResult = withContext(Dispatchers.IO) {
    if (query.isBlank()) return@withContext SearchApiResult.Success(emptyList())
    try {
        val encodedQuery = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val locParams = if (currentLocation != null) "&lat=${currentLocation.latitude}&lon=${currentLocation.longitude}" else ""
        val urlString = "https://photon.komoot.io/api/?q=$encodedQuery$locParams&limit=8"

        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", "WakeyWakeyApp/1.0 (Android Mobile App; com.example.wakeywakey)")
        connection.connectTimeout = 6000
        connection.readTimeout = 6000

        if (connection.responseCode == 200) {
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(responseText)
            val features = jsonObject.optJSONArray("features") ?: JSONArray()
            val list = mutableListOf<SearchResultItem>()

            for (i in 0 until features.length()) {
                val feat = features.getJSONObject(i)
                val props = feat.optJSONObject("properties") ?: JSONObject()
                val geom = feat.optJSONObject("geometry") ?: JSONObject()
                val coords = geom.optJSONArray("coordinates") ?: JSONArray()

                if (coords.length() >= 2) {
                    val lon = coords.getDouble(0)
                    val lat = coords.getDouble(1)
                    val name = props.optString("name", "").ifEmpty { props.optString("street", "Landmark") }
                    val city = props.optString("city", "")
                    val state = props.optString("state", "")
                    val country = props.optString("country", "")
                    val subtitleParts = listOf(city, state, country).filter { it.isNotBlank() }
                    val subtitle = subtitleParts.joinToString(", ")

                    val osmType = props.optString("osm_value", "")
                    val iconType = when (osmType) {
                        "mall", "supermarket", "department_store" -> "mall"
                        "station", "bus_station", "halt" -> "station"
                        "hospital", "clinic" -> "hospital"
                        else -> "place"
                    }

                    list.add(SearchResultItem(name, subtitle, lat, lon, iconType))
                }
            }
            return@withContext SearchApiResult.Success(list)
        } else {
            return@withContext SearchApiResult.NetworkError("Server returned error (${connection.responseCode}). Please try again.")
        }
    } catch (_: Exception) {
        return@withContext SearchApiResult.NetworkError("⚠️ Network connection error. Please check your internet connection and try again.")
    }
}

private suspend fun fetchValhallaNearestRoad(
    target: LocationCoordinates,
): Double? = withContext(Dispatchers.IO) {
    try {
        val urlString = "https://valhalla1.openstreetmap.de/locate"
        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("User-Agent", "WakeyWakeyApp/1.0 (Android Mobile App; com.example.wakeywakey)")
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        val payload = JSONObject().apply {
            put("locations", JSONArray().put(JSONObject().apply {
                put("lat", target.latitude)
                put("lon", target.longitude)
            }))
            put("costing", "auto")
        }

        connection.doOutput = true
        connection.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
        }

        if (connection.responseCode == 200) {
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(responseText)
            if (jsonArray.length() > 0) {
                val item = jsonArray.getJSONObject(0)
                val edges = item.optJSONArray("edges")
                if (edges != null && edges.length() > 0) {
                    val firstEdge = edges.getJSONObject(0)
                    val corrLat = firstEdge.optDouble("correlated_lat", 0.0)
                    val corrLon = firstEdge.optDouble("correlated_lon", 0.0)
                    if (corrLat != 0.0 || corrLon != 0.0) {
                        return@withContext calculateDistanceInMeters(
                            target,
                            LocationCoordinates(corrLat, corrLon)
                        )
                    }
                }
            }
        }
    } catch (_: Exception) {
    }
    null
}

private suspend fun fetchValhallaRouteWithDetails(
    start: LocationCoordinates,
    end: LocationCoordinates,
): ValhallaRouteResult = withContext(Dispatchers.IO) {
    try {
        val urlString = "https://valhalla1.openstreetmap.de/route"
        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("User-Agent", "WakeyWakeyApp/1.0 (Android Mobile App; com.example.wakeywakey)")
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        val payload = JSONObject().apply {
            put("locations", JSONArray().apply {
                put(JSONObject().apply {
                    put("lat", start.latitude)
                    put("lon", start.longitude)
                    put("type", "break")
                })
                put(JSONObject().apply {
                    put("lat", end.latitude)
                    put("lon", end.longitude)
                    put("type", "break")
                })
            })
            put("costing", "auto")
            put("directions_options", JSONObject().apply {
                put("units", "kilometers")
                put("language", "en-US")
            })
        }

        connection.doOutput = true
        connection.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
        }

        if (connection.responseCode == 200) {
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(responseText)
            val trip = jsonObject.optJSONObject("trip")
            if (trip != null) {
                val summary = trip.optJSONObject("summary")
                val lengthKm = summary?.optDouble("length", 0.0) ?: 0.0
                val durationSec = summary?.optDouble("time", 0.0) ?: 0.0
                val hasToll = summary?.optBoolean("has_toll", false) ?: false

                val legs = trip.optJSONArray("legs")
                val points = mutableListOf<GeoPoint>()
                val instructions = mutableListOf<String>()

                if (legs != null && legs.length() > 0) {
                    val leg = legs.getJSONObject(0)
                    val shapeStr = leg.optString("shape", "")
                    if (shapeStr.isNotEmpty()) {
                        points.addAll(decodeValhallaPolyline(shapeStr))
                    }
                    val maneuvers = leg.optJSONArray("maneuvers")
                    if (maneuvers != null) {
                        for (i in 0 until maneuvers.length()) {
                            val m = maneuvers.getJSONObject(i)
                            val inst = m.optString("instruction", "")
                            if (inst.isNotEmpty()) {
                                instructions.add(inst)
                            }
                        }
                    }
                }
                return@withContext ValhallaRouteResult(
                    points = points,
                    distanceMeters = lengthKm * 1000.0,
                    durationSeconds = durationSec,
                    hasToll = hasToll,
                    instructions = instructions
                )
            }
        }
    } catch (_: Exception) {
    }

    // Fallback straight route line if Valhalla service is unreachable
    val fallbackPoints = listOf(GeoPoint(start.latitude, start.longitude), GeoPoint(end.latitude, end.longitude))
    val fallbackDist = calculateDistanceInMeters(start, end)
    ValhallaRouteResult(fallbackPoints, fallbackDist, fallbackDist / 13.8)
}

// Decodes Valhalla 6-digit Encoded Polyline Shape String into list of GeoPoint
private fun decodeValhallaPolyline(encoded: String, precision: Double = 1e6): List<GeoPoint> {
    val poly = mutableListOf<GeoPoint>()
    var index = 0
    val len = encoded.length
    var lat = 0
    var lng = 0

    while (index < len) {
        var b: Int
        var shift = 0
        var result = 0
        do {
            b = encoded[index++].code - 63
            result = result or ((b and 0x1f) shl shift)
            shift += 5
        } while (b >= 0x20)
        val dlat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
        lat += dlat

        shift = 0
        result = 0
        do {
            b = encoded[index++].code - 63
            result = result or ((b and 0x1f) shl shift)
            shift += 5
        } while (b >= 0x20)
        val dlng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
        lng += dlng

        poly.add(GeoPoint(lat / precision, lng / precision))
    }
    return poly
}

@Composable
private fun LocationPermissionRequestCard(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Location Permission Needed",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "To display your current position on OpenStreetMap, WakeyWakey requires permission to access device location.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Location Permission")
            }
        }
    }
}

private fun checkLocationPermission(context: Context): Boolean {
    val fineLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val coarseLocation = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    return fineLocation || coarseLocation
}

@SuppressLint("MissingPermission")
private fun fetchCurrentLocation(
    context: Context,
    onLocationFetched: (LocationCoordinates) -> Unit,
    onError: (String) -> Unit,
) {
    if (!checkLocationPermission(context)) {
        onError("Location permission not granted")
        return
    }

    try {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location: Location? ->
                if (location != null) {
                    onLocationFetched(LocationCoordinates(location.latitude, location.longitude))
                } else {
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { lastLoc: Location? ->
                            if (lastLoc != null) {
                                onLocationFetched(LocationCoordinates(lastLoc.latitude, lastLoc.longitude))
                            } else {
                                fetchLocationFromSystemManager(context, onLocationFetched, onError)
                            }
                        }
                        .addOnFailureListener {
                            fetchLocationFromSystemManager(context, onLocationFetched, onError)
                        }
                }
            }
            .addOnFailureListener {
                fetchLocationFromSystemManager(context, onLocationFetched, onError)
            }
    } catch (_: Exception) {
        fetchLocationFromSystemManager(context, onLocationFetched, onError)
    }
}

@SuppressLint("MissingPermission")
private fun fetchLocationFromSystemManager(
    context: Context,
    onLocationFetched: (LocationCoordinates) -> Unit,
    onError: (String) -> Unit,
) {
    try {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
        if (locationManager == null) {
            onError("System LocationManager unavailable")
            return
        }

        val gpsLocation = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
        val networkLocation = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)

        val bestLocation = when {
            (gpsLocation != null) && (networkLocation != null) -> {
                if (gpsLocation.time > networkLocation.time) gpsLocation else networkLocation
            }
            gpsLocation != null -> gpsLocation
            else -> networkLocation
        }

        if (bestLocation != null) {
            onLocationFetched(LocationCoordinates(bestLocation.latitude, bestLocation.longitude))
        } else {
            onError("Unable to retrieve location. Please check if GPS or Location is enabled on device.")
        }
    } catch (e: Exception) {
        onError(e.localizedMessage ?: "Failed to read system location")
    }
}