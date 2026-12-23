package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.VipTier
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lokasikuDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lokasiku_settings"
)

data class UserSettings(
    val onboardingDone: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageCode: String = "id",
    val userName: String = "",
    val userPhone: String = "+62",
    val userStatus: String = "",
    val userAvatarEmoji: String = "🧑",
    val userAvatarUri: String? = null,
    val sharingEnabled: Boolean = true,
    val updateIntervalSeconds: Int = 30,
    val offlineSmsFallback: Boolean = true,
    val sosMessageTemplate: String = "",
    val vipTier: VipTier = VipTier.FREE,
    val vipBillingCycle: String = "yearly",
    val vipExpiresAtMs: Long = 0L,
    val lowBatteryAlertEnabled: Boolean = false,
    val speedAlertKmh: Int = 0, // 0 = disabled, e.g. 60 / 80 / 100 km/h
    val bgConsent24h: Boolean = false,
    val bgConsentAtMs: Long = 0L,
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PHONE = stringPreferencesKey("user_phone")
        val USER_STATUS = stringPreferencesKey("user_status")
        val USER_AVATAR_EMOJI = stringPreferencesKey("user_avatar_emoji")
        val USER_AVATAR_URI = stringPreferencesKey("user_avatar_uri")
        val SHARING_ENABLED = booleanPreferencesKey("sharing_enabled")
        val UPDATE_INTERVAL = intPreferencesKey("update_interval_seconds")
        val OFFLINE_SMS_FALLBACK = booleanPreferencesKey("offline_sms_fallback")
        val SOS_TEMPLATE = stringPreferencesKey("sos_message_template")
        val VIP_TIER = stringPreferencesKey("vip_tier")
        val VIP_BILLING_CYCLE = stringPreferencesKey("vip_billing_cycle")
        val VIP_EXPIRES_AT = longPreferencesKey("vip_expires_at_ms")
        val LOW_BATTERY_ALERT = booleanPreferencesKey("low_battery_alert_enabled")
        val SPEED_ALERT_KMH = intPreferencesKey("speed_alert_kmh")
        val BG_CONSENT_24H = booleanPreferencesKey("bg_consent_24h")
        val BG_CONSENT_AT_MS = longPreferencesKey("bg_consent_at_ms")
    }

    val settingsFlow: Flow<UserSettings> = context.lokasikuDataStore.data.map { p ->
        UserSettings(
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
            themeMode = ThemeMode.fromKey(p[Keys.THEME_MODE]),
            languageCode = p[Keys.LANGUAGE_CODE] ?: "id",
            userName = p[Keys.USER_NAME] ?: "",
            userPhone = p[Keys.USER_PHONE] ?: "+62",
            userStatus = p[Keys.USER_STATUS] ?: "",
            userAvatarEmoji = p[Keys.USER_AVATAR_EMOJI] ?: "🧑",
            userAvatarUri = p[Keys.USER_AVATAR_URI]?.takeIf { it.isNotBlank() },
            sharingEnabled = p[Keys.SHARING_ENABLED] ?: true,
            updateIntervalSeconds = p[Keys.UPDATE_INTERVAL] ?: 30,
            offlineSmsFallback = p[Keys.OFFLINE_SMS_FALLBACK] ?: true,
            sosMessageTemplate = p[Keys.SOS_TEMPLATE] ?: "",
            vipTier = VipTier.fromKey(p[Keys.VIP_TIER]),
            vipBillingCycle = p[Keys.VIP_BILLING_CYCLE] ?: "yearly",
            vipExpiresAtMs = p[Keys.VIP_EXPIRES_AT] ?: 0L,
            lowBatteryAlertEnabled = p[Keys.LOW_BATTERY_ALERT] ?: false,
            speedAlertKmh = p[Keys.SPEED_ALERT_KMH] ?: 0,
            bgConsent24h = p[Keys.BG_CONSENT_24H] ?: false,
            bgConsentAtMs = p[Keys.BG_CONSENT_AT_MS] ?: 0L,
        )
    }

    suspend fun completeOnboarding(name: String, phone: String, languageCode: String) {
        context.lokasikuDataStore.edit { p ->
            p[Keys.ONBOARDING_DONE] = true
            p[Keys.USER_NAME] = name.trim()
            p[Keys.USER_PHONE] = phone.trim()
            p[Keys.LANGUAGE_CODE] = languageCode
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.lokasikuDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setLanguageCode(code: String) {
        context.lokasikuDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun updateProfile(name: String, phone: String, status: String) {
        context.lokasikuDataStore.edit { p ->
            p[Keys.USER_NAME] = name.trim()
            p[Keys.USER_PHONE] = phone.trim()
            p[Keys.USER_STATUS] = status.trim()
        }
    }

    suspend fun setAvatarEmoji(emoji: String) {
        context.lokasikuDataStore.edit { p ->
            p[Keys.USER_AVATAR_EMOJI] = emoji
            p.remove(Keys.USER_AVATAR_URI)
        }
    }

    suspend fun setAvatarUri(uri: String) {
        context.lokasikuDataStore.edit { p ->
            p[Keys.USER_AVATAR_URI] = uri
        }
    }

    suspend fun setSharingEnabled(enabled: Boolean) {
        context.lokasikuDataStore.edit { it[Keys.SHARING_ENABLED] = enabled }
    }

    suspend fun setUpdateInterval(seconds: Int) {
        context.lokasikuDataStore.edit { it[Keys.UPDATE_INTERVAL] = seconds.coerceIn(10, 300) }
    }

    suspend fun setOfflineSmsFallback(enabled: Boolean) {
        context.lokasikuDataStore.edit { it[Keys.OFFLINE_SMS_FALLBACK] = enabled }
    }

    suspend fun setSosTemplate(template: String) {
        context.lokasikuDataStore.edit { it[Keys.SOS_TEMPLATE] = template.trim() }
    }

    suspend fun setVipSubscription(tier: VipTier, billingCycle: String, expiresAtMs: Long) {
        context.lokasikuDataStore.edit { p ->
            p[Keys.VIP_TIER] = tier.key
            p[Keys.VIP_BILLING_CYCLE] = billingCycle
            p[Keys.VIP_EXPIRES_AT] = expiresAtMs
            if (!tier.allowsLowBatteryAlert) p[Keys.LOW_BATTERY_ALERT] = false
            if (!tier.allowsSpeedAlert) p[Keys.SPEED_ALERT_KMH] = 0
            if (!tier.allowsFastGps && (p[Keys.UPDATE_INTERVAL] ?: 30) < 30) {
                p[Keys.UPDATE_INTERVAL] = 30
            }
        }
    }

    suspend fun setLowBatteryAlert(enabled: Boolean) {
        context.lokasikuDataStore.edit { it[Keys.LOW_BATTERY_ALERT] = enabled }
    }

    suspend fun setSpeedAlertKmh(kmh: Int) {
        context.lokasikuDataStore.edit { it[Keys.SPEED_ALERT_KMH] = kmh.coerceIn(0, 180) }
    }

    suspend fun setBgConsent24h(accepted: Boolean) {
        context.lokasikuDataStore.edit { p ->
            p[Keys.BG_CONSENT_24H] = accepted
            p[Keys.BG_CONSENT_AT_MS] = if (accepted) System.currentTimeMillis() else 0L
        }
    }

    suspend fun resetProfileData() {
        context.lokasikuDataStore.edit { p ->
            val keepTheme = p[Keys.THEME_MODE]
            val keepLang = p[Keys.LANGUAGE_CODE]
            p.clear()
            if (keepTheme != null) p[Keys.THEME_MODE] = keepTheme
            if (keepLang != null) p[Keys.LANGUAGE_CODE] = keepLang
        }
    }
}
