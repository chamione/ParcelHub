package com.parcelhub.app.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.settings.tv
import kotlin.math.roundToInt

object Ui {

    /** 两个颜色的线性混合（t = 0 取 a，t = 1 取 b），用于在调色板基础上派生出浅底 / 渐变。 */
    fun mix(a: Int, b: Int, t: Float): Int {
        val ar = (a shr 16) and 0xff; val ag = (a shr 8) and 0xff; val ab = a and 0xff
        val br = (b shr 16) and 0xff; val bg = (b shr 8) and 0xff; val bb = b and 0xff
        val r = (ar + (br - ar) * t).roundToInt()
        val g = (ag + (bg - ag) * t).roundToInt()
        val bl = (ab + (bb - ab) * t).roundToInt()
        return (0xff shl 24) or (r shl 16) or (g shl 8) or bl
    }

    /** 按背景亮度选前景色：亮底用墨色，暗底用米白。 */
    fun onColor(bg: Int): Int {
        val r = (bg shr 16) and 0xff
        val g = (bg shr 8) and 0xff
        val b = bg and 0xff
        val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        return if (lum > 0.6) 0xff15171b.toInt() else 0xfffffefb.toInt()
    }

    /** 顶部固定标题栏背后的「纸面」遮罩：状态栏与标题区域不透明，向下逐渐透明，滚动内容不会从标题下透出来。 */
    fun topScrim(ctx: Context, pal: Palette): Drawable {
        val solid = if (pal.dark) 0xff141b21.toInt() else 0xfff5f2ed.toInt()
        val edge = solid and 0x00ffffff
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(solid, edge))
    }

    /** 标题栏背后的不透明底色（与 [topScrim] 的起始色一致）。 */
    fun topScrimSolid(pal: Palette): Int = if (pal.dark) 0xff141b21.toInt() else 0xfff5f2ed.toInt()

    // ---------- 形状 ----------

    fun rounded(ctx: Context, color: Int, radiusDp: Float, strokeDp: Float = 0f, strokeColor: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.RECTANGLE
        g.setColor(color)
        g.cornerRadius = radiusDp * ctx.resources.displayMetrics.density
        if (strokeDp > 0f) g.setStroke(Math.max(1, (strokeDp * ctx.resources.displayMetrics.density).roundToInt()), strokeColor)
        return g
    }

    fun oval(ctx: Context, color: Int, strokeDp: Float = 0f, strokeColor: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(color)
        if (strokeDp > 0f) g.setStroke(Math.max(1, (strokeDp * ctx.resources.displayMetrics.density).roundToInt()), strokeColor)
        return g
    }

    /** 圆角 + 水波纹背景。 */
    fun ripple(ctx: Context, color: Int, radiusDp: Float, rippleColor: Int = 0x1f000000, strokeDp: Float = 0f, strokeColor: Int = 0): Drawable {
        val mask = GradientDrawable()
        mask.shape = GradientDrawable.RECTANGLE
        mask.setColor(Color.WHITE)
        mask.cornerRadius = radiusDp * ctx.resources.displayMetrics.density
        val content = rounded(ctx, color, radiusDp, strokeDp, strokeColor)
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    fun tinted(ctx: Context, res: Int, color: Int): Drawable? {
        val d = ctx.getDrawable(res)?.mutate()
        d?.setTint(color)
        return d
    }

    /** 主题里的无边界点击水波纹。 */
    fun borderless(ctx: Context): Drawable? {
        val tv = TypedValue()
        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)
        return if (tv.resourceId != 0) ctx.getDrawable(tv.resourceId) else null
    }

    // ---------- 文本与图标 ----------

    fun tv(ctx: Context, text: CharSequence = "", sizeSp: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(ctx)
        t.text = text
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        t.setTextColor(color)
        t.includeFontPadding = false
        if (bold) t.setTypeface(Typeface.create(t.typeface, Typeface.BOLD))
        return t
    }

    fun ImageView(ctx: Context, res: Int, tint: Int?, sizeDp: Float = 24f): ImageView {
        val iv = ImageView(ctx)
        val px = ctx.dp(sizeDp)
        iv.layoutParams = LinearLayout.LayoutParams(px, px)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        if (tint != null) iv.setImageDrawable(tinted(ctx, res, tint)) else iv.setImageResource(res)
        return iv
    }

    /** 44dp 触控区的图标按钮；回调带上按钮本身（方便把弹出菜单锚定在它下面）。 */
    fun iconButton(ctx: Context, pal: Palette, res: Int, sizeDp: Float = 26f, tint: Int = pal.textPrimary, onClick: (ImageView) -> Unit): ImageView {
        val iv = ImageView(ctx)
        iv.layoutParams = LinearLayout.LayoutParams(ctx.dp(44f), ctx.dp(44f))
        val pad = ctx.dp((44f - sizeDp) / 2f)
        iv.setPadding(pad, pad, pad, pad)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        iv.setImageDrawable(tinted(ctx, res, tint))
        iv.background = borderless(ctx)
        iv.setOnClickListener { onClick(iv) }
        iv.isClickable = true
        return iv
    }

    // ---------- 系统栏与窗口 ----------

    fun setupWindow(activity: Activity, dark: Boolean) {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.setBackgroundDrawableResource(if (dark) R.drawable.bg_page_dark else R.drawable.bg_page)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        ThemeManager.setLightBars(window, !dark)
    }

    /** 输入框背景：未聚焦时是浅灰圆角底，聚焦时加一圈主题色描边，方便看清当前正在填哪一格。 */
    fun inputBg(ctx: Context, pal: Palette): Drawable {
        val idle = rounded(ctx, pal.field, 14f)
        val focused = rounded(ctx, if (pal.dark) pal.field else Color.WHITE, 14f, 1.5f, pal.accent)
        val states = android.graphics.drawable.StateListDrawable()
        states.addState(intArrayOf(android.R.attr.state_focused), focused)
        states.addState(android.util.StateSet.WILD_CARD, idle)
        return states
    }
}
