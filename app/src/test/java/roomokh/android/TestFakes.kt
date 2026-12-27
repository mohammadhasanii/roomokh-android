package roomokh.android

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import roomokh.android.network.SessionCookieJar
import roomokh.android.session.SessionCipher
import roomokh.android.session.SessionManager
import roomokh.android.session.SessionStore
import java.io.File

/** Reversible and obviously not secure; the Keystore is unavailable on the JVM. */
object FakeCipher : SessionCipher {
    override fun encrypt(plain: ByteArray) = "enc:".toByteArray() + plain.map { (it + 1).toByte() }.toByteArray()

    override fun decrypt(data: ByteArray): ByteArray {
        require(String(data.copyOf(4)) == "enc:") { "corrupt" }
        return data.drop(4).map { (it - 1).toByte() }.toByteArray()
    }
}

fun tempSessionFile(): File = File.createTempFile("session", ".bin").apply {
    delete()
    deleteOnExit()
}

fun testSession(
    jar: SessionCookieJar = SessionCookieJar(),
    file: File = tempSessionFile(),
) = SessionManager(jar, SessionStore(file, FakeCipher))

/** Answers every request locally with [body]; nothing leaves the machine. */
fun cannedClient(
    jar: SessionCookieJar,
    onRequest: (Request) -> Unit = {},
    body: (Request) -> String,
): OkHttpClient = OkHttpClient.Builder().cookieJar(jar).addInterceptor { chain ->
    val request = chain.request()
    onRequest(request)
    Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body(body(request).toResponseBody())
        .build()
}.build()
