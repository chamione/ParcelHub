package com.parcelhub.app.ui.component

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.medium
import com.parcelhub.app.ui.settings.tv

class Segmented(ctx: Context, options: List<String>, private val pal: Palette) : LinearLayout(ctx) {
    var selected: Int = 0
        private set
    var onSelected: ((Int) -> Unit)? = null
    private val chips = ArrayList<TextView>()

    init {
        orientation = HORIZONTAL
        background = Ui.rounded(ctx, pal.segTrack, 12f)
        setPadding(context.dp(3f), context.dp(3f), context.dp(3f), context.dp(3f))
        for ((i, label) in options.withIndex()) {
            val t = Ui.tv(ctx, label, 13.5f, pal.textPrimary)
            t.gravity = Gravity.CENTER
            t.minWidth = context.dp(54f)
            t.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, context.dp(32f))
            t.setPadding(context.dp(10f), 0, context.dp(10f), 0)
            t.isClickable = true
            t.setOnClickListener { choose(i, true) }
            chips.add(t)
            addView(t)
        }
        refresh()
    }

    fun select(index: Int) {
        if (index in chips.indices) {
            selected = index
            refresh()
        }
    }

    private fun choose(index: Int, notify: Boolean) {
        if (index !in chips.indices) return
        selected = index
        refresh()
        if (notify) onSelected?.invoke(index)
    }

    private fun refresh() {
        for ((i, t) in chips.withIndex()) {
            if (i == selected) {
                t.background = Ui.rounded(context, pal.segAccent, 10f)
                t.setTextColor(pal.segAccentText)
                t.medium()
            } else {
                t.background = null
                t.setTextColor(pal.textPrimary)
            }
        }
    }
}
