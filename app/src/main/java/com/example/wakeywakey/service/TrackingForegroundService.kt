package com.example.wakeywakey.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.wakeywakey.MainActivity
import com.example.wakeywakey.R
import com.example.wakeywakey.repository.TrackingRepository
import com.example.wakeywakey.ui.LocationCoordinates
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

class TrackingForegroundService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null
    private var nativeLocationListener: LocationListener? = null

    private var targetLat: Double = 0.0
    private var targetLng: Double = 0.0
    private var currentIntervalMs: Long = 4000L

    companion object {
        const val TRACKING_CHANNEL_ID = "wakeywakey_ongoing_tracking_channel"
        const val ALARM_CHANNEL_ID = "wakeywakey_arrival_alarm_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START_TRACKING = "ACTION_START_TRACKING"
        const val ACTION_STOP_TRACKING = "ACTION_STOP_TRACKING"
        const val EXTRA_TARGET_LAT = "EXTRA_TARGET_LAT"
        const val EXTRA_TARGET_LNG = "EXTRA_TARGET_LNG"

        fun startService(context: Context, lat: Double, lng: Double) {
            val intent = Intent(context, TrackingForegroundService::class.java).apply {
                action = ACTION_START_TRACKING
                putExtra(EXTRA_TARGET_LAT, lat)
                putExtra(EXTRA_TARGET_LNG, lng)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, TrackingForegroundService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_TRACKING) {
            stopForegroundService()
            return START_NOT_STICKY
        }

        val intentLat = intent?.getDoubleExtra(EXTRA_TARGET_LAT, 0.0) ?: 0.0
        val intentLng = intent?.getDoubleExtra(EXTRA_TARGET_LNG, 0.0) ?: 0.0

        val prefs = getSharedPreferences("wakeywakey_prefs", MODE_PRIVATE)

        if (intentLat != 0.0 || intentLng != 0.0) {
            targetLat = intentLat
            targetLng = intentLng
            prefs.edit()
                .putString("target_lat_str", intentLat.toString())
                .putString("target_lng_str", intentLng.toString())
                .apply()
        } else {
            val latStr = prefs.getString("target_lat_str", "0.0") ?: "0.0"
            val lngStr = prefs.getString("target_lng_str", "0.0") ?: "0.0"
            targetLat = latStr.toDoubleOrNull() ?: 0.0
            targetLng = lngStr.toDoubleOrNull() ?: 0.0
        }

        if (targetLat != 0.0 || targetLng != 0.0) {
            TrackingRepository.setTrackingActive(this, true, LocationCoordinates(targetLat, targetLng))
        }

        promoteToForeground(buildOngoingNotification("Monitoring distance to arrival destination..."))
        startLocationTracking(4000L)

        return START_STICKY
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } catch (_: Exception) {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateLocationInterval(newIntervalMs: Long) {
        if (Math.abs(newIntervalMs - currentIntervalMs) < 2000L) return
        currentIntervalMs = newIntervalMs
        startLocationTracking(newIntervalMs)
    }

    @SuppressLint("MissingPermission")
    private fun startLocationTracking(intervalMs: Long = currentIntervalMs) {
        // Unregister previous listeners
        locationCallback?.let { try { fusedLocationClient.removeLocationUpdates(it) } catch (_: Exception) {} }
        nativeLocationListener?.let {
            try {
                val locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager
                locationManager?.removeUpdates(it)
            } catch (_: Exception) {}
        }

        // 1. Try Google Play Services FusedLocationProviderClient first
        try {
            @Suppress("DEPRECATION")
            val locationRequest = com.google.android.gms.location.LocationRequest.create().apply {
                priority = Priority.PRIORITY_HIGH_ACCURACY
                interval = intervalMs
                fastestInterval = (intervalMs / 2).coerceAtLeast(1500L)
            }

            locationCallback = object : LocationCallback() {
                override fun onLocationResult(locationResult: LocationResult) {
                    val location = locationResult.lastLocation ?: return
                    checkDistanceToTarget(location)
                }
            }

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (_: Exception) {
        }

        // 2. ALSO Register Native Android LocationManager (Guarantees updates on non-GMS / AOSP / Huawei devices)
        try {
            val locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager
            if (locationManager != null) {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        checkDistanceToTarget(location)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
                    }

                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                nativeLocationListener = listener

                val distFilter = if (intervalMs >= 30000L) 10f else 3f

                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        intervalMs,
                        distFilter,
                        listener,
                        Looper.getMainLooper()
                    )
                }
                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        intervalMs,
                        distFilter,
                        listener,
                        Looper.getMainLooper()
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun checkDistanceToTarget(currentLoc: Location) {
        val speedKmh = if (currentLoc.hasSpeed() && currentLoc.speed > 0f) {
            currentLoc.speed * 3.6f
        } else 0f

        val coords = LocationCoordinates(currentLoc.latitude, currentLoc.longitude, speedKmh)
        TrackingRepository.updateCurrentLocation(coords)

        if (targetLat == 0.0 && targetLng == 0.0) {
            val prefs = getSharedPreferences("wakeywakey_prefs", MODE_PRIVATE)
            targetLat = prefs.getString("target_lat_str", "0.0")?.toDoubleOrNull() ?: 0.0
            targetLng = prefs.getString("target_lng_str", "0.0")?.toDoubleOrNull() ?: 0.0
        }

        if (targetLat == 0.0 && targetLng == 0.0) return

        val results = FloatArray(1)
        Location.distanceBetween(
            currentLoc.latitude,
            currentLoc.longitude,
            targetLat,
            targetLng,
            results
        )
        val distMeters = results[0]
        TrackingRepository.updateDistanceToTarget(distMeters)

        val sharedPrefs = getSharedPreferences("wakeywakey_prefs", MODE_PRIVATE)
        val alertThreshold = sharedPrefs.getFloat("alert_threshold_meters", 200f)

        // Dynamically adjust GPS polling interval based on distance to destination
        val recommendedInterval = calculateDynamicInterval(distMeters, alertThreshold)
        updateLocationInterval(recommendedInterval)

        if (distMeters <= alertThreshold) {
            triggerArrivalAlarm(distMeters.toInt(), alertThreshold.toInt())
        } else {
            val distText = "Distance: ${alertThreshold.toInt()}m / ${distMeters.toInt()}m"

            // Road Route Distance Winding Commute Model (~1.4x road factor at 15 km/h urban speed)
            val directKm = distMeters / 1000.0f
            val roadKm = directKm * 1.4f
            val effectiveSpeedKmh = if (speedKmh >= 20.0f) (speedKmh * 0.4f + 15.0f * 0.6f) else 15.0f
            val timeEstMins = ((roadKm / effectiveSpeedKmh) * 60.0f).toInt().coerceAtLeast(1)

            val speedText = if (speedKmh >= 1.0f) " | ${speedKmh.toInt()} km/h" else ""

            val updateText = "$distText | Est. $timeEstMins mins$speedText"
            updateNotification(updateText)
        }
    }

    private fun calculateDynamicInterval(distMeters: Float, thresholdMeters: Float): Long {
        val nearZoneMeters = Math.max(200f, thresholdMeters + 100f)
        return when {
            distMeters <= nearZoneMeters -> 4000L      // 4s when close to destination / alarm threshold
            distMeters <= 1000f -> 10000L               // 10s when within 1 km
            distMeters <= 2500f -> 20000L               // 20s when within 2.5 km
            distMeters <= 5000f -> 30000L               // 30s when within 5 km
            else -> 60000L                             // 60s when > 5 km away
        }
    }

    private fun triggerArrivalAlarm(distance: Int, threshold: Int) {
        // Start unified audio, vibration, and audio focus via AlarmPlayer
        AlarmPlayer.startAlarm(this)

        // Post high-priority Arrival Notification
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildArrivalNotification(distance, threshold))
    }

    private fun stopForegroundService() {
        AlarmPlayer.stopAlarm(this)
        TrackingRepository.setTrackingActive(this, false)

        locationCallback?.let {
            try { fusedLocationClient.removeLocationUpdates(it) } catch (_: Exception) {}
        }
        nativeLocationListener?.let {
            try {
                val locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager
                locationManager?.removeUpdates(it)
            } catch (_: Exception) {}
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java) ?: return

            val trackingChannel = NotificationChannel(
                TRACKING_CHANNEL_ID,
                "Ongoing Location Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent status notification while background location tracking is active"
                setSound(null, null)
                enableVibration(false)
            }

            val alarmChannel = NotificationChannel(
                ALARM_CHANNEL_ID,
                "Arrival Destination Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High priority alarm notification when approaching your destination"
            }

            notificationManager.createNotificationChannel(trackingChannel)
            notificationManager.createNotificationChannel(alarmChannel)
        }
    }

    private fun buildOngoingNotification(content: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("DESTINATION", "MAP")
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, TRACKING_CHANNEL_ID)
            .setContentTitle("WakeyWakey Arrival Tracker")
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_map)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .build()
    }

    private fun buildArrivalNotification(distance: Int, threshold: Int): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("DESTINATION", "MAP")
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TrackingForegroundService::class.java).apply {
            action = ACTION_STOP_TRACKING
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
            .setContentTitle("⏰ ARRIVED AT DESTINATION!")
            .setContentText("You are within ${distance}m of target (${threshold}m threshold). Get ready to hop off!")
            .setSmallIcon(R.drawable.ic_map)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .addAction(R.drawable.ic_map, "STOP ALARM", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(content: String) {
        val notification = buildOngoingNotification(content)
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
        promoteToForeground(notification)
    }

    override fun onDestroy() {
        stopForegroundService()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}