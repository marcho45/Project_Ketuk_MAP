package com.chat.ketukprojectmap.data.nativehelper

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chat.ketukprojectmap.KetukApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Worker berkala (tiap 15 menit) khusus perangkat Oma/Opa pada flavor `full`.
 * Membaca level baterai asli (+ koordinat GPS bila izin diberikan), memperbarui
 * `ElderEntity` & menambahkan `LocationLogEntity` ke Room lalu otomatis sync ke Supabase.
 */
class OmaHeartbeatWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) {
            return Result.success()
        }

        val app = applicationContext as? KetukApplication ?: return Result.failure()
        val repository = app.appContainer.repository

        return try {
            val prefs = repository.getCachedUserPreferences()
            if (prefs.userId.isNullOrBlank() || prefs.userRole != "oma_opa") {
                return Result.success()
            }

            val elders = repository.observeElders().first()
            val elder = elders.firstOrNull { it.elderUserId == prefs.userId }
                ?: elders.firstOrNull { it.id == prefs.activeElderId }
                ?: elders.firstOrNull()
                ?: return Result.success()

            val batteryLevel = BatteryHelper.getBatteryPercentage(applicationContext)
            val location = LocationHelper.getCurrentLocation(applicationContext)

            repository.createOrUpdateElder(
                id = elder.id,
                waliId = elder.waliId,
                elderUserId = elder.elderUserId ?: prefs.userId,
                callName = elder.callName,
                fullName = elder.fullName,
                age = elder.age,
                address = location?.addressLabel?.ifBlank { elder.address } ?: elder.address,
                batteryLevel = batteryLevel,
                lastStatus = elder.lastStatus,
                lastActiveAt = System.currentTimeMillis()
            )

            if (location != null) {
                repository.addLocationLog(
                    elderId = elder.id,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    addressLabel = location.addressLabel
                )
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

object OmaHeartbeatScheduler {
    private const val UNIQUE_OMA_HEARTBEAT = "ketuk_oma_heartbeat"

    fun schedule(context: Context) {
        if (com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) return

        val request = PeriodicWorkRequestBuilder<OmaHeartbeatWorker>(15L, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_OMA_HEARTBEAT,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(UNIQUE_OMA_HEARTBEAT)
    }
}
