package roomokh.android.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import roomokh.android.network.SessionCookieJar

/**
 * Owns the persisted login. The session file mirrors the cookie jar while, and
 * only while, the user is authenticated. No background traffic of any kind.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionManager(
    private val cookieJar: SessionCookieJar,
    private val store: SessionStore,
    /** Forgets cookies held outside the jar (the WebView's). */
    private val clearExternalCookies: () -> Unit = {},
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    // A single lane keeps saves and deletes in order.
    private val writer: CoroutineDispatcher = io.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + writer)
    private val lock = Any()

    private var expiredNotice = false
    private var justLoggedIn = false

    @Volatile
    var isAuthenticated: Boolean = false
        private set

    /** Changes on every login and logout, so late results of old requests can be told apart. */
    @Volatile
    var generation: Int = 0
        private set

    /** Null until [restore] has run. */
    @Volatile
    var restored: Boolean? = null
        private set

    init {
        cookieJar.onChanged = { if (isAuthenticated) sync() }
    }

    /** Reads the saved session once. True when the dashboard can be opened. */
    suspend fun restore(): Boolean = withContext(writer) {
        restored?.let { return@withContext isAuthenticated }
        val saved = store.load()?.takeIf { it.authenticated }
        val now = System.currentTimeMillis()
        val cookies = saved?.cookies.orEmpty()
            .filter { it.expiresAt > now }
            .mapNotNull { runCatching { it.toCookie() }.getOrNull() }
        synchronized(lock) {
            if (cookies.isNotEmpty()) {
                cookieJar.restore(cookies)
                isAuthenticated = true
            }
            restored = isAuthenticated
        }
        if (cookies.isEmpty()) store.clear()
        isAuthenticated
    }

    /** Waits for queued saves and deletes. */
    internal suspend fun flush() = withContext(writer) {}

    /** Call only after the server confirmed the login. */
    fun markAuthenticated() {
        synchronized(lock) {
            isAuthenticated = true
            restored = true
            justLoggedIn = true
            generation++
        }
        sync()
    }

    /** A new login starts from an empty session. */
    fun beginLogin() = wipe()

    fun logout() = wipe()

    /**
     * The server rejected the session. Ignored (false) when the request that
     * found out belongs to an earlier session.
     */
    fun expire(requestGeneration: Int): Boolean {
        synchronized(lock) {
            if (requestGeneration != generation) return false
            wipe()
            expiredNotice = true
        }
        return true
    }

    fun consumeExpiredNotice(): Boolean = synchronized(lock) {
        expiredNotice.also { expiredNotice = false }
    }

    fun consumeJustLoggedIn(): Boolean = synchronized(lock) {
        justLoggedIn.also { justLoggedIn = false }
    }

    private fun wipe() {
        synchronized(lock) {
            isAuthenticated = false
            restored = false
            justLoggedIn = false
            generation++
            cookieJar.clear()
        }
        clearExternalCookies()
        sync()
    }

    /** Makes the file match the current state, whatever that is when the write runs. */
    private fun sync() {
        scope.launch {
            val snapshot = synchronized(lock) {
                if (isAuthenticated) cookieJar.snapshot().map(StoredCookie::from) else null
            }
            if (snapshot == null) store.clear() else store.save(StoredSession(true, snapshot))
        }
    }
}
