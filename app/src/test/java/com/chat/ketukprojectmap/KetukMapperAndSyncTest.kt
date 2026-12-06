package com.chat.ketukprojectmap

import com.chat.ketukprojectmap.data.local.SyncStatus
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.LocationLogEntity
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.data.local.entity.UserProfileEntity
import com.chat.ketukprojectmap.data.remote.dto.TimestampMapper
import com.chat.ketukprojectmap.data.remote.dto.toDto
import com.chat.ketukprojectmap.data.remote.dto.toEntity
import com.chat.ketukprojectmap.ui.components.QrBitmapGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test untuk konversi TimestampMapper (ISO-8601 <-> epoch millis),
 * mapper Entity <-> DTO seluruh entitas utama, aturan Last-Write-Wins / SyncStatus,
 * dan parser payload QR Pairing.
 */
class KetukMapperAndSyncTest {

    @Test
    fun timestampMapper_roundTripEpochMillisAndIso8601() {
        val originalEpoch = 1_765_046_117_000L // 2025-12-06T18:35:17Z
        val iso = TimestampMapper.toIsoString(originalEpoch)
        val parsed = TimestampMapper.toEpochMillis(iso, fallback = -1L)

        assertEquals(originalEpoch, parsed)
        assertNull(TimestampMapper.toIsoStringOrNull(null))
        assertNull(TimestampMapper.toEpochMillisOrNull(null))
        assertNull(TimestampMapper.toEpochMillisOrNull("   "))
        assertNull(TimestampMapper.toEpochMillisOrNull("not-a-timestamp"))
    }

    @Test
    fun timestampMapper_normalizesPostgresSpaceAndShortOffset() {
        val postgresFormat = "2026-12-06 18:35:17.250+00"
        val isoStandard = "2026-12-06T18:35:17.250Z"

        val parsedPg = TimestampMapper.toEpochMillis(postgresFormat, fallback = -1L)
        val parsedIso = TimestampMapper.toEpochMillis(isoStandard, fallback = -2L)

        assertEquals(parsedIso, parsedPg)
        assertTrue(parsedPg > 0L)
    }

    @Test
    fun userProfile_entityDtoRoundTripPreservesFields() {
        val now = 1_765_046_200_000L
        val entity = UserProfileEntity(
            id = "11111111-1111-1111-1111-111111111111",
            fullName = "Nanda Valeri",
            phone = "081234567890",
            email = "wali@ketuk.app",
            role = "wali",
            createdAt = now - 5_000L,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPDATE,
            isDeleted = false
        )

        val roundTripped = entity.toDto().toEntity(SyncStatus.SYNCED)

        assertEquals(entity.id, roundTripped.id)
        assertEquals(entity.fullName, roundTripped.fullName)
        assertEquals(entity.phone, roundTripped.phone)
        assertEquals(entity.email, roundTripped.email)
        assertEquals(entity.role, roundTripped.role)
        assertEquals(entity.createdAt, roundTripped.createdAt)
        assertEquals(entity.updatedAt, roundTripped.updatedAt)
        assertEquals(SyncStatus.SYNCED, roundTripped.syncStatus)
    }

    @Test
    fun elder_entityDtoRoundTripPreservesFields() {
        val now = 1_765_046_300_000L
        val entity = ElderEntity(
            id = "22222222-2222-2222-2222-222222222222",
            waliId = "11111111-1111-1111-1111-111111111111",
            elderUserId = "33333333-3333-3333-3333-333333333333",
            callName = "Oma",
            fullName = "Sri Diyas Anjarwati",
            age = 67,
            address = "Jl. Syeckh Nawawi Albantani 13",
            batteryLevel = 84,
            lastStatus = "NORMAL",
            lastActiveAt = now - 60_000L,
            createdAt = now - 120_000L,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_CREATE,
            isDeleted = false
        )

        val roundTripped = entity.toDto().toEntity()

        assertEquals(entity.id, roundTripped.id)
        assertEquals(entity.waliId, roundTripped.waliId)
        assertEquals(entity.elderUserId, roundTripped.elderUserId)
        assertEquals(entity.callName, roundTripped.callName)
        assertEquals(entity.fullName, roundTripped.fullName)
        assertEquals(67, roundTripped.age)
        assertEquals(84, roundTripped.batteryLevel)
        assertEquals(entity.lastActiveAt, roundTripped.lastActiveAt)
        assertEquals(entity.updatedAt, roundTripped.updatedAt)
    }

    @Test
    fun guardian_entityDtoRoundTripPreservesEmailForAutoLink() {
        val now = 1_765_046_400_000L
        val entity = GuardianEntity(
            id = "44444444-4444-4444-4444-444444444444",
            elderId = "22222222-2222-2222-2222-222222222222",
            userId = null,
            name = "Markolintang",
            phone = "081355557777",
            email = "penjaga@ketuk.app",
            distanceMeters = 170,
            isActive = true,
            createdAt = now - 10_000L,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_CREATE,
            isDeleted = false
        )

        val dto = entity.toDto()
        assertEquals("penjaga@ketuk.app", dto.email)

        val roundTripped = dto.toEntity()
        assertEquals(entity.id, roundTripped.id)
        assertEquals(entity.name, roundTripped.name)
        assertEquals(entity.phone, roundTripped.phone)
        assertEquals("penjaga@ketuk.app", roundTripped.email)
        assertEquals(170, roundTripped.distanceMeters)
        assertTrue(roundTripped.isActive)
    }

