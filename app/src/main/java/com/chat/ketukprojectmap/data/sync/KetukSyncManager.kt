package com.chat.ketukprojectmap.data.sync

import android.content.Context
import android.util.Log
import com.chat.ketukprojectmap.data.local.KetukDatabase
import com.chat.ketukprojectmap.data.local.SyncStatus
import com.chat.ketukprojectmap.data.local.UserPreferencesDataStore
import com.chat.ketukprojectmap.data.nativehelper.KetukNotificationHelper
import com.chat.ketukprojectmap.data.remote.KetukRemoteDataSource
import com.chat.ketukprojectmap.data.remote.dto.toDto
import com.chat.ketukprojectmap.data.remote.dto.toEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class SyncDisplayStatus {
    SYNCED,
    SYNCING,
    PENDING,
    OFFLINE,
    ERROR
}

data class SyncUiState(
    val isOnline: Boolean = true,
    val pendingCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastError: String? = null,
    val status: SyncDisplayStatus = SyncDisplayStatus.SYNCED
)

sealed interface SyncResult {
    data object Success : SyncResult
    data object SkippedDemo : SyncResult
    data object Offline : SyncResult
    data object Unauthenticated : SyncResult
    data class RetryableError(val cause: Throwable) : SyncResult
}

/**
 * Koordinator sinkronisasi dua arah (Push Pending -> Pull Remote) antara Room dan Supabase.
 *
 * - **Anti-Duplikasi:** Push menggunakan idempotent `upsert` berbasis client UUID (`id`).
 * - **Resolusi Konflik (Last-Write-Wins):** Saat Pull, item lokal dengan `syncStatus != SYNCED`
 *   dan `local.updatedAt > remote.updatedAt` dipertahankan agar edit offline terbaru tidak tertimpa.
 */
