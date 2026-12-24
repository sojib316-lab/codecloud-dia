package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sip_accounts")
data class SipAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val username: String,
    val encryptedPassword: String,
    val domain: String,
    val port: Int,
    val transport: String,
    val proxy: String,
    val outboundProxy: String,
    val isEnabled: Boolean,
    val isDefault: Boolean,
    val registrationExpiresSeconds: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "call_history")
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteNumber: String,
    val contactName: String?,
    val callType: String,
    val timestampMillis: Long,
    val durationSeconds: Int,
    val accountId: Long?,
    val accountLabel: String,
    val isEncryptedMedia: Boolean
)

@Entity(tableName = "favorite_contacts")
data class FavoriteContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactKey: String,
    val displayName: String,
    val numberOrUri: String,
    val photoUri: String?,
    val isManual: Boolean,
    val addedAt: Long
)

@Entity(tableName = "local_contacts")
data class LocalContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val numberOrUri: String,
    val notes: String,
    val createdAt: Long
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val themeMode: String = "LIGHT",
    val dynamicColor: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val mediaEncryption: String = "SRTP",
    val mandatorySrtp: Boolean = false,
    val autoRegisterOnStart: Boolean = true,
    val backgroundServiceEnabled: Boolean = true,
    val vibrationOnRing: Boolean = true,
    val echoCancellationEnabled: Boolean = true,
    val registrationExpiresSeconds: Int = 600,
    val stunServer: String = "",
    @ColumnInfo(defaultValue = "1") val askBeforeCall: Boolean = true,
    @ColumnInfo(defaultValue = "'SIP'") val defaultCallMode: String = "SIP"
)
