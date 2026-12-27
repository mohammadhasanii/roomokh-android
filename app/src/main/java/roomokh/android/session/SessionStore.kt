package roomokh.android.session

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Cookie

/** Encrypts and decrypts the session file. Faked in JVM tests. */
interface SessionCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(data: ByteArray): ByteArray
}

/** Every attribute needed to rebuild a cookie exactly. */
@Serializable
data class StoredCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
    val expiresAt: Long,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
    /** False for session cookies, which carry no expiry of their own. */
    val persistent: Boolean,
) {
    fun toCookie(): Cookie = Cookie.Builder()
        .name(name)
        .value(value)
        .path(path)
        .apply {
            if (hostOnly) hostOnlyDomain(domain) else domain(domain)
            if (persistent) expiresAt(expiresAt)
            if (secure) secure()
            if (httpOnly) httpOnly()
        }
        .build()

    companion object {
        fun from(cookie: Cookie) = StoredCookie(
            cookie.name, cookie.value, cookie.domain, cookie.path, cookie.expiresAt,
            cookie.secure, cookie.httpOnly, cookie.hostOnly, cookie.persistent,
        )
    }
}

/** Written only for a fully authenticated session. */
@Serializable
data class StoredSession(val authenticated: Boolean, val cookies: List<StoredCookie>)

/** The encrypted session file. All calls do disk work: keep them off the main thread. */
class SessionStore(private val file: File, private val cipher: SessionCipher) {

    fun save(session: StoredSession) {
        runCatching {
            val plain = Json.encodeToString(StoredSession.serializer(), session).toByteArray()
            val temp = File(file.path + ".tmp")
            temp.writeBytes(cipher.encrypt(plain))
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
        }
    }

    /** Null when there is nothing usable. Unreadable or corrupt data is deleted. */
    fun load(): StoredSession? {
        if (!file.exists()) return null
        return try {
            val plain = cipher.decrypt(file.readBytes())
            Json.decodeFromString(StoredSession.serializer(), plain.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            clear()
            null
        }
    }

    fun clear() {
        file.delete()
        File(file.path + ".tmp").delete()
    }
}
