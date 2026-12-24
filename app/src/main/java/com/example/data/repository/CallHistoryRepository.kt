package com.example.data.repository

import com.example.data.local.dao.CallHistoryDao
import com.example.data.local.entity.CallHistoryEntity
import com.example.domain.model.CallHistoryItem
import com.example.domain.model.CallType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CallHistoryRepository(
    private val dao: CallHistoryDao
) {
    fun observeAllCalls(): Flow<List<CallHistoryItem>> =
        dao.observeAllCalls().map { list -> list.map { it.toDomain() } }

    fun searchCalls(query: String): Flow<List<CallHistoryItem>> {
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) dao.observeAllCalls() else dao.searchCalls(trimmed)
        return source.map { list -> list.map { it.toDomain() } }
    }

    suspend fun recordCall(
        remoteNumber: String,
        contactName: String?,
        callType: CallType,
        timestampMillis: Long = System.currentTimeMillis(),
        durationSeconds: Int,
        accountId: Long?,
        accountLabel: String,
        isEncryptedMedia: Boolean
    ): Long {
        val entity = CallHistoryEntity(
            remoteNumber = remoteNumber,
            contactName = contactName,
            callType = callType.name,
            timestampMillis = timestampMillis,
            durationSeconds = durationSeconds.coerceAtLeast(0),
            accountId = accountId,
            accountLabel = accountLabel,
            isEncryptedMedia = isEncryptedMedia
        )
        return dao.insertCall(entity)
    }

    suspend fun deleteEntry(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    private fun CallHistoryEntity.toDomain() = CallHistoryItem(
        id = id,
        remoteNumber = remoteNumber,
        contactName = contactName,
        callType = CallType.fromString(callType),
        timestampMillis = timestampMillis,
        durationSeconds = durationSeconds,
        accountId = accountId,
        accountLabel = accountLabel,
        isEncryptedMedia = isEncryptedMedia
    )
}
