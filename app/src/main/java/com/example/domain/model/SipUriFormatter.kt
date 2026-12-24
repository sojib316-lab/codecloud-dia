package com.example.domain.model

object SipUriFormatter {

    fun normalizeDialInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("sip:", ignoreCase = true) ||
            trimmed.startsWith("sips:", ignoreCase = true)
        ) {
            trimmed.replace("\\s+".toRegex(), "")
        } else {
            trimmed.replace(Regex("[\\s()\\-]"), "")
        }
    }

    fun buildTargetSipUri(rawInput: String, account: SipAccount?): String? {
        val normalized = normalizeDialInput(rawInput)
        if (normalized.isEmpty()) return null
        if (normalized.startsWith("sip:", ignoreCase = true) ||
            normalized.startsWith("sips:", ignoreCase = true)
        ) {
            return normalized
        }
        val domain = account?.domain?.trim().orEmpty()
        if (normalized.contains("@")) {
            return "sip:$normalized"
        }
        if (domain.isEmpty()) return null
        val portSuffix = if (account != null && account.port != account.transport.defaultPort && account.port > 0) {
            ":${account.port}"
        } else {
            ""
        }
        return "sip:$normalized@$domain$portSuffix"
    }

    fun buildServerUri(
        host: String,
        port: Int,
        transport: SipTransport
    ): String {
        val cleanHost = host.trim()
            .removePrefix("sip:")
            .removePrefix("sips:")
            .substringBefore(";")
            .trim()
        val hasExplicitPort = cleanHost.contains(":") && !cleanHost.startsWith("[")
        val hostWithPort = if (hasExplicitPort || port <= 0) {
            cleanHost
        } else {
            "$cleanHost:$port"
        }
        val transportParam = when (transport) {
            SipTransport.UDP -> "udp"
            SipTransport.TCP -> "tcp"
            SipTransport.TLS -> "tls"
        }
        return "sip:$hostWithPort;transport=$transportParam"
    }

    fun extractDisplayNumber(sipUriOrNumber: String?): String {
        if (sipUriOrNumber.isNullOrBlank()) return "Unknown"
        val cleaned = sipUriOrNumber
            .removePrefix("sip:")
            .removePrefix("sips:")
            .substringBefore(";")
            .trim()
        return cleaned.substringBefore("@").ifBlank { cleaned }
    }

    fun extractHostFromSipUri(sipUri: String?): String {
        if (sipUri.isNullOrBlank()) return ""
        val afterPrefix = sipUri
            .removePrefix("sip:")
            .removePrefix("sips:")
            .substringBefore(";")
        val afterAt = if (afterPrefix.contains("@")) afterPrefix.substringAfter("@") else afterPrefix
        return afterAt.substringBefore(":").trim()
    }

    fun formatDuration(seconds: Int): String {
        val safeSeconds = seconds.coerceAtLeast(0)
        val hours = safeSeconds / 3600
        val minutes = (safeSeconds % 3600) / 60
        val secs = safeSeconds % 60
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format("%02d:%02d", minutes, secs)
        }
    }

    fun validateAccountInput(
        username: String,
        password: String,
        domain: String,
        portText: String,
        expiresText: String
    ): ValidationResult {
        if (username.trim().isEmpty()) {
            return ValidationResult.Error("SIP username is required.")
        }
        if (password.isEmpty()) {
            return ValidationResult.Error("SIP password is required.")
        }
        val cleanDomain = domain.trim()
        if (cleanDomain.isEmpty() || cleanDomain.contains(" ")) {
            return ValidationResult.Error("Enter a valid SIP domain or server IP.")
        }
        val port = portText.toIntOrNull()
        if (port == null || port !in 1..65535) {
            return ValidationResult.Error("SIP port must be between 1 and 65535.")
        }
        val expires = expiresText.toIntOrNull()
        if (expires == null || expires !in 60..86400) {
            return ValidationResult.Error("Registration expiry must be between 60 and 86400 seconds.")
        }
        return ValidationResult.Valid
    }

    sealed class ValidationResult {
        data object Valid : ValidationResult()
        data class Error(val message: String) : ValidationResult()
    }
}
