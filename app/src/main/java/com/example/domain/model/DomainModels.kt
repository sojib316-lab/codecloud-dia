package com.example.domain.model

data class SipAccount(
    val id: Long = 0,
    val displayName: String = "",
    val username: String,
    val password: String = "",
    val domain: String,
    val port: Int = 5060,
    val transport: SipTransport = SipTransport.UDP,
    val proxy: String = "",
    val outboundProxy: String = "",
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val registrationExpiresSeconds: Int = 600,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val sipIdentityUri: String
        get() = "sip:$username@$domain"

    val label: String
        get() = displayName.takeIf { it.isNotBlank() } ?: "$username@$domain"
}

data class ContactItem(
    val contactKey: String,
    val displayName: String,
    val phoneNumbers: List<String>,
    val photoUri: String? = null,
    val isFavorite: Boolean = false,
    val isManual: Boolean = false,
    val localContactId: Long? = null
) {
    val primaryNumber: String
        get() = phoneNumbers.firstOrNull().orEmpty()

    val initials: String
        get() {
            val words = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                words.isEmpty() -> "#"
                words.size == 1 -> words[0].take(2).uppercase()
                else -> "${words.first().first().uppercaseChar()}${words.last().first().uppercaseChar()}"
            }
        }
}

data class CallHistoryItem(
    val id: Long = 0,
    val remoteNumber: String,
    val contactName: String?,
    val callType: CallType,
    val timestampMillis: Long,
    val durationSeconds: Int,
    val accountId: Long?,
    val accountLabel: String,
    val isEncryptedMedia: Boolean
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val mediaEncryption: MediaEncryptionMode = MediaEncryptionMode.SRTP,
    val mandatorySrtp: Boolean = false,
    val autoRegisterOnStart: Boolean = true,
    val backgroundServiceEnabled: Boolean = true,
    val vibrationOnRing: Boolean = true,
    val echoCancellationEnabled: Boolean = true,
    val registrationExpiresSeconds: Int = 600,
    val stunServer: String = "",
    val askBeforeCall: Boolean = true,
    val defaultCallMode: String = "SIP" // SIP or SIM when askBeforeCall is off
)
