package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CallHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CallHistoryDao {
    @Query("SELECT * FROM call_history ORDER BY timestampMillis DESC")
    fun observeAllCalls(): Flow<List<CallHistoryEntity>>

    @Query(
        """
        SELECT * FROM call_history
        WHERE remoteNumber LIKE '%' || :query || '%'
           OR IFNULL(contactName, '') LIKE '%' || :query || '%'
           OR accountLabel LIKE '%' || :query || '%'
        ORDER BY timestampMillis DESC
        """
    )
    fun searchCalls(query: String): Flow<List<CallHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(entry: CallHistoryEntity): Long

    @Query("DELETE FROM call_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM call_history")
    suspend fun clearAll()
}
