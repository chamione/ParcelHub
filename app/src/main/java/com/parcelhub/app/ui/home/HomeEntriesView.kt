package com.parcelhub.app.ui.home

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.links.JumpManager
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sectionHeader
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap

/**
 * 首页的「查询快递」区：6 个平台的待取 / 订单入口，3 列网格，每格是官方 App 图标 + 名称 + 一句说明，
 * 点一下直达。身份码入口不在这里（在右上角二维码图标的弹出菜单里）；全部入口的管理在「设置 → 入口与小组件」。
 * 入口全部被隐藏时显示一张可点击的提示卡，[onOpenEntries] 用来直接打开设置页面。
 */
class HomeEntriesView(
    private val ctx: Context,
    private val pal: Palette,
    private val onOpenEntries: (() -> Unit)? = null,
) : LinearLayout(ctx) {

    init {
        orientation = VERTICAL
    }

    fun bind() {
        removeAllViews()
        val entries = JumpManager.visibleEntries(ctx)
        if (entries.isEmpty()) {
            val hint = Ui.tv(ctx, ctx.getString(R.string.home_empty_entries), 13f, pal.textSecondary)
            hint.gravity = Gravity.CENTER
            hint.setPadding(ctx.dp(16f), ctx.dp(16f), ctx.dp(16f), ctx.dp(16f))
            hint.background = Ui.ripple(ctx, pal.card, 18f, if (pal.dark) 0x1fffffff else 0x0d000000, 1f, pal.line)
            if (onOpenEntries != null) {
                hint.isClickable = true
                hint.setOnClickListener { onOpenEntries.invoke() }
            }
            addView(hint, ctx.matchWidth())
            return
        }
        addSection(ctx.getString(R.string.home_section_query), entries, topMarginDp = 0f)
    }

    private fun addSection(title: String, list: List<JumpManager.Entry>, topMarginDp: Float = 0f) {
        addView(sectionHeader(ctx, pal, title), ctx.matchWidth().margins(ctx, top = topMarginDp, start = 6f, bottom = 8f))

        var row: LinearLayout? = null
        list.forEachIndexed { i, entry ->
            if (i % 3 == 0) {
                row = LinearLayout(ctx)
                row.orientation = HORIZONTAL
                addView(row, ctx.matchWidth().also { if (i > 0) it.topMargin = ctx.dp(10f) })
            }
            val tile = buildTile(entry)
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            if (i % 3 != 0) lp.leftMargin = ctx.dp(10f)
            row!!.addView(tile, lp)
        }
    }

    private fun buildTile(entry: JumpManager.Entry): LinearLayout {
        val tile = LinearLayout(ctx)
        tile.orientation = VERTICAL
        tile.gravity = Gravity.CENTER
        tile.setPadding(ctx.dp(6f), ctx.dp(12f), ctx.dp(6f), ctx.dp(11f))
        tile.background = Ui.ripple(ctx, pal.card, 18f, if (pal.dark) 0x1fffffff else 0x0d000000, 1f, pal.line)
        tile.isClickable = true
        tile.setOnClickListener { JumpManager.jump(ctx, entry) }
        val icon = ImageView(ctx)
        icon.layoutParams = LinearLayout.LayoutParams(ctx.dp(46f), ctx.dp(46f))
        icon.scaleType = ImageView.ScaleType.FIT_CENTER
        icon.setImageResource(entry.iconRes)
        tile.addView(icon)
        val label = Ui.tv(ctx, ctx.getString(entry.titleRes), 12.5f, pal.textPrimary, bold = true)
        label.gravity = Gravity.CENTER
        label.maxLines = 1
        label.setPadding(ctx.dp(4f), 0, ctx.dp(4f), 0)
        label.ellipsize = android.text.TextUtils.TruncateAt.END
        tile.addView(label, ctx.wrap().margins(ctx, top = 8f))
        val sub = Ui.tv(ctx, ctx.getString(entry.subtitleRes), 10.5f, pal.textSecondary)
        sub.gravity = Gravity.CENTER
        sub.maxLines = 1
        tile.addView(sub, ctx.wrap().margins(ctx, top = 3f))
        return tile
    }
}
