package com.parcelhub.app.ui.settings

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.wrap

/**
 * 设置中心的外观工具：统一的圆角分组卡片、图标胶囊、行布局、分隔线、页面背景。
 * 设置中心首页与所有二级页面共用这一套，新增设置项时直接调用这里的 [newGroup] / [navRow] / [divider] 等方法。
 */
object SettingsUi {

    /** 顶部返回标题栏：返回箭头 + 标题（+ 副标题），固定在页面顶部，由窗口 insets 留出状态栏高度。 */
    fun titleBar(ctx: Context, pal: Palette, title: String, subtitle: String, onBack: () -> Unit): LinearLayout {
        val bar = LinearLayout(ctx)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(ctx.dp(6f), ctx.dp(6f), ctx.dp(16f), ctx.dp(6f))
        val back = ImageView(ctx)
        back.layoutParams = LinearLayout.LayoutParams(ctx.dp(44f), ctx.dp(44f))
        val pad = ctx.dp(10f)
        back.setPadding(pad, pad, pad, pad)
        back.scaleType = ImageView.ScaleType.FIT_CENTER
        back.setImageDrawable(Ui.tinted(ctx, R.drawable.ic_arrow_back, pal.textPrimary))
        back.background = Ui.borderless(ctx)
        back.contentDescription = ctx.getString(R.string.settings_back)
        back.setOnClickListener { onBack() }
        bar.addView(back)
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.addView(Ui.tv(ctx, title, 24f, pal.textPrimary, bold = true))
        if (subtitle.isNotEmpty()) {
            col.addView(Ui.tv(ctx, subtitle, 12.5f, pal.textSecondary).also { it.layoutParams = ctx.matchWidth().margins(ctx, top = 3f) })
        }
        bar.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.leftMargin = ctx.dp(4f) })
        return bar
    }

    /** 一张圆角分组卡片：暖白纸面 + 1dp 细描边 + 极轻投影。 */
    fun newGroup(ctx: Context, pal: Palette): LinearLayout {
        val g = LinearLayout(ctx)
        g.orientation = LinearLayout.VERTICAL
        g.background = Ui.rounded(ctx, pal.card, 20f, 1f, pal.line)
        g.elevation = ctx.dp(1.5f).toFloat()
        g.clipToOutline = true
        return g
    }

    /** 分组内分隔线（默认从左侧图标之后开始，与文字对齐）。 */
    fun divider(ctx: Context, pal: Palette, startDp: Float = 69f): View {
        val v = View(ctx)
        v.setBackgroundColor(pal.line)
        val lp = ctx.matchWidth()
        lp.height = Math.max(1, ctx.dp(0.8f))
        lp.leftMargin = ctx.dp(startDp)
        v.layoutParams = lp
        return v
    }

    /** 带浅色底的小图标胶囊（42×42dp）；[tintIcon] 为 false 时保留图标原色（官方 App 图标）。 */
    fun iconBox(ctx: Context, pal: Palette, iconRes: Int, tint: Int, tintIcon: Boolean = true, sizeDp: Float = 42f): FrameLayout {
        val box = FrameLayout(ctx)
        box.background = Ui.rounded(ctx, Ui.mix(pal.card, tint, if (pal.dark) 0.24f else 0.14f), 13f, 1f, Ui.mix(pal.card, tint, if (pal.dark) 0.36f else 0.26f))
        val ic = Ui.ImageView(ctx, iconRes, if (tintIcon) tint else null, 23f)
        box.addView(ic, FrameLayout.LayoutParams(ctx.dp(23f), ctx.dp(23f), Gravity.CENTER))
        return box
    }

    /** 右向小箭头。 */
    fun chevron(ctx: Context, pal: Palette): ImageView {
        val cv = Ui.ImageView(ctx, R.drawable.ic_chevron_down, pal.textTertiary, 20f)
        cv.rotation = -90f
        return cv
    }

    /** 一行设置的基础容器：左侧图标胶囊，右侧由调用方继续添加内容。 */
    fun rowBase(ctx: Context, pal: Palette, iconRes: Int, iconTint: Int, paddingV: Float = 12f, tintIcon: Boolean = true): LinearLayout {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(ctx.dp(14f), ctx.dp(paddingV), ctx.dp(12f), ctx.dp(paddingV))
        val box = iconBox(ctx, pal, iconRes, iconTint, tintIcon)
        row.addView(box, LinearLayout.LayoutParams(ctx.dp(42f), ctx.dp(42f)).also { it.rightMargin = ctx.dp(13f) })
        return row
    }

    /** 可点击的跳转行：图标 + 标题（+ 副标题）+ 右侧当前值 + 箭头；[titleColor] 可用于危险操作（红字）。 */
    fun navRow(ctx: Context, pal: Palette, iconRes: Int, iconTint: Int, title: String, sub: String? = null, value: String? = null, titleColor: Int = pal.textPrimary, onClick: () -> Unit): LinearLayout {
        val row = rowBase(ctx, pal, iconRes, iconTint)
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.addView(Ui.tv(ctx, title, 16f, titleColor))
        if (!sub.isNullOrEmpty()) {
            val st = Ui.tv(ctx, sub, 12f, pal.textSecondary)
            st.maxLines = 2
            st.ellipsize = android.text.TextUtils.TruncateAt.END
            st.layoutParams = ctx.matchWidth().margins(ctx, top = 3f)
            col.addView(st)
        }
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (!value.isNullOrEmpty()) {
            val vt = Ui.tv(ctx, value, 13.5f, pal.textSecondary)
            vt.maxLines = 1
            row.addView(vt, ctx.wrap().also { it.leftMargin = ctx.dp(6f) })
        }
        row.addView(chevron(ctx, pal), LinearLayout.LayoutParams(ctx.dp(18f), ctx.dp(18f)).also { it.leftMargin = ctx.dp(2f) })
        row.isClickable = true
        row.background = Ui.ripple(ctx, pal.card, 0f, if (pal.dark) 0x1fffffff else 0x0d000000)
        row.setOnClickListener { onClick() }
        return row
    }

    /** 圆角渐变小色块（设置中心的分组图标底）。 */
    fun gradientBox(ctx: Context, top: Int, bottom: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom)).apply { cornerRadius = ctx.dp(radiusDp).toFloat() }
}
