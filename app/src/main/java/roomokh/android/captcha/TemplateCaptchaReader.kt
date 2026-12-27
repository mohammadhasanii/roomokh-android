package roomokh.android.captcha

import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tries the template matcher first and asks [fallback] only when it is not confident. */
class TemplateCaptchaReader(
    private val fallback: CaptchaReader,
    private val match: suspend (ByteArray) -> Recognition? = bitmapMatcher(DigitRecognizer()),
) : CaptchaReader {

    override suspend fun read(image: ByteArray): String? {
        val result = match(image)
        return if (result != null && result.confidence >= DigitRecognizer.MIN_CONFIDENCE) {
            result.digits
        } else {
            fallback.read(image)
        }
    }

    private companion object {
        fun bitmapMatcher(recognizer: DigitRecognizer): suspend (ByteArray) -> Recognition? = { image ->
            withContext(Dispatchers.Default) {
                runCatching {
                    BitmapFactory.decodeByteArray(image, 0, image.size)?.let { bitmap ->
                        val pixels = IntArray(bitmap.width * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        val result = recognizer.recognize(pixels, bitmap.width, bitmap.height)
                        bitmap.recycle()
                        result
                    }
                }.getOrNull()
            }
        }
    }
}
