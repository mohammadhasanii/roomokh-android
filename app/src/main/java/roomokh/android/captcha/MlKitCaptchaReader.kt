package roomokh.android.captcha

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * On-device recognition with the bundled ML Kit Latin model. Images are kept in
 * memory only and are never logged or stored.
 */
class MlKitCaptchaReader : CaptchaReader {

    override suspend fun read(image: ByteArray): String? = withContext(Dispatchers.Default) {
        try {
            val source = BitmapFactory.decodeByteArray(image, 0, image.size) ?: return@withContext null
            val plain = upscale(source)
            source.recycle()
            val binary = binarize(plain)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                recognizer.recognize(binary) ?: recognizer.recognize(plain)
            } finally {
                recognizer.close()
                binary.recycle()
                plain.recycle()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } catch (e: LinkageError) {
            // Native library missing on an unusual device: manual entry still works.
            null
        }
    }

    // Deliberately not cancellable: the bitmap must outlive the ML Kit task.
    private suspend fun TextRecognizer.recognize(bitmap: Bitmap): String? {
        val text = suspendCoroutine { continuation ->
            process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { continuation.resume(it.text) }
                .addOnFailureListener { continuation.resume(null) }
                .addOnCanceledListener { continuation.resume(null) }
        }
        return text?.let(CaptchaText::normalize)
    }

    /** Scales the image up onto a white, padded canvas (which also removes transparency). */
    private fun upscale(source: Bitmap): Bitmap {
        val scale = (TARGET_HEIGHT.toFloat() / source.height).coerceIn(1f, MAX_SCALE)
        val width = (source.width * scale).toInt()
        val height = (source.height * scale).toInt()
        val result = Bitmap.createBitmap(width + PADDING * 2, height + PADDING * 2, Bitmap.Config.ARGB_8888)
        Canvas(result).apply {
            drawColor(Color.WHITE)
            drawBitmap(
                source,
                null,
                Rect(PADDING, PADDING, PADDING + width, PADDING + height),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
        }
        return result
    }

    /** Grayscale plus Otsu threshold, giving dark characters on white. */
    private fun binarize(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val gray = IntArray(pixels.size) { i ->
            val p = pixels[i]
            (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000
        }
        val threshold = otsuThreshold(gray)
        for (i in pixels.indices) {
            pixels[i] = if (gray[i] <= threshold) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun otsuThreshold(gray: IntArray): Int {
        val histogram = IntArray(256)
        gray.forEach { histogram[it]++ }
        val total = gray.size
        val sum = histogram.indices.sumOf { it.toLong() * histogram[it] }

        var backgroundCount = 0
        var backgroundSum = 0L
        var best = 0.0
        var threshold = 127
        for (level in 0..255) {
            backgroundCount += histogram[level]
            if (backgroundCount == 0) continue
            val foregroundCount = total - backgroundCount
            if (foregroundCount == 0) break
            backgroundSum += level.toLong() * histogram[level]
            val difference = backgroundSum.toDouble() / backgroundCount -
                (sum - backgroundSum).toDouble() / foregroundCount
            val variance = backgroundCount.toDouble() * foregroundCount * difference * difference
            if (variance > best) {
                best = variance
                threshold = level
            }
        }
        return threshold
    }

    private companion object {
        const val TARGET_HEIGHT = 240
        const val MAX_SCALE = 6f
        const val PADDING = 32
    }
}
