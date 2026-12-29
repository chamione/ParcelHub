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
import kotlin.math.max
import kotlin.math.min

/** 统计页的「每日已取」柱状图：最多显示最近 [maxBars] 根柱子，柱顶标数字，底部稀疏显示日期。 */
class DailyBarChart(ctx: Context, private val pal: Palette) : View(ctx) {

    private var data: List<Pair<String, Int>> = emptyList()
    private var maxBars = 0
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10.5f * resources.displayMetrics.scaledDensity
        color = pal.textSecondary
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10.5f * resources.displayMetrics.scaledDensity
        color = pal.textTertiary
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = pal.divider
        strokeWidth = resources.displayMetrics.density
    }

    fun setData(pickedByDay: List<Pair<String, Int>>, days: Int) {
        // 近 N 天模式补齐没有记录的日期，保证每天一根柱
        if (days > 0) {
            val map = pickedByDay.toMap()
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
            val cal = java.util.Calendar.getInstance()
            cal.timeInMillis = StatsCalc.dayStart(System.currentTimeMillis())
            val out = ArrayList<Pair<String, Int>>()
            for (i in days - 1 downTo 0) {
                val c = cal.clone() as java.util.Calendar
                c.add(java.util.Calendar.DAY_OF_YEAR, -i)
                val key = fmt.format(c.time)
                out.add(key to (map[key] ?: 0))
            }
            data = if (out.size > 31) out.takeLast(31) else out
            maxBars = 0
        } else {
            data = pickedByDay
            maxBars = 31
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val d = resources.displayMetrics.density
        if (data.isEmpty()) {
            valuePaint.color = pal.textTertiary
            canvas.drawText(context.getString(R.string.stats_empty), w / 2f, h / 2f, valuePaint)
            return
        }
        val shown = if (maxBars > 0 && data.size > maxBars) data.takeLast(maxBars) else data
        val topPad = 18f * d
        val bottomPad = 22f * d
        val chartH = h - topPad - bottomPad
        val slot = w / shown.size
        val barW = min(slot * 0.56f, 22f * d)
        val maxVal = max(1, shown.maxOf { it.second })
        // 基准线
        canvas.drawLine(0f, topPad + chartH, w, topPad + chartH, linePaint)
        val radius = RectF()
        val labelEvery = when {
            shown.size <= 7 -> 1
            shown.size <= 16 -> 2
            else -> 5
        }
        for ((i, item) in shown.withIndex()) {
            val v = item.second
            val cx = slot * i + slot / 2f
            val bh = if (v <= 0) 0f else (chartH * (v.toFloat() / maxVal)).coerceAtLeast(4f * d)
            if (bh > 0f) {
                barPaint.color = if (i == shown.lastIndex) pal.accent else Ui.mix(pal.card, pal.accent, 0.30f)
                radius.set(cx - barW / 2f, topPad + chartH - bh, cx + barW / 2f, topPad + chartH)
                val r = min(barW / 2f, 6f * d)
                canvas.drawRoundRect(radius, r, r, barPaint)
                // 柱顶数值：高柱用白色，矮柱用正文色
                val textY = topPad + chartH - bh - 5f * d
                valuePaint.color = pal.textSecondary
                canvas.drawText(v.toString(), cx, textY, valuePaint)
            }
            // 横轴标签：稀疏显示
            if (i % labelEvery == 0 || i == shown.lastIndex) {
                val label = item.first.takeLast(5) // MM-dd
                canvas.drawText(label, cx, h - 6f * d, labelPaint)
            }
        }
    }
}
