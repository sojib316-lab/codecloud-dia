package bd.codecloud.dial

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class SipAccount(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val server: String = "",
    val username: String = "",
    val password: String = "",
    val transport: String = "UDP",
    val port: Int = 5060,
    val codec: String = "Auto",
    val portalUrl: String = "",
    val ratePerMinute: Double = 0.30,
    val balance: Double? = null,
    val balanceAt: Long = 0L
) {
    val host: String get() = server.trim().removePrefix("sip:").removePrefix("sips:")
        .substringBefore("/").substringBefore(":")
    val minutes: Int? get() = balance?.let { if (ratePerMinute > 0) (it / ratePerMinute).toInt() else null }
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("server", server); put("username", username)
        put("password", PasswordCipher.encrypt(password)); put("transport", transport)
        put("port", port); put("codec", codec); put("portalUrl", portalUrl)
        put("rate", ratePerMinute); put("balance", balance ?: JSONObject.NULL); put("balanceAt", balanceAt)
    }
    companion object {
        fun fromJson(o: JSONObject) = SipAccount(
            id = o.optString("id", UUID.randomUUID().toString()),
            name = o.optString("name"), server = o.optString("server"),
            username = o.optString("username"),
            password = PasswordCipher.decrypt(o.optString("password")),
            transport = o.optString("transport", "UDP"),
            port = o.optInt("port", 5060).takeIf { it in 1..65535 } ?: 5060,
            codec = o.optString("codec", "Auto"), portalUrl = o.optString("portalUrl"),
            ratePerMinute = o.optDouble("rate", 0.30),
            balance = if (o.isNull("balance")) null else o.optDouble("balance"),
            balanceAt = o.optLong("balanceAt")
        )
    }
}

data class ContactItem(val name: String, val number: String, val contactId: Long = 0L)

/** One active SIM subscription, shown as SIM1 / SIM2 in the call sheet. */
data class SimLine(
    val slotIndex: Int,
    val subscriptionId: Int,
    val carrier: String,
    val number: String
) {
    val label: String get() = "SIM${slotIndex + 1}"
}

/**
 * Active SIM subscriptions in slot order. Needs READ_PHONE_STATE; returns an
 * empty list when the permission is missing or the phone reports no SIMs, in
 * which case the UI falls back to a single generic SIM row.
 */
fun loadSimLines(context: Context): List<SimLine> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
        != PackageManager.PERMISSION_GRANTED
    ) return emptyList()
    return runCatching {
        val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE)
            as SubscriptionManager
        (sm.activeSubscriptionInfoList ?: emptyList())
            .sortedBy { it.simSlotIndex }
            .map { info ->
                SimLine(
                    slotIndex = info.simSlotIndex,
                    subscriptionId = info.subscriptionId,
                    carrier = info.carrierName?.toString()?.ifBlank { null }
                        ?: info.displayName?.toString() ?: "",
                    number = runCatching {
                        if (android.os.Build.VERSION.SDK_INT >= 33)
                            sm.getPhoneNumber(info.subscriptionId)
                        else @Suppress("DEPRECATION") info.number
                    }.getOrDefault("") ?: ""
                )
            }
    }.getOrDefault(emptyList())
}

/** kind: SIM or SIP. type uses CallLog.Calls constants. */
data class HistoryItem(
    val name: String, val number: String, val type: Int,
    val date: Long, val duration: Long, val kind: String = "SIM"
)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("dial", Context.MODE_PRIVATE)

    var accounts: List<SipAccount>
        get() {
            val raw = sp.getString("accounts", null)
            if (raw != null) {
                val parsed = runCatching {
                    val arr = JSONArray(raw)
                    List(arr.length()) { SipAccount.fromJson(arr.getJSONObject(it)) }
                }.getOrDefault(emptyList())
                // One-time migration: rewrite any legacy plaintext password encrypted.
                val hasPlain = runCatching {
                    val arr = JSONArray(raw)
                    (0 until arr.length()).any {
                        !PasswordCipher.isEncrypted(arr.getJSONObject(it).optString("password"))
                    }
                }.getOrDefault(false)
                if (hasPlain && parsed.isNotEmpty()) accounts = parsed
                return parsed
            }
            // migrate single legacy account
            val server = sp.getString("server", "") ?: ""
            val user = sp.getString("username", "") ?: ""
            return if (server.isNotBlank() && user.isNotBlank()) listOf(
                SipAccount(
                    name = "SIP Account 1", server = server, username = user,
                    password = sp.getString("password", "") ?: "",
                    transport = sp.getString("transport", "UDP") ?: "UDP"
                )
            ) else emptyList()
        }
        set(v) {
            val arr = JSONArray(); v.forEach { arr.put(it.toJson()) }
            sp.edit().putString("accounts", arr.toString()).apply()
        }

    var activeAccountId: String
        get() = sp.getString("activeAccount", "") ?: ""
        set(v) = sp.edit().putString("activeAccount", v).apply()

    fun activeAccount(): SipAccount? =
        accounts.firstOrNull { it.id == activeAccountId } ?: accounts.firstOrNull()

    var askBeforeCall: Boolean
        get() = sp.getBoolean("ask", true)
        set(v) = sp.edit().putBoolean("ask", v).apply()
    var defaultSip: Boolean
        get() = sp.getBoolean("defaultSip", true)
        set(v) = sp.edit().putBoolean("defaultSip", v).apply()
    /** 0 system, 1 light, 2 dark */
    var themeMode: Int
        get() = sp.getInt("themeMode", 0)
        set(v) = sp.edit().putInt("themeMode", v).apply()
    var favorites: Set<String>
        get() = sp.getStringSet("favorites", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("favorites", v).apply()
    var callRecording: Boolean
        get() = sp.getBoolean("callRecording", false)
        set(v) = sp.edit().putBoolean("callRecording", v).apply()
    var headerImage: String
        get() = sp.getString("headerImage", "") ?: ""
        set(v) = sp.edit().putString("headerImage", v).apply()

    var sipHistory: List<HistoryItem>
        get() = runCatching {
            val arr = JSONArray(sp.getString("sipHistory", "[]") ?: "[]")
            List(arr.length()) {
                val o = arr.getJSONObject(it)
                HistoryItem(o.optString("name"), o.optString("number"), o.optInt("type"),
                    o.optLong("date"), o.optLong("duration"), "SIP")
            }
        }.getOrDefault(emptyList())
        set(v) {
            val arr = JSONArray()
            v.take(300).forEach {
                arr.put(JSONObject().apply {
                    put("name", it.name); put("number", it.number); put("type", it.type)
                    put("date", it.date); put("duration", it.duration)
                })
            }
            sp.edit().putString("sipHistory", arr.toString()).apply()
        }

    fun addSipHistory(item: HistoryItem) { sipHistory = listOf(item) + sipHistory }
}

