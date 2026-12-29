package com.parcelhub.app.ui.sheet

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.tv
import kotlin.math.max

/**
 * 底部弹层：从屏幕底部滑入的圆角面板，用于添加 / 编辑取件码、入口列表、确认框等。
 *
 * 输入法处理：弹层的 Dialog 窗口保持全屏、不跟随输入法缩放（自己接管 insets：把系统栏与输入法的
 * bottom inset 消费掉，再换成面板的 bottomMargin）。这样键盘弹出时面板正好贴在键盘上方，
 * 高度不够时内部 ScrollView 自动滚动，并把当前聚焦的输入框滚进可视区，不会出现「面板被顶起两次」的错位。
 */
class BottomSheet(private val ctx: Context, val pal: Palette) {

    val dialog: Dialog = Dialog(ctx, R.style.AppTheme_SheetDialog)
    val content: LinearLayout
    private val sheet: LinearLayout
    private val scroll: ScrollView
    private var lastBottom = -1
    /** 弹层出现时如果已经有输入框获得焦点（例如「手动输入」），在窗口拿到焦点后主动弹出软键盘。 */
    var showKeyboardOnOpen = false

    init {
        val root = FrameLayout(ctx)
        root.isClickable = true
        root.setOnClickListener { dialog.dismiss() }

        sheet = LinearLayout(ctx)
        sheet.orientation = LinearLayout.VERTICAL
        sheet.isClickable = true
        sheet.background = Ui.rounded(ctx, pal.sheet, 26f, 1f, pal.line)
        sheet.clipToOutline = true
        val sheetLp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        root.addView(sheet, sheetLp)

        val handle = View(ctx)
        handle.background = Ui.rounded(ctx, pal.divider, 3f)
        val hLp = LinearLayout.LayoutParams(ctx.dp(40f), ctx.dp(5f))
        hLp.gravity = Gravity.CENTER_HORIZONTAL
        hLp.topMargin = ctx.dp(10f)
        hLp.bottomMargin = ctx.dp(2f)
        sheet.addView(handle, hLp)

        scroll = ScrollView(ctx)
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        content = LinearLayout(ctx)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(ctx.dp(20f), ctx.dp(14f), ctx.dp(20f), ctx.dp(24f))
        scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        sheet.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        dialog.setContentView(root)
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.45f }
        }
        dialog.window?.decorView?.setOnApplyWindowInsetsListener { v, insets ->
            val ime: Int
            val bars: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ime = insets.getInsets(WindowInsets.Type.ime()).bottom
                bars = insets.getInsets(WindowInsets.Type.systemBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                val combined = insets.systemWindowInsetBottom
                // Android 10 及以下拿不到单独的输入法高度：没有导航栏占位时 combined 就是键盘高度
                ime = combined
                bars = 0
            }
            applyBottom(if (ime > 0) max(ime, bars) else bars + ctx.dp(6f))
            // 消费掉 insets：不让 DecorView 再按输入法缩放 / 加内边距，避免面板被顶起两次
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsets.CONSUMED
            } else {
                @Suppress("DEPRECATION")
                insets.replaceSystemWindowInsets(0, 0, 0, 0)
            }
        }
    }

    /** 更新面板距屏幕底部的高度，并在键盘弹出时把聚焦的输入框滚进可视区。 */
    private fun applyBottom(bottom: Int) {
        if (bottom == lastBottom) return
        val wasIme = lastBottom > ctx.dp(60f)
        lastBottom = bottom
        val lp = sheet.layoutParams as FrameLayout.LayoutParams
        lp.bottomMargin = bottom
        sheet.layoutParams = lp
        if (bottom > ctx.dp(60f)) {
            scroll.post { ensureFocusedVisible() }
            if (!wasIme) {
                // 等这一帧面板按新高度重新布局后再滚动
                sheet.post { sheet.post { ensureFocusedVisible() } }
            }
        }
    }

    private fun ensureFocusedVisible() {
        val focused = sheet.findFocus() ?: return
        if (focused === sheet || !isDescendant(scroll, focused)) return
        val r = Rect()
        focused.getDrawingRect(r)
        scroll.offsetDescendantRectToMyCoords(focused, r)
        val viewport = scroll.height
        if (viewport <= 0) return
        val margin = ctx.dp(18f)
        val delta = when {
            r.bottom > viewport - margin -> r.bottom - (viewport - margin)
            r.top < margin -> r.top - margin
            else -> 0
        }
        if (delta != 0) scroll.smoothScrollBy(0, delta)
    }

    private fun isDescendant(parent: ViewGroup, child: View): Boolean {
        var p = child.parent
        while (p is View) {
            if (p === parent) return true
            p = p.parent
        }
        return false
    }

    /** 弹层标题，可选一行小字说明。 */
    fun title(text: CharSequence, sub: CharSequence? = null): BottomSheet {
        val t = Ui.tv(ctx, text, 20f, pal.textPrimary, bold = true)
        t.layoutParams = ctx.matchWidth().margins(ctx, top = 4f)
        content.addView(t)
        if (!sub.isNullOrEmpty()) {
            val s = Ui.tv(ctx, sub, 13.5f, pal.textSecondary)
            s.layoutParams = ctx.matchWidth().margins(ctx, top = 8f, bottom = 2f)
            s.setLineSpacing(0f, 1.25f)
            content.addView(s)
        }
        return this
    }

    /** 带图标的列表行。iconTint 传 null 时保留图标本身的颜色（用于官方 App 图标）。 */
    fun row(
        label: CharSequence,
        sub: CharSequence? = null,
        iconRes: Int? = null,
        iconTint: Int? = null,
        right: CharSequence? = null,
        rightColor: Int? = null,
        labelColor: Int? = null,
        chevron: Boolean = false,
        onClick: (() -> Unit)? = null,
    ): LinearLayout {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(ctx.dp(14f), ctx.dp(14f), ctx.dp(14f), ctx.dp(14f))
        if (onClick != null) {
            row.isClickable = true
            row.isFocusable = true
            row.background = Ui.ripple(ctx, pal.card, 16f, if (pal.dark) 0x22ffffff else 0x0d000000)
            row.setOnClickListener { onClick() }
        }
        if (iconRes != null) {
            // iconTint 为 null 时保留图标原色（官方 App 图标不能染成单色）
            val iv = Ui.ImageView(ctx, iconRes, iconTint, 23f)
            row.addView(iv, LinearLayout.LayoutParams(ctx.dp(23f), ctx.dp(23f)).also { it.rightMargin = ctx.dp(14f) })
        }
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.addView(Ui.tv(ctx, label, 16f, labelColor ?: pal.textPrimary))
        if (!sub.isNullOrEmpty()) {
            val st = Ui.tv(ctx, sub, 12.5f, pal.textSecondary)
            st.layoutParams = ctx.matchWidth().margins(ctx, top = 4f)
            col.addView(st)
        }
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (right != null) {
            val rt = Ui.tv(ctx, right, 14f, rightColor ?: pal.textSecondary)
            rt.setPadding(ctx.dp(8f), 0, ctx.dp(2f), 0)
            row.addView(rt)
        }
        if (chevron) {
            val cv = Ui.ImageView(ctx, R.drawable.ic_chevron_down, pal.textTertiary, 20f)
            cv.rotation = -90f
            row.addView(cv, LinearLayout.LayoutParams(ctx.dp(18f), ctx.dp(18f)))
        }
        content.addView(row, ctx.matchWidth().also { it.topMargin = ctx.dp(4f) })
        return row
    }

    /** 根据背景色亮度选择文字颜色：亮底用墨色，暗底用米白（与 Ui.onColor 一致）。 */
    private fun textOn(bg: Int): Int = Ui.onColor(bg)

    /** 弹层底部的整行主按钮 / 次按钮。 */
    fun actionButton(text: CharSequence, primary: Boolean = true, bgColor: Int? = null, textColor: Int? = null, onClick: () -> Unit): TextView {
        val bg = bgColor ?: pal.navActive
        val fg = textColor ?: if (primary) textOn(bg) else pal.textPrimary
        val t = Ui.tv(ctx, text, 16f, fg, bold = true)
        t.gravity = Gravity.CENTER
        t.isClickable = true
        t.isFocusable = true
        t.background = if (primary) {
            Ui.ripple(ctx, bg, 16f, 0x33ffffff)
        } else {
            Ui.ripple(ctx, pal.field, 16f, 0x1f000000)
        }
        t.layoutParams = ctx.matchWidth().margins(ctx, top = 14f).also { it.height = ctx.dp(52f) }
        t.setOnClickListener { onClick() }
        content.addView(t)
        return t
    }

    /** 一行两个等宽按钮：左边取消，右边确认。 */
    fun twoButtons(cancelText: CharSequence, okText: CharSequence, okColor: Int, onOk: () -> Unit) {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = ctx.matchWidth().margins(ctx, top = 24f)
        val cancel = Ui.tv(ctx, cancelText, 16f, pal.textPrimary, bold = true)
        cancel.gravity = Gravity.CENTER
        cancel.background = Ui.ripple(ctx, pal.field, 16f, 0x1f000000)
        cancel.setOnClickListener { dialog.dismiss() }
        val ok = Ui.tv(ctx, okText, 16f, textOn(okColor), bold = true)
        ok.gravity = Gravity.CENTER
        ok.background = Ui.ripple(ctx, okColor, 16f, 0x33ffffff)
        ok.setOnClickListener { dialog.dismiss(); onOk() }
        row.addView(cancel, LinearLayout.LayoutParams(0, ctx.dp(52f), 1f).also { it.rightMargin = ctx.dp(5f) })
        row.addView(ok, LinearLayout.LayoutParams(0, ctx.dp(52f), 1f).also { it.leftMargin = ctx.dp(5f) })
        content.addView(row)
    }

    fun paragraph(text: CharSequence, color: Int = pal.textSecondary, sizeSp: Float = 14.5f, top: Float = 10f): TextView {
        val t = Ui.tv(ctx, text, sizeSp, color)
        t.setLineSpacing(0f, 1.3f)
        t.layoutParams = ctx.matchWidth().margins(ctx, top = top)
        content.addView(t)
        return t
    }

    fun show() {
        val w = dialog.window
        if (showKeyboardOnOpen && w != null) {
            @Suppress("DEPRECATION")
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        }
        dialog.show()
        w?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        w?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        // 键盘弹出后窗口 insets 会变化；这里再主动申请一次，保证首帧就有正确的底部位置
        sheet.requestApplyInsets()
        if (showKeyboardOnOpen && w != null) {
            val decor = w.decorView
            // 新弹窗要等窗口真正拿到焦点之后 showSoftInput 才会生效：监听窗口焦点变化再请求一次
            decor.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
                if (!hasFocus) return@addOnWindowFocusChangeListener
                val focused = w.currentFocus
                if (focused is android.widget.EditText) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        decor.windowInsetsController?.show(WindowInsets.Type.ime())
                    }
                    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                    imm?.showSoftInput(focused, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
    }
}
