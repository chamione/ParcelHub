package com.parcelhub.app.ui.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.parcelhub.app.R
import com.parcelhub.app.data.StatsCalc
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui

/**
 * 统计页的「取件热力图」：最近 N 周、每周 7 天（周一在最上面）的方格图，
 * 颜色越深表示当天已取的件数越多；未来日期不画。底部带「少 ▢▢▢▢▢ 多」图例。
 */
class HeatmapView(ctx: Context, private val pal: Palette) : View(ctx) {

    private var data: StatsCalc.HeatmapData? = null
    private var colors = IntArray(5)
    private var cell = 0f
    private var gap = 0f
    private var leftPad = 0f
    private var topPad = 0f
    private var legendH = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10f * resources.displayMetrics.scaledDensity
        color = pal.textTertiary
    }
    private val rect = RectF()

    init {
        colors[0] = pal.field
        colors[1] = Ui.mix(pal.card, pal.accent, 0.28f)
        colors[2] = Ui.mix(pal.card, pal.accent, 0.5f)
        colors[3] = Ui.mix(pal.card, pal.accent, 0.74f)
        colors[4] = pal.accent
    }

    fun setData(d: StatsCalc.HeatmapData) {
        data = d
        requestLayout()
        invalidate()
    }

    private fun level(v: Int, max: Int): Int {
        if (v <= 0) return 0
        if (max <= 1) return 4
        return ((4 * v + max - 1) / max).coerceIn(1, 4)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val d = resources.displayMetrics.density
        val weeks = (data?.weeks ?: 12).coerceAtLeast(1)
        leftPad = 20f * d
        topPad = 18f * d
        gap = 3.5f * d
        legendH = 26f * d
        val avail = (w - leftPad).coerceAtLeast(1f)
        cell = ((avail / weeks) - gap).coerceIn(6f * d, 22f * d)
        val gridH = 7 * cell + 6 * gap
        val h = (topPad + gridH + legendH).toInt() + 1
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val data = data ?: return
        val weeks = data.weeks
        val max = data.cells.maxOfOrNull { col -> col.maxOrNull() ?: 0 }?.coerceAtLeast(1) ?: 1
        val gridLeft = leftPad
        val gridTop = topPad
        val radius = cell * 0.28f

        // 月份标签
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = pal.textTertiary
        for (col in 0 until weeks) {
            val label = data.monthLabels.getOrNull(col) ?: continue
            val x = gridLeft + col * (cell + gap)
            if (x + textPaint.measureText(label) <= width) {
                canvas.drawText(label, x, gridTop - 6f * d, textPaint)
            }
        }

        // 星期标签（只标 一 / 三 / 五 / 日）
        val dayLabels = arrayOf("一", "", "三", "", "五", "", "日")
        textPaint.textAlign = Paint.Align.RIGHT
        for (row in 0 until 7) {
            if (dayLabels[row].isEmpty()) continue
            val cy = gridTop + row * (cell + gap) + cell / 2f + 3.5f * d
            canvas.drawText(dayLabels[row], leftPad - 6f * d, cy, textPaint)
        }

        // 方格
        for (col in 0 until weeks) {
            val column = data.cells.getOrNull(col) ?: continue
            for (row in 0 until 7) {
                val v = column.getOrNull(row) ?: -1
                if (v < 0) continue
                val x = gridLeft + col * (cell + gap)
                val y = gridTop + row * (cell + gap)
                rect.set(x, y, x + cell, y + cell)
                fill.color = colors[level(v, max)]
                canvas.drawRoundRect(rect, radius, radius, fill)
            }
        }

        // 图例：少 ▢▢▢▢▢ 多
        val legendY = gridTop + 7 * cell + 6 * gap + 10f * d
        val smallCell = 11f * d
        val smallGap = 3f * d
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = pal.textTertiary
        val less = context.getString(R.string.stats_heatmap_less)
        val more = context.getString(R.string.stats_heatmap_more)
        val wLess = textPaint.measureText(less)
        val wMore = textPaint.measureText(more)
        val legendW = wLess + 6f * d + 5 * smallCell + 4 * smallGap + 6f * d + wMore
        var x = (width - legendW) / 2f
        if (x < leftPad) x = leftPad
        val baseY = legendY + smallCell
        canvas.drawText(less, x, baseY - 2f * d, textPaint)
        x += wLess + 6f * d
        for (i in 0 until 5) {
            rect.set(x, legendY, x + smallCell, legendY + smallCell)
            fill.color = colors[i]
            canvas.drawRoundRect(rect, smallCell * 0.28f, smallCell * 0.28f, fill)
            x += smallCell + smallGap
        }
        x += 6f * d - smallGap
        canvas.drawText(more, x, baseY - 2f * d, textPaint)
    }

}
