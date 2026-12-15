package io.github.miyukiru.inkmark

import io.github.miyukiru.inkmark.data.InvisibleWatermarkCore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.log10

class InvisibleWatermarkTest {

    private val width = 640
    private val height = 480
    private val payload = "InkMark|Evelyn|2026-12-15"

    private fun sourcePixels(): IntArray {
        val random = Random(42)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r = (40 + x * 180 / width + random.nextInt(24)).coerceIn(0, 255)
                val g = (70 + y * 150 / height + random.nextInt(24)).coerceIn(0, 255)
                val b = (110 + ((x + y) % 90) + random.nextInt(24)).coerceIn(0, 255)
                pixels[y * width + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return pixels
    }

    private fun psnr(a: IntArray, b: IntArray): Double {
        var sum = 0.0
        for (i in a.indices) {
            val dr = ((a[i] ushr 16) and 0xFF) - ((b[i] ushr 16) and 0xFF)
            val dg = ((a[i] ushr 8) and 0xFF) - ((b[i] ushr 8) and 0xFF)
            val db = (a[i] and 0xFF) - (b[i] and 0xFF)
            sum += dr * dr + dg * dg + db * db
        }
        val mse = sum / (a.size * 3.0)
        return 10 * log10(255.0 * 255.0 / mse)
    }

    private fun toBufferedImage(pixels: IntArray, w: Int = width, h: Int = height): BufferedImage {
        val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, w, h, pixels, 0, w)
        return image
    }

    private fun fromBufferedImage(image: BufferedImage): IntArray {
        val w = image.width
        val h = image.height
        val pixels = IntArray(w * h)
        image.getRGB(0, 0, w, h, pixels, 0, w)
        for (i in pixels.indices) pixels[i] = pixels[i] or (0xFF shl 24)
        return pixels
    }

    private fun jpegRoundTrip(
        pixels: IntArray,
        quality: Float,
        w: Int = width,
        h: Int = height,
    ): IntArray {
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        val param = writer.defaultWriteParam
        param.compressionMode = ImageWriteParam.MODE_EXPLICIT
        param.compressionQuality = quality
        val out = ByteArrayOutputStream()
        ImageIO.createImageOutputStream(out).use { ios ->
            writer.output = ios
            writer.write(null, IIOImage(toBufferedImage(pixels, w, h), null, null), param)
        }
        writer.dispose()
        val decoded = ImageIO.read(ByteArrayInputStream(out.toByteArray()))
        return fromBufferedImage(decoded)
    }

    @Test
    fun embedAndExtractAfterJpeg() {
        val original = sourcePixels()
        val embedded = original.copyOf()
        assertTrue(InvisibleWatermarkCore.embedPixels(embedded, width, height, payload))
        val quality = psnr(original, embedded)
        println("PSNR after embed: %.2f dB".format(quality))
        assertTrue("PSNR too low: $quality", quality > 35.0)

        for (q in listOf(0.95f, 0.9f, 0.85f, 0.8f)) {
            val jpegPixels = jpegRoundTrip(embedded, q)
            val result = InvisibleWatermarkCore.extractPixels(jpegPixels, width, height)
            println("JPEG q=$q -> found=${result.found} confidence=${result.confidence} payload=${result.payload}")
            assertTrue("failed at q=$q", result.found)
            assertEquals(payload, result.payload)
        }
    }

    @Test
    fun unicodePayloadSurvivesJpeg() {
        val original = sourcePixels()
        val embedded = original.copyOf()
        val text = "墨印 · Evelyn · 2026-12-15"
        assertTrue(InvisibleWatermarkCore.embedPixels(embedded, width, height, text))
        val result = InvisibleWatermarkCore.extractPixels(jpegRoundTrip(embedded, 0.9f), width, height)
        assertTrue(result.found)
        assertEquals(text, result.payload)
    }

    @Test
    fun tinyImageRejectsEmbedding() {
        val pixels = IntArray(64 * 64) { 0xFF808080.toInt() }
        assertFalse(InvisibleWatermarkCore.embedPixels(pixels, 64, 64, payload))
    }

    @Test
    fun extractWithoutWatermarkFails() {
        val original = sourcePixels()
        val result = InvisibleWatermarkCore.extractPixels(original, width, height)
        println("no watermark -> found=${result.found} confidence=${result.confidence}")
        assertFalse(result.found)
    }

    @Test
    fun brightBackgroundSurvivesJpeg() {
        val w = 1200
        val h = 900
        val pixels = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        for (y in 100 until 800 step 60) {
            for (yy in y until y + 20) {
                for (x in 100 until 900) pixels[yy * w + x] = 0xFF202020.toInt()
            }
        }
        assertTrue(InvisibleWatermarkCore.embedPixels(pixels, w, h, payload))
        for (q in listOf(0.95f, 0.85f, 0.8f)) {
            val jpeg = jpegRoundTrip(pixels, q, w, h)
            val result = InvisibleWatermarkCore.extractPixels(jpeg, w, h)
            println("bright JPEG q=$q -> found=${result.found} confidence=${result.confidence} payload=${result.payload}")
            assertTrue("bright failed at q=$q", result.found)
            assertEquals(payload, result.payload)
        }
    }

    @Test
    fun pureWhiteImageSurvivesJpeg() {
        val w = 1024
        val h = 768
        val pixels = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        assertTrue(InvisibleWatermarkCore.embedPixels(pixels, w, h, payload))
        val result = InvisibleWatermarkCore.extractPixels(jpegRoundTrip(pixels, 0.95f, w, h), w, h)
        assertTrue(result.found)
        assertEquals(payload, result.payload)
    }

    @Test
    fun hammingCorrectsSingleBitErrors() {
        val random = Random(7)
        val data = IntArray(440) { random.nextInt(2) }
        val coded = InvisibleWatermarkCore.encodeHamming(data)
        assertEquals(600, coded.size)
        assertArrayEquals(data, InvisibleWatermarkCore.decodeHamming(coded))
        val corrupted = coded.copyOf()
        for (g in 0 until 40) {
            val pos = random.nextInt(15)
            corrupted[g * 15 + pos] = corrupted[g * 15 + pos] xor 1
        }
        assertArrayEquals(data, InvisibleWatermarkCore.decodeHamming(corrupted))
    }
}
