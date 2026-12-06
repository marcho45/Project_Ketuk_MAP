package com.chat.ketukprojectmap.data.local

/**
 * Status sinkronisasi offline-first untuk setiap baris data di Room (SQLite).
 * Menggunakan konstanta String agar dapat dipakai langsung di anotasi @Query Room
 * tanpa memerlukan TypeConverter tambahan.
 */
object SyncStatus {
    const val SYNCED = "SYNCED"
    const val PENDING_CREATE = "PENDING_CREATE"
    const val PENDING_UPDATE = "PENDING_UPDATE"
    const val PENDING_DELETE = "PENDING_DELETE"

    fun isPending(status: String): Boolean = status != SYNCED
}
