package bd.codecloud.dial

import android.content.Context
import android.media.MediaMetadataRetriever
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** SIP passwords encrypted at rest with an Android Keystore AES-GCM key. */
object PasswordCipher {
    private const val ALIAS = "dristy_dialer_sip_passwords"
    private const val PREFIX = "enc:v1:"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        if (plain.isEmpty() || plain.startsWith(PREFIX)) return plain
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val data = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            PREFIX + Base64.encodeToString(data, Base64.NO_WRAP)
        }.getOrDefault(plain)
    }

    fun decrypt(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored // legacy plaintext, migrated on next save
        return runCatching {
            val data = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
            String(cipher.doFinal(data.copyOfRange(12, data.size)), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun isEncrypted(stored: String) = stored.isEmpty() || stored.startsWith(PREFIX)
}

data class RecordingItem(val file: File, val title: String, val date: Long, val durationSec: Long, val kind: String)

object Recordings {
    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "recordings").apply { mkdirs() }

    fun newFile(context: Context, kind: String, number: String, ext: String): File {
        val clean = number.filter { it.isDigit() || it == '+' }.ifBlank { "unknown" }
        return File(dir(context), "${kind.lowercase()}_${clean}_${System.currentTimeMillis()}.$ext")
    }

    fun list(context: Context): List<RecordingItem> =
        (dir(context).listFiles() ?: emptyArray())
            .filter { it.isFile && it.length() > 1024 }
            .sortedByDescending { it.lastModified() }
            .map { f ->
                val parts = f.nameWithoutExtension.split("_")
                val kind = parts.firstOrNull()?.uppercase()?.takeIf { it == "SIP" || it == "SIM" } ?: "CALL"
                val number = parts.getOrNull(1) ?: f.name
                RecordingItem(f, number, f.lastModified(), durationSec(f), kind)
            }

    private fun durationSec(file: File): Long = runCatching {
        val r = MediaMetadataRetriever()
        r.setDataSource(file.absolutePath)
        val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        r.release()
        ms / 1000
    }.getOrDefault(0L)
}
