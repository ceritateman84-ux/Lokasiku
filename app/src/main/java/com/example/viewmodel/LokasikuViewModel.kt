package com.example.viewmodel

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityLog
import com.example.data.FamilyMember
import com.example.data.LokasikuDatabase
import com.example.data.LokasikuRepository
import com.example.data.SafeZone
import com.example.data.SettingsDataStore
import com.example.data.SosAlert
import com.example.data.UserSettings
import com.example.i18n.AppLanguage
import com.example.i18n.VipTier
import com.example.i18n.stringsFor
import com.example.i18n.vipStringsFor
import com.example.location.DeviceTelemetry
import com.example.location.LocationTracker
import com.example.sos.SosHelper
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LokasikuUiState(
    val settings: UserSettings = UserSettings(),
    val settingsLoaded: Boolean = false,
    val members: List<FamilyMember> = emptyList(),
    val zones: List<SafeZone> = emptyList(),
    val logs: List<ActivityLog> = emptyList(),
    val activeSos: SosAlert? = null,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
)

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class OpenSosSms(val phones: List<String>, val body: String) : UiEvent
}

class LokasikuViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LokasikuRepository(
        dao = LokasikuDatabase.getInstance(application).dao(),
        settings = SettingsDataStore(application)
    )
    private val tracker = LocationTracker(application)

    private val _telemetry = MutableStateFlow(
        DeviceTelemetry(hasPermission = tracker.hasLocationPermission())
    )
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _settingsLoaded = MutableStateFlow(false)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var batteryJob: Job? = null
    private var lastLowBatteryAlertMs: Long = 0L
    private var lastSpeedAlertMs: Long = 0L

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
            telemetry = _telemetry.value,
        )
    }.combine(_telemetry) { state, tele ->
        state.copy(telemetry = tele)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LokasikuUiState(settingsLoaded = false)
    )

    init {
        refreshBattery()
        startBatteryLoop()
        viewModelScope.launch {
            val s = repository.userSettings.first()
            _settingsLoaded.value = true
            val strings = stringsFor(AppLanguage.fromCode(s.languageCode))
            SosHelper.ensureNotificationChannel(
                getApplication(),
                strings.notificationChannelName,
                strings.notificationChannelDesc
            )
            if (tracker.hasLocationPermission() && s.sharingEnabled) {
                startLocationTracking(s.updateIntervalSeconds)
            }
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

    fun refreshBattery() {
        val (pct, charging) = tracker.readBatteryStatus()
        _telemetry.value = _telemetry.value.copy(
            batteryPercent = pct,
            charging = charging,
            hasPermission = tracker.hasLocationPermission()
        )
        evaluateLowBattery(pct, charging)
    }

    private fun evaluateLowBattery(pct: Int?, charging: Boolean) {
        val state = uiState.value
        if (pct == null || charging || pct > 20) return
        if (!state.settings.vipTier.allowsLowBatteryAlert || !state.settings.lowBatteryAlertEnabled) return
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
            SosHelper.showAlertNotification(
                getApplication(),
                id = 3001,
                title = vs.lowBatteryLogTitle,
                body = detail
            )
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _telemetry.value = _telemetry.value.copy(hasPermission = granted)
        if (granted && uiState.value.settings.sharingEnabled) {
            startLocationTracking(uiState.value.settings.updateIntervalSeconds)
        } else if (!granted) {
            tracker.stopUpdates()
        }
    }

    private fun startLocationTracking(intervalSeconds: Int) {
        tracker.startUpdates(intervalSeconds) { loc ->
            onNewLocation(loc)
        }
    }

    private fun onNewLocation(loc: Location) {
        val (pct, charging) = tracker.readBatteryStatus()
        _telemetry.value = _telemetry.value.copy(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
            speedMps = if (loc.hasSpeed()) loc.speed else 0f,
            batteryPercent = pct,
            charging = charging,
            updatedAtMs = System.currentTimeMillis(),
            hasPermission = true,
        )
        evaluateLowBattery(pct, charging)
        evaluateSpeed(loc)
        evaluateZones(loc.latitude, loc.longitude)
    }

    private fun evaluateSpeed(loc: Location) {
        val state = uiState.value
        val limitKmh = state.settings.speedAlertKmh
        if (!state.settings.vipTier.allowsSpeedAlert || limitKmh <= 0 || !loc.hasSpeed()) return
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
            SosHelper.showAlertNotification(
                getApplication(),
                id = 3002,
                title = vs.speedLogTitle,
                body = detail
            )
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
                        val title = if (nowInside) {
                            "${zone.icon} ${strings.zoneEnteredTitle}: ${zone.name}"
                        } else {
                            "${zone.icon} ${strings.zoneExitedTitle}: ${zone.name}"
                        }
                        val detail = "${strings.distanceFormat}: ${LocationTracker.formatDistance(dist)}"
                        repository.addLog(
                            ActivityLog(
                                type = if (nowInside) "ZONE_ENTER" else "ZONE_EXIT",
                                title = title,
                                detail = detail,
                                latitude = lat,
                                longitude = lng,
                                resolved = true
                            )
                        )
                        SosHelper.showAlertNotification(
                            getApplication(),
                            id = 2000 + zone.id.toInt(),
                            title = title,
                            body = detail
                        )
                    }
                }
            }
        }
    }

    // Onboarding & profile
    fun completeOnboarding(name: String, phone: String, language: AppLanguage) {
        viewModelScope.launch {
            repository.completeOnboarding(name, phone, language.code)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguageCode(language.code)
            val s = stringsFor(language)
            SosHelper.ensureNotificationChannel(
                getApplication(),
                s.notificationChannelName,
                s.notificationChannelDesc
            )
        }
    }

    fun updateProfile(name: String, phone: String, status: String) {
        viewModelScope.launch { repository.updateProfile(name, phone, status) }
    }

    fun setAvatarEmoji(emoji: String) {
        viewModelScope.launch { repository.setAvatarEmoji(emoji) }
    }

    fun setAvatarUri(uri: String) {
        viewModelScope.launch { repository.setAvatarUri(uri) }
    }

    fun setSharingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSharingEnabled(enabled)
            if (enabled && tracker.hasLocationPermission()) {
                startLocationTracking(uiState.value.settings.updateIntervalSeconds)
            } else {
                tracker.stopUpdates()
            }
        }
    }

    fun setUpdateInterval(seconds: Int) {
        viewModelScope.launch {
            repository.setUpdateInterval(seconds)
            if (uiState.value.settings.sharingEnabled && tracker.hasLocationPermission()) {
                startLocationTracking(seconds)
            }
        }
    }

    fun setOfflineSmsFallback(enabled: Boolean) {
        viewModelScope.launch { repository.setOfflineSmsFallback(enabled) }
    }

    fun setSosTemplate(template: String) {
        viewModelScope.launch { repository.setSosTemplate(template) }
    }

    fun activateVipTier(tier: VipTier, billingCycle: String) {
        viewModelScope.launch {
            val days = if (billingCycle == "yearly") 365L else 30L
            val expiresAt = if (tier == VipTier.FREE) 0L
            else System.currentTimeMillis() + days * 86_400_000L
            repository.setVipSubscription(tier, billingCycle, expiresAt)
            val vs = vipStringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
            val msg = if (tier == VipTier.FREE) vs.cancelledMsg else vs.activatedMsg
            _events.emit(UiEvent.Snackbar(msg))
        }
    }

    fun setLowBatteryAlert(enabled: Boolean) {
        viewModelScope.launch { repository.setLowBatteryAlert(enabled) }
    }

    fun setSpeedAlertKmh(kmh: Int) {
        viewModelScope.launch { repository.setSpeedAlertKmh(kmh) }
    }

    fun buildExportReport(): String {
        val state = uiState.value
        val s = stringsFor(AppLanguage.fromCode(state.settings.languageCode))
        val df = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine("${s.appName} — ${s.activityTitle}")
        sb.appendLine("${state.settings.userName} (${state.settings.userPhone})")
        sb.appendLine("--------------------------------")
        state.logs.take(50).forEach { log ->
            sb.appendLine("[${df.format(Date(log.createdAtMs))}] ${log.title}")
            sb.appendLine("  ${log.detail}")
            if (log.latitude != null && log.longitude != null) {
                sb.appendLine("  https://maps.google.com/?q=${log.latitude},${log.longitude}")
            }
        }
        return sb.toString()
    }

    // Family / Friends CRUD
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

    // Zones CRUD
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

    // Check-In & SOS
    fun performCheckIn() {
        viewModelScope.launch {
            val strings = stringsFor(AppLanguage.fromCode(uiState.value.settings.languageCode))
            val tele = _telemetry.value
            val coordsText = if (tele.latitude != null && tele.longitude != null) {
                "${LocationTracker.formatCoord(tele.latitude)}, ${LocationTracker.formatCoord(tele.longitude)}"
            } else {
                strings.gpsWaiting
            }
            repository.addLog(
                ActivityLog(
                    type = "CHECK_IN",
                    title = strings.checkInLogTitle,
                    detail = "${strings.checkInLogDetail} • $coordsText",
                    latitude = tele.latitude,
                    longitude = tele.longitude,
                    resolved = true
                )
            )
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
            val phones = emergencyMembers.map { it.phone }.filter { it.isNotBlank() }

            SosHelper.vibrateUrgent(getApplication())

            val smsBody = SosHelper.buildSosSmsBody(
                message = message,
                latitude = tele.latitude,
                longitude = tele.longitude,
                batteryPercent = tele.batteryPercent,
                locationWord = strings.locationWord,
                batteryLabel = strings.batteryLabel
            )

            repository.triggerSos(
                message = message,
                latitude = tele.latitude,
                longitude = tele.longitude,
                recipientsCsv = phones.joinToString(","),
                logTitle = strings.sosLogTitle,
                logDetail = if (phones.isEmpty()) {
                    message
                } else {
                    "${strings.sosRecipientsLabel}: ${emergencyMembers.joinToString(", ") { it.name }}"
                }
            )

            SosHelper.showAlertNotification(
                getApplication(),
                id = 911,
                title = "SOS! ${strings.sosLogTitle}",
                body = message
            )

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
            _events.emit(UiEvent.Snackbar(strings.markedSafeMsg))
        }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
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
