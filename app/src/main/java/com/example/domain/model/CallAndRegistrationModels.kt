package com.example.domain.model

sealed class RegistrationState {
    data object Offline : RegistrationState()
    data object Registering : RegistrationState()
    data class Registered(val expiresSeconds: Int = 0) : RegistrationState()
    data class Failed(val message: String) : RegistrationState()

    val displayLabel: String
        get() = when (this) {
            Offline -> "Offline"
            Registering -> "Registering"
            is Registered -> "Registered"
            is Failed -> "Failed"
        }
}

data class AccountRegistrationInfo(
    val accountId: Long,
    val accountLabel: String,
    val state: RegistrationState
)

sealed class CallPhase {
    data object Idle : CallPhase()
    data object IncomingRinging : CallPhase()
    data object OutgoingDialing : CallPhase()
    data object OutgoingRinging : CallPhase()
    data object Connected : CallPhase()
    data object Paused : CallPhase()
    data class Error(val message: String) : CallPhase()
}

data class ActiveCallUiState(
    val callId: String = "",
    val phase: CallPhase = CallPhase.Idle,
    val remoteDisplayName: String = "",
    val remoteAddress: String = "",
    val accountId: Long? = null,
    val accountLabel: String = "",
    val isIncoming: Boolean = false,
    val durationSeconds: Int = 0,
    val isMuted: Boolean = false,
    val isOnHold: Boolean = false,
    val activeAudioRoute: AudioRoute = AudioRoute.EARPIECE,
    val availableAudioRoutes: Set<AudioRoute> = setOf(AudioRoute.EARPIECE, AudioRoute.SPEAKER),
    val isEncryptedMedia: Boolean = false,
    val mediaEncryptionLabel: String = "RTP"
) {
    val hasActiveSession: Boolean
        get() = phase != CallPhase.Idle && phase !is CallPhase.Error
}
