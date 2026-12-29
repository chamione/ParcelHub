package com.parcelhub.app.ui.settings

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.component.Segmented
import com.parcelhub.app.ui.component.ToggleView
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth

// ======================= 通用部件 =======================

internal fun tv(c: Context, text: CharSequence, sizeSp: Float, color: Int, bold: Boolean = false): TextView = Ui.tv(c, text, sizeSp, color, bold)

/**
 * 页面根容器：不透明主题背景 + 固定在顶部的返回标题栏 + 可滚动内容（底部自动让出导航栏）。
 * 状态栏 / 导航栏高度由 [SettingsActivity.contentHolder] 的 insets 监听统一留出（首帧起就生效，不会与状态栏重叠）。
 */
internal fun pageRoot(activity: Activity, pal: Palette, title: String, subtitle: String, onBack: () -> Unit, fill: (LinearLayout) -> Unit): View {
    val c: Context = activity
    val root = LinearLayout(c)
    root.orientation = LinearLayout.VERTICAL
    root.isClickable = true
    // 页面自己铺一层不透明背景：切换动画时滑入的页面能完整盖住下面的页面
    root.background = c.getDrawable(if (pal.dark) R.drawable.bg_page_dark else R.drawable.bg_page)
    root.addView(SettingsUi.titleBar(c, pal, title, subtitle, onBack), c.matchWidth())

    val scroll = ScrollView(c)
    scroll.isVerticalScrollBarEnabled = false
    scroll.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
    scroll.clipToPadding = false
    val content = LinearLayout(c)
    content.orientation = LinearLayout.VERTICAL
    content.setPadding(c.dp(18f), c.dp(6f), c.dp(18f), c.dp(36f))
    scroll.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    fill(content)
    return root
}

/** 左侧图标胶囊 + 标题（+ 说明）+ 右侧开关 的一行。 */
internal fun switchRow(c: Context, pal: Palette, iconRes: Int, iconTint: Int, title: String, desc: String?, checked: Boolean, onToggle: (Boolean) -> Unit): LinearLayout {
    val row = SettingsUi.rowBase(c, pal, iconRes, iconTint, paddingV = 13f)
    val col = LinearLayout(c)
    col.orientation = LinearLayout.VERTICAL
    col.addView(tv(c, title, 16f, pal.textPrimary))
    if (!desc.isNullOrEmpty()) {
        val d = tv(c, desc, 12.5f, pal.textSecondary)
        d.setLineSpacing(0f, 1.2f)
        col.addView(d, c.matchWidth().margins(c, top = 4f))
    }
    row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    val toggle = ToggleView(c)
    toggle.bind(checked, pal)
    toggle.onToggle = onToggle
    row.addView(toggle, LinearLayout.LayoutParams(c.dp(52f), c.dp(32f)).also { it.leftMargin = c.dp(10f) })
    row.setOnClickListener { toggle.onToggle?.invoke(!toggle.checked) }
    return row
}

/** 分段控件行：左侧图标胶囊 + 标题 + 右侧 Segmented。 */
internal fun segRow(c: Context, pal: Palette, iconRes: Int, iconTint: Int, title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit): LinearLayout {
    val row = SettingsUi.rowBase(c, pal, iconRes, iconTint, paddingV = 12f)
    row.addView(tv(c, title, 16f, pal.textPrimary), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    val seg = Segmented(c, options, pal)
    seg.select(selected)
    seg.onSelected = onSelect
    row.addView(seg, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    return row
}

internal fun toast(c: Context, text: CharSequence) {
    Toast.makeText(c.applicationContext, text, Toast.LENGTH_SHORT).show()
}
