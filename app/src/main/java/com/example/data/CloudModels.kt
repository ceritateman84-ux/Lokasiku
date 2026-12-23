package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String,
    auth: FirebaseAuth,
) {
    val user = auth.currentUser
    val payload = JSONObject().apply {
        put("error", error.message ?: error::class.java.simpleName)
        put("operationType", operationType.name)
        put("path", path)
        put("authInfo", JSONObject().apply {
            put("userId", user?.uid ?: "null")
            put("email", user?.email ?: "null")
            put("emailVerified", user?.isEmailVerified ?: false)
        })
    }
    Log.e("FirestoreError", payload.toString(), error)
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phoneNormalized: String = "",
    val phoneDisplay: String = "",
    val avatarEmoji: String = "🧑",
    val statusNote: String = "",
    val sharingEnabled: Boolean = true,
    val bgConsent24h: Boolean = false,
    val friendUids: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val speedMps: Double? = null,
    val batteryPercent: Int? = null,
    val charging: Boolean? = null,
    val online: Boolean = false,
    val sosActive: Boolean = false,
    val sosMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendInvite(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromPhone: String = "",
    val fromAvatarEmoji: String = "🧑",
    val toPhone: String = "",
    val toUid: String? = null,
    val toName: String? = null,
    val toAvatarEmoji: String? = null,
    val status: String = "pending", // pending | accepted | declined
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudActivityEvent(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerAvatarEmoji: String = "🧑",
    val type: String = "CHECK_IN", // SOS | CHECK_IN | ZONE_ENTER | ZONE_EXIT | LOW_BATTERY | SPEED_ALERT | SAFE | SYSTEM
    val title: String = "",
    val detail: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val resolved: Boolean = true,
    val visibleToUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
