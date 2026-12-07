package com.chat.ketukprojectmap.data

import android.content.Context
import com.chat.ketukprojectmap.data.local.KetukDatabase
import com.chat.ketukprojectmap.data.local.UserPreferencesDataStore
import com.chat.ketukprojectmap.data.remote.KetukRemoteDataSource
import com.chat.ketukprojectmap.data.repository.KetukRepository
import com.chat.ketukprojectmap.data.sync.KetukSyncManager
import com.chat.ketukprojectmap.data.sync.NetworkMonitor
import com.chat.ketukprojectmap.data.sync.SyncScheduler

/**
 * Manual Dependency Injection Container tingkat aplikasi (Clean MVVM).
 * Menyimpan singleton Room Database, DataStore, NetworkMonitor, RemoteDataSource,
 * SyncManager, dan KetukRepository.
 */
class KetukAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: KetukDatabase by lazy {
        KetukDatabase.getInstance(appContext)
    }

    val userPreferences: UserPreferencesDataStore by lazy {
        UserPreferencesDataStore(appContext)
    }

    val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(
            context = appContext,
            onReconnect = { SyncScheduler.enqueueImmediateSync(appContext) }
        )
    }

    val remoteDataSource: KetukRemoteDataSource by lazy {
        KetukRemoteDataSource()
    }

    val syncManager: KetukSyncManager by lazy {
        KetukSyncManager(
            context = appContext,
            database = database,
            remote = remoteDataSource,
            userPreferences = userPreferences,
            networkMonitor = networkMonitor
        )
    }

    val repository: KetukRepository by lazy {
        KetukRepository(
            context = appContext,
            database = database,
            remote = remoteDataSource,
            syncManager = syncManager,
            userPreferences = userPreferences
        )
    }
}
