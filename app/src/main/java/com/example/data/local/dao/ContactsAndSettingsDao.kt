package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.FavoriteContactEntity
import com.example.data.local.entity.LocalContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteContactDao {
    @Query("SELECT * FROM favorite_contacts ORDER BY displayName COLLATE NOCASE ASC")
    fun observeAllFavorites(): Flow<List<FavoriteContactEntity>>

    @Query("SELECT * FROM favorite_contacts WHERE contactKey = :contactKey LIMIT 1")
    suspend fun getByContactKey(contactKey: String): FavoriteContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteContactEntity)

    @Query("DELETE FROM favorite_contacts WHERE contactKey = :contactKey")
    suspend fun deleteByContactKey(contactKey: String)
}

@Dao
interface LocalContactDao {
    @Query("SELECT * FROM local_contacts ORDER BY displayName COLLATE NOCASE ASC")
    fun observeLocalContacts(): Flow<List<LocalContactEntity>>

    @Query("SELECT * FROM local_contacts ORDER BY displayName COLLATE NOCASE ASC")
    suspend fun getLocalContactsOnce(): List<LocalContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocalContact(contact: LocalContactEntity): Long

    @Query("DELETE FROM local_contacts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)
}
