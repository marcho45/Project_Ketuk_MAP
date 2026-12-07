package com.chat.ketukprojectmap.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.chat.ketukprojectmap.data.local.SyncStatus

@Entity(
    tableName = "user_profiles",
    indices = [Index(value = ["updatedAt"])]
)
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val fullName: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val role: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.SYNCED,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "elders",
    indices = [
        Index(value = ["waliId"]),
        Index(value = ["elderUserId"]),
        Index(value = ["updatedAt"])
    ]
)
data class ElderEntity(
    @PrimaryKey val id: String,
    val waliId: String,
    val elderUserId: String? = null,
    val callName: String = "Oma",
    val fullName: String,
    val age: Int = 65,
    val address: String = "",
    val batteryLevel: Int = 100,
    val lastStatus: String = "NORMAL",
    val lastActiveAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "circle_members",
    indices = [
        Index(value = ["elderId"]),
        Index(value = ["userId"]),
        Index(value = ["updatedAt"])
    ]
)
data class CircleMemberEntity(
    @PrimaryKey val id: String,
    val elderId: String,
    val userId: String? = null,
    val name: String,
    val relation: String = "Anggota",
    val phone: String = "",
    val isLeader: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "guardians",
    indices = [
        Index(value = ["elderId"]),
        Index(value = ["userId"]),
        Index(value = ["updatedAt"])
    ]
)
data class GuardianEntity(
    @PrimaryKey val id: String,
    val elderId: String,
    val userId: String? = null,
    val name: String,
    val phone: String = "",
    val email: String? = null,
    val distanceMeters: Int = 150,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "activity_logs",
    indices = [
        Index(value = ["elderId"]),
        Index(value = ["actorId"]),
        Index(value = ["updatedAt"])
    ]
)
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val elderId: String,
    val actorId: String? = null,
    val title: String,
    val description: String = "",
    val escalationLevel: String = "NORMAL",
    val status: String = "OPEN",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "notifications",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["elderId"]),
        Index(value = ["activityId"]),
        Index(value = ["updatedAt"])
    ]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val elderId: String? = null,
    val activityId: String? = null,
    val title: String,
    val body: String = "",
    val level: String = "NORMAL",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "location_logs",
    indices = [
        Index(value = ["elderId"]),
        Index(value = ["recordedAt"]),
        Index(value = ["updatedAt"])
    ]
)
data class LocationLogEntity(
    @PrimaryKey val id: String,
    val elderId: String,
    val latitude: Double,
    val longitude: Double,
    val addressLabel: String = "",
    val recordedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE,
    val isDeleted: Boolean = false
)
