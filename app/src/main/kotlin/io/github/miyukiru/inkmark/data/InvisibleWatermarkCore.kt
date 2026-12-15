package io.github.miyukiru.inkmark.data

import java.util.zip.CRC32
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 隐形水印的核心实现：YCbCr 亮度通道 + 8x8 DCT + QIM 量化索引调制。
 *
 * 只依赖 Kotlin 标准库，方便在 JVM 单元测试里验证，再由 Android 层包装成 Bitmap 读写。
 */
object InvisibleWatermarkCore {

    const val DEFAULT_KEY = 0x494E4B4D

    private const val BLOCK = 8
    private const val PAYLOAD_CAPACITY = 48
    private const val HEADER_SIZE = 3
    private const val PACKET_SIZE = HEADER_SIZE + PAYLOAD_CAPACITY + 4
    private const val PACKET_BITS = PACKET_SIZE * 8
    private const val HAMMING_DATA_BITS = 11
    private const val HAMMING_CODE_BITS = 15
    private const val HAMMING_GROUPS = PACKET_BITS / HAMMING_DATA_BITS
    private const val CODED_BITS = HAMMING_GROUPS * HAMMING_CODE_BITS
    private const val MAX_REPEAT = 12
    private const val BITS_PER_BLOCK = 4
    private const val DELTA = 30f
    private const val MAX_COMPENSATION_ITERATIONS = 4

    /** 选取的中频系数位置 (v, u)，兼顾不可见性与抗 JPEG 压缩能力。 */
    private val COEFF_POSITIONS = arrayOf(
        intArrayOf(2, 2),
        intArrayOf(1, 3),
        intArrayOf(3, 1),
        intArrayOf(2, 3),
    )

    private val COSINE = Array(BLOCK) { u ->
        val alpha = if (u == 0) sqrt(1.0 / BLOCK) else sqrt(2.0 / BLOCK)
        FloatArray(BLOCK) { x ->
            (alpha * cos((2 * x + 1) * u * Math.PI / (2 * BLOCK))).toFloat()
        }
    }

    interface PixelStore {
        fun readBlock(x0: Int, y0: Int, out: IntArray)
        fun writeBlock(x0: Int, y0: Int, block: IntArray)
    }

    data class ExtractResult(
        val found: Boolean,
        val payload: String? = null,
        val confidence: Float = 0f,
    )

    fun embed(
        store: PixelStore,
        width: Int,
        height: Int,
        payload: String,
        key: Int = DEFAULT_KEY,
    ): Boolean {
        val bytes = payload.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return false
        val packet = buildPacket(bytes)
        val bits = encodeHamming(bytesToBits(packet))

        val blocksX = width / BLOCK
        val blocksY = height / BLOCK
        if (blocksX <= 0 || blocksY <= 0) return false
        val totalBlocks = blocksX * blocksY
        val repeat = minOf(MAX_REPEAT, totalBlocks * BITS_PER_BLOCK / CODED_BITS)
        if (repeat < 1) return false
        val totalSlots = CODED_BITS * repeat
        val neededBlocks = (totalSlots + BITS_PER_BLOCK - 1) / BITS_PER_BLOCK
        val sequence = BlockSequence(totalBlocks, key)
        val block = IntArray(BLOCK * BLOCK)
        val slotBits = IntArray(BITS_PER_BLOCK)

        for (b in 0 until neededBlocks) {
            val baseSlot = b * BITS_PER_BLOCK
            var count = 0
            for (c in 0 until BITS_PER_BLOCK) {
                val slot = baseSlot + c
                if (slot < totalSlots) {
                    slotBits[c] = bits[slot % CODED_BITS]
                    count = c + 1
                }
            }
            if (count == 0) break
            val index = sequence.at(b)
            val x0 = (index % blocksX) * BLOCK
            val y0 = (index / blocksX) * BLOCK
            store.readBlock(x0, y0, block)
            embedIntoBlock(block, slotBits, count)
            store.writeBlock(x0, y0, block)
        }
        return true
    }

