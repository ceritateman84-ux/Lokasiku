package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ActivityLog
import com.example.data.CloudRepository
import com.example.data.LokasikuDatabase
import com.example.data.SettingsDataStore
import com.example.data.UserSettings
import com.example.location.LocationTracker
import com.example.sos.SosHelper
import com.example.util.PhoneUtils
import android.Manifest
import android.content.pm.PackageManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Foreground location sharing service that keeps real-time map sharing, safe-zone alerts,
 * incoming friend-request notifications, and friend SOS alerts active 24 hours a day
 * even when the app UI is closed — strictly gated behind explicit user consent.
 */
class LocationSharingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var tracker: LocationTracker
    private lateinit var settingsStore: SettingsDataStore
    private var cloudRepository: CloudRepository? = null
    private lateinit var db: LokasikuDatabase

    private var currentSettings: UserSettings = UserSettings()
    private var friendUids: List<String> = emptyList()
    private var listenersJob: Job? = null
    private var lastCloudPushMs: Long = 0L
    private var lastLowBatteryAlertMs: Long = 0L
    private var lastSpeedAlertMs: Long = 0L
    private val notifiedInviteIds = mutableSetOf<String>()
    private val notifiedActivityIds = mutableSetOf<String>()
    private var initialActivityLoaded = false

    companion object {
        const val CHANNEL_ID = "lokasiku_bg_sharing"
        const val NOTIF_ID = 4201
        const val ACTION_START = "com.example.lokasiku.ACTION_START_SHARING"
        const val ACTION_STOP = "com.example.lokasiku.ACTION_STOP_SHARING"
        private const val TAG = "LocationSharingService"

        fun hasForegroundLocationPermission(context: Context): Boolean {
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

        fun start(context: Context) {
            if (!hasForegroundLocationPermission(context)) {
                Log.w(TAG, "Skipping foreground service start: location permission missing")
                return
            }
            val intent = Intent(context, LocationSharingService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start foreground service", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationSharingService::class.java)
            try {
                context.stopService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to stop foreground service", e)
            }
        }
    }

    private fun resolveCloudRepository(): CloudRepository? {
        cloudRepository?.let { return it }
        return runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            if (FirebaseApp.getApps(this).isNotEmpty()) {
                CloudRepository(this).also { cloudRepository = it }
            } else {
                null
            }
        }.onFailure { e ->
            Log.w(TAG, "Firebase unavailable in service", e)
        }.getOrNull()
    }

    override fun onCreate() {
        super.onCreate()
        tracker = LocationTracker(this)
        settingsStore = SettingsDataStore(this)
        cloudRepository = resolveCloudRepository()
        db = LokasikuDatabase.getInstance(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching {
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
            scope.launch {
                runCatching { settingsStore.setSharingEnabled(false) }
                runCatching { resolveCloudRepository()?.setOnline(false) }
                stopSelf()
            }
            return START_NOT_STICKY
        }

        if (!tracker.hasLocationPermission()) {
            Log.w(TAG, "Stopping service: location permission not granted")
            stopSelf()
            return START_NOT_STICKY
        }

        val started = startForegroundSafely(buildNotification("Menyiapkan berbagi lokasi 24 jam..."))
        if (!started) {
            return START_NOT_STICKY
        }

        scope.launch {
            val settings = settingsStore.settingsFlow.first()
            currentSettings = settings
            if (!settings.sharingEnabled || !settings.bgConsent24h || !tracker.hasLocationPermission()) {
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return@launch
            }
            SosHelper.ensureNotificationChannel(
                this@LocationSharingService,
                "Peringatan Lokasiku",
                "Notifikasi pertemanan, zona aman, dan darurat SOS"
            )
            beginTracking(settings.updateIntervalSeconds)
            startBackgroundCloudListeners()
        }

        return START_NOT_STICKY
    }

    private fun startForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            stopSelf()
            false
        }
    }

    private fun beginTracking(intervalSeconds: Int) {
        val statusText = "Aktif 24 jam • interval ${intervalSeconds}d • Ketuk Hentikan untuk nonaktifkan"
        updateNotification(statusText)
        tracker.startUpdates(intervalSeconds) { loc ->
            handleLocationUpdate(loc)
        }
    }

    private fun handleLocationUpdate(loc: Location) {
        val now = System.currentTimeMillis()
        val (batteryPct, charging) = tracker.readBatteryStatus()

        scope.launch {
            val settings = settingsStore.settingsFlow.first()
            currentSettings = settings
            if (!settings.sharingEnabled || !settings.bgConsent24h) {
                stopSelf()
                return@launch
            }

            // Push live GPS telemetry to Firestore (throttled to respect interval)
            val minGapMs = (settings.updateIntervalSeconds.coerceIn(10, 300) * 1000L) - 1500L
            if (now - lastCloudPushMs >= minGapMs) {
                lastCloudPushMs = now
                resolveCloudRepository()?.updateLiveTelemetry(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                    speedMps = if (loc.hasSpeed()) loc.speed else 0f,
                    batteryPercent = batteryPct,
                    charging = charging,
                    sharingEnabled = settings.sharingEnabled,
                    bgConsent24h = settings.bgConsent24h,
                    online = true,
                )
            }

            evaluateZones(loc.latitude, loc.longitude, settings)
            evaluateBatteryAndSpeed(loc, batteryPct, charging, settings)
            val coordStr = "${LocationTracker.formatCoord(loc.latitude)}, ${LocationTracker.formatCoord(loc.longitude)}"
            val batStr = batteryPct?.let { " • Baterai $it%" } ?: ""
            updateNotification("Berbagi aktif 24 jam ($coordStr$batStr)")
        }
    }

    private suspend fun evaluateZones(lat: Double, lng: Double, settings: UserSettings) {
        val dao = db.dao()
        val zones = dao.getAllZonesOnce()
        for (zone in zones) {
            if (!zone.active) continue
            val dist = LocationTracker.distanceMeters(lat, lng, zone.latitude, zone.longitude)
            val nowInside = dist <= zone.radiusMeters
            val prevInside = zone.currentlyInside
            if (prevInside == null || prevInside != nowInside) {
                dao.updateZone(zone.copy(currentlyInside = nowInside))
                if (prevInside != null) {
                    val eventType = if (nowInside) "ZONE_ENTER" else "ZONE_EXIT"
                    val title = if (nowInside) "${zone.icon} Masuk Zona: ${zone.name}"
                    else "${zone.icon} Keluar Zona: ${zone.name}"
                    val detail = "Jarak: ${LocationTracker.formatDistance(dist)}"
                    dao.insertLog(
                        ActivityLog(
                            type = eventType,
                            title = title,
                            detail = detail,
                            latitude = lat,
                            longitude = lng,
                            resolved = true,
                        )
                    )
                    resolveCloudRepository()?.publishActivityEvent(
                        ownerName = settings.userName.ifBlank { "Saya" },
                        ownerAvatarEmoji = settings.userAvatarEmoji,
                        type = eventType,
                        title = title,
                        detail = detail,
                        latitude = lat,
                        longitude = lng,
                        resolved = true,
                        friendUids = friendUids,
                    )
                    SosHelper.showAlertNotification(
                        this,
                        id = 2000 + zone.id.toInt(),
                        title = title,
                        body = detail,
                    )
                }
            }
        }
    }

    private suspend fun evaluateBatteryAndSpeed(
        loc: Location,
        batteryPct: Int?,
        charging: Boolean,
        settings: UserSettings,
    ) {
        val now = System.currentTimeMillis()
        if (settings.lowBatteryAlertEnabled && batteryPct != null && !charging && batteryPct <= 20) {
            if (now - lastLowBatteryAlertMs >= 15 * 60_000L) {
                lastLowBatteryAlertMs = now
                val title = "Baterai Lemah (${batteryPct}%)"
                val detail = "${settings.userName.ifBlank { "Perangkat" }} tersisa $batteryPct% baterai"
                resolveCloudRepository()?.publishActivityEvent(
                    ownerName = settings.userName.ifBlank { "Saya" },
                    ownerAvatarEmoji = settings.userAvatarEmoji,
                    type = "LOW_BATTERY",
                    title = title,
                    detail = detail,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    resolved = true,
                    friendUids = friendUids,
                )
            }
        }

        val limitKmh = settings.speedAlertKmh
        if (limitKmh > 0 && loc.hasSpeed()) {
            val currentKmh = (loc.speed * 3.6f).toInt()
            if (currentKmh > limitKmh && now - lastSpeedAlertMs >= 5 * 60_000L) {
                lastSpeedAlertMs = now
                val title = "Peringatan Kecepatan ($currentKmh km/j)"
                val detail = "Melebihi batas $limitKmh km/j"
                resolveCloudRepository()?.publishActivityEvent(
                    ownerName = settings.userName.ifBlank { "Saya" },
                    ownerAvatarEmoji = settings.userAvatarEmoji,
                    type = "SPEED_ALERT",
                    title = title,
                    detail = detail,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    resolved = true,
                    friendUids = friendUids,
                )
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun startBackgroundCloudListeners() {
        listenersJob?.cancel()
        val repo = resolveCloudRepository() ?: return
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        val confirmedPhoneFlow = kotlinx.coroutines.flow.MutableStateFlow("")
        listenersJob = scope.launch {
            launch {
                repo.observeOwnProfile(uid)
                    .catch { e -> Log.w(TAG, "profile listener stopped", e) }
                    .collect { profile ->
                        if (profile != null) {
                            friendUids = profile.friendUids
                            confirmedPhoneFlow.value = profile.phoneNormalized
                        }
                    }
            }
            launch {
                confirmedPhoneFlow
                    .flatMapLatest { phone ->
                        if (phone.length >= 6) {
                            repo.observeIncomingInvites(phone)
                                .catch { e ->
                                    Log.w(TAG, "invite listener error", e)
                                    emit(emptyList())
                                }
                        } else {
                            flowOf(emptyList())
                        }
                    }
                    .catch { e -> Log.w(TAG, "invite listener stopped", e) }
                    .collect { invites ->
                        invites.forEach { invite ->
                            if (notifiedInviteIds.add(invite.id)) {
                                SosHelper.showAlertNotification(
                                    this@LocationSharingService,
                                    id = 5000 + (invite.id.hashCode() and 0x7FFF),
                                    title = "Permintaan Pertemanan Baru",
                                    body = "${invite.fromAvatarEmoji} ${invite.fromName} (+${invite.fromPhone}) ingin terhubung di Lokasiku.",
                                )
                            }
                        }
                    }
            }
            launch {
                repo.observeSharedActivity(uid)
                    .catch { e -> Log.w(TAG, "activity listener stopped", e) }
                    .collect { events ->
                        if (!initialActivityLoaded) {
                            initialActivityLoaded = true
                            events.forEach { notifiedActivityIds.add(it.id) }
                            return@collect
                        }
                        events.forEach { event ->
                            if (event.ownerUid != uid && notifiedActivityIds.add(event.id)) {
                                SosHelper.showAlertNotification(
                                    this@LocationSharingService,
                                    id = 6000 + (event.id.hashCode() and 0x7FFF),
                                    title = "${event.ownerAvatarEmoji} ${event.ownerName}: ${event.title}",
                                    body = event.detail.ifBlank { "Aktivitas baru dari teman" },
                                )
                            }
                        }
                    }
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Berbagi Lokasi 24 Jam",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Menjaga berbagi lokasi real-time tetap aktif di latar belakang"
                    setShowBadge(false)
                }
                val nm = getSystemService(NotificationManager::class.java)
                nm?.createNotificationChannel(channel)
            } catch (e: Exception) {
                Log.w(TAG, "ensureChannel failed", e)
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LocationSharingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Lokasiku • Berbagi Peta Aktif")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "Hentikan", stopPending)
            .build()
    }

    private fun updateNotification(text: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIF_ID, buildNotification(text))
        } catch (e: Exception) {
            Log.w(TAG, "updateNotification failed", e)
        }
    }

    override fun onDestroy() {
        tracker.stopUpdates()
        listenersJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
