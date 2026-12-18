package io.github.miyukiru.inkmark

import io.github.miyukiru.inkmark.data.WatermarkRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class WatermarkRendererTest {

    private val canvasCases = listOf(
        1080f to 2400f, // 常见竖屏
        2400f to 1080f, // 横屏
        1000f to 1000f, // 正方形
        720f to 1600f,  // 小尺寸竖屏
    )

    @Test
    fun tileBounds_centerAlignsWithCanvasCenter() {
        for ((w, h) in canvasCases) {
            val b = WatermarkRenderer.tiledBounds(w, h)
            assertEquals("center x for ${w}x${h}", w / 2f, (b.left + b.right) / 2f, 0.001f)
            assertEquals("center y for ${w}x${h}", h / 2f, (b.top + b.bottom) / 2f, 0.001f)
        }
    }

    @Test
    fun tileBounds_coversEntireCanvas() {
        for ((w, h) in canvasCases) {
            val b = WatermarkRenderer.tiledBounds(w, h)
            assertTrue("left should cover ${w}x${h}", b.left <= 0f)
            assertTrue("top should cover ${w}x${h}", b.top <= 0f)
            assertTrue("right should cover ${w}x${h}", b.right >= w)
            assertTrue("bottom should cover ${w}x${h}", b.bottom >= h)
        }
    }

    @Test
    fun tileBounds_spanEqualsDiagonal() {
        val w = 1080f
        val h = 2400f
        val b = WatermarkRenderer.tiledBounds(w, h)
        val diag = hypot(w.toDouble(), h.toDouble()).toFloat()
        assertEquals("width span", diag, b.right - b.left, 0.001f)
        assertEquals("height span", diag, b.bottom - b.top, 0.001f)
    }

    @Test
    fun tileBounds_doesNotAnchorAtOrigin() {
        // 回归测试：旧实现以坐标系原点 (0,0) 为中心铺设 [-radius, radius]，
        // 导致竖屏画布右下角漏铺。新实现必须以画布中心为基准。
        val w = 1080f
        val h = 2400f
        val radius = hypot(w.toDouble(), h.toDouble()).toFloat() / 2f
        val b = WatermarkRenderer.tiledBounds(w, h)
        assertTrue("left must be shifted right by canvas center", b.left > -radius)
        assertTrue("top must be shifted down by canvas center", b.top > -radius)
    }
}