    fun extract(
        store: PixelStore,
        width: Int,
        height: Int,
        key: Int = DEFAULT_KEY,
    ): ExtractResult {
        val blocksX = width / BLOCK
        val blocksY = height / BLOCK
        if (blocksX <= 0 || blocksY <= 0) return ExtractResult(false)
        val totalBlocks = blocksX * blocksY
        val repeat = minOf(MAX_REPEAT, totalBlocks * BITS_PER_BLOCK / CODED_BITS)
        if (repeat < 1) return ExtractResult(false)
        val totalSlots = CODED_BITS * repeat
        val neededBlocks = (totalSlots + BITS_PER_BLOCK - 1) / BITS_PER_BLOCK
        val sequence = BlockSequence(totalBlocks, key)
        val softSums = FloatArray(CODED_BITS)
        val counts = IntArray(CODED_BITS)
        val block = IntArray(BLOCK * BLOCK)
        val luma = FloatArray(BLOCK * BLOCK)
        val dct = FloatArray(BLOCK * BLOCK)

        for (b in 0 until neededBlocks) {
            val baseSlot = b * BITS_PER_BLOCK
            val index = sequence.at(b)
            val x0 = (index % blocksX) * BLOCK
            val y0 = (index / blocksX) * BLOCK
            store.readBlock(x0, y0, block)
            for (i in block.indices) {
                val color = block[i]
                val r = (color ushr 16) and 0xFF
                val g = (color ushr 8) and 0xFF
                val bl = color and 0xFF
                luma[i] = 0.299f * r + 0.587f * g + 0.114f * bl
            }
            forwardDct(luma, dct)
            for (c in 0 until BITS_PER_BLOCK) {
                val slot = baseSlot + c
                if (slot >= totalSlots) break
                val pos = COEFF_POSITIONS[c]
                val value = dct[pos[0] * BLOCK + pos[1]]
                val bitIndex = slot % CODED_BITS
                softSums[bitIndex] += softDetect(value)
                counts[bitIndex]++
            }
        }

        val codedBits = IntArray(CODED_BITS)
        var confidenceSum = 0f
        for (i in 0 until CODED_BITS) {
            val count = counts[i].coerceAtLeast(1)
            val sum = softSums[i]
            codedBits[i] = if (sum >= 0f) 0 else 1
            confidenceSum += abs(sum) / count
        }
        val confidence = confidenceSum / CODED_BITS
        val packet = bitsToBytes(decodeHamming(codedBits))
        val payload = parsePacket(packet)
        return ExtractResult(payload != null, payload, confidence)
    }

