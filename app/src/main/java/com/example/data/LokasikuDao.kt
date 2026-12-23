package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LokasikuDao {
    // Family Members
    @Query("SELECT * FROM family_members ORDER BY emergencyContact DESC, name ASC")
    fun observeMembers(): Flow<List<FamilyMember>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: FamilyMember): Long

    @Update
    suspend fun updateMember(member: FamilyMember)

    @Delete
    suspend fun deleteMember(member: FamilyMember)

    @Query("DELETE FROM family_members")
    suspend fun clearMembers()

    // Safe Zones
    @Query("SELECT * FROM safe_zones ORDER BY active DESC, createdAtMs DESC")
    fun observeZones(): Flow<List<SafeZone>>

    @Query("SELECT * FROM safe_zones")
    suspend fun getAllZonesOnce(): List<SafeZone>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZone(zone: SafeZone): Long

    @Update
    suspend fun updateZone(zone: SafeZone)

    @Delete
    suspend fun deleteZone(zone: SafeZone)

    @Query("DELETE FROM safe_zones")
    suspend fun clearZones()

    // Activity Logs
    @Query("SELECT * FROM activity_logs ORDER BY createdAtMs DESC LIMIT 200")
    fun observeLogs(): Flow<List<ActivityLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLog): Long

    @Query("UPDATE activity_logs SET resolved = 1 WHERE type = 'SOS'")
    suspend fun markAllSosLogsResolved()

    @Query("DELETE FROM activity_logs")
    suspend fun clearLogs()

    // SOS Alerts
    @Query("SELECT * FROM sos_alerts WHERE status = 'active' ORDER BY createdAtMs DESC LIMIT 1")
    fun observeActiveSos(): Flow<SosAlert?>

    @Query("SELECT * FROM sos_alerts ORDER BY createdAtMs DESC LIMIT 50")
    fun observeSosHistory(): Flow<List<SosAlert>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSos(alert: SosAlert): Long

    @Query("UPDATE sos_alerts SET status = 'safe', resolvedAtMs = :resolvedAt WHERE status = 'active'")
    suspend fun resolveAllActiveSos(resolvedAt: Long)

    @Query("DELETE FROM sos_alerts")
    suspend fun clearSosAlerts()
}
