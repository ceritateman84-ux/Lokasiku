package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "family_members")
data class FamilyMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String,
    val avatarEmoji: String = "🧑",
    val statusNote: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val batteryPercent: Int? = null,
    val online: Boolean = false,
    val emergencyContact: Boolean = true,
    val lastSeenMs: Long = System.currentTimeMillis(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "safe_zones")
data class SafeZone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val icon: String = "🏠",
    /** "place" or "watch" */
    val type: String = "place",
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 200f,
    val active: Boolean = true,
    val currentlyInside: Boolean? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** "SOS", "ZONE_ENTER", "ZONE_EXIT", "CHECK_IN", "MEMBER", "ZONE" */
    val type: String,
    val title: String,
    val detail: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val resolved: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "sos_alerts")
data class SosAlert(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val message: String,
    val latitude: Double?,
    val longitude: Double?,
    val recipientsCsv: String,
    /** "active" or "safe" */
    val status: String = "active",
    val createdAtMs: Long = System.currentTimeMillis(),
    val resolvedAtMs: Long? = null
)