    fun embedPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        payload: String,
        key: Int = DEFAULT_KEY,
    ): Boolean = embed(arrayStore(pixels, width), width, height, payload, key)

    fun extractPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        key: Int = DEFAULT_KEY,
    ): ExtractResult = extract(arrayStore(pixels, width), width, height, key)

    private fun arrayStore(pixels: IntArray, width: Int): PixelStore = object : PixelStore {
        override fun readBlock(x0: Int, y0: Int, out: IntArray) {
            for (y in 0 until BLOCK) {
                val row = (y0 + y) * width + x0
                for (x in 0 until BLOCK) out[y * BLOCK + x] = pixels[row + x]
            }
        }

        override fun writeBlock(x0: Int, y0: Int, block: IntArray) {
            for (y in 0 until BLOCK) {
                val row = (y0 + y) * width + x0
                for (x in 0 until BLOCK) pixels[row + x] = block[y * BLOCK + x]
            }
        }
    }

    private fun buildPacket(payload: ByteArray): ByteArray {
        val length = minOf(payload.size, PAYLOAD_CAPACITY)
        val packet = ByteArray(PACKET_SIZE)
        packet[0] = 'I'.code.toByte()
        packet[1] = 'M'.code.toByte()
        packet[2] = length.toByte()
        System.arraycopy(payload, 0, packet, HEADER_SIZE, length)
        val crc = CRC32()
        crc.update(packet, 0, HEADER_SIZE + PAYLOAD_CAPACITY)
        val value = crc.value
        val crcOffset = HEADER_SIZE + PAYLOAD_CAPACITY
        packet[crcOffset] = (value ushr 24).toByte()
        packet[crcOffset + 1] = (value ushr 16).toByte()
        packet[crcOffset + 2] = (value ushr 8).toByte()
        packet[crcOffset + 3] = value.toByte()
        return packet
    }

    private fun parsePacket(packet: ByteArray): String? {
        if (packet.size != PACKET_SIZE) return null
        if (packet[0] != 'I'.code.toByte() || packet[1] != 'M'.code.toByte()) return null
        val length = packet[2].toInt() and 0xFF
        if (length > PAYLOAD_CAPACITY) return null
        val crc = CRC32()
        crc.update(packet, 0, HEADER_SIZE + PAYLOAD_CAPACITY)
        val expected = crc.value
        val crcOffset = HEADER_SIZE + PAYLOAD_CAPACITY
        val stored = ((packet[crcOffset].toInt() and 0xFF) shl 24) or
            ((packet[crcOffset + 1].toInt() and 0xFF) shl 16) or
            ((packet[crcOffset + 2].toInt() and 0xFF) shl 8) or
            (packet[crcOffset + 3].toInt() and 0xFF)
        if (expected.toInt() != stored) return null
        return String(packet, HEADER_SIZE, length, Charsets.UTF_8)
    }

    private fun bytesToBits(bytes: ByteArray): IntArray {
        val bits = IntArray(bytes.size * 8)
        for (i in bytes.indices) {
            val value = bytes[i].toInt() and 0xFF
            for (b in 0 until 8) {
                bits[i * 8 + b] = (value ushr (7 - b)) and 1
            }
        }
        return bits
    }

    private fun bitsToBytes(bits: IntArray): ByteArray {
        val bytes = ByteArray(bits.size / 8)
        for (i in bytes.indices) {
            var value = 0
            for (b in 0 until 8) {
                value = (value shl 1) or (bits[i * 8 + b] and 1)
            }
            bytes[i] = value.toByte()
        }
        return bytes
    }

    private fun embedIntoBlock(block: IntArray, bits: IntArray, count: Int) {
        val y = FloatArray(BLOCK * BLOCK)
        val cb = FloatArray(BLOCK * BLOCK)
        val cr = FloatArray(BLOCK * BLOCK)
        val alpha = IntArray(BLOCK * BLOCK)
        for (i in block.indices) {
            val color = block[i]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            y[i] = 0.299f * r + 0.587f * g + 0.114f * b
            cb[i] = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b - 128f
            cr[i] = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b - 128f
            alpha[i] = color and 0xFF000000.toInt()
        }
        val dct = FloatArray(BLOCK * BLOCK)
        forwardDct(y, dct)
        val targets = FloatArray(count)
        val indices = IntArray(count)
        for (c in 0 until count) {
            val pos = COEFF_POSITIONS[c]
            val idx = pos[0] * BLOCK + pos[1]
            indices[c] = idx
            targets[c] = quantize(dct[idx], bits[c])
            dct[idx] = targets[c]
        }

        val rgb = IntArray(BLOCK * BLOCK)
        val lumaOut = FloatArray(BLOCK * BLOCK)
        val actual = FloatArray(BLOCK * BLOCK)
        var iteration = 0
        while (true) {
            inverseDct(dct, y)
            // 转回 RGB 后按 0..255 截断，再重新计算亮度，
            // 与提取端读取到的像素保持一致（高光/暗部/饱和色块会触发截断）。
            for (i in block.indices) {
                val newCb = cb[i]
                val newCr = cr[i]
                val r = (y[i] + 1.402f * newCr).roundToInt().coerceIn(0, 255)
                val g = (y[i] - 0.344136f * newCb - 0.714136f * newCr).roundToInt().coerceIn(0, 255)
                val b = (y[i] + 1.772f * newCb).roundToInt().coerceIn(0, 255)
                rgb[i] = alpha[i] or (r shl 16) or (g shl 8) or b
                lumaOut[i] = 0.299f * r + 0.587f * g + 0.114f * b
            }
            forwardDct(lumaOut, actual)
            var maxError = 0f
            for (c in 0 until count) {
                val error = targets[c] - actual[indices[c]]
                if (abs(error) > abs(maxError)) maxError = error
            }
            if (abs(maxError) < 0.5f || iteration >= MAX_COMPENSATION_ITERATIONS) break
            // 截断会让实际系数偏离目标，迭代补偿量化系数，保证写入后的像素仍落在目标量化格内。
            for (c in 0 until count) {
                val target = targets[c]
                val updated = dct[indices[c]] + (target - actual[indices[c]])
                dct[indices[c]] = updated.coerceIn(target - DELTA, target + DELTA)
            }
            iteration++
        }
        for (i in block.indices) block[i] = rgb[i]
    }

    internal fun encodeHamming(dataBits: IntArray): IntArray {
        val out = IntArray(CODED_BITS)
        val code = IntArray(HAMMING_CODE_BITS + 1)
        for (g in 0 until HAMMING_GROUPS) {
            val dataBase = g * HAMMING_DATA_BITS
            var dataIndex = 0
            for (pos in 1..HAMMING_CODE_BITS) {
                if (isPowerOfTwo(pos)) continue
                code[pos] = dataBits[dataBase + dataIndex] and 1
                dataIndex++
            }
            for (parityPos in intArrayOf(1, 2, 4, 8)) {
                var parity = 0
                for (pos in 1..HAMMING_CODE_BITS) {
                    if (pos != parityPos && (pos and parityPos) != 0) {
                        parity = parity xor code[pos]
                    }
                }
                code[parityPos] = parity
            }
            val outBase = g * HAMMING_CODE_BITS
            for (pos in 1..HAMMING_CODE_BITS) out[outBase + pos - 1] = code[pos]
        }
        return out
    }

    internal fun decodeHamming(codedBits: IntArray): IntArray {
        val out = IntArray(PACKET_BITS)
        val code = IntArray(HAMMING_CODE_BITS + 1)
        for (g in 0 until HAMMING_GROUPS) {
            val base = g * HAMMING_CODE_BITS
            var syndrome = 0
            for (pos in 1..HAMMING_CODE_BITS) {
                val bit = codedBits[base + pos - 1] and 1
                code[pos] = bit
                if (bit == 1) syndrome = syndrome xor pos
            }
            if (syndrome != 0 && syndrome <= HAMMING_CODE_BITS) {
                code[syndrome] = code[syndrome] xor 1
            }
            val outBase = g * HAMMING_DATA_BITS
            var dataIndex = 0
            for (pos in 1..HAMMING_CODE_BITS) {
                if (isPowerOfTwo(pos)) continue
                out[outBase + dataIndex] = code[pos]
                dataIndex++
            }
        }
        return out
    }

    private fun isPowerOfTwo(value: Int): Boolean = value > 0 && (value and (value - 1)) == 0

    private fun forwardDct(input: FloatArray, output: FloatArray) {
        val tmp = FloatArray(BLOCK * BLOCK)
        for (row in 0 until BLOCK) {
            for (u in 0 until BLOCK) {
                var sum = 0f
                val basis = COSINE[u]
                val offset = row * BLOCK
                for (x in 0 until BLOCK) sum += basis[x] * input[offset + x]
                tmp[offset + u] = sum
            }
        }
        for (v in 0 until BLOCK) {
            val basis = COSINE[v]
            for (u in 0 until BLOCK) {
                var sum = 0f
                for (row in 0 until BLOCK) sum += basis[row] * tmp[row * BLOCK + u]
                output[v * BLOCK + u] = sum
            }
        }
    }

    private fun inverseDct(input: FloatArray, output: FloatArray) {
        val tmp = FloatArray(BLOCK * BLOCK)
        for (row in 0 until BLOCK) {
            for (u in 0 until BLOCK) {
                var sum = 0f
                for (v in 0 until BLOCK) sum += COSINE[v][row] * input[v * BLOCK + u]
                tmp[row * BLOCK + u] = sum
            }
        }
        for (row in 0 until BLOCK) {
            val offset = row * BLOCK
            for (x in 0 until BLOCK) {
                var sum = 0f
                for (u in 0 until BLOCK) sum += tmp[offset + u] * COSINE[u][x]
                output[offset + x] = sum
            }
        }
    }

    private fun quantize(value: Float, bit: Int): Float {
        return if (bit == 0) {
            Math.round(value / DELTA) * DELTA
        } else {
            Math.round((value - DELTA / 2f) / DELTA) * DELTA + DELTA / 2f
        }
    }

    /** 返回 [-1, 1] 的软判决值：正数倾向比特 0，负数倾向比特 1。 */
    private fun softDetect(value: Float): Float {
        val d0 = abs(value - Math.round(value / DELTA) * DELTA)
        val shifted = Math.round((value - DELTA / 2f) / DELTA) * DELTA + DELTA / 2f
        val d1 = abs(value - shifted)
        return ((d1 - d0) / (DELTA / 2f)).coerceIn(-1f, 1f)
    }

    private class BlockSequence(private val total: Int, key: Int) {
        private val offset: Int
        private val step: Int

        init {
            var state = key xor 0x9E3779B9.toInt()
            state = state * 1664525 + 1013904223
            offset = ((state ushr 1).toLong() % total).toInt()
            var candidate = (((state * 1103515245 + 12345) ushr 1).toLong() % total).toInt()
            if (candidate == 0) candidate = 1
            while (gcd(candidate, total) != 1) {
                candidate++
                if (candidate >= total) candidate = 1
            }
            step = candidate
        }

        fun at(index: Int): Int {
            return ((offset.toLong() + index.toLong() * step) % total).toInt()
        }

        private fun gcd(a: Int, b: Int): Int {
            var x = a
            var y = b
            while (y != 0) {
                val t = x % y
                x = y
                y = t
            }
            return x
        }
    }
}
