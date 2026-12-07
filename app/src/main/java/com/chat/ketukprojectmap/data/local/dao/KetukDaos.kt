package com.chat.ketukprojectmap.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.chat.ketukprojectmap.data.local.SyncStatus
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.LocationLogEntity
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.data.local.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM user_profiles WHERE id = :id AND isDeleted = 0 LIMIT 1")
    fun observeById(id: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<UserProfileEntity>)

    @Query("SELECT * FROM user_profiles WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<UserProfileEntity>

    @Query("SELECT COUNT(*) FROM user_profiles WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE user_profiles SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE user_profiles SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM user_profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM user_profiles")
    suspend fun clearAll()
}

@Dao
interface ElderDao {
    @Query("SELECT * FROM elders WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ElderEntity>>

    @Query("SELECT * FROM elders WHERE id = :id AND isDeleted = 0 LIMIT 1")
    fun observeById(id: String): Flow<ElderEntity?>

    @Query("SELECT * FROM elders WHERE waliId = :waliId AND isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeByWali(waliId: String): Flow<List<ElderEntity>>

    @Query("SELECT * FROM elders WHERE elderUserId = :elderUserId AND isDeleted = 0 LIMIT 1")
    fun observeByElderUser(elderUserId: String): Flow<ElderEntity?>

    @Query("SELECT * FROM elders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ElderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(elder: ElderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(elders: List<ElderEntity>)

    @Query("SELECT * FROM elders WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<ElderEntity>

    @Query("SELECT COUNT(*) FROM elders WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE elders SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE elders SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM elders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM elders")
    suspend fun clearAll()
}

@Dao
interface CircleMemberDao {
    @Query("SELECT * FROM circle_members WHERE isDeleted = 0 ORDER BY isLeader DESC, createdAt ASC")
    fun observeAll(): Flow<List<CircleMemberEntity>>

    @Query("SELECT * FROM circle_members WHERE elderId = :elderId AND isDeleted = 0 ORDER BY isLeader DESC, createdAt ASC")
    fun observeByElder(elderId: String): Flow<List<CircleMemberEntity>>

    @Query("SELECT * FROM circle_members WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CircleMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(member: CircleMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(members: List<CircleMemberEntity>)

    @Query("SELECT * FROM circle_members WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<CircleMemberEntity>

    @Query("SELECT COUNT(*) FROM circle_members WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE circle_members SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE circle_members SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM circle_members WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM circle_members")
    suspend fun clearAll()
}

@Dao
interface GuardianDao {
    @Query("SELECT * FROM guardians WHERE isDeleted = 0 ORDER BY isActive DESC, distanceMeters ASC")
    fun observeAll(): Flow<List<GuardianEntity>>

    @Query("SELECT * FROM guardians WHERE elderId = :elderId AND isDeleted = 0 ORDER BY isActive DESC, distanceMeters ASC")
    fun observeByElder(elderId: String): Flow<List<GuardianEntity>>

    @Query("SELECT * FROM guardians WHERE userId = :userId AND isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeByUser(userId: String): Flow<List<GuardianEntity>>

    @Query("SELECT * FROM guardians WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GuardianEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(guardian: GuardianEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(guardians: List<GuardianEntity>)

    @Query("SELECT * FROM guardians WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<GuardianEntity>

    @Query("SELECT COUNT(*) FROM guardians WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE guardians SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE guardians SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM guardians WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM guardians")
    suspend fun clearAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE elderId = :elderId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeByElder(elderId: String): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE id = :id AND isDeleted = 0 LIMIT 1")
    fun observeById(id: String): Flow<ActivityLogEntity?>

    @Query("SELECT * FROM activity_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ActivityLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(activity: ActivityLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(activities: List<ActivityLogEntity>)

    @Query("SELECT * FROM activity_logs WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<ActivityLogEntity>

    @Query("SELECT COUNT(*) FROM activity_logs WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE activity_logs SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE activity_logs SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM activity_logs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE userId = :userId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeByUser(userId: String): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0 AND isDeleted = 0")
    fun observeUnreadCount(userId: String): Flow<Int>

    @Query("SELECT * FROM notifications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NotificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isRead = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markRead(id: String, syncStatus: String = SyncStatus.PENDING_UPDATE, updatedAt: Long)

    @Query("UPDATE notifications SET isRead = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE userId = :userId AND isRead = 0 AND isDeleted = 0")
    suspend fun markAllRead(userId: String, syncStatus: String = SyncStatus.PENDING_UPDATE, updatedAt: Long)

    @Query("SELECT * FROM notifications WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<NotificationEntity>

    @Query("SELECT COUNT(*) FROM notifications WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE notifications SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE notifications SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM notifications")
    suspend fun clearAll()
}

@Dao
interface LocationLogDao {
    @Query("SELECT * FROM location_logs WHERE isDeleted = 0 ORDER BY recordedAt DESC")
    fun observeAll(): Flow<List<LocationLogEntity>>

    @Query("SELECT * FROM location_logs WHERE elderId = :elderId AND isDeleted = 0 ORDER BY recordedAt DESC")
    fun observeByElder(elderId: String): Flow<List<LocationLogEntity>>

    @Query("SELECT * FROM location_logs WHERE elderId = :elderId AND recordedAt >= :sinceEpochMillis AND isDeleted = 0 ORDER BY recordedAt DESC")
    fun observeRecentByElder(elderId: String, sinceEpochMillis: Long): Flow<List<LocationLogEntity>>

    @Query("SELECT * FROM location_logs WHERE elderId = :elderId AND isDeleted = 0 ORDER BY recordedAt DESC LIMIT 1")
    fun observeLatestByElder(elderId: String): Flow<LocationLogEntity?>

    @Query("SELECT * FROM location_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocationLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(location: LocationLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(locations: List<LocationLogEntity>)

    @Query("SELECT * FROM location_logs WHERE syncStatus != '${SyncStatus.SYNCED}'")
    suspend fun getPendingSync(): List<LocationLogEntity>

    @Query("SELECT COUNT(*) FROM location_logs WHERE syncStatus != '${SyncStatus.SYNCED}'")
    fun observePendingCount(): Flow<Int>

    @Query("UPDATE location_logs SET syncStatus = '${SyncStatus.SYNCED}', updatedAt = :updatedAt WHERE id = :id")
    suspend fun markSynced(id: String, updatedAt: Long)

    @Query("UPDATE location_logs SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, syncStatus: String = SyncStatus.PENDING_DELETE, updatedAt: Long)

    @Query("DELETE FROM location_logs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM location_logs")
    suspend fun clearAll()
}
