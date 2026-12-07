package com.chat.ketukprojectmap.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.chat.ketukprojectmap.KetukApplication

/**
 * Worker latar belakang (WorkManager) untuk menjalankan sinkronisasi otomatis Room <-> Supabase.
 */
class KetukSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) {
            return Result.success()
        }

        val app = applicationContext as? KetukApplication
            ?: return Result.failure()

        return when (app.appContainer.syncManager.syncNow()) {
            SyncResult.Success,
            SyncResult.SkippedDemo,
            SyncResult.Unauthenticated -> Result.success()

            SyncResult.Offline,
            is SyncResult.RetryableError -> {
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 5
    }
}
