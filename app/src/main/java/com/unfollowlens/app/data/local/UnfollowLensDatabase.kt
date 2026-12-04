package com.unfollowlens.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SnapshotEntity::class,
        SnapshotAccountEntity::class,
        WhitelistedAccountEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class UnfollowLensDatabase : RoomDatabase() {

    abstract fun dao(): UnfollowLensDao

    companion object {
        @Volatile
        private var INSTANCE: UnfollowLensDatabase? = null

        fun getInstance(context: Context): UnfollowLensDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UnfollowLensDatabase::class.java,
                    "unfollow_lens.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
