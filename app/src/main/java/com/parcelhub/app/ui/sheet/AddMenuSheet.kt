package com.parcelhub.app.ui.sheet

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap

object AddMenuSheet {
    /**
     * 录入方式（与参考截图一致）：粘贴短信文字（推荐，绿色高亮，直接读剪贴板识别）/ 文字识别（打开短信原文逐项识别页）/
     * 从相册选截图 / 手动输入，底部居中「取消」。取件入口已移到「设置 → 首页入口」。
     */
    fun show(activity: Activity, pal: Palette, onManual: () -> Unit, onScreenshot: () -> Unit, onClipboard: () -> Unit, onTextOcr: () -> Unit) {
        val sheet = BottomSheet(activity, pal)
        val title = Ui.tv(activity, activity.getString(R.string.edit_title_add), 21f, pal.textPrimary, bold = true)
        title.gravity = Gravity.CENTER
        title.layoutParams = activity.matchWidth().margins(activity, top = 2f)
        sheet.content.addView(title)
        val sub = Ui.tv(activity, activity.getString(R.string.add_menu_sub), 13.5f, pal.textSecondary)
        sub.gravity = Gravity.CENTER
        sub.layoutParams = activity.matchWidth().margins(activity, top = 8f, bottom = 6f)
        sheet.content.addView(sub)

        sheet.content.addView(
            addMenuCard(
                activity, pal,
                iconRes = R.drawable.ic_clipboard,
                title = activity.getString(R.string.add_menu_paste_title),
                subtitle = activity.getString(R.string.add_menu_paste_sub),
                badge = activity.getString(R.string.add_menu_badge_recommend),
                highlight = true,
            ) { sheet.dialog.dismiss(); onClipboard() },
            activity.matchWidth().margins(activity, top = 14f),
        )
        sheet.content.addView(
            addMenuCard(
                activity, pal,
                iconRes = R.drawable.ic_sms_message,
                title = activity.getString(R.string.add_menu_text_ocr_title),
                subtitle = activity.getString(R.string.add_menu_text_ocr_sub),
                badge = null,
                highlight = false,
            ) { sheet.dialog.dismiss(); onTextOcr() },
            activity.matchWidth().margins(activity, top = 12f),
        )
        sheet.content.addView(
            addMenuCard(
                activity, pal,
                iconRes = R.drawable.ic_gallery,
                title = activity.getString(R.string.add_menu_gallery_title),
                subtitle = activity.getString(R.string.add_menu_gallery_sub),
                badge = null,
                highlight = false,
            ) { sheet.dialog.dismiss(); onScreenshot() },
            activity.matchWidth().margins(activity, top = 12f),
        )
        sheet.content.addView(
            addMenuCard(
                activity, pal,
                iconRes = R.drawable.ic_edit_note,
                title = activity.getString(R.string.add_menu_manual_title),
                subtitle = activity.getString(R.string.add_menu_manual_sub),
                badge = null,
                highlight = false,
            ) { sheet.dialog.dismiss(); onManual() },
            activity.matchWidth().margins(activity, top = 12f),
        )
        val cancel = Ui.tv(activity, activity.getString(R.string.add_menu_cancel), 15.5f, pal.textSecondary, bold = true)
        cancel.gravity = Gravity.CENTER
        cancel.setPadding(0, activity.dp(18f), 0, activity.dp(10f))
        cancel.isClickable = true
        cancel.setOnClickListener { sheet.dialog.dismiss() }
        sheet.content.addView(cancel, activity.matchWidth().margins(activity, top = 6f))
        sheet.show()
    }

    private fun addMenuCard(
        ctx: Context,
        pal: Palette,
        iconRes: Int,
        title: String,
        subtitle: String,
        badge: String?,
        highlight: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        val dark = pal.dark
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(ctx.dp(14f), ctx.dp(14f), ctx.dp(14f), ctx.dp(14f))
        row.clipToOutline = true
        val bg: Int
        val stroke: Int
        val iconBg: Int
        val iconTint: Int
        val titleColor: Int
        val subColor: Int
        val arrowColor: Int
        if (highlight) {
            // 推荐项：松绿浅底 + 细描边 + 松绿徽章（与待取/已取的状态色同一套）
            bg = pal.mossBg
            stroke = Ui.mix(pal.mossBg, pal.moss, 0.45f)
            iconBg = pal.moss
            iconTint = Ui.onColor(pal.moss)
            titleColor = pal.textPrimary
            subColor = if (dark) Ui.mix(pal.textPrimary, pal.moss, 0.35f) else Ui.mix(pal.textPrimary, pal.moss, 0.55f)
            arrowColor = pal.moss
        } else {
            bg = pal.card
            stroke = pal.line
            iconBg = pal.field
            iconTint = pal.textSecondary
            titleColor = pal.textPrimary
            subColor = pal.textSecondary
            arrowColor = pal.textTertiary
        }
        row.background = Ui.ripple(ctx, bg, 18f, if (dark) 0x22ffffff else 0x0f000000, 1.2f, stroke)
        row.isClickable = true
        row.isFocusable = true
        row.setOnClickListener { onClick() }

        val iconBox = android.widget.FrameLayout(ctx)
        iconBox.background = Ui.rounded(ctx, iconBg, 14f)
        val ic = Ui.ImageView(ctx, iconRes, iconTint, 24f)
        iconBox.addView(ic, android.widget.FrameLayout.LayoutParams(ctx.dp(24f), ctx.dp(24f), Gravity.CENTER))
        row.addView(iconBox, LinearLayout.LayoutParams(ctx.dp(46f), ctx.dp(46f)).also { it.rightMargin = ctx.dp(14f) })

        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        val titleRow = LinearLayout(ctx)
        titleRow.orientation = LinearLayout.HORIZONTAL
        titleRow.gravity = Gravity.CENTER_VERTICAL
        val t = Ui.tv(ctx, title, 16.5f, titleColor, bold = true)
        t.maxLines = 1
        titleRow.addView(t)
        if (!badge.isNullOrEmpty()) {
            val b = Ui.tv(ctx, badge, 10.5f, Ui.onColor(pal.moss), bold = true)
            b.gravity = Gravity.CENTER
            b.setPadding(ctx.dp(8f), ctx.dp(3f), ctx.dp(8f), ctx.dp(3f))
            b.background = Ui.rounded(ctx, pal.moss, 9f)
            titleRow.addView(b, ctx.wrap().margins(ctx, start = 7f))
        }
        col.addView(titleRow)
        val s = Ui.tv(ctx, subtitle, 12.5f, subColor)
        s.maxLines = 2
        col.addView(s, ctx.matchWidth().margins(ctx, top = 5f))
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val arrow = Ui.ImageView(ctx, R.drawable.ic_chevron_down, arrowColor, 20f)
        arrow.rotation = -90f
        row.addView(arrow, LinearLayout.LayoutParams(ctx.dp(20f), ctx.dp(20f)).also { it.leftMargin = ctx.dp(6f) })
        return row
    }
}
