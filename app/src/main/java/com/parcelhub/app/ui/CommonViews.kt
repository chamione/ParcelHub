package com.parcelhub.app.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.settings.tv

/** 通用的小段标题（左竖条 + 文字）：墨色小竖条，字号克制，不用全大写/大字距的标签腔调。 */
fun sectionHeader(ctx: Context, pal: Palette, title: String): LinearLayout {
    val header = LinearLayout(ctx)
    header.orientation = LinearLayout.HORIZONTAL
    header.gravity = Gravity.CENTER_VERTICAL
    val bar = View(ctx)
    bar.background = Ui.rounded(ctx, pal.accent, 1.5f)
    header.addView(bar, LinearLayout.LayoutParams(ctx.dp(3f), ctx.dp(14f)))
    val t = Ui.tv(ctx, title, 14f, pal.textPrimary, bold = true)
    header.addView(t, ctx.wrap().margins(ctx, start = 7f))
    return header
}

/** 空状态：虚线框里的提示（纸张上的「撕线」框），标题 + 一句指引。 */
fun emptyState(ctx: Context, pal: Palette, title: String, sub: String): LinearLayout {
    val box = LinearLayout(ctx)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER_HORIZONTAL
    box.setPadding(ctx.dp(22f), ctx.dp(34f), ctx.dp(22f), ctx.dp(34f))
    box.background = Ui.rounded(ctx, if (pal.dark) Ui.mix(pal.page, pal.card, 0.5f) else Ui.mix(pal.page, pal.card, 0.55f), 20f, 1.2f, pal.line)
    val t = Ui.tv(ctx, title, 16f, pal.textPrimary, bold = true)
    t.gravity = Gravity.CENTER
    box.addView(t)
    val s = Ui.tv(ctx, sub, 13f, pal.textSecondary)
    s.gravity = Gravity.CENTER
    s.setLineSpacing(0f, 1.25f)
    box.addView(s, ctx.matchWidth().margins(ctx, top = 8f))
    return box
}
