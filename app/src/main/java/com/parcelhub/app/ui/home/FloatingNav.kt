package com.parcelhub.app.ui.home

import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.dp

/**
 * 悬浮底部导航：纸张胶囊底 + 选中项胶带墨色小胶囊（深色主题为浅墨底深字），未选中项为次要文字色。
 * 待取 / 已取 / 统计三个标签共用（设置已移到统计页右上角的齿轮图标，进入独立的设置页面）。
 * 胶囊底是一张带 1dp 细描边的「纸片」，与页面卡片同一套纸张语言。
 */
class FloatingNav(
    private val ctx: Context,
    private val pal: Palette,
    private val onSelect: (Int) -> Unit,
) : FrameLayout(ctx) {

    private val tabs = arrayOf(R.string.tab_pending, R.string.tab_picked, R.string.tab_stats)
    private val chips = ArrayList<TextView>()
    var selected: Int = 0
        private set

    init {
        clipToOutline = false
        elevation = ctx.dp(10f).toFloat()
        val bar = LinearLayout(ctx)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.background = Ui.rounded(ctx, pal.navBg, 36f, 1f, pal.line)
        bar.setPadding(ctx.dp(5f), ctx.dp(5f), ctx.dp(5f), ctx.dp(5f))
        for (i in tabs.indices) {
            val t = TextView(ctx)
            t.text = ctx.getString(tabs[i])
            t.gravity = Gravity.CENTER
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            t.includeFontPadding = false
            t.isClickable = true
            t.isFocusable = true
            t.setOnClickListener { choose(i, true) }
            bar.addView(t, LinearLayout.LayoutParams(0, ctx.dp(54f), 1f))
            chips.add(t)
        }
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        refresh()
    }

    fun select(index: Int) {
        if (index in tabs.indices) {
            selected = index
            refresh()
        }
    }

    private fun choose(index: Int, notify: Boolean) {
        if (index !in tabs.indices) return
        if (selected == index && notify) return
        selected = index
        refresh()
        if (notify) onSelect(index)
    }

    private fun refresh() {
        for ((i, t) in chips.withIndex()) {
            if (i == selected) {
                t.background = Ui.rounded(ctx, pal.navActive, 27f)
                t.setTextColor(Ui.onColor(pal.navActive))
                t.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            } else {
                t.background = null
                t.setTextColor(pal.navInactive)
                t.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            }
        }
    }
}
