package com.example.domain.model

enum class SipTransport(val label: String, val defaultPort: Int) {
    UDP("UDP", 5060),
    TCP("TCP", 5060),
    TLS("TLS", 5061);

    companion object {
        fun fromString(value: String?): SipTransport =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UDP
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromString(value: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class MediaEncryptionMode(val label: String, val description: String) {
    NONE("None (RTP)", "Unencrypted audio stream"),
    SRTP("SRTP", "Encrypted RTP media (recommended with TLS)"),
    ZRTP("ZRTP", "Peer-to-peer key exchange encryption"),
    DTLS("DTLS-SRTP", "Datagram TLS media encryption");

    companion object {
        fun fromString(value: String?): MediaEncryptionMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SRTP
    }
}

enum class CallType(val label: String) {
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    MISSED("Missed"),
    REJECTED("Rejected"),
    FAILED("Failed");

    companion object {
        fun fromString(value: String?): CallType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OUTGOING
    }
}

enum class AudioRoute(val label: String) {
    EARPIECE("Earpiece"),
    SPEAKER("Speaker"),
    BLUETOOTH("Bluetooth"),
    WIRED_HEADSET("Headset")
}
