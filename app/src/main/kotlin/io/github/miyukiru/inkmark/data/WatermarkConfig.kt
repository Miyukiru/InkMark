package io.github.miyukiru.inkmark.data

import androidx.compose.ui.graphics.Color

enum class WatermarkPosition(val label: String) {
    TopStart("左上"),
    TopCenter("上中"),
    TopEnd("右上"),
    CenterStart("左中"),
    Center("居中"),
    CenterEnd("右中"),
    BottomStart("左下"),
    BottomCenter("下中"),
    BottomEnd("右下"),
}

data class WatermarkConfig(
    val text: String = "© Evelyn",
    val fontId: String = FontRepository.BUNDLED_REGULAR,
    val fontSizeRatio: Float = 0.06f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val opacity: Float = 0.92f,
    val position: WatermarkPosition = WatermarkPosition.BottomEnd,
    val marginRatio: Float = 0.045f,
    val rotation: Float = 0f,
    val letterSpacing: Float = 0f,
    val shadow: Boolean = true,
    val background: Boolean = false,
    val tile: Boolean = false,
) {
    val color: Color get() = Color(colorArgb)
}

data class WatermarkPreset(
    val id: String,
    val name: String,
    val tag: String,
    val description: String,
    val config: WatermarkConfig,
)

object WatermarkPresets {
    const val CUSTOM_ID = "custom"

    val all: List<WatermarkPreset> = listOf(
        WatermarkPreset(
            id = "classic",
            name = "经典署名",
            tag = "署名",
            description = "右下角小字署名，克制而清晰，适合日常分享与作品归档。",
            config = WatermarkConfig(
                text = "© Evelyn",
                fontSizeRatio = 0.06f,
                colorArgb = 0xFFFFFFFF.toInt(),
                opacity = 0.92f,
                position = WatermarkPosition.BottomEnd,
                marginRatio = 0.045f,
                letterSpacing = 0.02f,
                shadow = true,
            ),
        ),
        WatermarkPreset(
            id = "film_date",
            name = "胶片时间",
            tag = "日期",
            description = "左下角日期戳，像胶片边缘的编号，适合旅行与生活记录。",
            config = WatermarkConfig(
                text = "{date}",
                fontSizeRatio = 0.05f,
                colorArgb = 0xFFFFF2D8.toInt(),
                opacity = 0.88f,
                position = WatermarkPosition.BottomStart,
                marginRatio = 0.05f,
                letterSpacing = 0.14f,
                shadow = true,
            ),
        ),
        WatermarkPreset(
            id = "minimal",
            name = "极简留白",
            tag = "极简",
            description = "宽字距的大写落款，安静地停在右下角，不打扰画面。",
            config = WatermarkConfig(
                text = "INKMARK",
                fontSizeRatio = 0.04f,
                colorArgb = 0xFFFFFFFF.toInt(),
                opacity = 0.85f,
                position = WatermarkPosition.BottomEnd,
                marginRatio = 0.055f,
                letterSpacing = 0.26f,
                shadow = false,
            ),
        ),
        WatermarkPreset(
            id = "center_title",
            name = "居中题字",
            tag = "标题",
            description = "居中大字题名，留白充足，适合封面、海报与明信片。",
            config = WatermarkConfig(
                text = "Evelyn",
                fontSizeRatio = 0.12f,
                colorArgb = 0xFFFFFFFF.toInt(),
                opacity = 0.82f,
                position = WatermarkPosition.Center,
                marginRatio = 0.05f,
                letterSpacing = 0.08f,
                shadow = true,
            ),
        ),
        WatermarkPreset(
            id = "tag_label",
            name = "标签底片",
            tag = "标签",
            description = "带半透明底衬的机型标签，可自动读取拍摄设备型号。",
            config = WatermarkConfig(
                text = "Xiaomi · {model}",
                fontSizeRatio = 0.045f,
                colorArgb = 0xFFFFFFFF.toInt(),
                opacity = 0.95f,
                position = WatermarkPosition.BottomStart,
                marginRatio = 0.05f,
                letterSpacing = 0.04f,
                shadow = false,
                background = true,
            ),
        ),
        WatermarkPreset(
            id = "studio_credit",
            name = "影棚落款",
            tag = "作品",
            description = "下中宽字距落款，克制庄重，适合人像与商业作品展示。",
            config = WatermarkConfig(
                text = "PHOTO BY EVELYN",
                fontSizeRatio = 0.038f,
                colorArgb = 0xFFFFFFFF.toInt(),
                opacity = 0.9f,
                position = WatermarkPosition.BottomCenter,
                marginRatio = 0.05f,
                letterSpacing = 0.2f,
                shadow = true,
            ),
        ),
        WatermarkPreset(
            id = "privacy_tile",
            name = "防伪平铺",
            tag = "证件",
            description = "斜向平铺的浅色文字，适合证件复印件与敏感资料的用途声明。",
            config = WatermarkConfig(
                text = "仅供本人使用 他用无效",
                fontSizeRatio = 0.06f,
                colorArgb = 0xFFFFFFFF.toInt(),
                opacity = 0.34f,
                position = WatermarkPosition.Center,
                marginRatio = 0.05f,
                rotation = -24f,
                letterSpacing = 0.06f,
                shadow = false,
                tile = true,
            ),
        ),
        WatermarkPreset(
            id = "corner_caption",
            name = "角落注脚",
            tag = "双行",
            description = "双行文字落在左下角，可同时写标题与说明，层次分明。",
            config = WatermarkConfig(
                text = "MEMORY\n{datetime}",
                fontSizeRatio = 0.052f,
                colorArgb = 0xFFFFF2D8.toInt(),
                opacity = 0.9f,
                position = WatermarkPosition.BottomStart,
                marginRatio = 0.055f,
                letterSpacing = 0.06f,
                shadow = true,
            ),
        ),
    )
}
