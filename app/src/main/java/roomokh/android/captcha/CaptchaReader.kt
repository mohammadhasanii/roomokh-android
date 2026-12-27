package roomokh.android.captcha

/** Reads the number shown in a captcha image. */
interface CaptchaReader {

    /** The recognized code, or null when nothing trustworthy was read. Never throws for bad input. */
    suspend fun read(image: ByteArray): String?
}
