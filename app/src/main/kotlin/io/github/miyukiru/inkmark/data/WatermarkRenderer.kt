package io.github.miyukiru.inkmark.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WatermarkRenderer {

    fun resolveText(template: String): String {
        val now = Date()
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now)
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val datetime = "$date $time"
        val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(now)
        val model = Build.MODEL?.trim().orEmpty().ifEmpty { "Android" }
        return template
            .replace("{date}", date)
            .replace("{time}", time)
            .replace("{datetime}", datetime)
            .replace("{year}", year)
            .replace("{model}", model)
    }

    fun createPreviewBase(source: Bitmap, maxDimension: Int = 1400): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxSide
        val w = (source.width * scale).coerceAtLeast(1f).toInt()
        val h = (source.height * scale).coerceAtLeast(1f).toInt()
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    fun render(source: Bitmap, config: WatermarkConfig, typeface: Typeface): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also {
                it.eraseColor(Color.BLACK)
                Canvas(it).drawBitmap(source, 0f, 0f, null)
            }
        val canvas = Canvas(output)
        val width = output.width.toFloat()
        val height = output.height.toFloat()
        val shortSide = minOf(width, height)
        val textSize = (shortSide * config.fontSizeRatio).coerceAtLeast(10f)
        val resolved = resolveText(config.text).ifBlank { " " }
        val alpha = (config.opacity.coerceIn(0f, 1f) * 255f).toInt()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSize
            this.color = config.colorArgb
            this.alpha = alpha
            letterSpacing = config.letterSpacing
            textAlign = Paint.Align.LEFT
            if (config.shadow) {
                setShadowLayer(textSize * 0.07f, 0f, textSize * 0.03f, Color.argb((alpha * 0.62f).toInt(), 0, 0, 0))
            }
        }

        if (config.tile) {
            drawTiled(canvas, width, height, resolved, paint, config, textSize)
        } else {
            drawBlock(canvas, width, height, shortSide, resolved, paint, config, textSize, alpha)
        }
        return output
    }

    private fun drawBlock(
        canvas: Canvas,
        width: Float,
        height: Float,
        shortSide: Float,
        text: String,
        paint: Paint,
        config: WatermarkConfig,
        textSize: Float,
        alpha: Int,
    ) {
        val lines = text.split('\n').map { it.ifEmpty { " " } }
        val metrics = paint.fontMetrics
        val lineHeight = metrics.descent - metrics.ascent
        val lineStep = lineHeight * 1.12f
        val lineWidths = lines.map { paint.measureText(it) }
        val blockWidth = lineWidths.maxOrNull() ?: 0f
        // 首行只占一行字高，其余行按行距累加，保证底边与边距精确对齐。
        val blockHeight = lineHeight + lineStep * (lines.size - 1)

        val margin = shortSide * config.marginRatio
        val left = when (config.position) {
            WatermarkPosition.TopStart, WatermarkPosition.CenterStart, WatermarkPosition.BottomStart -> margin
            WatermarkPosition.TopCenter, WatermarkPosition.Center, WatermarkPosition.BottomCenter -> (width - blockWidth) / 2f
            WatermarkPosition.TopEnd, WatermarkPosition.CenterEnd, WatermarkPosition.BottomEnd -> width - margin - blockWidth
        }
        val top = when (config.position) {
            WatermarkPosition.TopStart, WatermarkPosition.TopCenter, WatermarkPosition.TopEnd -> margin
            WatermarkPosition.CenterStart, WatermarkPosition.Center, WatermarkPosition.CenterEnd -> (height - blockHeight) / 2f
            WatermarkPosition.BottomStart, WatermarkPosition.BottomCenter, WatermarkPosition.BottomEnd -> height - margin - blockHeight
        }

        val centerX = left + blockWidth / 2f
        val centerY = top + blockHeight / 2f

        canvas.save()
        if (config.rotation != 0f) {
            canvas.rotate(config.rotation, centerX, centerY)
        }

        if (config.background) {
            val padX = textSize * 0.5f
            val padY = textSize * 0.3f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((alpha * 0.42f).toInt(), 0, 0, 0)
                style = Paint.Style.FILL
            }
            val rect = RectF(left - padX, top - padY, left + blockWidth + padX, top + blockHeight + padY)
            val radius = textSize * 0.35f
            canvas.drawRoundRect(rect, radius, radius, bgPaint)
        }

        lines.forEachIndexed { index, line ->
            val lineWidth = lineWidths[index]
            val x = left + (blockWidth - lineWidth) / 2f
            val baseline = top - metrics.ascent + index * lineStep
            canvas.drawText(line, x, baseline, paint)
        }
        canvas.restore()
    }

    /**
     * 平铺水印的网格覆盖范围。
     *
     * 画布在绘制前会绕 [width]/2, [height]/2 旋转，而旋转不会移动这个中心点，
     * 因此网格必须以画布中心为基准，而不是坐标系原点。用矩形外接圆半径
     * (对角线的一半) 作为覆盖半径，可保证任意旋转角下都覆盖整个画面。
     */
    internal data class TileBounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    internal fun tiledBounds(width: Float, height: Float): TileBounds {
        val cx = width / 2f
        val cy = height / 2f
        val radius = kotlin.math.hypot(width.toDouble(), height.toDouble()).toFloat() / 2f
        return TileBounds(cx - radius, cy - radius, cx + radius, cy + radius)
    }

    private fun drawTiled(
        canvas: Canvas,
        width: Float,
        height: Float,
        text: String,
        paint: Paint,
        config: WatermarkConfig,
        textSize: Float,
    ) {
        val singleLine = text.replace('\n', ' ')
        val tilePaint = Paint(paint).apply {
            clearShadowLayer()
            textAlign = Paint.Align.LEFT
            alpha = (paint.alpha * 0.95f).toInt()
        }
        val textWidth = tilePaint.measureText(singleLine)
        val stepX = textWidth + textSize * 2.2f
        val stepY = textSize * 3.4f
        val rotation = if (config.rotation != 0f) config.rotation else -24f

        val bounds = tiledBounds(width, height)
        canvas.save()
        canvas.rotate(rotation, width / 2f, height / 2f)
        var y = bounds.top
        var row = 0
        while (y < bounds.bottom + stepY) {
            var x = bounds.left - (if (row % 2 == 1) stepX / 2f else 0f)
            while (x < bounds.right + stepX) {
                canvas.drawText(singleLine, x, y, tilePaint)
                x += stepX
            }
            y += stepY
            row++
        }
        canvas.restore()
    }
}
