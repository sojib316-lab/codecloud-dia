package com.example.provider

import android.content.Context
import com.example.security.AndroidKeystorePasswordCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ProviderConfig(val siteUrl: String = "", val username: String = "", val ratePerMinute: Double = 0.30)
data class BalanceResult(val balance: Double?, val minutes: Int?, val raw: String, val message: String)

object ProviderStore {
    private const val PREFS = "provider_balance"
    private val cipher = AndroidKeystorePasswordCipher()
    fun load(ctx: Context): ProviderConfig {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ProviderConfig(p.getString("site", "") ?: "", p.getString("user", "") ?: "",
            p.getString("rate", "0.30")?.toDoubleOrNull() ?: 0.30)
    }
    fun save(ctx: Context, cfg: ProviderConfig, password: String) {
        val e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("site", cfg.siteUrl.trim()).putString("user", cfg.username.trim())
            .putString("rate", cfg.ratePerMinute.toString())
        if (password.isNotEmpty()) e.putString("pass", runCatching { cipher.encrypt(password) }.getOrDefault(""))
        e.apply()
    }
    fun password(ctx: Context): String {
        val enc = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("pass", "") ?: ""
        return if (enc.isEmpty()) "" else runCatching { cipher.decrypt(enc) }.getOrDefault("")
    }
    fun cached(ctx: Context): BalanceResult? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val b = p.getString("balance", null)?.toDoubleOrNull() ?: return null
        return BalanceResult(b, p.getInt("minutes", -1).takeIf { it >= 0 }, "", "Cached")
    }
    fun cache(ctx: Context, r: BalanceResult) {
        if (r.balance == null) return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("balance", r.balance.toString()).putInt("minutes", r.minutes ?: -1).apply()
    }
}

/** Generic provider-panel balance fetch. Panels differ, so this tries the
 *  common patterns: placeholder URL, form POST to the given page and to
 *  common login paths, keeping cookies, then parses a balance figure. */
object ProviderBalanceFetcher {
    suspend fun fetch(ctx: Context): BalanceResult = withContext(Dispatchers.IO) {
        val cfg = ProviderStore.load(ctx); val pass = ProviderStore.password(ctx)
        if (cfg.siteUrl.isBlank() || cfg.username.isBlank() || pass.isBlank())
            return@withContext BalanceResult(null, null, "", "Settings-এ provider site, username ও password দিন")
        val base = if (cfg.siteUrl.startsWith("http")) cfg.siteUrl else "https://${cfg.siteUrl}"
        val cookies = CookieManager(null, CookiePolicy.ACCEPT_ALL)
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        fun request(url: String, postBody: String?): String {
            var current = url; var body = postBody
            repeat(5) {
                val conn = URL(current).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 12000; conn.readTimeout = 12000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 CodeCloudBDDial")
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
            attempts += base.replace("{username}", enc(cfg.username)).replace("{password}", enc(pass)) to null
        }
        val form = "username=${enc(cfg.username)}&password=${enc(pass)}" +
            "&user=${enc(cfg.username)}&pass=${enc(pass)}&login=Login&submit=Login"
        attempts += base to form
        val origin = runCatching { val u = URL(base); "${u.protocol}://${u.host}" }.getOrDefault(base)
        listOf("/login", "/index.php", "/user/login", "/client/login", "/dashboard", "/home", "/balance")
            .forEach { attempts += (origin + it) to form }
        var lastText = ""
        for ((url, body) in attempts) {
            val html = runCatching { request(url, body) }.getOrDefault("")
            if (html.isBlank()) continue
            lastText = html
            parseBalance(html)?.let { bal ->
                val mins = if (cfg.ratePerMinute > 0) (bal / cfg.ratePerMinute).toInt() else null
                val r = BalanceResult(bal, mins, html.take(200), "Live")
                ProviderStore.cache(ctx, r); return@withContext r
            }
            // after a login POST, dashboard often holds the balance
            if (body != null) {
                for (path in listOf("/dashboard", "/home", "/user", "/client", "/balance", "/")) {
                    val h2 = runCatching { request(origin + path, null) }.getOrDefault("")
                    parseBalance(h2)?.let { bal ->
                        val mins = if (cfg.ratePerMinute > 0) (bal / cfg.ratePerMinute).toInt() else null
                        val r = BalanceResult(bal, mins, "", "Live")
                        ProviderStore.cache(ctx, r); return@withContext r
                    }
                }
            }
        }
        BalanceResult(null, null, lastText.take(200),
            "Balance পাওয়া যায়নি — এই provider panel-এর login পদ্ধতি আলাদা হতে পারে")
    }

    fun parseBalance(html: String): Double? {
        val text = html.replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ")
        val patterns = listOf(
            Regex("(?i)balance[^0-9]{0,30}([0-9][0-9,]*\\.?[0-9]*)"),
            Regex("(?i)(?:৳|tk\\.?|bdt)\\s*([0-9][0-9,]*\\.?[0-9]*)"),
            Regex("([0-9][0-9,]*\\.[0-9]{2})\\s*(?:৳|tk|bdt)", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) p.find(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()?.let { return it }
        return null
    }
}
