package com.example.data.repository

import com.example.data.local.dao.AppSettingsDao
import com.example.data.local.entity.AppSettingsEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.MediaEncryptionMode
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(
    private val dao: AppSettingsDao
) {
    val settingsFlow: Flow<AppSettings> = dao.observeSettings().map { entity ->
        entity?.toDomain() ?: AppSettings()
    }

    suspend fun getSettingsOnce(): AppSettings {
        return dao.getSettingsOnce()?.toDomain() ?: AppSettings()
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = getSettingsOnce()
        val updated = transform(current)
        dao.upsertSettings(updated.toEntity())
    }

    suspend fun markOnboardingCompleted() {
        updateSettings { it.copy(onboardingCompleted = true) }
    }

    private fun AppSettingsEntity.toDomain() = AppSettings(
        themeMode = ThemeMode.fromString(themeMode),
        dynamicColor = dynamicColor,
        onboardingCompleted = onboardingCompleted,
        mediaEncryption = MediaEncryptionMode.fromString(mediaEncryption),
        mandatorySrtp = mandatorySrtp,
        autoRegisterOnStart = autoRegisterOnStart,
        backgroundServiceEnabled = backgroundServiceEnabled,
        vibrationOnRing = vibrationOnRing,
        echoCancellationEnabled = echoCancellationEnabled,
        registrationExpiresSeconds = registrationExpiresSeconds,
        stunServer = stunServer,
        askBeforeCall = askBeforeCall,
        defaultCallMode = defaultCallMode
    )

    private fun AppSettings.toEntity() = AppSettingsEntity(
        id = 1,
        themeMode = themeMode.name,
        dynamicColor = dynamicColor,
        onboardingCompleted = onboardingCompleted,
        mediaEncryption = mediaEncryption.name,
        mandatorySrtp = mandatorySrtp,
        autoRegisterOnStart = autoRegisterOnStart,
        backgroundServiceEnabled = backgroundServiceEnabled,
        vibrationOnRing = vibrationOnRing,
        echoCancellationEnabled = echoCancellationEnabled,
        registrationExpiresSeconds = registrationExpiresSeconds,
        stunServer = stunServer,
        askBeforeCall = askBeforeCall,
        defaultCallMode = defaultCallMode
    )
}
