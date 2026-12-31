package bd.codecloud.dial

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * On-device diagnostic log for Dristy Dialer.
 *
 * Keeps the most recent events (registration, calls, balance checks, SIM
 * routing) in memory and in a small capped file inside the app's private
 * storage so the user can copy/share them when something goes wrong.
 * Nothing is uploaded anywhere, and credential-looking values are scrubbed
 * before a line is stored.
 */
object Diag {
    private const val MAX_LINES = 300
    private const val MAX_FILE_BYTES = 256 * 1024

    val lines = MutableStateFlow<List<String>>(emptyList())

    private var logFile: File? = null
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss", Locale.ENGLISH)
    private val secretPattern = Regex(
        "(?i)(password|passwd|pwd|token|secret|authorization)\\s*[:=]\\s*\\S+"
    )

    fun init(context: Context) {
        if (logFile != null) return
        val file = File(context.filesDir, "diagnostics.log")
        logFile = file
        lines.value = runCatching {
            if (file.exists()) file.readLines().takeLast(MAX_LINES) else emptyList()
        }.getOrDefault(emptyList())
    }

    fun log(tag: String, message: String) {
        val clean = secretPattern.replace(message) { "${it.groupValues[1]}=***" }
        val line = "${timeFormat.format(Date())} [$tag] $clean"
        val updated = (lines.value + line).takeLast(MAX_LINES)
        lines.value = updated
        val file = logFile ?: return
        runCatching {
            if (file.exists() && file.length() > MAX_FILE_BYTES) {
                file.writeText(updated.joinToString("\n") + "\n")
            } else {
                file.appendText(line + "\n")
            }
        }
    }

    fun clear() {
        lines.value = emptyList()
        runCatching { logFile?.writeText("") }
        log("diag", "Log cleared by user")
    }

    fun snapshotText(header: String): String =
        header + "\n" + lines.value.joinToString("\n").ifBlank { "(no log lines yet)" }
}
