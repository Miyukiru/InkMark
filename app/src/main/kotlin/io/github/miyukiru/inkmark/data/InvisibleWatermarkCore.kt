package io.github.miyukiru.inkmark.data

import java.util.zip.CRC32
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 隐形水印的核心实现：YCbCr 亮度通道 + 8x8 块 DCT 中频系数加性扩频调制。
 *
 * 每个块把 4 个中频系数按 ±AMPLITUDE 写入比特；嵌入使用周期性的块槽位映射
 * （与图片宽高无关），检测端先搜索 8x8 网格偏移，再尝试槽位循环移位。
 * 全图大量重复样本的累加使水印对裁切、局部遮挡、噪声与线性滤镜都有较好的耐受性。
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
    private const val BITS_PER_BLOCK = 4
    private const val SLOTS_PER_COPY = CODED_BITS / BITS_PER_BLOCK
    private const val SLOT_STRIDE = 37
    private const val AMPLITUDE_MIN = 5.5f
    private const val AMPLITUDE_MAX = 9.5f
    private const val AMPLITUDE_REF = (AMPLITUDE_MIN + AMPLITUDE_MAX) / 2f
    private const val TEXTURE_LOW = 1.5f
    private const val TEXTURE_HIGH = 18f
    private const val MAX_COMPENSATION_ITERATIONS = 4
    private const val PROBE_BLOCKS = 1024
    private const val MAX_OFFSET_CANDIDATES = 8
    private const val SMALL_IMAGE_BLOCKS = 12000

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

    /** 4 个目标 DCT 系数对应的 8x8 空间基函数，内积即为该系数值。 */
    private val BASIS = Array(BITS_PER_BLOCK) { c ->
        val v = COEFF_POSITIONS[c][0]
        val u = COEFF_POSITIONS[c][1]
        FloatArray(BLOCK * BLOCK) { idx ->
            COSINE[v][idx / BLOCK] * COSINE[u][idx % BLOCK]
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

    private class EmbedWorkspace {
        val y = FloatArray(BLOCK * BLOCK)
        val cb = FloatArray(BLOCK * BLOCK)
        val cr = FloatArray(BLOCK * BLOCK)
        val alpha = IntArray(BLOCK * BLOCK)
        val rgb = IntArray(BLOCK * BLOCK)
        val luma = FloatArray(BLOCK * BLOCK)
        val orig = FloatArray(BITS_PER_BLOCK)
        val target = FloatArray(BITS_PER_BLOCK)
        val delta = FloatArray(BITS_PER_BLOCK)
        val actual = FloatArray(BITS_PER_BLOCK)
        var amplitude = AMPLITUDE_MIN
    }

    private class ExtractWorkspace {
        val block = IntArray(BLOCK * BLOCK)
        val luma = FloatArray(BLOCK * BLOCK)
        val sums = FloatArray(CODED_BITS)
        val counts = IntArray(CODED_BITS)
    }

    fun embed(
        store: PixelStore,
        width: Int,
        height: Int,
        payload: String,
        key: Int = DEFAULT_KEY,
    ): Boolean {
        val bytes = truncateUtf8(payload, PAYLOAD_CAPACITY)
        if (bytes.isEmpty()) return false
        val packet = buildPacket(bytes)
        val scrambled = scrambleBits(encodeHamming(bytesToBits(packet)), key)

        val blocksX = width / BLOCK
        val blocksY = height / BLOCK
        if (blocksX <= 0 || blocksY <= 0) return false
        if (blocksX * blocksY * BITS_PER_BLOCK < CODED_BITS) return false

        val block = IntArray(BLOCK * BLOCK)
        val slotBits = IntArray(BITS_PER_BLOCK)
        val ws = EmbedWorkspace()
        for (by in 0 until blocksY) {
            for (bx in 0 until blocksX) {
                val slot = (bx + by * SLOT_STRIDE) % SLOTS_PER_COPY
                val base = slot * BITS_PER_BLOCK
                for (c in 0 until BITS_PER_BLOCK) slotBits[c] = scrambled[base + c]
                store.readBlock(bx * BLOCK, by * BLOCK, block)
                embedIntoBlock(block, slotBits, ws)
                store.writeBlock(bx * BLOCK, by * BLOCK, block)
            }
        }
        return true
    }

    fun extract(
        store: PixelStore,
        width: Int,
        height: Int,
        key: Int = DEFAULT_KEY,
    ): ExtractResult {
        if (width < BLOCK || height < BLOCK) return ExtractResult(false)
        val offsets = probeOffsets(store, width, height)
        if (offsets.isEmpty()) return ExtractResult(false)

        val totalBlocks = (width / BLOCK) * (height / BLOCK)
        val limit = if (totalBlocks <= SMALL_IMAGE_BLOCKS) offsets.size else minOf(MAX_OFFSET_CANDIDATES, offsets.size)
        var bestConfidence = 0f
        for (i in 0 until limit) {
            val candidate = offsets[i]
            val result = extractWithOffset(store, width, height, candidate.first, candidate.second, key)
            if (result.found) return result
            if (result.confidence > bestConfidence) bestConfidence = result.confidence
        }
        return ExtractResult(false, null, bestConfidence)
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

    /**
     * 在 64 种 8x8 网格偏移中采样探测：正确对齐时同一槽位的重复比特符号一致，
     * 相干度明显高于错误偏移，据此选出候选偏移交给完整提取。
     */
    private fun probeOffsets(
        store: PixelStore,
        width: Int,
        height: Int,
    ): List<Pair<Int, Int>> {
        val scored = ArrayList<Pair<Int, Int>>()
        val scores = ArrayList<Float>()
        val ws = ExtractWorkspace()
        for (oy in 0 until BLOCK) {
            for (ox in 0 until BLOCK) {
                val blocksX = (width - ox) / BLOCK
                val blocksY = (height - oy) / BLOCK
                if (blocksX <= 0 || blocksY <= 0) continue
                val totalBlocks = blocksX * blocksY
                ws.sums.fill(0f)
                ws.counts.fill(0)
                val samples = minOf(PROBE_BLOCKS, totalBlocks)
                for (k in 0 until samples) {
                    val index = if (samples == totalBlocks) {
                        k
                    } else {
                        ((k.toLong() * 2654435761L) % totalBlocks).toInt()
                    }
                    val bx = index % blocksX
                    val by = index / blocksX
                    store.readBlock(ox + bx * BLOCK, oy + by * BLOCK, ws.block)
                    computeLuma(ws.block, ws.luma)
                    val slot = (bx + by * SLOT_STRIDE) % SLOTS_PER_COPY
                    val base = slot * BITS_PER_BLOCK
                    for (c in 0 until BITS_PER_BLOCK) {
                        ws.sums[base + c] += dot(ws.luma, BASIS[c])
                        ws.counts[base + c]++
                    }
                }
                scored.add(ox to oy)
                scores.add(slotScore(ws.sums, ws.counts))
            }
        }
        val order = scored.indices.sortedByDescending { scores[it] }
        return order.map { scored[it] }
    }

    private fun extractWithOffset(
        store: PixelStore,
        width: Int,
        height: Int,
        ox: Int,
        oy: Int,
        key: Int,
    ): ExtractResult {
        val blocksX = (width - ox) / BLOCK
        val blocksY = (height - oy) / BLOCK
        if (blocksX <= 0 || blocksY <= 0) return ExtractResult(false)
        val ws = ExtractWorkspace()
        for (by in 0 until blocksY) {
            for (bx in 0 until blocksX) {
                store.readBlock(ox + bx * BLOCK, oy + by * BLOCK, ws.block)
                computeLuma(ws.block, ws.luma)
                val slot = (bx + by * SLOT_STRIDE) % SLOTS_PER_COPY
                val base = slot * BITS_PER_BLOCK
                for (c in 0 until BITS_PER_BLOCK) {
                    ws.sums[base + c] += dot(ws.luma, BASIS[c])
                    ws.counts[base + c]++
                }
            }
        }
        val confidence = confidence(ws.sums, ws.counts)
        val pn = pnBits(key)
        val codedBits = IntArray(CODED_BITS)
        for (shift in 0 until SLOTS_PER_COPY) {
            for (slot in 0 until SLOTS_PER_COPY) {
                val origSlot = (slot + shift) % SLOTS_PER_COPY
                val obsBase = slot * BITS_PER_BLOCK
                val origBase = origSlot * BITS_PER_BLOCK
                for (c in 0 until BITS_PER_BLOCK) {
                    val j = obsBase + c
                    val hard = if (ws.sums[j] >= 0f) 0 else 1
                    codedBits[origBase + c] = hard xor pn[origBase + c]
                }
            }
            val packet = bitsToBytes(decodeHamming(codedBits))
            val payload = parsePacket(packet)
            if (payload != null) return ExtractResult(true, payload, confidence)
        }
        return ExtractResult(false, null, confidence)
    }

    /** 槽位均值平方的均值：正确对齐时同一比特的样本符号一致，分数明显更高。 */
    private fun slotScore(sums: FloatArray, counts: IntArray): Float {
        var total = 0f
        var used = 0
        for (i in sums.indices) {
            val count = counts[i]
            if (count > 0) {
                val mean = sums[i] / count
                total += mean * mean
                used++
            }
        }
        return if (used == 0) 0f else total / used
    }

    private fun confidence(sums: FloatArray, counts: IntArray): Float {
        var total = 0f
        var used = 0
        for (i in sums.indices) {
            val count = counts[i]
            if (count > 0) {
                val mean = abs(sums[i] / count) / AMPLITUDE_REF
                total += mean.coerceIn(0f, 1f)
                used++
            }
        }
        return if (used == 0) 0f else total / used
    }

    private fun computeLuma(block: IntArray, out: FloatArray) {
        for (i in block.indices) {
            val color = block[i]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            out[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices) sum += a[i] * b[i]
        return sum
    }

    private fun truncateUtf8(text: String, maxBytes: Int): ByteArray {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return bytes
        var end = text.length
        while (end > 0 && text.substring(0, end).toByteArray(Charsets.UTF_8).size > maxBytes) end--
        return text.substring(0, end).toByteArray(Charsets.UTF_8)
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

    private fun pnBits(key: Int): IntArray {
        val bits = IntArray(CODED_BITS)
        var state = key xor 0x9E3779B9.toInt()
        for (i in 0 until CODED_BITS) {
            state = state * 1664525 + 1013904223
            bits[i] = (state ushr 31) and 1
        }
        return bits
    }

    private fun scrambleBits(codedBits: IntArray, key: Int): IntArray {
        val pn = pnBits(key)
        return IntArray(codedBits.size) { codedBits[it] xor pn[it] }
    }

    private fun embedIntoBlock(block: IntArray, bits: IntArray, ws: EmbedWorkspace) {
        val y = ws.y
        val cb = ws.cb
        val cr = ws.cr
        val alpha = ws.alpha
        for (i in block.indices) {
            val color = block[i]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            y[i] = 0.299f * r + 0.587f * g + 0.114f * b
            cb[i] = -0.168736f * r - 0.331264f * g + 0.5f * b
            cr[i] = 0.5f * r - 0.418688f * g - 0.081312f * b
            alpha[i] = color and 0xFF000000.toInt()
        }
        // 按块内纹理强度自适应调整写入幅度：平坦区域用更小幅度，避免出现可见噪点；
        // 纹理区域可以用较大幅度，细节本身会掩蔽水印。
        var mean = 0f
        for (i in 0 until 64) mean += y[i]
        mean /= 64f
        var variance = 0f
        for (i in 0 until 64) {
            val d = y[i] - mean
            variance += d * d
        }
        val sigma = sqrt(variance / 64f)
        val texture = ((sigma - TEXTURE_LOW) / (TEXTURE_HIGH - TEXTURE_LOW)).coerceIn(0f, 1f)
        val amplitude = AMPLITUDE_MIN + (AMPLITUDE_MAX - AMPLITUDE_MIN) * texture
        ws.amplitude = amplitude
        for (c in 0 until BITS_PER_BLOCK) {
            val orig = dot(y, BASIS[c])
            ws.orig[c] = orig
            val target = orig + if (bits[c] == 0) amplitude else -amplitude
            ws.target[c] = target
            ws.delta[c] = target - orig
        }

        val rgb = ws.rgb
        val luma = ws.luma
        var iteration = 0
        while (true) {
            for (i in block.indices) {
                var newY = y[i]
                for (c in 0 until BITS_PER_BLOCK) newY += ws.delta[c] * BASIS[c][i]
                val newCb = cb[i]
                val newCr = cr[i]
                val r = (newY + 1.402f * newCr).roundToInt().coerceIn(0, 255)
                val g = (newY - 0.344136f * newCb - 0.714136f * newCr).roundToInt().coerceIn(0, 255)
                val b = (newY + 1.772f * newCb).roundToInt().coerceIn(0, 255)
                rgb[i] = alpha[i] or (r shl 16) or (g shl 8) or b
                luma[i] = 0.299f * r + 0.587f * g + 0.114f * b
            }
            var maxError = 0f
            for (c in 0 until BITS_PER_BLOCK) {
                val actual = dot(luma, BASIS[c])
                ws.actual[c] = actual
                val error = ws.target[c] - actual
                if (abs(error) > abs(maxError)) maxError = error
            }
            if (abs(maxError) < 0.5f || iteration >= MAX_COMPENSATION_ITERATIONS) break
            // 高光/暗部/饱和色块的像素截断会让实际系数偏离目标，迭代补偿写入量。
            for (c in 0 until BITS_PER_BLOCK) {
                val target = ws.target[c]
                val updated = (ws.orig[c] + ws.delta[c] + (target - ws.actual[c]))
                    .coerceIn(target - ws.amplitude, target + ws.amplitude)
                ws.delta[c] = updated - ws.orig[c]
            }
            iteration++
        }
        for (i in block.indices) block[i] = rgb[i]
    }

}
