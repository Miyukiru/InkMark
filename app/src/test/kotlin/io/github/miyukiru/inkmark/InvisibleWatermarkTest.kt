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

    private fun sourcePixels(w: Int = width, h: Int = height): IntArray {
        val random = Random(42)
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val r = (40 + x * 180 / w + random.nextInt(24)).coerceIn(0, 255)
                val g = (70 + y * 150 / h + random.nextInt(24)).coerceIn(0, 255)
                val b = (110 + ((x + y) % 90) + random.nextInt(24)).coerceIn(0, 255)
                pixels[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return pixels
    }

    private fun crop(pixels: IntArray, w: Int, left: Int, top: Int, cw: Int, ch: Int): IntArray {
        val out = IntArray(cw * ch)
        for (y in 0 until ch) {
            System.arraycopy(pixels, (top + y) * w + left, out, y * cw, cw)
        }
        return out
    }

    private fun transform(pixels: IntArray, fn: (Int, Int, Int) -> Triple<Int, Int, Int>): IntArray {
        return IntArray(pixels.size) { i ->
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val (nr, ng, nb) = fn(r, g, b)
            (0xFF shl 24) or (nr.coerceIn(0, 255) shl 16) or (ng.coerceIn(0, 255) shl 8) or nb.coerceIn(0, 255)
        }
    }

    private fun blur5x5(pixels: IntArray, w: Int, h: Int): IntArray {
        val weights = intArrayOf(1, 4, 6, 4, 1)
        val tmp = IntArray(w * h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0; var g = 0; var b = 0; var sum = 0
                for (k in -2..2) {
                    val xx = (x + k).coerceIn(0, w - 1)
                    val c = pixels[y * w + xx]
                    val wt = weights[k + 2]
                    r += ((c ushr 16) and 0xFF) * wt
                    g += ((c ushr 8) and 0xFF) * wt
                    b += (c and 0xFF) * wt
                    sum += wt
                }
                tmp[y * w + x] = (0xFF shl 24) or ((r / sum) shl 16) or ((g / sum) shl 8) or (b / sum)
            }
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0; var g = 0; var b = 0; var sum = 0
                for (k in -2..2) {
                    val yy = (y + k).coerceIn(0, h - 1)
                    val c = tmp[yy * w + x]
                    val wt = weights[k + 2]
                    r += ((c ushr 16) and 0xFF) * wt
                    g += ((c ushr 8) and 0xFF) * wt
                    b += (c and 0xFF) * wt
                    sum += wt
                }
                out[y * w + x] = (0xFF shl 24) or ((r / sum) shl 16) or ((g / sum) shl 8) or (b / sum)
            }
        }
        return out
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
    fun survivesCropping() {
        val w = 800
        val h = 600
        val embedded = sourcePixels(w, h)
        assertTrue(InvisibleWatermarkCore.embedPixels(embedded, w, h, payload))
        // 非 8 对齐偏移的裁切
        val cropped = crop(embedded, w, 37, 53, 600, 480)
        val direct = InvisibleWatermarkCore.extractPixels(cropped, 600, 480)
        assertTrue("crop direct failed", direct.found)
        assertEquals(payload, direct.payload)
        val jpegCropped = jpegRoundTrip(cropped, 0.9f, 600, 480)
        val afterJpeg = InvisibleWatermarkCore.extractPixels(jpegCropped, 600, 480)
        assertTrue("crop + jpeg failed", afterJpeg.found)
        assertEquals(payload, afterJpeg.payload)
    }

    @Test
    fun survivesNoiseAndOverlay() {
        val w = 800
        val h = 600
        val embedded = sourcePixels(w, h)
        assertTrue(InvisibleWatermarkCore.embedPixels(embedded, w, h, payload))

        val random = Random(99)
        val noisy = IntArray(embedded.size) { i ->
            val c = embedded[i]
            val r = (((c ushr 16) and 0xFF) + random.nextGaussian() * 12).toInt().coerceIn(0, 255)
            val g = (((c ushr 8) and 0xFF) + random.nextGaussian() * 12).toInt().coerceIn(0, 255)
            val b = ((c and 0xFF) + random.nextGaussian() * 12).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val noiseResult = InvisibleWatermarkCore.extractPixels(noisy, w, h)
        assertTrue("noise failed", noiseResult.found)
        assertEquals(payload, noiseResult.payload)

        val overlaid = embedded.copyOf()
        for (y in 0 until h) {
            for (x in 0 until (w * 40 / 100)) {
                overlaid[y * w + x] = 0xFFE02020.toInt()
            }
        }
        val overlayResult = InvisibleWatermarkCore.extractPixels(overlaid, w, h)
        assertTrue("overlay failed", overlayResult.found)
        assertEquals(payload, overlayResult.payload)
    }

    @Test
    fun survivesCommonFilters() {
        val w = 800
        val h = 600
        val embedded = sourcePixels(w, h)
        assertTrue(InvisibleWatermarkCore.embedPixels(embedded, w, h, payload))

        val bright = transform(embedded) { r, g, b -> Triple((r * 1.2).toInt(), (g * 1.2).toInt(), (b * 1.2).toInt()) }
        assertTrue(InvisibleWatermarkCore.extractPixels(bright, w, h).found)

        val contrast = transform(embedded) { r, g, b ->
            val f = { v: Int -> ((v - 128) * 1.2 + 128).toInt() }
            Triple(f(r), f(g), f(b))
        }
        assertTrue(InvisibleWatermarkCore.extractPixels(contrast, w, h).found)

        val gray = transform(embedded) { r, g, b ->
            val y = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
            Triple(y, y, y)
        }
        assertTrue(InvisibleWatermarkCore.extractPixels(gray, w, h).found)

        val blurred = blur5x5(embedded, w, h)
        val blurResult = InvisibleWatermarkCore.extractPixels(blurred, w, h)
        assertTrue("blur failed", blurResult.found)
        assertEquals(payload, blurResult.payload)
    }

    @Test
    fun longPayloadIsTruncatedAtCharBoundary() {
        val w = 800
        val h = 600
        val pixels = sourcePixels(w, h)
        val text = "墨印隐形水印自定义内容测试文本墨印隐形水印自定义内容测试文本"
        assertTrue(InvisibleWatermarkCore.embedPixels(pixels, w, h, text))
        val result = InvisibleWatermarkCore.extractPixels(pixels, w, h)
        assertTrue(result.found)
        val extracted = result.payload.orEmpty()
        assertEquals(16, extracted.length)
        assertTrue(text.startsWith(extracted))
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
