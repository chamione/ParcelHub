package com.parcelhub.app.ui.component

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.dp

class ToggleView(ctx: Context) : View(ctx) {
    var checked: Boolean = false
        private set
    private var onColor = Color.BLACK
    private var offColor = Color.GRAY
    private var thumbColor = Color.WHITE
    var onToggle: ((Boolean) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        setOnClickListener {
            checked = !checked
            invalidate()
            onToggle?.invoke(checked)
        }
    }

    fun bind(isChecked: Boolean, pal: Palette) {
        checked = isChecked
        onColor = pal.switchOn
        offColor = pal.switchOff
        thumbColor = pal.switchThumb
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(context.dp(52f), context.dp(32f))
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = if (checked) onColor else offColor
        canvas.drawRoundRect(0f, 0f, w, h, h / 2f, h / 2f, p)
        val r = h / 2f - 2.5f * d
        val cx = if (checked) w - h / 2f else h / 2f
        p.color = thumbColor
        canvas.drawCircle(cx, h / 2f, r, p)
    }
}
