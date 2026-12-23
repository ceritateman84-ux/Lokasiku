package com.example.data

import kotlinx.coroutines.flow.Flow

class LokasikuRepository(
    private val dao: LokasikuDao,
    private val settings: SettingsDataStore,
) {
    val userSettings: Flow<UserSettings> = settings.settingsFlow
    val members: Flow<List<FamilyMember>> = dao.observeMembers()
    val zones: Flow<List<SafeZone>> = dao.observeZones()
    val logs: Flow<List<ActivityLog>> = dao.observeLogs()
    val activeSos: Flow<SosAlert?> = dao.observeActiveSos()
    val sosHistory: Flow<List<SosAlert>> = dao.observeSosHistory()

    suspend fun completeOnboarding(name: String, phone: String, languageCode: String) =
        settings.completeOnboarding(name, phone, languageCode)

    suspend fun setThemeMode(mode: com.example.ui.theme.ThemeMode) = settings.setThemeMode(mode)
    suspend fun setLanguageCode(code: String) = settings.setLanguageCode(code)
    suspend fun updateProfile(name: String, phone: String, status: String) =
        settings.updateProfile(name, phone, status)
    suspend fun setAvatarEmoji(emoji: String) = settings.setAvatarEmoji(emoji)
    suspend fun setAvatarUri(uri: String) = settings.setAvatarUri(uri)
    suspend fun setSharingEnabled(enabled: Boolean) = settings.setSharingEnabled(enabled)
    suspend fun setUpdateInterval(seconds: Int) = settings.setUpdateInterval(seconds)
    suspend fun setOfflineSmsFallback(enabled: Boolean) = settings.setOfflineSmsFallback(enabled)
    suspend fun setSosTemplate(template: String) = settings.setSosTemplate(template)
    suspend fun setVipSubscription(
        tier: com.example.i18n.VipTier,
        billingCycle: String,
        expiresAtMs: Long
    ) = settings.setVipSubscription(tier, billingCycle, expiresAtMs)
    suspend fun setLowBatteryAlert(enabled: Boolean) = settings.setLowBatteryAlert(enabled)
    suspend fun setSpeedAlertKmh(kmh: Int) = settings.setSpeedAlertKmh(kmh)
    suspend fun setBgConsent24h(accepted: Boolean) = settings.setBgConsent24h(accepted)

    suspend fun addMember(member: FamilyMember): Long = dao.insertMember(member)
    suspend fun updateMember(member: FamilyMember) = dao.updateMember(member)
    suspend fun deleteMember(member: FamilyMember) = dao.deleteMember(member)

    suspend fun getAllZonesOnce(): List<SafeZone> = dao.getAllZonesOnce()
    suspend fun addZone(zone: SafeZone): Long = dao.insertZone(zone)
    suspend fun updateZone(zone: SafeZone) = dao.updateZone(zone)
    suspend fun deleteZone(zone: SafeZone) = dao.deleteZone(zone)

    suspend fun addLog(log: ActivityLog): Long = dao.insertLog(log)
    suspend fun clearLogs() = dao.clearLogs()

    suspend fun triggerSos(
        message: String,
        latitude: Double?,
        longitude: Double?,
        recipientsCsv: String,
        logTitle: String,
        logDetail: String
    ): Long {
        val alertId = dao.insertSos(
            SosAlert(
                message = message,
                latitude = latitude,
                longitude = longitude,
                recipientsCsv = recipientsCsv,
                status = "active"
            )
        )
        dao.insertLog(
            ActivityLog(
                type = "SOS",
                title = logTitle,
                detail = logDetail,
                latitude = latitude,
                longitude = longitude,
                resolved = false
            )
        )
        return alertId
    }

    suspend fun markSafe(logTitle: String, logDetail: String, latitude: Double?, longitude: Double?) {
        dao.resolveAllActiveSos(System.currentTimeMillis())
        dao.markAllSosLogsResolved()
        dao.insertLog(
            ActivityLog(
                type = "CHECK_IN",
                title = logTitle,
                detail = logDetail,
                latitude = latitude,
                longitude = longitude,
                resolved = true
            )
        )
    }

    suspend fun clearAllLocalData() {
        dao.clearMembers()
        dao.clearZones()
        dao.clearLogs()
        dao.clearSosAlerts()
        settings.resetProfileData()
    }
}
