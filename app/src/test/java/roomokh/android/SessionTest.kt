package roomokh.android

import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roomokh.android.network.SessionCookieJar
import roomokh.android.session.SessionStore
import roomokh.android.session.StoredCookie
import roomokh.android.session.StoredSession

class SessionTest {

    private val url = "https://myftth.tci.ir/".toHttpUrl()
    private val sessionCookie = Cookie.Builder()
        .name("PHPSESSID").value("abc").hostOnlyDomain("myftth.tci.ir").secure().httpOnly().build()
    private val domainCookie = Cookie.Builder()
        .name("d").value("1").domain("tci.ir").path("/a").expiresAt(4_000_000_000_000).build()

    @Test
    fun cookiesRoundTripExactly() {
        val file = tempSessionFile()
        val store = SessionStore(file, FakeCipher)
        store.save(StoredSession(true, listOf(sessionCookie, domainCookie).map(StoredCookie::from)))
        assertFalse(String(file.readBytes()).contains("PHPSESSID"))
        val restored = store.load()!!.cookies.map { it.toCookie() }
        assertEquals(listOf(sessionCookie, domainCookie), restored)
        assertTrue(restored[0].hostOnly)
        assertFalse(restored[0].persistent)
    }

    @Test
    fun authenticatedSessionSurvivesRestartButExpiredCookiesDoNot() = runBlocking {
        val file = tempSessionFile()
        val jar = SessionCookieJar()
        val expiring = Cookie.Builder().name("old").value("x").hostOnlyDomain("myftth.tci.ir")
            .expiresAt(System.currentTimeMillis() + 50).build()
        jar.saveFromResponse(url, listOf(sessionCookie, expiring))
        testSession(jar, file).apply {
            markAuthenticated()
            flush()
        }
        Thread.sleep(100)

        val newJar = SessionCookieJar()
        assertTrue(testSession(newJar, file).restore())
        assertEquals(listOf("PHPSESSID"), newJar.loadForRequest(url).map { it.name })
    }

    @Test
    fun unfinishedLoginIsNotSaved() = runBlocking {
        val file = tempSessionFile()
        val jar = SessionCookieJar()
        val session = testSession(jar, file)
        jar.saveFromResponse(url, listOf(sessionCookie))
        session.flush()
        assertFalse(file.exists())
        assertFalse(testSession(file = file).restore())
    }

    @Test
    fun corruptFileIsDeleted() = runBlocking {
        val file = tempSessionFile().apply { writeText("garbage") }
        assertFalse(testSession(file = file).restore())
        assertFalse(file.exists())
        file.writeText("enc:not json")
        assertNull(SessionStore(file, FakeCipher).load())
    }

    @Test
    fun staleExpiryDoesNotWipeANewerLogin() = runBlocking {
        val jar = SessionCookieJar()
        val file = tempSessionFile()
        val session = testSession(jar, file)
        jar.saveFromResponse(url, listOf(sessionCookie))
        session.markAuthenticated()
        val old = session.generation
        session.markAuthenticated()

        assertFalse(session.expire(old))
        assertTrue(session.isAuthenticated)
        assertTrue(session.expire(session.generation))
        session.flush()
        assertFalse(file.exists())
        assertTrue(jar.snapshot().isEmpty())
        assertTrue(session.consumeExpiredNotice())
    }
}
