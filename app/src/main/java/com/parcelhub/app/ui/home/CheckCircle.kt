package com.parcelhub.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.dp

/** 右侧的圆形勾选按钮：空心墨圈 → 点击后变成实心状态色圆底 + 对比色勾。 */
class CheckCircle(ctx: Context) : View(ctx) {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val check = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    var checked: Boolean = false
        private set
    private var accent = Color.BLUE

    init {
        isClickable = true
        isFocusable = true
    }

    fun bind(isChecked: Boolean, accentColor: Int) {
        checked = isChecked
        accent = accentColor
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = context.dp(28f)
        setMeasuredDimension(s, s)
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val c = width / 2f
        val r = c - 2.5f * d
        stroke.color = accent
        stroke.strokeWidth = 2.1f * d
        fill.color = accent
        check.color = Ui.onColor(accent)
        check.strokeWidth = 2.5f * d
        if (checked) {
            canvas.drawCircle(c, c, r, fill)
            path.reset()
            path.moveTo(c - r * 0.46f, c + r * 0.01f)
            path.lineTo(c - r * 0.12f, c + r * 0.36f)
            path.lineTo(c + r * 0.48f, c - r * 0.32f)
            canvas.drawPath(path, check)
        } else {
            canvas.drawCircle(c, c, r, stroke)
        }
    }
}
