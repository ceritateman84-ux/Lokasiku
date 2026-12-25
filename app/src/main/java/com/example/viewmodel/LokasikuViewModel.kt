package com.example.viewmodel

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityLog
import com.example.data.CloudActivityEvent
import com.example.data.CloudRepository
import com.example.data.CloudUserProfile
import com.example.data.FamilyMember
import com.example.data.FriendInvite
import com.example.data.LokasikuDatabase
import com.example.data.LokasikuRepository
import com.example.data.SafeZone
import com.example.data.SettingsDataStore
import com.example.data.SosAlert
import com.example.data.UserSettings
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.i18n.vipStringsFor
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.service.LocationSharingService
import com.example.sos.SosHelper
import com.example.ui.theme.ThemeMode
import com.example.util.LokasikuIdUtils
import com.example.util.PhoneUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LokasikuUiState(
    val settings: UserSettings = UserSettings(),
    val settingsLoaded: Boolean = false,
    val members: List<FamilyMember> = emptyList(),
    val cloudFriends: List<CloudUserProfile> = emptyList(),
    val incomingInvites: List<FriendInvite> = emptyList(),
    val outgoingInvites: List<FriendInvite> = emptyList(),
    val sharedActivity: List<CloudActivityEvent> = emptyList(),
    val zones: List<SafeZone> = emptyList(),
    val logs: List<ActivityLog> = emptyList(),
    val activeSos: SosAlert? = null,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val currentUserId: String = "",
    val hasBackgroundPermission: Boolean = false,
    val cloudSyncError: String? = null,
)

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class OpenSosSms(val phones: List<String>, val body: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class LokasikuViewModel(
    private val appContext: Context,
    db: FirebaseFirestore,
    private val currentUserId: String,
) : ViewModel() {

    private val repository = LokasikuRepository(
        dao = LokasikuDatabase.getInstance(appContext).dao(),
        settings = SettingsDataStore(appContext)
    )
    private val cloudRepository = CloudRepository(db = db)
    private val tracker = LocationTracker(appContext)

    private val _telemetry = MutableStateFlow(
        DeviceTelemetry(hasPermission = tracker.hasLocationPermission())
    )
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _cloudFriends = MutableStateFlow<List<CloudUserProfile>>(emptyList())
    private val _incomingInvites = MutableStateFlow<List<FriendInvite>>(emptyList())
    private val _outgoingInvites = MutableStateFlow<List<FriendInvite>>(emptyList())
    private val _sharedActivity = MutableStateFlow<List<CloudActivityEvent>>(emptyList())
    private val _ownProfile = MutableStateFlow<CloudUserProfile?>(null)
    private val _cloudError = MutableStateFlow<String?>(null)
    private val _hasBgPermission = MutableStateFlow(tracker.hasBackgroundLocationPermission())

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var batteryJob: Job? = null
    private var lastLowBatteryAlertMs: Long = 0L
    private var lastSpeedAlertMs: Long = 0L
    private var lastCloudPushMs: Long = 0L
    private var profileReadyOnCloud = false

    private val knownIncomingIds = mutableSetOf<String>()
    private val knownOutgoingStatus = mutableMapOf<String, String>()
    private val knownActivityIds = mutableSetOf<String>()
    private var initialIncomingDone = false
    private var initialOutgoingDone = false
    private var initialActivityDone = false

    companion object {
        private const val TAG = "LokasikuViewModel"
    }

    private data class CloudSnapshot(
        val friends: List<CloudUserProfile>,
        val incoming: List<FriendInvite>,
        val outgoing: List<FriendInvite>,
        val activity: List<CloudActivityEvent>,
        val error: String?,
    )

    private val cloudFlow = combine(
        _cloudFriends,
        _incomingInvites,
        _outgoingInvites,
        _sharedActivity,
        _cloudError,
    ) { friends, incoming, outgoing, activity, error ->
        CloudSnapshot(friends, incoming, outgoing, activity, error)
    }

    val uiState: StateFlow<LokasikuUiState> = combine(
        repository.userSettings,
        repository.members,
        repository.zones,
        repository.logs,
        repository.activeSos,
    ) { settings, members, zones, logs, activeSos ->
        LokasikuUiState(
            settings = settings,
            settingsLoaded = true,
            members = members,
            zones = zones,
            logs = logs,
            activeSos = activeSos,
            currentUserId = currentUserId,
        )
    }.combine(cloudFlow) { state, cloud ->
        state.copy(
            cloudFriends = cloud.friends,
            incomingInvites = cloud.incoming,
            outgoingInvites = cloud.outgoing,
            sharedActivity = cloud.activity,
            cloudSyncError = cloud.error,
        )
    }.combine(combine(_telemetry, _hasBgPermission) { t, bg -> t to bg }) { state, (tele, bg) ->
        state.copy(
            telemetry = tele,
            hasBackgroundPermission = bg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LokasikuUiState(settingsLoaded = false, currentUserId = currentUserId)
    )

    init {
        refreshBattery()
        startBatteryLoop()
        viewModelScope.launch {
            val s = repository.userSettings.first()
            val strings = stringsFor(AppLanguage.fromCode(s.languageCode))
            SosHelper.ensureNotificationChannel(
                appContext,
                strings.notificationChannelName,
                strings.notificationChannelDesc
            )
            if (tracker.hasLocationPermission() && s.sharingEnabled) {
                startLocationTracking(s.updateIntervalSeconds)
                if (s.bgConsent24h) {
                    LocationSharingService.start(appContext)
                }
            }
            if (s.onboardingDone && PhoneUtils.isValidWaPhone(s.userPhone)) {
                syncOwnProfileToCloud(s)
            }
        }
        startCloudObservers()
    }

    private fun handleCloudStreamError(label: String, e: Throwable) {
        val fse = generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fse?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            Log.w(TAG, "$label denied (likely profile not created yet): ${fse.message}")
        } else {
            Log.e(TAG, "$label stream error", e)
            _cloudError.value = fse?.message ?: e.localizedMessage
        }
    }

    private fun startCloudObservers() {
        // 1. Own profile (source of truth for friendUids)
        viewModelScope.launch {
            cloudRepository.observeOwnProfile(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleCloudStreamError("ownProfile", e)
                }
                .collect { profile ->
                    if (profile != null) {
                        profileReadyOnCloud = true
                        _ownProfile.value = profile
                    }
                }
        }

        // 2. Real-time connected friends (positions, battery, online, SOS)
        viewModelScope.launch {
            cloudRepository.observeFriends(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleCloudStreamError("friends", e)
                }
                .collect { friends ->
                    _cloudFriends.value = friends
                    _cloudError.value = null
                }
        }

        // 3. Incoming friend invites driven by confirmed cloud profile phone
        // (avoids PERMISSION_DENIED race on first signup and auto-rebinds on phone edit)
        viewModelScope.launch {
            _ownProfile
                .map { it?.phoneNormalized.orEmpty() }
                .distinctUntilChanged()
                .flatMapLatest { normPhone ->
                    if (normPhone.length >= 6) {
                        cloudRepository.observeIncomingInvites(normPhone)
                            .catch { e ->
                                if (e is CancellationException) throw e
                                handleCloudStreamError("incomingInvites", e)
                                emit(emptyList())
                            }
                    } else {
                        flowOf(emptyList())
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleCloudStreamError("incomingInvitesOuter", e)
                }
                .collect { invites ->
                    _incomingInvites.value = invites
                    invites.forEach { inv ->
                        if (knownIncomingIds.add(inv.id)) {
                            val senderId = LokasikuIdUtils.encodeFromPhone(inv.fromPhone)
                            val title = "Permintaan Pertemanan Baru"
                            val body = if (senderId.isNotEmpty()) {
                                "${inv.fromAvatarEmoji} ${inv.fromName} ($senderId • +${inv.fromPhone}) ingin berteman di Lokasiku."
                            } else {
                                "${inv.fromAvatarEmoji} ${inv.fromName} (+${inv.fromPhone}) ingin terhubung di Lokasiku."
                            }
                            SosHelper.showAlertNotification(
                                appContext,
                                id = 5000 + (inv.id.hashCode() and 0x7FFF),
                                title = title,
                                body = body
                            )
                            _events.emit(UiEvent.Snackbar("🔔 $title dari ${inv.fromName}"))
                        }
                    }
                    initialIncomingDone = true
                }
        }

        // 4. Outgoing friend invites (notify when accepted!)
        viewModelScope.launch {
            cloudRepository.observeOutgoingInvites(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleCloudStreamError("outgoingInvites", e)
                }
                .collect { invites ->
                    _outgoingInvites.value = invites
                    if (!initialOutgoingDone) {
                        initialOutgoingDone = true
                        invites.forEach { knownOutgoingStatus[it.id] = it.status }
                    } else {
                        invites.forEach { inv ->
                            val prev = knownOutgoingStatus.put(inv.id, inv.status)
                            if (prev == "pending" && inv.status == "accepted") {
                                val targetId = LokasikuIdUtils.encodeFromPhone(inv.toPhone)
                                val friendName = inv.toName?.ifBlank { null }
                                    ?: targetId.ifBlank { "+${inv.toPhone}" }
                                val msg = "🎉 $friendName menerima pertemanan! Lokasi kini muncul real-time di peta."
                                SosHelper.showAlertNotification(
                                    appContext,
                                    id = 5500 + (inv.id.hashCode() and 0x7FFF),
                                    title = "Pertemanan Terhubung!",
                                    body = msg
                                )
                                _events.emit(UiEvent.Snackbar(msg))
                            }
                        }
                    }
                }
        }

        // 5. Shared activity feed from friends + self
        viewModelScope.launch {
            cloudRepository.observeSharedActivity(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleCloudStreamError("sharedActivity", e)
                }
                .collect { events ->
                    _sharedActivity.value = events
                    if (!initialActivityDone) {
                        initialActivityDone = true
                        events.forEach { knownActivityIds.add(it.id) }
                    } else {
                        events.forEach { evt ->
                            if (evt.ownerUid != currentUserId && knownActivityIds.add(evt.id)) {
                                val title = "${evt.ownerAvatarEmoji} ${evt.ownerName}: ${evt.title}"
                                val body = evt.detail.ifBlank { "Aktivitas baru" }
                                SosHelper.showAlertNotification(
                                    appContext,
                                    id = 6000 + (evt.id.hashCode() and 0x7FFF),
                                    title = title,
                                    body = body
                                )
                                _events.emit(UiEvent.Snackbar(title))
                            }
                        }
                    }
                }
        }
    }

    private suspend fun syncOwnProfileToCloud(settings: UserSettings) {
        if (!PhoneUtils.isValidWaPhone(settings.userPhone)) return
        val tele = _telemetry.value
        val result = cloudRepository.upsertProfile(
            name = settings.userName.ifBlank { "Pengguna" },
            phoneRaw = settings.userPhone,
            avatarEmoji = settings.userAvatarEmoji,
            statusNote = settings.userStatus,
            sharingEnabled = settings.sharingEnabled,
            bgConsent24h = settings.bgConsent24h,
            latitude = if (settings.sharingEnabled) tele.latitude else null,
            longitude = if (settings.sharingEnabled) tele.longitude else null,
            accuracyMeters = if (settings.sharingEnabled) tele.accuracyMeters?.toDouble() else null,
            speedMps = if (settings.sharingEnabled) tele.speedMps.toDouble() else null,
            batteryPercent = tele.batteryPercent,
            charging = tele.charging,
            online = true,
        )
        if (result.isSuccess) {
            profileReadyOnCloud = true
            _cloudError.value = null
        } else {
            _cloudError.value = result.exceptionOrNull()?.localizedMessage
        }
    }

    private fun startBatteryLoop() {
        batteryJob?.cancel()
        batteryJob = viewModelScope.launch {
            while (true) {
                refreshBattery()
                delay(60_000L)
            }
        }
    }

    fun refreshPermissions() {
        _hasBgPermission.value = tracker.hasBackgroundLocationPermission()
        _telemetry.value = _telemetry.value.copy(hasPermission = tracker.hasLocationPermission())
    }

    fun refreshBattery() {
        val (pct, charging) = tracker.readBatteryStatus()
        _telemetry.value = _telemetry.value.copy(
            batteryPercent = pct,
            charging = charging,
            hasPermission = tracker.hasLocationPermission()
        )
        _hasBgPermission.value = tracker.hasBackgroundLocationPermission()
        evaluateLowBattery(pct, charging)
    }

    private fun evaluateLowBattery(pct: Int?, charging: Boolean) {
        val state = uiState.value
        if (pct == null || charging || pct > 20) return
        if (!state.settings.lowBatteryAlertEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastLowBatteryAlertMs < 15 * 60_000L) return
        lastLowBatteryAlertMs = now
        val vs = vipStringsFor(AppLanguage.fromCode(state.settings.languageCode))
        val detail = "${pct}%"
        viewModelScope.launch {
            repository.addLog(
                ActivityLog(
                    type = "SYSTEM",
                    title = "🔋 ${vs.lowBatteryLogTitle}",
                    detail = detail,
                    latitude = _telemetry.value.latitude,
                    longitude = _telemetry.value.longitude,
                    resolved = true
                )
            )
            publishActivityToCloud(
                type = "LOW_BATTERY",
                title = vs.lowBatteryLogTitle,
                detail = detail,
                lat = _telemetry.value.latitude,
                lng = _telemetry.value.longitude,
                resolved = true,
            )
            SosHelper.showAlertNotification(appContext, id = 3001, title = vs.lowBatteryLogTitle, body = detail)
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _telemetry.value = _telemetry.value.copy(hasPermission = granted)
        _hasBgPermission.value = tracker.hasBackgroundLocationPermission()
        val s = uiState.value.settings
        if (granted && s.sharingEnabled) {
            startLocationTracking(s.updateIntervalSeconds)
            if (s.bgConsent24h) {
                LocationSharingService.start(appContext)
            }
        } else if (!granted) {
            tracker.stopUpdates()
            LocationSharingService.stop(appContext)
        }
    }

    private fun startLocationTracking(intervalSeconds: Int) {
        tracker.startUpdates(intervalSeconds) { loc ->
            onNewLocation(loc)
        }
    }

    private fun onNewLocation(loc: Location) {
        val (pct, charging) = tracker.readBatteryStatus()
        val now = System.currentTimeMillis()
        _telemetry.value = _telemetry.value.copy(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
            speedMps = if (loc.hasSpeed()) loc.speed else 0f,
            batteryPercent = pct,
            charging = charging,
            updatedAtMs = now,
            hasPermission = true,
        )
        evaluateLowBattery(pct, charging)
        evaluateSpeed(loc)
        evaluateZones(loc.latitude, loc.longitude)

        // Push live telemetry to Firestore so friends see real-time movement
        val s = uiState.value.settings
        val minGapMs = (s.updateIntervalSeconds.coerceIn(10, 300) * 1000L) - 1500L
        if (s.sharingEnabled && profileReadyOnCloud && now - lastCloudPushMs >= minGapMs) {
            lastCloudPushMs = now
            viewModelScope.launch {
                cloudRepository.updateLiveTelemetry(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                    speedMps = if (loc.hasSpeed()) loc.speed else 0f,
                    batteryPercent = pct,
                    charging = charging,
                    sharingEnabled = s.sharingEnabled,
                    bgConsent24h = s.bgConsent24h,
                    online = true,
                )
            }
        }
    }

    private fun evaluateSpeed(loc: Location) {
        val state = uiState.value
        val limitKmh = state.settings.speedAlertKmh
        if (limitKmh <= 0 || !loc.hasSpeed()) return
        val currentKmh = (loc.speed * 3.6f).toInt()
        if (currentKmh <= limitKmh) return
        val now = System.currentTimeMillis()
        if (now - lastSpeedAlertMs < 5 * 60_000L) return
        lastSpeedAlertMs = now
        val vs = vipStringsFor(AppLanguage.fromCode(state.settings.languageCode))
        val detail = "$currentKmh km/h (max $limitKmh km/h)"
        viewModelScope.launch {
            repository.addLog(
                ActivityLog(
                    type = "SYSTEM",
                    title = "⚡ ${vs.speedLogTitle}",
                    detail = detail,
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    resolved = true
                )
            )
            publishActivityToCloud("SPEED_ALERT", vs.speedLogTitle, detail, loc.latitude, loc.longitude, true)
            SosHelper.showAlertNotification(appContext, id = 3002, title = vs.speedLogTitle, body = detail)
        }
    }

    private fun evaluateZones(lat: Double, lng: Double) {
        viewModelScope.launch {
            val strings = stringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
            val zones = repository.getAllZonesOnce()
            for (zone in zones) {
                if (!zone.active) continue
                val dist = LocationTracker.distanceMeters(lat, lng, zone.latitude, zone.longitude)
                val nowInside = dist <= zone.radiusMeters
                val prevInside = zone.currentlyInside
                if (prevInside == null || prevInside != nowInside) {
                    repository.updateZone(zone.copy(currentlyInside = nowInside))
                    if (prevInside != null) {
                        val eventType = if (nowInside) "ZONE_ENTER" else "ZONE_EXIT"
                        val title = if (nowInside) {
                            "${zone.icon} ${strings.zoneEnteredTitle}: ${zone.name}"
                        } else {
                            "${zone.icon} ${strings.zoneExitedTitle}: ${zone.name}"
                        }
                        val detail = "${strings.distanceFormat}: ${LocationTracker.formatDistance(dist)}"
                        repository.addLog(
                            ActivityLog(
                                type = eventType,
                                title = title,
                                detail = detail,
                                latitude = lat,
                                longitude = lng,
                                resolved = true
                            )
                        )
                        publishActivityToCloud(eventType, title, detail, lat, lng, true)
                        SosHelper.showAlertNotification(appContext, id = 2000 + zone.id.toInt(), title = title, body = detail)
                    }
                }
            }
        }
    }

    private suspend fun publishActivityToCloud(
        type: String,
        title: String,
        detail: String,
        lat: Double?,
        lng: Double?,
        resolved: Boolean,
    ) {
        val s = uiState.value.settings
        val friendUids = _ownProfile.value?.friendUids ?: _cloudFriends.value.map { it.userId }
        cloudRepository.publishActivityEvent(
            ownerName = s.userName.ifBlank { "Saya" },
            ownerAvatarEmoji = s.userAvatarEmoji,
            type = type,
            title = title,
            detail = detail,
            latitude = lat,
            longitude = lng,
            resolved = resolved,
            friendUids = friendUids,
        )
    }

    // ---- Onboarding & Profile ----
    fun completeOnboarding(name: String, phone: String, language: AppLanguage) {
        viewModelScope.launch {
            val normalizedDisplay = PhoneUtils.formatPhoneDisplay(phone)
            repository.completeOnboarding(name, normalizedDisplay, language.code)
            val updated = repository.userSettings.first()
            syncOwnProfileToCloud(updated)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguageCode(language.code)
            val s = stringsFor(language)
            SosHelper.ensureNotificationChannel(appContext, s.notificationChannelName, s.notificationChannelDesc)
        }
    }

    fun updateProfile(name: String, phone: String, status: String) {
        viewModelScope.launch {
            val displayPhone = PhoneUtils.formatPhoneDisplay(phone)
            repository.updateProfile(name, displayPhone, status)
            val updated = repository.userSettings.first()
            syncOwnProfileToCloud(updated)
            _events.emit(UiEvent.Snackbar("Profil tersimpan & tersinkronisasi"))
        }
    }

    fun setAvatarEmoji(emoji: String) {
        viewModelScope.launch {
            repository.setAvatarEmoji(emoji)
            val updated = repository.userSettings.first()
            syncOwnProfileToCloud(updated)
        }
    }

    fun setAvatarUri(uri: String) {
        viewModelScope.launch { repository.setAvatarUri(uri) }
    }

    // ---- 24h Background Sharing ----
    fun enable24hBackgroundSharing() {
        viewModelScope.launch {
            repository.setBgConsent24h(true)
            repository.setSharingEnabled(true)
            val s = repository.userSettings.first()
            syncOwnProfileToCloud(s)
            if (tracker.hasLocationPermission()) {
                startLocationTracking(s.updateIntervalSeconds)
                LocationSharingService.start(appContext)
                _events.emit(UiEvent.Snackbar("Berbagi peta 24 jam aktif di latar belakang"))
            } else {
                _events.emit(UiEvent.Snackbar("Persetujuan disimpan. Izinkan lokasi untuk mulai berbagi."))
            }
        }
    }

    fun disableBackgroundSharing() {
        viewModelScope.launch {
            repository.setSharingEnabled(false)
            tracker.stopUpdates()
            LocationSharingService.stop(appContext)
            cloudRepository.updateLiveTelemetry(
                latitude = null,
                longitude = null,
                accuracyMeters = null,
                speedMps = null,
                batteryPercent = _telemetry.value.batteryPercent,
                charging = _telemetry.value.charging,
                sharingEnabled = false,
                bgConsent24h = uiState.value.settings.bgConsent24h,
                online = false,
            )
            _events.emit(UiEvent.Snackbar("Berbagi lokasi dijeda"))
        }
    }

    fun setSharingEnabled(enabled: Boolean) {
        if (enabled) {
            if (uiState.value.settings.bgConsent24h) {
                enable24hBackgroundSharing()
            } else {
                // UI intercepts and shows BackgroundConsentDialog first
                viewModelScope.launch {
                    _events.emit(UiEvent.Snackbar("Centang persetujuan berbagi 24 jam terlebih dahulu"))
                }
            }
        } else {
            disableBackgroundSharing()
        }
    }

    fun revokeBgConsent() {
        viewModelScope.launch {
            repository.setBgConsent24h(false)
            repository.setSharingEnabled(false)
            tracker.stopUpdates()
            LocationSharingService.stop(appContext)
            val s = repository.userSettings.first()
            syncOwnProfileToCloud(s)
            _events.emit(UiEvent.Snackbar("Izin berbagi 24 jam dicabut"))
        }
    }

    fun setUpdateInterval(seconds: Int) {
        viewModelScope.launch {
            repository.setUpdateInterval(seconds)
            val s = uiState.value.settings
            if (s.sharingEnabled && tracker.hasLocationPermission()) {
                startLocationTracking(seconds)
                if (s.bgConsent24h) {
                    LocationSharingService.start(appContext)
                }
            }
        }
    }

    fun setOfflineSmsFallback(enabled: Boolean) {
        viewModelScope.launch { repository.setOfflineSmsFallback(enabled) }
    }

    fun setSosTemplate(template: String) {
        viewModelScope.launch { repository.setSosTemplate(template) }
    }

    fun setLowBatteryAlert(enabled: Boolean) {
        viewModelScope.launch { repository.setLowBatteryAlert(enabled) }
    }

    fun setSpeedAlertKmh(kmh: Int) {
        viewModelScope.launch { repository.setSpeedAlertKmh(kmh) }
    }

    // ---- Cloud Friend Invites by Lokasiku ID or WhatsApp Phone ----
    fun sendFriendInviteByPhone(nameHint: String, inputRaw: String) {
        viewModelScope.launch {
            val s = uiState.value.settings
            if (!PhoneUtils.isValidWaPhone(s.userPhone)) {
                _events.emit(UiEvent.Snackbar("Lengkapi nomor WhatsApp kamu di tab Profil terlebih dahulu"))
                return@launch
            }
            val resolvedPhone = LokasikuIdUtils.resolveTargetPhone(inputRaw)
            if (resolvedPhone == null) {
                val msg = if (LokasikuIdUtils.isIdInput(inputRaw)) {
                    "ID Lokasiku tidak valid. Periksa kembali kode ID temanmu."
                } else {
                    "Nomor WhatsApp atau ID teman tidak valid"
                }
                _events.emit(UiEvent.Snackbar(msg))
                return@launch
            }
            val myNorm = PhoneUtils.normalizePhone(s.userPhone)
            if (resolvedPhone == myNorm) {
                _events.emit(UiEvent.Snackbar("Tidak bisa menambahkan ID atau nomor WA sendiri"))
                return@launch
            }
            if (!profileReadyOnCloud) {
                syncOwnProfileToCloud(s)
            }
            val result = cloudRepository.sendFriendInvite(
                fromName = s.userName.ifBlank { "Teman" },
                fromPhoneRaw = s.userPhone,
                fromAvatarEmoji = s.userAvatarEmoji,
                targetPhoneRaw = resolvedPhone,
            )
            result.onSuccess { invite ->
                val targetId = LokasikuIdUtils.encodeFromPhone(invite.toPhone)
                _events.emit(
                    UiEvent.Snackbar("Permintaan dikirim ke $targetId (+${invite.toPhone})! Teman akan langsung menerima notifikasi.")
                )
                repository.addLog(
                    ActivityLog(
                        type = "MEMBER",
                        title = "Undangan Dikirim: ${nameHint.ifBlank { targetId.ifBlank { "+${invite.toPhone}" } }}",
                        detail = "$targetId • +${invite.toPhone}",
                        resolved = true
                    )
                )
            }.onFailure { e ->
                _events.emit(UiEvent.Snackbar(e.message ?: "Gagal mengirim undangan"))
            }
        }
    }

    fun acceptFriendInvite(invite: FriendInvite) {
        viewModelScope.launch {
            val s = uiState.value.settings
            if (!profileReadyOnCloud) {
                syncOwnProfileToCloud(s)
            }
            val res = cloudRepository.acceptFriendInvite(
                invite = invite,
                myName = s.userName.ifBlank { "Teman" },
                myAvatarEmoji = s.userAvatarEmoji,
            )
            res.onSuccess {
                val msg = "✅ Terhubung dengan ${invite.fromName}! Lokasi real-time kini terlihat."
                _events.emit(UiEvent.Snackbar(msg))
                val tele = _telemetry.value
                if (s.sharingEnabled && tele.latitude != null && tele.longitude != null) {
                    cloudRepository.updateLiveTelemetry(
                        latitude = tele.latitude,
                        longitude = tele.longitude,
                        accuracyMeters = tele.accuracyMeters,
                        speedMps = tele.speedMps,
                        batteryPercent = tele.batteryPercent,
                        charging = tele.charging,
                        sharingEnabled = true,
                        bgConsent24h = s.bgConsent24h,
                        online = true,
                    )
                }
                repository.addLog(
                    ActivityLog(
                        type = "MEMBER",
                        title = "Teman Terhubung: ${invite.fromName}",
                        detail = "+${invite.fromPhone}",
                        resolved = true
                    )
                )
            }.onFailure { e ->
                _events.emit(UiEvent.Snackbar(e.message ?: "Gagal menerima pertemanan"))
            }
        }
    }

    fun declineFriendInvite(invite: FriendInvite) {
        viewModelScope.launch {
            val s = uiState.value.settings
            val res = cloudRepository.declineFriendInvite(
                invite = invite,
                myName = s.userName.ifBlank { "Teman" },
                myAvatarEmoji = s.userAvatarEmoji,
            )
            res.onSuccess {
                _events.emit(UiEvent.Snackbar("Permintaan dari ${invite.fromName} ditolak"))
            }.onFailure { e ->
                _events.emit(UiEvent.Snackbar(e.message ?: "Gagal menolak permintaan"))
            }
        }
    }

    fun cancelOutgoingInvite(invite: FriendInvite) {
        viewModelScope.launch {
            val id = invite.id.ifBlank { "${invite.fromUid}_${invite.toPhone}" }
            cloudRepository.cancelOutgoingInvite(id)
                .onSuccess { _events.emit(UiEvent.Snackbar("Undangan dibatalkan")) }
                .onFailure { e -> _events.emit(UiEvent.Snackbar(e.message ?: "Gagal membatalkan")) }
        }
    }

    fun removeCloudFriend(friend: CloudUserProfile) {
        viewModelScope.launch {
            cloudRepository.removeFriend(friend.userId)
                .onSuccess { _events.emit(UiEvent.Snackbar("${friend.name} dihapus dari daftar teman")) }
                .onFailure { e -> _events.emit(UiEvent.Snackbar(e.message ?: "Gagal menghapus teman")) }
        }
    }

    // ---- Export Report ----
    fun buildExportReport(): String {
        val state = uiState.value
        val s = stringsFor(AppLanguage.fromCode(state.settings.languageCode))
        val df = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine("${s.appName} — ${s.activityTitle}")
        sb.appendLine("${state.settings.userName} (${state.settings.userPhone})")
        sb.appendLine("--------------------------------")
        state.sharedActivity.take(100).forEach { evt ->
            val ts = evt.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            sb.appendLine("[${df.format(Date(ts))}] ${evt.ownerName}: ${evt.title}")
            sb.appendLine("  ${evt.detail}")
            if (evt.latitude != null && evt.longitude != null) {
                sb.appendLine(String.format(Locale.US, "  https://maps.google.com/?q=%.6f,%.6f", evt.latitude, evt.longitude))
            }
        }
        state.logs.take(100).forEach { log ->
            sb.appendLine("[${df.format(Date(log.createdAtMs))}] ${log.title}")
            sb.appendLine("  ${log.detail}")
        }
        return sb.toString()
    }

    // ---- Local Room Emergency Contacts CRUD ----
    fun saveMember(member: FamilyMember) {
        viewModelScope.launch {
            val isNew = member.id == 0L
            if (isNew) {
                repository.addMember(member)
                val strings = stringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
                repository.addLog(
                    ActivityLog(
                        type = "MEMBER",
                        title = "${strings.friendAddedLog}: ${member.name}",
                        detail = member.phone,
                        resolved = true
                    )
                )
            } else {
                repository.updateMember(member)
            }
        }
    }

    fun deleteMember(member: FamilyMember) {
        viewModelScope.launch { repository.deleteMember(member) }
    }

    // ---- Safe Zones CRUD ----
    fun saveZone(zone: SafeZone) {
        viewModelScope.launch {
            val tele = _telemetry.value
            val inside = if (tele.latitude != null && tele.longitude != null) {
                LocationTracker.distanceMeters(
                    tele.latitude, tele.longitude, zone.latitude, zone.longitude
                ) <= zone.radiusMeters
            } else null

            val isNew = zone.id == 0L
            if (isNew) {
                repository.addZone(zone.copy(currentlyInside = inside))
                val strings = stringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
                repository.addLog(
                    ActivityLog(
                        type = "ZONE",
                        title = "${zone.icon} ${strings.zoneAddedLog}: ${zone.name}",
                        detail = "${zone.radiusMeters.toInt()} m",
                        latitude = zone.latitude,
                        longitude = zone.longitude,
                        resolved = true
                    )
                )
            } else {
                repository.updateZone(zone.copy(currentlyInside = inside))
            }
        }
    }

    fun toggleZoneActive(zone: SafeZone, active: Boolean) {
        viewModelScope.launch { repository.updateZone(zone.copy(active = active)) }
    }

    fun deleteZone(zone: SafeZone) {
        viewModelScope.launch { repository.deleteZone(zone) }
    }

    // ---- Check-In & SOS (synced to cloud + friends notified!) ----
    fun performCheckIn() {
        viewModelScope.launch {
            val strings = stringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
            val tele = _telemetry.value
            val coordsText = if (tele.latitude != null && tele.longitude != null) {
                "${LocationTracker.formatCoord(tele.latitude)}, ${LocationTracker.formatCoord(tele.longitude)}"
            } else {
                strings.gpsWaiting
            }
            val detail = "${strings.checkInLogDetail} • $coordsText"
            repository.addLog(
                ActivityLog(
                    type = "CHECK_IN",
                    title = strings.checkInLogTitle,
                    detail = detail,
                    latitude = tele.latitude,
                    longitude = tele.longitude,
                    resolved = true
                )
            )
            publishActivityToCloud("CHECK_IN", strings.checkInLogTitle, detail, tele.latitude, tele.longitude, true)
            _events.emit(UiEvent.Snackbar(strings.checkInSuccess))
        }
    }

    fun triggerSos() {
        viewModelScope.launch {
            val state = uiState.value
            val strings = stringsFor(AppLanguage.fromCode(state.settings.languageCode))
            val tele = _telemetry.value
            val message = state.settings.sosMessageTemplate.ifBlank { strings.sosDefaultMessage }
            val emergencyMembers = state.members.filter { it.emergencyContact }
            val cloudPhones = state.cloudFriends.map { it.phoneDisplay }.filter { it.isNotBlank() }
            val phones = (emergencyMembers.map { it.phone } + cloudPhones).distinct().filter { it.isNotBlank() }

            SosHelper.vibrateUrgent(appContext)

            val smsBody = SosHelper.buildSosSmsBody(
                message = message,
                latitude = tele.latitude,
                longitude = tele.longitude,
                batteryPercent = tele.batteryPercent,
                locationWord = strings.locationWord,
                batteryLabel = strings.batteryLabel
            )

            val detailText = if (phones.isEmpty()) {
                message
            } else {
                "$message • ${state.cloudFriends.size} teman terhubung"
            }

            repository.triggerSos(
                message = message,
                latitude = tele.latitude,
                longitude = tele.longitude,
                recipientsCsv = phones.joinToString(","),
                logTitle = strings.sosLogTitle,
                logDetail = detailText
            )

            cloudRepository.updateSosState(sosActive = true, sosMessage = message)
            publishActivityToCloud("SOS", strings.sosLogTitle, detailText, tele.latitude, tele.longitude, false)
            SosHelper.showAlertNotification(appContext, id = 911, title = "SOS! ${strings.sosLogTitle}", body = message)

            _events.emit(UiEvent.Snackbar(strings.sosSentSnackbar))
            if (state.settings.offlineSmsFallback) {
                _events.emit(UiEvent.OpenSosSms(phones = phones, body = smsBody))
            }
        }
    }

    fun markSafe() {
        viewModelScope.launch {
            val strings = stringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
            val tele = _telemetry.value
            repository.markSafe(
                logTitle = strings.sosSafeLogTitle,
                logDetail = strings.sosSafeLogDetail,
                latitude = tele.latitude,
                longitude = tele.longitude
            )
            cloudRepository.updateSosState(sosActive = false, sosMessage = "")
            cloudRepository.resolveOwnActiveSosEvents()
            publishActivityToCloud("SAFE", strings.sosSafeLogTitle, strings.sosSafeLogDetail, tele.latitude, tele.longitude, true)
            _events.emit(UiEvent.Snackbar(strings.markedSafeMsg))
        }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    fun prepareSignOut() {
        LocationSharingService.stop(appContext)
        tracker.stopUpdates()
        viewModelScope.launch {
            cloudRepository.setOnline(false)
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            LocationSharingService.stop(appContext)
            tracker.stopUpdates()
            repository.clearAllLocalData()
        }
    }

    override fun onCleared() {
        tracker.stopUpdates()
        batteryJob?.cancel()
        super.onCleared()
    }
}