class KetukSyncManager(
    context: Context,
    private val database: KetukDatabase,
    private val remote: KetukRemoteDataSource,
    private val userPreferences: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    private val _lastError = MutableStateFlow<String?>(null)

    private val totalPendingCountFlow: Flow<Int> = combine(
        combine(
            database.userProfileDao().observePendingCount(),
            database.elderDao().observePendingCount(),
            database.circleMemberDao().observePendingCount(),
            database.guardianDao().observePendingCount()
        ) { profiles, elders, circle, guardians ->
            profiles + elders + circle + guardians
        },
        combine(
            database.activityLogDao().observePendingCount(),
            database.notificationDao().observePendingCount(),
            database.locationLogDao().observePendingCount()
        ) { activities, notifications, locations ->
            activities + notifications + locations
        }
    ) { groupA, groupB ->
        groupA + groupB
    }

    val syncUiState: StateFlow<SyncUiState> = combine(
        networkMonitor.isOnline,
        totalPendingCountFlow,
        _isSyncing,
        _lastError
    ) { isOnline, pendingCount, isSyncing, lastError ->
        val displayStatus = when {
            !isOnline -> SyncDisplayStatus.OFFLINE
            isSyncing -> SyncDisplayStatus.SYNCING
            lastError != null -> SyncDisplayStatus.ERROR
            pendingCount > 0 -> SyncDisplayStatus.PENDING
            else -> SyncDisplayStatus.SYNCED
        }
        SyncUiState(
            isOnline = isOnline,
            pendingCount = pendingCount,
            isSyncing = isSyncing,
            lastError = lastError,
            status = displayStatus
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = SyncUiState(
            isOnline = networkMonitor.isOnline.value,
            status = if (networkMonitor.isOnline.value) SyncDisplayStatus.SYNCED else SyncDisplayStatus.OFFLINE
        )
    )

    suspend fun syncNow(): SyncResult = syncMutex.withLock {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) {
            return@withLock SyncResult.SkippedDemo
        }
        if (!networkMonitor.isOnline.value) {
            return@withLock SyncResult.Offline
        }

        val userId = try {
            remote.currentUserIdOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengecek sesi auth Supabase sebelum sync", e)
            _lastError.value = "Gagal memeriksa sesi login"
            return@withLock SyncResult.RetryableError(e)
        }

        if (userId.isNullOrBlank()) {
            return@withLock SyncResult.Unauthenticated
        }

        _isSyncing.value = true
        _lastError.value = null

        return@withLock try {
            withContext(Dispatchers.IO) {
                pushPendingChanges()
                pullRemoteUpdates(userId)
                userPreferences.setLastSyncedAt(System.currentTimeMillis())
            }
            SyncResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Sinkronisasi gagal", e)
            _lastError.value = e.localizedMessage ?: "Sinkronisasi tertunda"
            SyncResult.RetryableError(e)
        } finally {
            _isSyncing.value = false
        }
    }

    /**
     * Fase 1 — Push berurutan secara relasional agar bebas pelanggaran Foreign Key:
     * UserProfile -> Elder -> CircleMember & Guardian -> ActivityLog -> Notification & LocationLog.
     */
    private suspend fun pushPendingChanges() {
        // 1. UserProfile
        val profileDao = database.userProfileDao()
        for (entity in profileDao.getPendingSync()) {
            remote.upsertProfile(entity.toDto())
            profileDao.markSynced(entity.id, entity.updatedAt)
        }

        // 2. Elder
        val elderDao = database.elderDao()
        for (entity in elderDao.getPendingSync()) {
            remote.upsertElder(entity.toDto())
            elderDao.markSynced(entity.id, entity.updatedAt)
        }

        // 3. CircleMember & Guardian
        val circleDao = database.circleMemberDao()
        for (entity in circleDao.getPendingSync()) {
            remote.upsertCircleMember(entity.toDto())
            circleDao.markSynced(entity.id, entity.updatedAt)
        }

        val guardianDao = database.guardianDao()
        for (entity in guardianDao.getPendingSync()) {
            remote.upsertGuardian(entity.toDto())
            guardianDao.markSynced(entity.id, entity.updatedAt)
        }

        // 4. ActivityLog
        val activityDao = database.activityLogDao()
        for (entity in activityDao.getPendingSync()) {
            remote.upsertActivityLog(entity.toDto())
            activityDao.markSynced(entity.id, entity.updatedAt)
        }

        // 5. Notification & LocationLog
        val notificationDao = database.notificationDao()
        for (entity in notificationDao.getPendingSync()) {
            remote.upsertNotification(entity.toDto())
            notificationDao.markSynced(entity.id, entity.updatedAt)
        }

        val locationDao = database.locationLogDao()
        for (entity in locationDao.getPendingSync()) {
            remote.upsertLocationLog(entity.toDto())
            locationDao.markSynced(entity.id, entity.updatedAt)
        }
    }

    /**
     * Fase 2 — Pull dari Supabase dengan resolusi konflik Last-Write-Wins (`updatedAt`).
     */
    private suspend fun pullRemoteUpdates(userId: String) {
        // 1. Profile
        val profileDao = database.userProfileDao()
        remote.fetchProfile(userId)?.let { dto ->
            val incoming = dto.toEntity(SyncStatus.SYNCED)
            val local = profileDao.getById(incoming.id)
            if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                profileDao.upsert(incoming)
            }
        }

        // 2. Elders (RLS Supabase otomatis menyaring sesuai akses Wali/Oma/Circle/Penjaga)
        val elderDao = database.elderDao()
        val remoteElders = remote.fetchElders()
        for (dto in remoteElders) {
            val incoming = dto.toEntity(SyncStatus.SYNCED)
            val local = elderDao.getById(incoming.id)
            if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                elderDao.upsert(incoming)
            }
        }

        // Kumpulkan seluruh elderId aktif (hasil remote + cache lokal) untuk pull tabel turunan
        val accessibleElderIds = buildSet {
            remoteElders.filterNot { it.isDeleted }.forEach { add(it.id) }
            elderDao.observeAll().first().forEach { add(it.id) }
        }

        val circleDao = database.circleMemberDao()
        val guardianDao = database.guardianDao()
        val activityDao = database.activityLogDao()
        val locationDao = database.locationLogDao()

        for (elderId in accessibleElderIds) {
            for (dto in remote.fetchCircleMembers(elderId)) {
                val incoming = dto.toEntity(SyncStatus.SYNCED)
                val local = circleDao.getById(incoming.id)
                if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                    circleDao.upsert(incoming)
                }
            }

            for (dto in remote.fetchGuardians(elderId)) {
                val incoming = dto.toEntity(SyncStatus.SYNCED)
                val local = guardianDao.getById(incoming.id)
                if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                    guardianDao.upsert(incoming)
                }
            }

            for (dto in remote.fetchActivityLogs(elderId)) {
                val incoming = dto.toEntity(SyncStatus.SYNCED)
                val local = activityDao.getById(incoming.id)
                if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                    activityDao.upsert(incoming)
                }
            }

            for (dto in remote.fetchLocationLogs(elderId)) {
                val incoming = dto.toEntity(SyncStatus.SYNCED)
                val local = locationDao.getById(incoming.id)
                if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                    locationDao.upsert(incoming)
                }
            }
        }

        // 3. Notifications untuk user aktif + pop-up Android Local Notification untuk notif baru lintas-device
        val notificationDao = database.notificationDao()
        for (dto in remote.fetchNotifications(userId)) {
            val incoming = dto.toEntity(SyncStatus.SYNCED)
            val local = notificationDao.getById(incoming.id)
            val isNewUnreadFromRemote = local == null && !incoming.isRead && !incoming.isDeleted
            if (local == null || !shouldKeepLocal(local.syncStatus, local.updatedAt, incoming.updatedAt)) {
                notificationDao.upsert(incoming)
            }
            if (isNewUnreadFromRemote) {
                KetukNotificationHelper.showAlertNotification(
                    context = appContext,
                    title = incoming.title.ifBlank { "Notifikasi Ketuk" },
                    body = incoming.body.ifBlank { incoming.title },
                    isUrgent = incoming.level.equals("L3", ignoreCase = true) ||
                        incoming.level.equals("L1", ignoreCase = true),
                    notificationId = incoming.id.hashCode()
                )
            }
        }
    }

    /**
     * Last-Write-Wins: pertahankan data lokal bila masih berstatus PENDING_* dan
     * timestamp lokal lebih baru dibandingkan versi remote.
     */
    private fun shouldKeepLocal(
        localSyncStatus: String,
        localUpdatedAt: Long,
        remoteUpdatedAt: Long
    ): Boolean {
        return SyncStatus.isPending(localSyncStatus) && localUpdatedAt > remoteUpdatedAt
    }

    companion object {
        private const val TAG = "KetukSyncManager"
    }
}
