package com.chat.ketukprojectmap.data.repository

import android.content.Context
import com.chat.ketukprojectmap.data.local.KetukDatabase
import com.chat.ketukprojectmap.data.local.SyncStatus
import com.chat.ketukprojectmap.data.local.UserPreferences
import com.chat.ketukprojectmap.data.local.UserPreferencesDataStore
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.LocationLogEntity
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.data.local.entity.UserProfileEntity
import com.chat.ketukprojectmap.data.nativehelper.OmaHeartbeatScheduler
import com.chat.ketukprojectmap.data.remote.KetukRemoteDataSource
import com.chat.ketukprojectmap.data.remote.SupabaseProvider
import com.chat.ketukprojectmap.data.remote.dto.PairingCodeDto
import com.chat.ketukprojectmap.data.remote.dto.TimestampMapper
import com.chat.ketukprojectmap.data.remote.dto.toEntity
import com.chat.ketukprojectmap.data.sync.KetukSyncManager
import com.chat.ketukprojectmap.data.sync.SyncResult
import com.chat.ketukprojectmap.data.sync.SyncScheduler
import com.chat.ketukprojectmap.data.sync.SyncUiState
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Pusat operasi Full CRUD Offline-First untuk seluruh ViewModel aplikasi Ketuk.
 *
 * - **Single Source of Truth:** Semua fungsi `observe*` membaca langsung dari Room DAO.
 * - **Offline-First Write:** Semua operasi Create/Update/Delete menulis ke Room lebih dulu
 *   dengan client-generated UUID, `updatedAt`, dan `SyncStatus.PENDING_*`, lalu otomatis
 *   menjadwalkan sinkronisasi via [SyncScheduler.enqueueImmediateSync].
 */
