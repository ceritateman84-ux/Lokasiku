package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.PhoneUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = getDatabase(context),
        auth = Firebase.auth
    )

    companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_INVITES = "friend_invites"
        const val COLLECTION_ACTIVITY = "activity_feed"
        private const val TAG = "CloudRepository"

        fun getDatabase(context: Context): FirebaseFirestore {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            return FirebaseFirestore.getInstance(databaseId)
        }
    }

    private fun currentUid(): String? = auth.currentUser?.uid

    fun observeOwnProfile(uid: String): Flow<CloudUserProfile?> {
        if (uid.isBlank()) return flowOf(null)
        return db.collection(COLLECTION_USERS).document(uid)
            .snapshots()
            .map { snap ->
                snap.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { e ->
                if (e is CancellationException) throw e
                val fse = generateSequence(e) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fse?.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Log.w(TAG, "observeOwnProfile error", e)
                }
                throw e
            }
    }

    /**
     * Real-time stream of accepted friends using a single-field array-contains query
     * (zero composite index required).
     */
    fun observeFriends(uid: String): Flow<List<CloudUserProfile>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection(COLLECTION_USERS)
            .whereArrayContains("friendUids", uid)
            .snapshots()
            .map { snap: QuerySnapshot ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.filter { it.userId != uid && it.userId.isNotBlank() }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
    }

    /**
     * Real-time stream of friend invites addressed to the user's normalized WhatsApp phone number.
     */
    fun observeIncomingInvites(phoneNormalized: String): Flow<List<FriendInvite>> {
        if (phoneNormalized.length < 6) return flowOf(emptyList())
        return db.collection(COLLECTION_INVITES)
            .whereEqualTo("toPhone", phoneNormalized)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FriendInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.filter { it.status == "pending" }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
    }

    /**
     * Real-time stream of friend invites sent by the current user.
     */
    fun observeOutgoingInvites(uid: String): Flow<List<FriendInvite>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection(COLLECTION_INVITES)
            .whereEqualTo("fromUid", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        FriendInvite::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
    }

    /**
     * Real-time shared activity feed visible to the current user (self + connected friends).
     * Single-field array-contains query sorted client-side by createdAt descending.
     */
    fun observeSharedActivity(uid: String): Flow<List<CloudActivityEvent>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection(COLLECTION_ACTIVITY)
            .whereArrayContains("visibleToUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudActivityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .take(150)
            }
    }

    suspend fun upsertProfile(
        name: String,
        phoneRaw: String,
        avatarEmoji: String,
        statusNote: String,
        sharingEnabled: Boolean,
        bgConsent24h: Boolean,
        latitude: Double? = null,
        longitude: Double? = null,
        accuracyMeters: Double? = null,
        speedMps: Double? = null,
        batteryPercent: Int? = null,
        charging: Boolean? = null,
        online: Boolean = true,
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Belum masuk akun"))
        val phoneNorm = PhoneUtils.normalizePhone(phoneRaw)
        if (phoneNorm.length < 6) {
            return Result.failure(IllegalArgumentException("Nomor WhatsApp tidak valid"))
        }
        val phoneDisplay = PhoneUtils.formatPhoneDisplay(phoneRaw).take(24)
        val safeName = name.trim().ifBlank { "Pengguna" }.take(60)
        val path = "$COLLECTION_USERS/$uid"
        return try {
            val docRef = db.collection(COLLECTION_USERS).document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "name" to safeName,
                    "phoneNormalized" to phoneNorm,
                    "phoneDisplay" to phoneDisplay,
                    "avatarEmoji" to avatarEmoji.ifBlank { "🧑" }.take(16),
                    "statusNote" to statusNote.trim().take(120),
                    "sharingEnabled" to sharingEnabled,
                    "bgConsent24h" to bgConsent24h,
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                    updates["latitude"] = latitude.coerceIn(-90.0, 90.0)
                    updates["longitude"] = longitude.coerceIn(-180.0, 180.0)
                }
                accuracyMeters?.takeIf { it.isFinite() }?.let { updates["accuracyMeters"] = it.coerceIn(0.0, 50000.0) }
                speedMps?.takeIf { it.isFinite() }?.let { updates["speedMps"] = it.coerceIn(0.0, 300.0) }
                batteryPercent?.let { updates["batteryPercent"] = it.coerceIn(0, 100) }
                charging?.let { updates["charging"] = it }
                docRef.update(updates.filterValues { it != null }).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to safeName,
                    "phoneNormalized" to phoneNorm,
                    "phoneDisplay" to phoneDisplay,
                    "avatarEmoji" to avatarEmoji.ifBlank { "🧑" }.take(16),
                    "statusNote" to statusNote.trim().take(120),
                    "sharingEnabled" to sharingEnabled,
                    "bgConsent24h" to bgConsent24h,
                    "friendUids" to emptyList<String>(),
                    "online" to online,
                    "sosActive" to false,
                    "sosMessage" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                    payload["latitude"] = latitude.coerceIn(-90.0, 90.0)
                    payload["longitude"] = longitude.coerceIn(-180.0, 180.0)
                }
                accuracyMeters?.takeIf { it.isFinite() }?.let { payload["accuracyMeters"] = it.coerceIn(0.0, 50000.0) }
                speedMps?.takeIf { it.isFinite() }?.let { payload["speedMps"] = it.coerceIn(0.0, 300.0) }
                batteryPercent?.let { payload["batteryPercent"] = it.coerceIn(0, 100) }
                charging?.let { payload["charging"] = it }
                docRef.set(payload.filterValues { it != null }, SetOptions.merge()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun updateLiveTelemetry(
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Float?,
        speedMps: Float?,
        batteryPercent: Int?,
        charging: Boolean?,
        sharingEnabled: Boolean,
        bgConsent24h: Boolean,
        online: Boolean = true,
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Belum masuk akun"))
        val path = "$COLLECTION_USERS/$uid"
        return try {
            val updates = mutableMapOf<String, Any?>(
                "sharingEnabled" to sharingEnabled,
                "bgConsent24h" to bgConsent24h,
                "online" to online,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (sharingEnabled && latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
                updates["latitude"] = latitude.coerceIn(-90.0, 90.0)
                updates["longitude"] = longitude.coerceIn(-180.0, 180.0)
            }
            if (sharingEnabled && accuracyMeters != null && accuracyMeters.isFinite()) {
                updates["accuracyMeters"] = accuracyMeters.toDouble().coerceIn(0.0, 50000.0)
            }
            if (sharingEnabled && speedMps != null && speedMps.isFinite()) {
                updates["speedMps"] = speedMps.toDouble().coerceIn(0.0, 300.0)
            }
            batteryPercent?.let { updates["batteryPercent"] = it.coerceIn(0, 100) }
            charging?.let { updates["charging"] = it }
            db.collection(COLLECTION_USERS).document(uid)
                .update(updates.filterValues { it != null })
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun updateSosState(
        sosActive: Boolean,
        sosMessage: String,
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Belum masuk akun"))
        val path = "$COLLECTION_USERS/$uid"
        return try {
            db.collection(COLLECTION_USERS).document(uid).update(
                mapOf(
                    "sosActive" to sosActive,
                    "sosMessage" to sosMessage.take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun setOnline(online: Boolean): Result<Unit> {
        val uid = currentUid() ?: return Result.success(Unit)
        val path = "$COLLECTION_USERS/$uid"
        return try {
            db.collection(COLLECTION_USERS).document(uid).update(
                mapOf(
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    /**
     * Sends a deterministic friend invite addressed to targetPhoneRaw.
     * Even if the recipient has not signed up yet, they will immediately receive the notification
     * the moment they sign in and register that WhatsApp number.
     */
    suspend fun sendFriendInvite(
        fromName: String,
        fromPhoneRaw: String,
        fromAvatarEmoji: String,
        targetPhoneRaw: String,
    ): Result<FriendInvite> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu"))
        val fromPhone = PhoneUtils.normalizePhone(fromPhoneRaw)
        val toPhone = PhoneUtils.normalizePhone(targetPhoneRaw)
        if (fromPhone.length < 6) {
            return Result.failure(IllegalArgumentException("Lengkapi nomor WhatsApp kamu di Profil terlebih dahulu"))
        }
        if (toPhone.length < 6) {
            return Result.failure(IllegalArgumentException("Nomor WhatsApp teman tidak valid"))
        }
        if (fromPhone == toPhone) {
            return Result.failure(IllegalArgumentException("Tidak bisa menambahkan nomor sendiri"))
        }
        val inviteId = "${uid}_${toPhone}"
        val path = "$COLLECTION_INVITES/$inviteId"
        return try {
            val docRef = db.collection(COLLECTION_INVITES).document(inviteId)
            val existing = docRef.get().await()
            val safeName = fromName.trim().ifBlank { "Teman" }.take(60)
            val safeEmoji = fromAvatarEmoji.ifBlank { "🧑" }.take(16)
            if (existing.exists()) {
                val status = existing.getString("status") ?: "pending"
                if (status == "accepted") {
                    return Result.failure(IllegalStateException("Sudah terhubung sebagai teman"))
                }
                if (status == "declined") {
                    docRef.update(
                        mapOf(
                            "fromName" to safeName,
                            "fromAvatarEmoji" to safeEmoji,
                            "status" to "pending",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else {
                val payload = mapOf(
                    "fromUid" to uid,
                    "fromName" to safeName,
                    "fromPhone" to fromPhone,
                    "fromAvatarEmoji" to safeEmoji,
                    "toPhone" to toPhone,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(
                FriendInvite(
                    id = inviteId,
                    fromUid = uid,
                    fromName = safeName,
                    fromPhone = fromPhone,
                    fromAvatarEmoji = safeEmoji,
                    toPhone = toPhone,
                    status = "pending",
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    /**
     * Atomically accepts a friend invite:
     * 1. Marks /friend_invites/{id} status = "accepted" with recipient details
     * 2. Adds sender UID to my friendUids
     * 3. Adds my UID to sender's friendUids (validated by getAfter() in firestore.rules)
     */
    suspend fun acceptFriendInvite(
        invite: FriendInvite,
        myName: String,
        myAvatarEmoji: String,
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Belum masuk akun"))
        val inviteId = invite.id.ifBlank { "${invite.fromUid}_${invite.toPhone}" }
        val path = "$COLLECTION_INVITES/$inviteId"
        return try {
            val batch = db.batch()
            val inviteRef = db.collection(COLLECTION_INVITES).document(inviteId)
            val myRef = db.collection(COLLECTION_USERS).document(uid)
            val senderRef = db.collection(COLLECTION_USERS).document(invite.fromUid)

            batch.update(
                inviteRef,
                mapOf(
                    "status" to "accepted",
                    "toUid" to uid,
                    "toName" to myName.trim().ifBlank { "Teman" }.take(60),
                    "toAvatarEmoji" to myAvatarEmoji.ifBlank { "🧑" }.take(16),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                myRef,
                mapOf(
                    "friendUids" to FieldValue.arrayUnion(invite.fromUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                senderRef,
                mapOf(
                    "friendUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun declineFriendInvite(
        invite: FriendInvite,
        myName: String,
        myAvatarEmoji: String,
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Belum masuk akun"))
        val inviteId = invite.id.ifBlank { "${invite.fromUid}_${invite.toPhone}" }
        val path = "$COLLECTION_INVITES/$inviteId"
        return try {
            db.collection(COLLECTION_INVITES).document(inviteId).update(
                mapOf(
                    "status" to "declined",
                    "toUid" to uid,
                    "toName" to myName.trim().ifBlank { "Teman" }.take(60),
                    "toAvatarEmoji" to myAvatarEmoji.ifBlank { "🧑" }.take(16),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun cancelOutgoingInvite(inviteId: String): Result<Unit> {
        val path = "$COLLECTION_INVITES/$inviteId"
        return try {
            db.collection(COLLECTION_INVITES).document(inviteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Belum masuk akun"))
        val path = "$COLLECTION_USERS/$uid"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection(COLLECTION_USERS).document(uid),
                mapOf(
                    "friendUids" to FieldValue.arrayRemove(friendUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection(COLLECTION_USERS).document(friendUid),
                mapOf(
                    "friendUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun publishActivityEvent(
        ownerName: String,
        ownerAvatarEmoji: String,
        type: String,
        title: String,
        detail: String,
        latitude: Double? = null,
        longitude: Double? = null,
        resolved: Boolean = true,
        friendUids: List<String> = emptyList(),
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.success(Unit)
        val allowedTypes = setOf(
            "SOS", "CHECK_IN", "ZONE_ENTER", "ZONE_EXIT",
            "LOW_BATTERY", "SPEED_ALERT", "SAFE", "SYSTEM"
        )
        val safeType = if (type in allowedTypes) type else "SYSTEM"
        val eventId = "evt_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "$COLLECTION_ACTIVITY/$eventId"
        val visible = (listOf(uid) + friendUids).distinct().take(51)
        return try {
            val payload = mutableMapOf<String, Any?>(
                "ownerUid" to uid,
                "ownerName" to ownerName.trim().ifBlank { "Teman" }.take(60),
                "ownerAvatarEmoji" to ownerAvatarEmoji.ifBlank { "🧑" }.take(16),
                "type" to safeType,
                "title" to title.trim().ifBlank { safeType }.take(120),
                "detail" to detail.trim().take(300),
                "resolved" to resolved,
                "visibleToUids" to visible,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (latitude != null && longitude != null) {
                payload["latitude"] = latitude.coerceIn(-90.0, 90.0)
                payload["longitude"] = longitude.coerceIn(-180.0, 180.0)
            }
            db.collection(COLLECTION_ACTIVITY).document(eventId)
                .set(payload.filterValues { it != null })
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(e)
        }
    }

    suspend fun resolveOwnActiveSosEvents(): Result<Unit> {
        val uid = currentUid() ?: return Result.success(Unit)
        return try {
            val snap = db.collection(COLLECTION_ACTIVITY)
                .whereArrayContains("visibleToUids", uid)
                .get()
                .await()
            val batch = db.batch()
            var count = 0
            snap.documents.forEach { doc ->
                if (doc.getString("ownerUid") == uid &&
                    doc.getString("type") == "SOS" &&
                    doc.getBoolean("resolved") == false
                ) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "resolved" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    count++
                }
            }
            if (count > 0) batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, COLLECTION_ACTIVITY, auth)
            Result.failure(e)
        }
    }
}
