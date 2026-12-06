package com.chat.ketukprojectmap

import android.app.Application
import android.content.Context
import com.chat.ketukprojectmap.data.KetukAppContainer
import com.chat.ketukprojectmap.data.sync.SyncScheduler

/**
 * Entry point Application untuk inisialisasi [KetukAppContainer], pemantauan konektivitas,
 * dan penjadwalan background sync periodik pada flavor `full`.
 */
class KetukApplication : Application() {

    lateinit var appContainer: KetukAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = KetukAppContainer(this)

        if (!com.chat.ketukprojectmap.BuildConfig.DEMO_MODE) {
            appContainer.networkMonitor.start()
            SyncScheduler.schedulePeriodicSync(this)
        }
    }

    companion object {
        fun containerFrom(context: Context): KetukAppContainer {
            return (context.applicationContext as KetukApplication).appContainer
        }
    }
}