fun loadContacts(context: Context): List<ContactItem> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
        != PackageManager.PERMISSION_GRANTED
    ) return emptyList()
    val out = mutableListOf<ContactItem>()
    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID
            ), null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx) ?: continue
                val number = cursor.getString(numIdx) ?: continue
                val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                out.add(ContactItem(name, number, id))
            }
        }
    }
    return out.distinctBy { it.number.replace(" ", "").replace("-", "") }
        .sortedBy { it.name.lowercase() }
}

fun loadHistory(context: Context): List<HistoryItem> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
        != PackageManager.PERMISSION_GRANTED
    ) return emptyList()
    val out = mutableListOf<HistoryItem>()
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE,
                CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null, CallLog.Calls.DATE + " DESC"
        )?.use { cursor ->
            var count = 0
            while (cursor.moveToNext() && count < 300) {
                out.add(HistoryItem(
                    name = cursor.getString(0) ?: "", number = cursor.getString(1) ?: "",
                    type = cursor.getInt(2), date = cursor.getLong(3),
                    duration = cursor.getLong(4), kind = "SIM"
                ))
                count++
            }
        }
    }
    return out
}

fun clearSimHistory(context: Context) {
    runCatching { context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) }
}

/** Balance from provider portal using the SIP username/password (same password). */
object BalanceFetcher {
    suspend fun fetch(account: SipAccount): Double? = withContext(Dispatchers.IO) {
        if (account.username.isBlank() || account.password.isBlank()) return@withContext null
        val baseRaw = account.portalUrl.trim().ifBlank { "https://${account.host}" }
        val base = if (baseRaw.startsWith("http")) baseRaw else "https://$baseRaw"
        val cookies = CookieManager(null, CookiePolicy.ACCEPT_ALL)
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

        fun request(url: String, postBody: String?): String {
            var current = url; var body = postBody
            repeat(5) {
                val conn = URL(current).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 12000; conn.readTimeout = 12000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 Dristy Dialer")
                cookies.cookieStore.cookies.takeIf { it.isNotEmpty() }?.let {
                    conn.setRequestProperty("Cookie", it.joinToString("; ") { c -> "${c.name}=${c.value}" })
                }
                val currentBody = body
                if (currentBody != null) {
                    conn.requestMethod = "POST"; conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    conn.outputStream.use { it.write(currentBody.toByteArray()) }
                }
                conn.headerFields["Set-Cookie"]?.forEach { h ->
                    runCatching { cookies.cookieStore.add(URL(current).toURI(), java.net.HttpCookie.parse(h).first()) }
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location") ?: return ""
                    current = URL(URL(current), loc).toString(); body = null
                } else {
                    val stream = if (code < 400) conn.inputStream else conn.errorStream
                    return stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
                }
            }
            return ""
        }

        val attempts = mutableListOf<Pair<String, String?>>()
        if (base.contains("{username}") || base.contains("{password}")) {
            attempts += base.replace("{username}", enc(account.username))
                .replace("{password}", enc(account.password)) to null
        }
        val form = "username=${enc(account.username)}&password=${enc(account.password)}" +
            "&user=${enc(account.username)}&pass=${enc(account.password)}&login=Login&submit=Login"
        attempts += base to form
        val origin = runCatching { val u = URL(base); "${u.protocol}://${u.host}" }.getOrDefault(base)
        listOf("/login", "/index.php", "/user/login", "/client/login", "/dashboard", "/home", "/balance")
            .forEach { attempts += (origin + it) to form }

        for ((url, body) in attempts) {
            val html = runCatching { request(url, body) }.getOrDefault("")
            if (html.isBlank()) continue
            parseBalance(html)?.let { return@withContext it }
            if (body != null) {
                for (path in listOf("/dashboard", "/home", "/user", "/client", "/balance", "/")) {
                    val h2 = runCatching { request(origin + path, null) }.getOrDefault("")
                    parseBalance(h2)?.let { return@withContext it }
                }
            }
        }
        null
    }

    fun parseBalance(html: String): Double? {
        val text = html.replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ")
        val patterns = listOf(
            Regex("(?i)balance[^0-9]{0,30}([0-9][0-9,]*\\.?[0-9]*)"),
            Regex("(?i)(?:৳|tk\\.?|bdt)\\s*([0-9][0-9,]*\\.?[0-9]*)"),
            Regex("([0-9][0-9,]*\\.[0-9]{2})\\s*(?:৳|tk|bdt)", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) p.find(text)?.groupValues?.get(1)?.replace(",", "")
            ?.toDoubleOrNull()?.let { return it }
        return null
    }
}
