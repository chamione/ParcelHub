package com.parcelhub.app.ui.component

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

class DashedLine(ctx: Context, color: Int) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * resources.displayMetrics.density
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(3.2f * resources.displayMetrics.density, 3.2f * resources.displayMetrics.density), 0f)
    }

    fun setLineColor(color: Int) {
        paint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val y = height / 2f
        canvas.drawLine(0f, y, width.toFloat(), y, paint)
    }
}
