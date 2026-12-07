package com.chat.ketukprojectmap.data.remote

import com.chat.ketukprojectmap.data.remote.dto.ActivityLogDto
import com.chat.ketukprojectmap.data.remote.dto.CircleMemberDto
import com.chat.ketukprojectmap.data.remote.dto.ElderDto
import com.chat.ketukprojectmap.data.remote.dto.GuardianDto
import com.chat.ketukprojectmap.data.remote.dto.LocationLogDto
import com.chat.ketukprojectmap.data.remote.dto.NotificationDto
import com.chat.ketukprojectmap.data.remote.dto.PairingCodeDto
import com.chat.ketukprojectmap.data.remote.dto.TimestampMapper
import com.chat.ketukprojectmap.data.remote.dto.UserProfileDto
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order

/**
 * Remote Data Source yang membungkus Supabase Postgrest untuk seluruh 8 tabel Ketuk.
 * Semua operasi dilindungi oleh [com.chat.ketukprojectmap.BuildConfig.DEMO_MODE] sehingga
 * client Supabase tidak pernah diinisialisasi maupun dipanggil pada flavor `demo`.
 */
class KetukRemoteDataSource {

    private val isDemoMode: Boolean
        get() = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE

    private val postgrest
        get() = SupabaseProvider.client.postgrest

    /** Mengembalikan UUID user yang sedang login di Supabase, atau null jika demo/belum login. */
    suspend fun currentUserIdOrNull(): String? {
        if (isDemoMode) return null
        val auth = SupabaseProvider.client.auth
        auth.awaitInitialization()
        return auth.currentUserOrNull()?.id
    }

    // ===== 1. profiles =====

    suspend fun upsertProfile(dto: UserProfileDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_PROFILES).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchProfile(userId: String): UserProfileDto? {
        if (isDemoMode) return null
        return postgrest.from(TABLE_PROFILES)
            .select {
                filter { eq("id", userId) }
            }
            .decodeSingleOrNull<UserProfileDto>()
    }

    // ===== 2. elders =====

    suspend fun upsertElder(dto: ElderDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_ELDERS).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchElders(): List<ElderDto> {
        if (isDemoMode) return emptyList()
        return postgrest.from(TABLE_ELDERS)
            .select {
                order("updated_at", Order.DESCENDING)
            }
            .decodeList<ElderDto>()
    }

    // ===== 3. circle_members =====

    suspend fun upsertCircleMember(dto: CircleMemberDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_CIRCLE_MEMBERS).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchCircleMembers(elderId: String): List<CircleMemberDto> {
        if (isDemoMode) return emptyList()
        return postgrest.from(TABLE_CIRCLE_MEMBERS)
            .select {
                filter { eq("elder_id", elderId) }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<CircleMemberDto>()
    }

    // ===== 4. guardians =====

    suspend fun upsertGuardian(dto: GuardianDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_GUARDIANS).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchGuardians(elderId: String): List<GuardianDto> {
        if (isDemoMode) return emptyList()
        return postgrest.from(TABLE_GUARDIANS)
            .select {
                filter { eq("elder_id", elderId) }
                order("distance_meters", Order.ASCENDING)
            }
            .decodeList<GuardianDto>()
    }

    // ===== 5. activity_logs =====

    suspend fun upsertActivityLog(dto: ActivityLogDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_ACTIVITY_LOGS).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchActivityLogs(elderId: String): List<ActivityLogDto> {
        if (isDemoMode) return emptyList()
        return postgrest.from(TABLE_ACTIVITY_LOGS)
            .select {
                filter { eq("elder_id", elderId) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<ActivityLogDto>()
    }

    // ===== 6. notifications =====

    suspend fun upsertNotification(dto: NotificationDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_NOTIFICATIONS).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchNotifications(userId: String): List<NotificationDto> {
        if (isDemoMode) return emptyList()
        return postgrest.from(TABLE_NOTIFICATIONS)
            .select {
                filter { eq("user_id", userId) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<NotificationDto>()
    }

    // ===== 7. location_logs =====

    suspend fun upsertLocationLog(dto: LocationLogDto) {
        if (isDemoMode) return
        postgrest.from(TABLE_LOCATION_LOGS).upsert(dto) {
            onConflict = "id"
        }
    }

    suspend fun fetchLocationLogs(elderId: String): List<LocationLogDto> {
        if (isDemoMode) return emptyList()
        return postgrest.from(TABLE_LOCATION_LOGS)
            .select {
                filter { eq("elder_id", elderId) }
                order("recorded_at", Order.DESCENDING)
            }
            .decodeList<LocationLogDto>()
    }

    // ===== 8. pairing_codes =====

    suspend fun createPairingCode(dto: PairingCodeDto): PairingCodeDto? {
        if (isDemoMode) return dto
        return postgrest.from(TABLE_PAIRING_CODES)
            .upsert(dto) {
                onConflict = "id"
                select()
            }
            .decodeSingleOrNull<PairingCodeDto>()
    }

    suspend fun fetchPairingCodeByCode(code: String): PairingCodeDto? {
        if (isDemoMode) return null
        return postgrest.from(TABLE_PAIRING_CODES)
            .select {
                filter { eq("code", code.trim()) }
            }
            .decodeSingleOrNull<PairingCodeDto>()
    }

    suspend fun claimPairingCode(code: String, userId: String): PairingCodeDto? {
        if (isDemoMode) return null
        val claimedAtIso = TimestampMapper.toIsoString(System.currentTimeMillis())
        return postgrest.from(TABLE_PAIRING_CODES)
            .update({
                set("claimed_by", userId)
                set("claimed_at", claimedAtIso)
            }) {
                filter {
                    eq("code", code.trim())
                    exact("claimed_by", null)
                }
                select()
            }
            .decodeSingleOrNull<PairingCodeDto>()
    }

    companion object {
        private const val TABLE_PROFILES = "profiles"
        private const val TABLE_ELDERS = "elders"
        private const val TABLE_CIRCLE_MEMBERS = "circle_members"
        private const val TABLE_GUARDIANS = "guardians"
        private const val TABLE_ACTIVITY_LOGS = "activity_logs"
        private const val TABLE_NOTIFICATIONS = "notifications"
        private const val TABLE_LOCATION_LOGS = "location_logs"
        private const val TABLE_PAIRING_CODES = "pairing_codes"
    }
}
