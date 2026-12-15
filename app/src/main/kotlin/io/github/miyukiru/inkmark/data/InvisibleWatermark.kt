package io.github.miyukiru.inkmark.data

import android.graphics.Bitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Android 侧的隐形水印入口，负责在 Bitmap 与核心算法之间搬运 8x8 像素块。
 */
object InvisibleWatermark {

    private const val KEY = InvisibleWatermarkCore.DEFAULT_KEY

    fun defaultPayload(): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        return "InkMark · ${AppInfo.AUTHOR} · $date"
    }

    /**
     * 将隐形水印写入 Bitmap。传入的 Bitmap 可写且为 ARGB_8888 时会原地修改，
     * 否则会先复制一份。返回写入后的 Bitmap，容量不足时返回 null。
     */
    fun embed(bitmap: Bitmap, payload: String): Bitmap? {
        val target = if (bitmap.isMutable && bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, true) ?: return null
        }
        val ok = InvisibleWatermarkCore.embed(
            store = BitmapPixelStore(target),
            width = target.width,
            height = target.height,
            payload = payload,
            key = KEY,
        )
        return if (ok) target else null
    }

    fun extract(bitmap: Bitmap): InvisibleWatermarkCore.ExtractResult {
        val source = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return InvisibleWatermarkCore.ExtractResult(false)
        }
        return InvisibleWatermarkCore.extract(
            store = BitmapPixelStore(source),
            width = source.width,
            height = source.height,
            key = KEY,
        )
    }

    private class BitmapPixelStore(private val bitmap: Bitmap) : InvisibleWatermarkCore.PixelStore {
        override fun readBlock(x0: Int, y0: Int, out: IntArray) {
            bitmap.getPixels(out, 0, 8, x0, y0, 8, 8)
        }

        override fun writeBlock(x0: Int, y0: Int, block: IntArray) {
            bitmap.setPixels(block, 0, 8, x0, y0, 8, 8)
        }
    }
}
