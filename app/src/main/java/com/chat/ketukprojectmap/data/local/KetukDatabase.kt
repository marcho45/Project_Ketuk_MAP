package com.chat.ketukprojectmap.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.chat.ketukprojectmap.data.local.dao.ActivityLogDao
import com.chat.ketukprojectmap.data.local.dao.CircleMemberDao
import com.chat.ketukprojectmap.data.local.dao.ElderDao
import com.chat.ketukprojectmap.data.local.dao.GuardianDao
import com.chat.ketukprojectmap.data.local.dao.LocationLogDao
import com.chat.ketukprojectmap.data.local.dao.NotificationDao
import com.chat.ketukprojectmap.data.local.dao.UserProfileDao
import com.chat.ketukprojectmap.data.local.entity.ActivityLogEntity
import com.chat.ketukprojectmap.data.local.entity.CircleMemberEntity
import com.chat.ketukprojectmap.data.local.entity.ElderEntity
import com.chat.ketukprojectmap.data.local.entity.GuardianEntity
import com.chat.ketukprojectmap.data.local.entity.LocationLogEntity
import com.chat.ketukprojectmap.data.local.entity.NotificationEntity
import com.chat.ketukprojectmap.data.local.entity.UserProfileEntity

@Database(
    entities = [
        UserProfileEntity::class,
        ElderEntity::class,
        CircleMemberEntity::class,
        GuardianEntity::class,
        ActivityLogEntity::class,
        NotificationEntity::class,
        LocationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KetukDatabase : RoomDatabase() {

    abstract fun userProfileDao(): UserProfileDao
    abstract fun elderDao(): ElderDao
    abstract fun circleMemberDao(): CircleMemberDao
    abstract fun guardianDao(): GuardianDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun notificationDao(): NotificationDao
    abstract fun locationLogDao(): LocationLogDao

    companion object {
        private const val DATABASE_NAME = "ketuk_offline.db"

        @Volatile
        private var INSTANCE: KetukDatabase? = null

        fun getInstance(context: Context): KetukDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KetukDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
