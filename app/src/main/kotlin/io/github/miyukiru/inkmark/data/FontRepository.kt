package io.github.miyukiru.inkmark.data

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import io.github.miyukiru.inkmark.R
import java.io.File

data class WatermarkFont(
    val id: String,
    val displayName: String,
    val sourceLabel: String,
    val bundled: Boolean,
    val file: File? = null,
)

object FontRepository {
    const val BUNDLED_REGULAR = "misans_regular"
    const val BUNDLED_MEDIUM = "misans_medium"
    const val BUNDLED_SEMIBOLD = "misans_semibold"

    private const val FONT_DIR = "fonts"

    fun bundledFonts(): List<WatermarkFont> = listOf(
        WatermarkFont(BUNDLED_REGULAR, "MiSans 常规", "内置 · 小米字体", true),
        WatermarkFont(BUNDLED_MEDIUM, "MiSans 中等", "内置 · 小米字体", true),
        WatermarkFont(BUNDLED_SEMIBOLD, "MiSans 粗体", "内置 · 小米字体", true),
    )

    fun fontDir(context: Context): File = File(context.filesDir, FONT_DIR).apply { mkdirs() }

    fun listFonts(context: Context): List<WatermarkFont> {
        val imported = fontDir(context).listFiles()
            ?.filter { it.isFile && it.length() > 0 && it.extension.lowercase() in setOf("ttf", "otf") }
            ?.sortedBy { it.name.lowercase() }
            ?.map { file ->
                WatermarkFont(
                    id = file.name,
                    displayName = file.nameWithoutExtension,
                    sourceLabel = "自定义 · ${file.extension.uppercase()}",
                    bundled = false,
                    file = file,
                )
            }
            ?: emptyList()
        return bundledFonts() + imported
    }

    fun importFont(context: Context, inputName: String?, open: () -> java.io.InputStream?): Result<WatermarkFont> {
        return runCatching {
            val originalName = inputName?.substringAfterLast('/')?.substringAfterLast('\\') ?: "font.ttf"
            val ext = originalName.substringAfterLast('.', "").lowercase()
            require(ext == "ttf" || ext == "otf") { "仅支持 TTF 或 OTF 字体文件" }

            val bytes = open()?.use { it.readBytes() } ?: error("无法读取字体文件")
            require(bytes.size > 12 && isValidFontHeader(bytes)) { "字体文件格式无效" }

            val base = originalName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fa5_-]"), "_")
                .ifBlank { "font" }
            var target = File(fontDir(context), "$base.$ext")
            var index = 1
            while (target.exists()) {
                target = File(fontDir(context), "${base}_$index.$ext")
                index++
            }
            target.writeBytes(bytes)
            // Verify that the platform font engine can actually parse it.
            try {
                Typeface.createFromFile(target)
            } catch (e: Exception) {
                target.delete()
                error("字体文件无法解析")
            }
            WatermarkFont(
                id = target.name,
                displayName = target.nameWithoutExtension,
                sourceLabel = "自定义 · ${ext.uppercase()}",
                bundled = false,
                file = target,
            )
        }
    }

    private fun isValidFontHeader(bytes: ByteArray): Boolean {
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        // TrueType: 00 01 00 00, "true", "ttcf"; OpenType: "OTTO"
        return (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) ||
            (b0 == 0x4F && b1 == 0x54 && b2 == 0x54 && b3 == 0x4F) ||
            (b0 == 0x74 && b1 == 0x72 && b2 == 0x75 && b3 == 0x65) ||
            (b0 == 0x74 && b1 == 0x74 && b2 == 0x63 && b3 == 0x66)
    }

    fun deleteFont(context: Context, id: String): Boolean {
        if (id == BUNDLED_REGULAR || id == BUNDLED_MEDIUM || id == BUNDLED_SEMIBOLD) return false
        return File(fontDir(context), id).delete()
    }

    fun loadTypeface(context: Context, id: String): Typeface {
        val fallback: Typeface = ResourcesCompat.getFont(context, R.font.misans_regular) ?: Typeface.DEFAULT
        return when (id) {
            BUNDLED_REGULAR -> fallback
            BUNDLED_MEDIUM -> ResourcesCompat.getFont(context, R.font.misans_medium) ?: fallback
            BUNDLED_SEMIBOLD -> ResourcesCompat.getFont(context, R.font.misans_semibold) ?: fallback
            else -> {
                val file = File(fontDir(context), id)
                if (file.exists()) {
                    runCatching { Typeface.createFromFile(file) }.getOrNull() ?: fallback
                } else {
                    fallback
                }
            }
        }
    }
}