    @Test
    fun circleActivityNotificationLocation_entityDtoRoundTrip() {
        val now = 1_765_046_500_000L

        val circle = CircleMemberEntity(
            id = "55555555-5555-5555-5555-555555555555",
            elderId = "22222222-2222-2222-2222-222222222222",
            name = "Mama",
            relation = "Anak",
            phone = "081200001111",
            isLeader = false,
            createdAt = now,
            updatedAt = now
        )
        assertEquals(circle.name, circle.toDto().toEntity().name)

        val activity = ActivityLogEntity(
            id = "66666666-6666-6666-6666-666666666666",
            elderId = "22222222-2222-2222-2222-222222222222",
            actorId = "11111111-1111-1111-1111-111111111111",
            title = "Oma membutuhkan bantuan!",
            description = "Tombol darurat ditekan",
            escalationLevel = "L3",
            status = "NEEDS_HELP",
            createdAt = now,
            updatedAt = now
        )
        val actRt = activity.toDto().toEntity()
        assertEquals("L3", actRt.escalationLevel)
        assertEquals("NEEDS_HELP", actRt.status)

        val notif = NotificationEntity(
            id = "77777777-7777-7777-7777-777777777777",
            userId = "11111111-1111-1111-1111-111111111111",
            elderId = activity.elderId,
            activityId = activity.id,
            title = "Darurat L3",
            body = "Segera cek Oma",
            level = "L3",
            isRead = false,
            createdAt = now,
            updatedAt = now
        )
        val notifRt = notif.toDto().toEntity()
        assertEquals(notif.activityId, notifRt.activityId)
        assertFalse(notifRt.isRead)

        val loc = LocationLogEntity(
            id = "88888888-8888-8888-8888-888888888888",
            elderId = activity.elderId,
            latitude = -6.241586,
            longitude = 106.628515,
            addressLabel = "Gading Serpong, Tangerang",
            recordedAt = now,
            updatedAt = now
        )
        val locRt = loc.toDto().toEntity()
        assertEquals(-6.241586, locRt.latitude, 0.000001)
        assertEquals(106.628515, locRt.longitude, 0.000001)
        assertEquals("Gading Serpong, Tangerang", locRt.addressLabel)
    }

    @Test
    fun syncStatus_andLastWriteWinsConflictResolution() {
        assertFalse(SyncStatus.isPending(SyncStatus.SYNCED))
        assertTrue(SyncStatus.isPending(SyncStatus.PENDING_CREATE))
        assertTrue(SyncStatus.isPending(SyncStatus.PENDING_UPDATE))
        assertTrue(SyncStatus.isPending(SyncStatus.PENDING_DELETE))

        // Helper mencerminkan aturan LWW di KetukSyncManager:
        // Remote menang bila lokal sudah SYNCED atau remoteUpdatedAt > localUpdatedAt.
        fun shouldRemoteOverwriteLocal(
            localSyncStatus: String,
            localUpdatedAt: Long,
            remoteUpdatedAt: Long
        ): Boolean {
            if (!SyncStatus.isPending(localSyncStatus)) return true
            return remoteUpdatedAt > localUpdatedAt
        }

        // Kasus 1: Lokal PENDING_UPDATE lebih baru -> lokal dipertahankan
        assertFalse(shouldRemoteOverwriteLocal(SyncStatus.PENDING_UPDATE, localUpdatedAt = 2000L, remoteUpdatedAt = 1500L))
        // Kasus 2: Lokal PENDING_UPDATE sama waktunya -> lokal dipertahankan
        assertFalse(shouldRemoteOverwriteLocal(SyncStatus.PENDING_UPDATE, localUpdatedAt = 2000L, remoteUpdatedAt = 2000L))
        // Kasus 3: Remote lebih baru -> remote menang (Last-Write-Wins)
        assertTrue(shouldRemoteOverwriteLocal(SyncStatus.PENDING_UPDATE, localUpdatedAt = 2000L, remoteUpdatedAt = 2500L))
        // Kasus 4: Lokal sudah SYNCED -> remote selalu diperbarui
        assertTrue(shouldRemoteOverwriteLocal(SyncStatus.SYNCED, localUpdatedAt = 2000L, remoteUpdatedAt = 1500L))
    }

    @Test
    fun qrPayload_buildAndExtractPairingCode() {
        val payload = QrBitmapGenerator.buildPayload("KETUK-AB12CD")
        assertEquals("ketuk://pair?code=KETUK-AB12CD", payload)
        assertEquals("KETUK-AB12CD", QrBitmapGenerator.extractPairingCode(payload))
        assertEquals("KETUK-99XZ10", QrBitmapGenerator.extractPairingCode("  ketuk-99xz10  "))
        assertNull(QrBitmapGenerator.extractPairingCode("https://example.com/other"))
    }
}