class KetukRepository(
    context: Context,
    private val database: KetukDatabase,
    private val remote: KetukRemoteDataSource,
    private val syncManager: KetukSyncManager,
    private val userPreferences: UserPreferencesDataStore
) {
    private val appContext = context.applicationContext

    val syncUiState: StateFlow<SyncUiState> = syncManager.syncUiState
    val userPreferencesFlow: Flow<UserPreferences> = userPreferences.userPreferencesFlow

    // =========================================================================
    // READ (Single Source of Truth dari Room DAO)
    // =========================================================================

    fun observeProfile(userId: String): Flow<UserProfileEntity?> =
        database.userProfileDao().observeById(userId)

    fun observeElders(): Flow<List<ElderEntity>> =
        database.elderDao().observeAll()

    fun observeElderById(elderId: String): Flow<ElderEntity?> =
        database.elderDao().observeById(elderId)

    fun observeEldersByWali(waliId: String): Flow<List<ElderEntity>> =
        database.elderDao().observeByWali(waliId)

    fun observeElderByUser(elderUserId: String): Flow<ElderEntity?> =
        database.elderDao().observeByElderUser(elderUserId)

    fun observeCircleMembers(elderId: String): Flow<List<CircleMemberEntity>> =
        database.circleMemberDao().observeByElder(elderId)

    fun observeGuardians(elderId: String): Flow<List<GuardianEntity>> =
        database.guardianDao().observeByElder(elderId)

    fun observeGuardiansByUser(userId: String): Flow<List<GuardianEntity>> =
        database.guardianDao().observeByUser(userId)

    fun observeActivities(elderId: String): Flow<List<ActivityLogEntity>> =
        database.activityLogDao().observeByElder(elderId)

    fun observeActivityById(activityId: String): Flow<ActivityLogEntity?> =
        database.activityLogDao().observeById(activityId)

    fun observeNotifications(userId: String): Flow<List<NotificationEntity>> =
        database.notificationDao().observeByUser(userId)

    fun observeUnreadNotificationCount(userId: String): Flow<Int> =
        database.notificationDao().observeUnreadCount(userId)

    fun observeLocations(elderId: String): Flow<List<LocationLogEntity>> =
        database.locationLogDao().observeByElder(elderId)

    fun observeRecentLocations(elderId: String, days: Int = 7): Flow<List<LocationLogEntity>> {
        val since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.toLong())
        return database.locationLogDao().observeRecentByElder(elderId, since)
    }

    fun observeLatestLocation(elderId: String): Flow<LocationLogEntity?> =
        database.locationLogDao().observeLatestByElder(elderId)

    // =========================================================================
    // WRITE — UserProfile
    // =========================================================================

    suspend fun saveProfile(
        id: String,
        fullName: String? = null,
        phone: String? = null,
        email: String? = null,
        role: String? = null
    ): UserProfileEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = database.userProfileDao().getById(id)
        val syncStatus = if (existing == null) SyncStatus.PENDING_CREATE else SyncStatus.PENDING_UPDATE

        val entity = UserProfileEntity(
            id = id,
            fullName = fullName ?: existing?.fullName,
            phone = phone ?: existing?.phone,
            email = email ?: existing?.email,
            role = role ?: existing?.role,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = syncStatus,
            isDeleted = false
        )
        database.userProfileDao().upsert(entity)
        userPreferences.saveUserSession(
            userId = entity.id,
            userEmail = entity.email,
            userName = entity.fullName,
            userRole = entity.role
        )
        enqueueSync()
        entity
    }

    // =========================================================================
    // WRITE — Elder
    // =========================================================================

    suspend fun createOrUpdateElder(
        id: String? = null,
        waliId: String,
        elderUserId: String? = null,
        callName: String = "Oma",
        fullName: String,
        age: Int,
        address: String = "",
        batteryLevel: Int = 100,
        lastStatus: String = "NORMAL",
        lastActiveAt: Long? = null
    ): ElderEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val targetId = id ?: UUID.randomUUID().toString()
        val existing = database.elderDao().getById(targetId)
        val syncStatus = if (existing == null) SyncStatus.PENDING_CREATE else SyncStatus.PENDING_UPDATE

        val entity = ElderEntity(
            id = targetId,
            waliId = waliId,
            elderUserId = elderUserId ?: existing?.elderUserId,
            callName = callName.trim().ifEmpty { "Oma" },
            fullName = fullName.trim(),
            age = age,
            address = address.trim(),
            batteryLevel = batteryLevel.coerceIn(0, 100),
            lastStatus = lastStatus,
            lastActiveAt = lastActiveAt ?: existing?.lastActiveAt,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = syncStatus,
            isDeleted = false
        )
        database.elderDao().upsert(entity)
        userPreferences.setActiveElderId(entity.id)
        enqueueSync()
        entity
    }

    suspend fun deleteElder(elderId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.elderDao().softDelete(
            id = elderId,
            syncStatus = SyncStatus.PENDING_DELETE,
            updatedAt = now
        )
        enqueueSync()
    }

    // =========================================================================
    // WRITE — CircleMember
    // =========================================================================

    suspend fun addCircleMember(
        elderId: String,
        name: String,
        relation: String = "Anggota",
        phone: String = "",
        isLeader: Boolean = false,
        userId: String? = null
    ): CircleMemberEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = CircleMemberEntity(
            id = UUID.randomUUID().toString(),
            elderId = elderId,
            userId = userId,
            name = name.trim(),
            relation = relation.trim().ifEmpty { "Anggota" },
            phone = phone.trim(),
            isLeader = isLeader,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_CREATE,
            isDeleted = false
        )
        database.circleMemberDao().upsert(entity)
        enqueueSync()
        entity
    }

    suspend fun updateCircleMember(
        id: String,
        name: String,
        relation: String,
        phone: String,
        isLeader: Boolean
    ): CircleMemberEntity? = withContext(Dispatchers.IO) {
        val existing = database.circleMemberDao().getById(id) ?: return@withContext null
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            name = name.trim(),
            relation = relation.trim().ifEmpty { existing.relation },
            phone = phone.trim(),
            isLeader = isLeader,
            updatedAt = now,
            syncStatus = if (existing.syncStatus == SyncStatus.PENDING_CREATE) {
                SyncStatus.PENDING_CREATE
            } else {
                SyncStatus.PENDING_UPDATE
            }
        )
        database.circleMemberDao().upsert(updated)
        enqueueSync()
        updated
    }

    suspend fun deleteCircleMember(memberId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.circleMemberDao().softDelete(
            id = memberId,
            syncStatus = SyncStatus.PENDING_DELETE,
            updatedAt = now
        )
        enqueueSync()
    }

    // =========================================================================
    // WRITE — Guardian
    // =========================================================================

    suspend fun upsertGuardian(
        id: String? = null,
        elderId: String,
        name: String,
        phone: String = "",
        email: String? = null,
        distanceMeters: Int = 150,
        isActive: Boolean = true,
        userId: String? = null
    ): GuardianEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val targetId = id ?: UUID.randomUUID().toString()
        val existing = database.guardianDao().getById(targetId)
        val syncStatus = if (existing == null) SyncStatus.PENDING_CREATE else SyncStatus.PENDING_UPDATE
        val cleanEmail = email?.trim()?.lowercase()?.ifBlank { null }

        val entity = GuardianEntity(
            id = targetId,
            elderId = elderId,
            userId = userId ?: existing?.userId,
            name = name.trim(),
            phone = phone.trim(),
            email = cleanEmail ?: existing?.email,
            distanceMeters = distanceMeters.coerceAtLeast(0),
            isActive = isActive,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = syncStatus,
            isDeleted = false
        )
        database.guardianDao().upsert(entity)
        enqueueSync()
        entity
    }

    suspend fun deleteGuardian(guardianId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.guardianDao().softDelete(
            id = guardianId,
            syncStatus = SyncStatus.PENDING_DELETE,
            updatedAt = now
        )
        enqueueSync()
    }

    // =========================================================================
    // WRITE — ActivityLog
    // =========================================================================

    suspend fun createActivityLog(
        elderId: String,
        actorId: String? = null,
        title: String,
        description: String = "",
        escalationLevel: String = "NORMAL",
        status: String = "OPEN"
    ): ActivityLogEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = ActivityLogEntity(
            id = UUID.randomUUID().toString(),
            elderId = elderId,
            actorId = actorId,
            title = title.trim(),
            description = description.trim(),
            escalationLevel = escalationLevel,
            status = status,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_CREATE,
            isDeleted = false
        )
        database.activityLogDao().upsert(entity)
        enqueueSync()
        entity
    }

    suspend fun updateActivityStatus(
        activityId: String,
        newStatus: String,
        escalationLevel: String? = null
    ): ActivityLogEntity? = withContext(Dispatchers.IO) {
        val existing = database.activityLogDao().getById(activityId) ?: return@withContext null
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            status = newStatus,
            escalationLevel = escalationLevel ?: existing.escalationLevel,
            updatedAt = now,
            syncStatus = if (existing.syncStatus == SyncStatus.PENDING_CREATE) {
                SyncStatus.PENDING_CREATE
            } else {
                SyncStatus.PENDING_UPDATE
            }
        )
        database.activityLogDao().upsert(updated)
        enqueueSync()
        updated
    }

    suspend fun deleteActivityLog(activityId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.activityLogDao().softDelete(
            id = activityId,
            syncStatus = SyncStatus.PENDING_DELETE,
            updatedAt = now
        )
        enqueueSync()
    }

    // =========================================================================
    // WRITE — Notification
    // =========================================================================

    suspend fun createNotification(
        userId: String,
        elderId: String? = null,
        activityId: String? = null,
        title: String,
        body: String = "",
        level: String = "NORMAL"
    ): NotificationEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = NotificationEntity(
            id = UUID.randomUUID().toString(),
            userId = userId,
            elderId = elderId,
            activityId = activityId,
            title = title.trim(),
            body = body.trim(),
            level = level,
            isRead = false,
            createdAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_CREATE,
            isDeleted = false
        )
        database.notificationDao().upsert(entity)
        enqueueSync()
        entity
    }

    suspend fun markNotificationRead(notificationId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.notificationDao().markRead(
            id = notificationId,
            syncStatus = SyncStatus.PENDING_UPDATE,
            updatedAt = now
        )
        enqueueSync()
    }

    suspend fun markAllNotificationsRead(userId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.notificationDao().markAllRead(
            userId = userId,
            syncStatus = SyncStatus.PENDING_UPDATE,
            updatedAt = now
        )
        enqueueSync()
    }

    suspend fun deleteNotification(notificationId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.notificationDao().softDelete(
            id = notificationId,
            syncStatus = SyncStatus.PENDING_DELETE,
            updatedAt = now
        )
        enqueueSync()
    }

    // =========================================================================
    // WRITE — LocationLog
    // =========================================================================

    suspend fun addLocationLog(
        elderId: String,
        latitude: Double,
        longitude: Double,
        addressLabel: String = ""
    ): LocationLogEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = LocationLogEntity(
            id = UUID.randomUUID().toString(),
            elderId = elderId,
            latitude = latitude,
            longitude = longitude,
            addressLabel = addressLabel.trim(),
            recordedAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_CREATE,
            isDeleted = false
        )
        database.locationLogDao().upsert(entity)
        enqueueSync()
        entity
    }

    // =========================================================================
    // PAIRING CODES (QR Wali <-> Oma/Opa)
    // =========================================================================

    suspend fun generatePairingCode(
        elderId: String,
        createdBy: String,
        expiresInMinutes: Long = 15L
    ): PairingCodeDto? = withContext(Dispatchers.IO) {
        val expiresAtMillis = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(expiresInMinutes)
        val dto = PairingCodeDto(
            id = UUID.randomUUID().toString(),
            elderId = elderId,
            code = buildRandomPairingCode(),
            createdBy = createdBy,
            expiresAt = TimestampMapper.toIsoString(expiresAtMillis)
        )
        remote.createPairingCode(dto)
    }

    suspend fun fetchPairingCode(code: String): PairingCodeDto? = withContext(Dispatchers.IO) {
        remote.fetchPairingCodeByCode(code)
    }

    suspend fun claimPairingCode(
        code: String,
        userId: String
    ): PairingCodeDto? = withContext(Dispatchers.IO) {
        val claimed = remote.claimPairingCode(code = code, userId = userId)
        if (claimed != null) {
            userPreferences.setActiveElderId(claimed.elderId)
            syncManager.syncNow()
        }
        claimed
    }

    // =========================================================================
    // SYNC & SESSION HELPERS
    // =========================================================================

    /** Membaca sesi tersimpan di DataStore untuk mendukung startup offline. */
    suspend fun getCachedUserPreferences(): UserPreferences =
        userPreferences.userPreferencesFlow.first()

    /**
     * Menyelaraskan sesi user Supabase aktif ke DataStore & Room lalu memicu sync awal.
     * Tidak melakukan apa pun saat `BuildConfig.DEMO_MODE == true`.
     */
    suspend fun syncAuthenticatedUser(
        roleOverride: String? = null,
        fullNameOverride: String? = null,
        phoneOverride: String? = null
    ) = withContext(Dispatchers.IO) {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) return@withContext

        val auth = SupabaseProvider.client.auth
        runCatching { auth.awaitInitialization() }
        val authUser = auth.currentUserOrNull()
        val cached = userPreferences.userPreferencesFlow.first()

        val userId = authUser?.id ?: cached.userId ?: return@withContext

        // Cegah data akun lama di Room memblokir sync akun baru (error RLS 403 / FK 409)
        val isUserSwitched = cached.userId != null && cached.userId != userId
        if (isUserSwitched) {
            database.clearAllTables()
            userPreferences.setActiveElderId(null)
        }
        val effectiveCached = if (isUserSwitched) null else cached

        val metaFullName = authUser?.userMetadata?.get("full_name")?.jsonPrimitive?.contentOrNull
            ?: authUser?.userMetadata?.get("name")?.jsonPrimitive?.contentOrNull
        val metaPhone = authUser?.userMetadata?.get("phone")?.jsonPrimitive?.contentOrNull

        val remoteProfile = runCatching { remote.fetchProfile(userId) }.getOrNull()
        val localProfile = database.userProfileDao().getById(userId)

        val resolvedEmail = authUser?.email ?: remoteProfile?.email ?: localProfile?.email ?: effectiveCached?.userEmail
        val resolvedName = fullNameOverride?.trim()?.ifBlank { null }
            ?: remoteProfile?.fullName?.ifBlank { null }
            ?: metaFullName?.ifBlank { null }
            ?: localProfile?.fullName
            ?: effectiveCached?.userName
        val resolvedPhone = phoneOverride?.trim()?.ifBlank { null }
            ?: remoteProfile?.phone?.ifBlank { null }
            ?: metaPhone?.ifBlank { null }
            ?: localProfile?.phone
            ?: effectiveCached?.userPhoneOrNull()
        val resolvedRole = roleOverride
            ?: remoteProfile?.role
            ?: localProfile?.role
            ?: effectiveCached?.userRole

        val hasLocalOverride = roleOverride != null || fullNameOverride != null || phoneOverride != null
        val now = System.currentTimeMillis()
        val profileEntity = if (remoteProfile != null && !hasLocalOverride) {
            remoteProfile.toEntity(SyncStatus.SYNCED).copy(
                email = resolvedEmail ?: remoteProfile.email,
                fullName = resolvedName ?: remoteProfile.fullName,
                phone = resolvedPhone ?: remoteProfile.phone,
                role = resolvedRole ?: remoteProfile.role
            )
        } else {
            UserProfileEntity(
                id = userId,
                fullName = resolvedName,
                phone = resolvedPhone,
                email = resolvedEmail,
                role = resolvedRole,
                createdAt = localProfile?.createdAt ?: now,
                updatedAt = now,
                syncStatus = if (hasLocalOverride || remoteProfile == null) {
                    SyncStatus.PENDING_UPDATE
                } else {
                    SyncStatus.SYNCED
                },
                isDeleted = false
            )
        }

        database.userProfileDao().upsert(profileEntity)
        userPreferences.saveUserSession(
            userId = userId,
            userEmail = resolvedEmail,
            userName = resolvedName,
            userRole = resolvedRole
        )

        if (hasLocalOverride) {
            enqueueSync()
        }
        runCatching { syncManager.syncNow() }
    }

    private fun UserPreferences.userPhoneOrNull(): String? = null

    /** Memicu sinkronisasi langsung (dipakai saat startup / selesai login). */
    suspend fun triggerSyncNow(): SyncResult = syncManager.syncNow()

    /** Menghapus seluruh cache Room & sesi DataStore saat logout agar akun berikutnya bersih. */
    suspend fun clearLocalDataOnLogout() = withContext(Dispatchers.IO) {
        SyncScheduler.cancelAllSync(appContext)
        OmaHeartbeatScheduler.cancel(appContext)
        database.locationLogDao().clearAll()
        database.notificationDao().clearAll()
        database.activityLogDao().clearAll()
        database.guardianDao().clearAll()
        database.circleMemberDao().clearAll()
        database.elderDao().clearAll()
        database.userProfileDao().clearAll()
        userPreferences.clearSession()
    }

    private fun enqueueSync() {
        SyncScheduler.enqueueImmediateSync(appContext)
    }

    private fun buildRandomPairingCode(): String {
        val sb = StringBuilder("KETUK-")
        repeat(6) {
            sb.append(PAIRING_ALPHABET[random.nextInt(PAIRING_ALPHABET.length)])
        }
        return sb.toString()
    }

    companion object {
        private const val PAIRING_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val random = SecureRandom()
    }
}
