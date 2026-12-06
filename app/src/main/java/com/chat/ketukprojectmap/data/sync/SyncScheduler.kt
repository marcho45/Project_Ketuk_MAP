package com.chat.ketukprojectmap.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Penjadwal sinkronisasi otomatis berbasis WorkManager.
 * Tidak menjadwalkan pekerjaan apa pun ketika `BuildConfig.DEMO_MODE == true`.
 */
object SyncScheduler {

    private const val UNIQUE_IMMEDIATE_SYNC = "ketuk_immediate_sync"
    private const val UNIQUE_PERIODIC_SYNC = "ketuk_periodic_sync"

    private val connectedConstraints: Constraints
        get() = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    /**
     * Menjadwalkan sinkronisasi satu kali segera setelah perangkat terhubung internet.
     * Menggunakan [ExistingWorkPolicy.APPEND_OR_REPLACE] agar perubahan baru saat sync berjalan
     * tetap ikut terdorong pada siklus berikutnya tanpa membatalkan push yang sedang berlangsung.
     */
    fun enqueueImmediateSync(context: Context) {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) return

        val request = OneTimeWorkRequestBuilder<KetukSyncWorker>()
            .setConstraints(connectedConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(
                UNIQUE_IMMEDIATE_SYNC,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
    }

    /** Menjadwalkan sinkronisasi periodik setiap 15 menit saat perangkat online. */
    fun schedulePeriodicSync(context: Context) {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) return

        val request = PeriodicWorkRequestBuilder<KetukSyncWorker>(15L, TimeUnit.MINUTES)
            .setConstraints(connectedConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_SYNC,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
    }

    /** Membatalkan antrean sync terjadwal (mis. saat user logout). */
    fun cancelAllSync(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(UNIQUE_IMMEDIATE_SYNC)
        wm.cancelUniqueWork(UNIQUE_PERIODIC_SYNC)
    }
}
