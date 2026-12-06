package com.chat.ketukprojectmap.data.remote.dto

import com.chat.ketukprojectmap.data.local.SyncStatus
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.LocationLogEntity
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.data.local.entity.UserProfileEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Helper konversi timestamp ISO-8601 (Supabase timestamptz) <-> epoch millis (Long).
 * Aman untuk minSdk = 26 (menggunakan java.time.Instant & OffsetDateTime bawaan API 26+).
 */
object TimestampMapper {
    fun toIsoString(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()

    fun toIsoStringOrNull(epochMillis: Long?): String? =
        epochMillis?.let { Instant.ofEpochMilli(it).toString() }

    fun toEpochMillis(isoString: String?, fallback: Long = System.currentTimeMillis()): Long {
        return toEpochMillisOrNull(isoString) ?: fallback
    }

    fun toEpochMillisOrNull(isoString: String?): Long? {
        if (isoString.isNullOrBlank()) return null
        val trimmed = isoString.trim().replace(' ', 'T')
        val normalized = when {
            trimmed.endsWith("+00") -> "${trimmed}:00"
            trimmed.endsWith("-00") -> "${trimmed}:00"
            else -> trimmed
        }
        return runCatching { OffsetDateTime.parse(normalized).toInstant().toEpochMilli() }
            .recoverCatching { Instant.parse(normalized).toEpochMilli() }
            .getOrNull()
    }
}

// ============================================================================
// Remote DTOs (snake_case sesuai kolom PostgreSQL Supabase)
// ============================================================================

@Serializable
data class UserProfileDto(
    @SerialName("id") val id: String,
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("phone") val phone: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("role") val role: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class ElderDto(
    @SerialName("id") val id: String,
    @SerialName("wali_id") val waliId: String,
    @SerialName("elder_user_id") val elderUserId: String? = null,
    @SerialName("call_name") val callName: String = "Oma",
    @SerialName("full_name") val fullName: String,
    @SerialName("age") val age: Int = 65,
    @SerialName("address") val address: String = "",
    @SerialName("battery_level") val batteryLevel: Int = 100,
    @SerialName("last_status") val lastStatus: String = "NORMAL",
    @SerialName("last_active_at") val lastActiveAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

@Serializable
data class CircleMemberDto(
    @SerialName("id") val id: String,
    @SerialName("elder_id") val elderId: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("name") val name: String,
    @SerialName("relation") val relation: String = "Anggota",
    @SerialName("phone") val phone: String = "",
    @SerialName("is_leader") val isLeader: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

@Serializable
data class GuardianDto(
    @SerialName("id") val id: String,
    @SerialName("elder_id") val elderId: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("name") val name: String,
    @SerialName("phone") val phone: String = "",
    @SerialName("email") val email: String? = null,
    @SerialName("distance_meters") val distanceMeters: Int = 150,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

@Serializable
data class PairingCodeDto(
    @SerialName("id") val id: String,
    @SerialName("elder_id") val elderId: String,
    @SerialName("code") val code: String,
    @SerialName("created_by") val createdBy: String,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("claimed_by") val claimedBy: String? = null,
    @SerialName("claimed_at") val claimedAt: String? = null
)

@Serializable
data class ActivityLogDto(
    @SerialName("id") val id: String,
    @SerialName("elder_id") val elderId: String,
    @SerialName("actor_id") val actorId: String? = null,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("escalation_level") val escalationLevel: String = "NORMAL",
    @SerialName("status") val status: String = "OPEN",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

@Serializable
data class NotificationDto(
    @SerialName("id") val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("elder_id") val elderId: String? = null,
    @SerialName("activity_id") val activityId: String? = null,
    @SerialName("title") val title: String,
    @SerialName("body") val body: String = "",
    @SerialName("level") val level: String = "NORMAL",
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

@Serializable
data class LocationLogDto(
    @SerialName("id") val id: String,
    @SerialName("elder_id") val elderId: String,
    @SerialName("latitude") val latitude: Double,
    @SerialName("longitude") val longitude: Double,
    @SerialName("address_label") val addressLabel: String = "",
    @SerialName("recorded_at") val recordedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

// ============================================================================
// Bidirectional Extension Mappers (Entity <-> DTO)
// ============================================================================

fun UserProfileEntity.toDto(): UserProfileDto = UserProfileDto(
    id = id,
    fullName = fullName,
    phone = phone,
    email = email,
    role = role,
    createdAt = TimestampMapper.toIsoString(createdAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt)
)

fun UserProfileDto.toEntity(syncStatus: String = SyncStatus.SYNCED): UserProfileEntity = UserProfileEntity(
    id = id,
    fullName = fullName,
    phone = phone,
    email = email,
    role = role,
    createdAt = TimestampMapper.toEpochMillis(createdAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = false
)

fun ElderEntity.toDto(): ElderDto = ElderDto(
    id = id,
    waliId = waliId,
    elderUserId = elderUserId,
    callName = callName,
    fullName = fullName,
    age = age,
    address = address,
    batteryLevel = batteryLevel,
    lastStatus = lastStatus,
    lastActiveAt = TimestampMapper.toIsoStringOrNull(lastActiveAt),
    createdAt = TimestampMapper.toIsoString(createdAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt),
    isDeleted = isDeleted
)

fun ElderDto.toEntity(syncStatus: String = SyncStatus.SYNCED): ElderEntity = ElderEntity(
    id = id,
    waliId = waliId,
    elderUserId = elderUserId,
    callName = callName,
    fullName = fullName,
    age = age,
    address = address,
    batteryLevel = batteryLevel,
    lastStatus = lastStatus,
    lastActiveAt = TimestampMapper.toEpochMillisOrNull(lastActiveAt),
    createdAt = TimestampMapper.toEpochMillis(createdAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = isDeleted
)

fun CircleMemberEntity.toDto(): CircleMemberDto = CircleMemberDto(
    id = id,
    elderId = elderId,
    userId = userId,
    name = name,
    relation = relation,
    phone = phone,
    isLeader = isLeader,
    createdAt = TimestampMapper.toIsoString(createdAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt),
    isDeleted = isDeleted
)

fun CircleMemberDto.toEntity(syncStatus: String = SyncStatus.SYNCED): CircleMemberEntity = CircleMemberEntity(
    id = id,
    elderId = elderId,
    userId = userId,
    name = name,
    relation = relation,
    phone = phone,
    isLeader = isLeader,
    createdAt = TimestampMapper.toEpochMillis(createdAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = isDeleted
)

fun GuardianEntity.toDto(): GuardianDto = GuardianDto(
    id = id,
    elderId = elderId,
    userId = userId,
    name = name,
    phone = phone,
    email = email,
    distanceMeters = distanceMeters,
    isActive = isActive,
    createdAt = TimestampMapper.toIsoString(createdAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt),
    isDeleted = isDeleted
)

fun GuardianDto.toEntity(syncStatus: String = SyncStatus.SYNCED): GuardianEntity = GuardianEntity(
    id = id,
    elderId = elderId,
    userId = userId,
    name = name,
    phone = phone,
    email = email,
    distanceMeters = distanceMeters,
    isActive = isActive,
    createdAt = TimestampMapper.toEpochMillis(createdAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = isDeleted
)

fun ActivityLogEntity.toDto(): ActivityLogDto = ActivityLogDto(
    id = id,
    elderId = elderId,
    actorId = actorId,
    title = title,
    description = description,
    escalationLevel = escalationLevel,
    status = status,
    createdAt = TimestampMapper.toIsoString(createdAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt),
    isDeleted = isDeleted
)

fun ActivityLogDto.toEntity(syncStatus: String = SyncStatus.SYNCED): ActivityLogEntity = ActivityLogEntity(
    id = id,
    elderId = elderId,
    actorId = actorId,
    title = title,
    description = description,
    escalationLevel = escalationLevel,
    status = status,
    createdAt = TimestampMapper.toEpochMillis(createdAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = isDeleted
)

fun NotificationEntity.toDto(): NotificationDto = NotificationDto(
    id = id,
    userId = userId,
    elderId = elderId,
    activityId = activityId,
    title = title,
    body = body,
    level = level,
    isRead = isRead,
    createdAt = TimestampMapper.toIsoString(createdAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt),
    isDeleted = isDeleted
)

fun NotificationDto.toEntity(syncStatus: String = SyncStatus.SYNCED): NotificationEntity = NotificationEntity(
    id = id,
    userId = userId,
    elderId = elderId,
    activityId = activityId,
    title = title,
    body = body,
    level = level,
    isRead = isRead,
    createdAt = TimestampMapper.toEpochMillis(createdAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = isDeleted
)

fun LocationLogEntity.toDto(): LocationLogDto = LocationLogDto(
    id = id,
    elderId = elderId,
    latitude = latitude,
    longitude = longitude,
    addressLabel = addressLabel,
    recordedAt = TimestampMapper.toIsoString(recordedAt),
    updatedAt = TimestampMapper.toIsoString(updatedAt),
    isDeleted = isDeleted
)

fun LocationLogDto.toEntity(syncStatus: String = SyncStatus.SYNCED): LocationLogEntity = LocationLogEntity(
    id = id,
    elderId = elderId,
    latitude = latitude,
    longitude = longitude,
    addressLabel = addressLabel,
    recordedAt = TimestampMapper.toEpochMillis(recordedAt),
    updatedAt = TimestampMapper.toEpochMillis(updatedAt),
    syncStatus = syncStatus,
    isDeleted = isDeleted
)
