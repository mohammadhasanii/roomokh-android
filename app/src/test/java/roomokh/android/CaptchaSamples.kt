package roomokh.android

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.util.zip.Inflater
import kotlin.math.abs

/** Labelled captcha images kept outside the app (never packaged). */
object CaptchaSamples {

    class Sample(val number: Int, val label: String, val pixels: IntArray, val width: Int, val height: Int)

    /** Unit tests run in the module directory. */
    val folder = File("../captcha-samples")

    fun load(): List<Sample> {
        val labels = File(folder, "labels.csv")
        if (!labels.isFile) return emptyList()
        return labels.readLines().drop(1).filter { it.isNotBlank() }.map { line ->
            val (name, label) = line.split(',')
            val (pixels, width, height) = decodePng(File(folder, name))
            Sample(name.filter { it.isDigit() }.toInt(), label.trim(), pixels, width, height)
        }
    }

    /** Minimal decoder for 8-bit, non-interlaced RGB/RGBA/grey PNGs (javax.imageio is unavailable here). */
    private fun decodePng(file: File): Triple<IntArray, Int, Int> {
        var width = 0
        var height = 0
        var channels = 0
        val compressed = ByteArrayOutputStream()
        DataInputStream(file.inputStream().buffered()).use { input ->
            input.readFully(ByteArray(8))
            while (true) {
                val length = input.readInt()
                val type = String(ByteArray(4).also { input.readFully(it) }, Charsets.US_ASCII)
                val data = ByteArray(length).also { input.readFully(it) }
                input.readInt()
                if (type == "IEND") break
                if (type == "IDAT") compressed.write(data)
                if (type == "IHDR") {
                    val header = DataInputStream(data.inputStream())
                    width = header.readInt()
                    height = header.readInt()
                    check(data[8].toInt() == 8 && data[12].toInt() == 0) { "Unsupported PNG: ${file.name}" }
                    channels = when (data[9].toInt()) {
                        0 -> 1
                        2 -> 3
                        6 -> 4
                        else -> error("Unsupported PNG colour type: ${file.name}")
                    }
                }
            }
        }

        val stride = width * channels
        val raw = ByteArray(height * (stride + 1))
        Inflater().run {
            setInput(compressed.toByteArray())
            var offset = 0
            while (offset < raw.size && !finished()) offset += inflate(raw, offset, raw.size - offset)
            end()
        }

        val bytes = IntArray(height * stride)
        for (y in 0 until height) {
            val filter = raw[y * (stride + 1)].toInt()
            for (x in 0 until stride) {
                val left = if (x >= channels) bytes[y * stride + x - channels] else 0
                val up = if (y > 0) bytes[(y - 1) * stride + x] else 0
                val corner = if (y > 0 && x >= channels) bytes[(y - 1) * stride + x - channels] else 0
                val predicted = when (filter) {
                    1 -> left
                    2 -> up
                    3 -> (left + up) / 2
                    4 -> {
                        val p = left + up - corner
                        val a = abs(p - left)
                        val b = abs(p - up)
                        val c = abs(p - corner)
                        if (a <= b && a <= c) left else if (b <= c) up else corner
                    }
                    else -> 0
                }
                bytes[y * stride + x] = (raw[y * (stride + 1) + 1 + x] + predicted) and 255
            }
        }

        val pixels = IntArray(width * height) { i ->
            val o = i * channels
            val r = bytes[o]
            val g = if (channels == 1) r else bytes[o + 1]
            val b = if (channels == 1) r else bytes[o + 2]
            val alpha = if (channels == 4) bytes[o + 3] else 255
            (alpha shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Triple(pixels, width, height)
    }
}
