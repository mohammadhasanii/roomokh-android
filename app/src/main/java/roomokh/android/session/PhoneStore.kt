package roomokh.android.session

import java.io.File

/**
 * The last mobile number the server accepted, encrypted in its own file so it
 * outlives the session (expiry and log out). Disk work: keep off the main thread.
 */
class PhoneStore(private val file: File, private val cipher: SessionCipher) {

    /** Null when nothing usable is saved. */
    fun load(): String? {
        if (!file.exists()) return null
        return try {
            cipher.decrypt(file.readBytes()).toString(Charsets.UTF_8)
                .takeIf { phone -> phone.isNotEmpty() && phone.all { it.isDigit() } }
        } catch (e: Exception) {
            file.delete()
            null
        }
    }

    fun save(phone: String) {
        runCatching { file.writeBytes(cipher.encrypt(phone.toByteArray())) }
    }
}
