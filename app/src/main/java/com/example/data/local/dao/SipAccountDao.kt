package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.SipAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SipAccountDao {
    @Query("SELECT * FROM sip_accounts ORDER BY isDefault DESC, createdAt ASC")
    fun observeAllAccounts(): Flow<List<SipAccountEntity>>

    @Query("SELECT * FROM sip_accounts ORDER BY isDefault DESC, createdAt ASC")
    suspend fun getAllAccountsOnce(): List<SipAccountEntity>

    @Query("SELECT * FROM sip_accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: Long): SipAccountEntity?

    @Query("SELECT * FROM sip_accounts WHERE isDefault = 1 AND isEnabled = 1 LIMIT 1")
    suspend fun getDefaultEnabledAccount(): SipAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: SipAccountEntity): Long

    @Update
    suspend fun updateAccount(account: SipAccountEntity)

    @Query("DELETE FROM sip_accounts WHERE id = :id")
    suspend fun deleteAccountById(id: Long)

    @Query("UPDATE sip_accounts SET isDefault = 0")
    suspend fun clearAllDefaults()

    @Query("UPDATE sip_accounts SET isDefault = 1, isEnabled = 1, updatedAt = :timestamp WHERE id = :id")
    suspend fun markAsDefault(id: Long, timestamp: Long)

    @Query("UPDATE sip_accounts SET isEnabled = :enabled, updatedAt = :timestamp WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, timestamp: Long)

    @Transaction
    suspend fun setDefaultAccount(id: Long, timestamp: Long = System.currentTimeMillis()) {
        clearAllDefaults()
        markAsDefault(id, timestamp)
    }
}
