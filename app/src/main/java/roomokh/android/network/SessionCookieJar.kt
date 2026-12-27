package roomokh.android.network

import java.util.concurrent.ConcurrentHashMap
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Cookie store shared by the single [okhttp3.OkHttpClient].
 *
 * Every `Set-Cookie` header returned by the server is kept, which keeps
 * `PHPSESSID` and `cookiesession1` alive across requests. Persistence is
 * handled by [roomokh.android.session.SessionManager].
 */
class SessionCookieJar : CookieJar {

    private val cookies = ConcurrentHashMap<String, Cookie>()

    /** Told whenever the server (or the WebView) changes a cookie. */
    @Volatile
    var onChanged: () -> Unit = {}

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        cookies.forEach(::put)
        onChanged()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        cookies.values.removeAll { it.expiresAt <= now }
        return cookies.values.filter { it.matches(url) }
    }

    fun snapshot(): List<Cookie> {
        val now = System.currentTimeMillis()
        return cookies.values.filter { it.expiresAt > now }
    }

    fun restore(saved: List<Cookie>) {
        cookies.clear()
        saved.forEach(::put)
    }

    /**
     * Takes over `name=value` pairs seen elsewhere, which carry no attributes:
     * known cookies keep theirs, new ones become host-only session cookies.
     */
    fun adopt(url: HttpUrl, header: String) {
        var changed = false
        header.split(';').forEach { pair ->
            val name = pair.substringBefore('=', "").trim()
            if (name.isEmpty()) return@forEach
            val value = pair.substringAfter('=').trim()
            val known = loadForRequest(url).firstOrNull { it.name == name }
            if (known?.value == value) return@forEach
            runCatching {
                put(known?.withValue(value)
                    ?: Cookie.Builder().name(name).value(value).hostOnlyDomain(url.host).secure().build())
                changed = true
            }
        }
        if (changed) onChanged()
    }

    fun clear() = cookies.clear()

    private fun put(cookie: Cookie) {
        cookies["${cookie.name};${cookie.domain};${cookie.path}"] = cookie
    }

    private fun Cookie.withValue(newValue: String): Cookie {
        val old = this
        return Cookie.Builder().name(old.name).value(newValue).path(old.path).apply {
            if (old.hostOnly) hostOnlyDomain(old.domain) else domain(old.domain)
            if (old.persistent) expiresAt(old.expiresAt)
            if (old.secure) secure()
            if (old.httpOnly) httpOnly()
        }.build()
    }
}
