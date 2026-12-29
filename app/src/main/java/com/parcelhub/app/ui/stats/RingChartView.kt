package com.parcelhub.app.ui.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.min

/**
 * 统计页的环形图（参照参考截图）：多段圆头弧线首尾相接、段与段之间留出空隙。
 * 中间的文字由外层 FrameLayout 叠加，这里只画环。
 */
class RingChartView(ctx: Context) : View(ctx) {

    data class Seg(val count: Int, val color: Int)

    private var segs: List<Seg> = emptyList()
    private var trackColor = 0xffe9ebef.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()

    fun setSegments(list: List<Seg>, track: Int) {
        segs = list.filter { it.count > 0 }
        trackColor = track
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val side = min(w, h)
        val stroke = side * 0.125f
        paint.strokeWidth = stroke
        val r = (side - stroke) / 2f - 2f * d
        val cx = w / 2f
        val cy = h / 2f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        val total = segs.sumOf { it.count }
        if (total <= 0) {
            paint.color = trackColor
            canvas.drawCircle(cx, cy, r, paint)
            return
        }
        if (segs.size == 1) {
            paint.color = segs[0].color
            canvas.drawArc(rect, -90f, 359.99f, false, paint)
            return
        }
        // 圆头端点会往外各延伸约半条线宽，空隙要留得比线段更长一些
        val gap = 10f + segs.size
        val avail = 360f - gap * segs.size
        var angle = -90f + gap / 2f
        for (s in segs) {
            val sweep = avail * s.count / total
            paint.color = s.color
            canvas.drawArc(rect, angle, sweep.coerceAtLeast(0.5f), false, paint)
            angle += sweep + gap
        }
    }
}
