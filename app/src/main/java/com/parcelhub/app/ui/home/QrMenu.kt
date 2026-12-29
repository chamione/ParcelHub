package com.parcelhub.app.ui.home

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import com.parcelhub.app.R
import com.parcelhub.app.links.JumpManager
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap

/**
 * 右上角二维码图标弹出的「身份码」菜单（类似微信右上角 + 的下拉菜单）：
 * 贴着二维码图标向下弹出，包含淘宝身份码、拼多多身份码两项（已去掉京东身份码）。
 */
object QrMenu {

    fun show(activity: Activity, anchor: View, pal: Palette) {
        val ctx = activity
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Float): Int = (v * density + 0.5f).toInt()

        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(pal.sheet)
            cornerRadius = 20f * density
            if (pal.dark) setStroke(Math.max(1, dp(1f)), pal.line) else setStroke(Math.max(1, dp(0.8f)), pal.line)
        }
        card.background = bg
        card.setPadding(dp(7f), dp(8f), dp(7f), dp(8f))

        // 标题区：身份码 + 说明
        val head = LinearLayout(ctx)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(9f), dp(4f), dp(9f), dp(6f))
        head.addView(Ui.tv(ctx, ctx.getString(R.string.qr_menu_title), 13f, pal.textSecondary, bold = true))
        head.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(Ui.tv(ctx, ctx.getString(R.string.qr_menu_hint), 11f, pal.textTertiary))
        card.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        var popup: PopupWindow? = null
        for (entry in JumpManager.codeEntries()) {
            val row = LinearLayout(ctx)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(9f), dp(10f), dp(8f), dp(10f))
            row.isClickable = true
            row.isFocusable = true
            row.background = Ui.ripple(ctx, 0x00000000, 16f, if (pal.dark) 0x26ffffff else 0x14000000)

            val icon = Ui.ImageView(ctx, entry.iconRes, null, 36f)
            row.addView(icon, LinearLayout.LayoutParams(dp(36f), dp(36f)).also { it.rightMargin = dp(11f) })

            val col = LinearLayout(ctx)
            col.orientation = LinearLayout.VERTICAL
            col.addView(Ui.tv(ctx, ctx.getString(entry.titleRes), 15.5f, pal.textPrimary, bold = true))
            col.addView(Ui.tv(ctx, ctx.getString(entry.subtitleRes), 11.5f, pal.textSecondary).also {
                it.layoutParams = ctx.wrap().margins(ctx, top = 3f)
            })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val chevron = Ui.ImageView(ctx, R.drawable.ic_chevron_down, pal.textTertiary, 18f)
            chevron.rotation = -90f
            row.addView(chevron, LinearLayout.LayoutParams(dp(16f), dp(16f)).also { it.leftMargin = dp(6f) })

            row.setOnClickListener {
                popup?.dismiss()
                JumpManager.jump(ctx, entry)
            }
            card.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.topMargin = dp(2f)
            })
        }

        val width = Math.min(dp(244f), ctx.resources.displayMetrics.widthPixels - dp(24f))
        val pw = PopupWindow(card, width, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        popup = pw
        pw.isOutsideTouchable = true
        pw.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        pw.elevation = dp(12f).toFloat()
        pw.animationStyle = R.style.QrMenuAnimation
        pw.setTouchInterceptor { _, _ -> false }
        // 右边缘与二维码图标的右边缘对齐，向下弹出
        pw.showAsDropDown(anchor, -dp(4f), -dp(1f), Gravity.END)
    }
}
