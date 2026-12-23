package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class DeviceTelemetry(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float = 0f,
    val batteryPercent: Int? = null,
    val charging: Boolean = false,
    val updatedAtMs: Long = 0L,
    val hasPermission: Boolean = false,
)

class LocationTracker(private val context: Context) {

    private val appContext = context.applicationContext
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)
    private var locationCallback: LocationCallback? = null
    private var running = false

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            return hasLocationPermission()
        }
        return ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readBatteryStatus(): Pair<Int?, Boolean> {
        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = when {
            level >= 0 && scale > 0 -> (level * 100) / scale
            bm != null -> bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                .takeIf { it in 0..100 }
            else -> null
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return percent to charging
    }

    @SuppressLint("MissingPermission")
    fun startUpdates(
        intervalSeconds: Int,
        onLocation: (Location) -> Unit
    ) {
        if (!hasLocationPermission()) return
        stopUpdates()

        // Try immediate last known position from Fused client or LocationManager
        fusedClient.lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) onLocation(loc)
                else fallbackLastKnownLocation()?.let(onLocation)
            }
            .addOnFailureListener {
                fallbackLastKnownLocation()?.let(onLocation)
            }

        val intervalMs = (intervalSeconds.coerceIn(5, 300) * 1000L)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateDistanceMeters(2f)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let(onLocation)
            }
        }
        locationCallback = callback
        running = true
        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            running = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun fallbackLastKnownLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { provider ->
            try {
                lm.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }
    }

    fun stopUpdates() {
        val cb = locationCallback
        if (cb != null) {
            fusedClient.removeLocationUpdates(cb)
            locationCallback = null
        }
        running = false
    }

    fun isRunning(): Boolean = running

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0

        /** Real Haversine great-circle distance in meters */
        fun distanceMeters(
            lat1: Double,
            lon1: Double,
            lat2: Double,
            lon2: Double
        ): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return EARTH_RADIUS_METERS * c
        }

        /** Compass bearing in degrees [0..360) from point 1 to point 2 */
        fun bearingDegrees(
            lat1: Double,
            lon1: Double,
            lat2: Double,
            lon2: Double
        ): Double {
            val phi1 = Math.toRadians(lat1)
            val phi2 = Math.toRadians(lat2)
            val dLon = Math.toRadians(lon2 - lon1)
            val y = sin(dLon) * cos(phi2)
            val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
            return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
        }

        fun formatDistance(meters: Double): String =
            if (meters < 1000.0) "${meters.toInt()} m"
            else String.format(Locale.US, "%.2f km", meters / 1000.0)

        fun formatCoord(value: Double?): String =
            if (value == null) "--" else String.format(Locale.US, "%.5f", value)
    }
}
