package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AppSettingsDao
import com.example.data.local.dao.CallHistoryDao
import com.example.data.local.dao.FavoriteContactDao
import com.example.data.local.dao.LocalContactDao
import com.example.data.local.dao.SipAccountDao
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.CallHistoryEntity
import com.example.data.local.entity.FavoriteContactEntity
import com.example.data.local.entity.LocalContactEntity
import com.example.data.local.entity.SipAccountEntity

@Database(
    entities = [
        SipAccountEntity::class,
        CallHistoryEntity::class,
        FavoriteContactEntity::class,
        LocalContactEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sipAccountDao(): SipAccountDao
    abstract fun callHistoryDao(): CallHistoryDao
    abstract fun favoriteContactDao(): FavoriteContactDao
    abstract fun localContactDao(): LocalContactDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        private const val DATABASE_NAME = "codecloud_dial.db"

        // Placeholder template for future schema upgrades without destructive loss
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN askBeforeCall INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN defaultCallMode TEXT NOT NULL DEFAULT 'SIP'")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
