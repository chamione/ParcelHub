package com.parcelhub.app.ui.home

import android.content.Context
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.data.Parcel
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp

/**
 * 滑动操作后的「撤回浮窗」：停在底部「+ 添加」上方的纸片，由列表页计时 3 秒后收起。
 *
 * - 点一下浮窗 → [onTap]：进入编辑页（删除后记录已不在，列表页会先原位恢复再打开）；
 * - 双击取件码小框 → [onCopy]：复制取件码（单击该小框仍按「点一下浮窗」处理）；
 * - 点「撤回」→ [onUndo]：撤销刚才的滑动。
 *
 * 单击 / 双击的区分交给 [GestureDetector]：代码小框上的单次点按要等双击间隔确认后才算单击，
 * 双击的第一下因此不会误开编辑页；浮窗其余区域的单击即时生效。
 * 浮窗与底部「+ 添加」在同一带，出现时加号让位，消失后由列表页恢复。
 */
class UndoBar(
    ctx: Context,
    pal: Palette,
    val parcel: Parcel,
    /** 原先在存储列表里的下标（撤回删除时原位插回）。 */
    val index: Int,
    /** true = 这是「已删除」，false = 这是「已标记为已取」。 */
    val deleted: Boolean,
    private val onTap: () -> Unit,
    private val onCopy: () -> Unit,
    private val onUndo: () -> Unit,
) : FrameLayout(ctx) {

    private val codeBox: FrameLayout
    private var done = false

    init {
        val accent = if (deleted) pal.dangerSolid else pal.moss
        val accentOn = Ui.onColor(accent)
        background = Ui.ripple(ctx, pal.sheet, 22f, if (pal.dark) 0x1fffffff else 0x0f000000, 1f, pal.line)
        elevation = ctx.dp(9f).toFloat()

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(ctx.dp(12f), ctx.dp(8f), ctx.dp(8f), ctx.dp(8f))

        val badge = ImageView(ctx)
        badge.scaleType = ImageView.ScaleType.FIT_CENTER
        badge.background = Ui.oval(ctx, accent)
        badge.setImageDrawable(Ui.tinted(ctx, R.drawable.ic_check, accentOn))
        badge.setPadding(ctx.dp(5f), ctx.dp(5f), ctx.dp(5f), ctx.dp(5f))
        row.addView(badge, LinearLayout.LayoutParams(ctx.dp(28f), ctx.dp(28f)).also { it.rightMargin = ctx.dp(10f) })

        val status = Ui.tv(ctx, ctx.getString(if (deleted) R.string.undo_deleted else R.string.undo_taken), 13.5f, pal.textPrimary, bold = true)
        status.maxLines = 1
        row.addView(status, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // 取件码小框：面单色底、等宽特粗字；双击复制，单击仍按「点一下浮窗 → 编辑」
        val code = Ui.tv(ctx, parcel.code, 15f, pal.textPrimary, bold = true)
        code.setTypeface(android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD))
        code.includeFontPadding = false
        code.letterSpacing = 0.04f
        code.maxLines = 1
        code.gravity = Gravity.CENTER
        codeBox = FrameLayout(ctx)
        codeBox.background = Ui.rounded(ctx, pal.paperLabel, 10f, 1f, pal.line)
        codeBox.setPadding(ctx.dp(9f), ctx.dp(4f), ctx.dp(9f), ctx.dp(5f))
        codeBox.addView(code, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        codeBox.contentDescription = ctx.getString(R.string.undo_code_hint)
        row.addView(codeBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).also { it.rightMargin = ctx.dp(6f) })

        val undo = Ui.tv(ctx, ctx.getString(R.string.undo_action), 13.5f, pal.textPrimary, bold = true)
        undo.gravity = Gravity.CENTER
        undo.setPadding(ctx.dp(12f), ctx.dp(9f), ctx.dp(12f), ctx.dp(9f))
        undo.background = Ui.ripple(ctx, pal.field, 14f, if (pal.dark) 0x1fffffff else 0x12000000)
        undo.contentDescription = ctx.getString(R.string.undo_action_cd)
        undo.isClickable = true
        undo.setOnClickListener { trigger(onUndo) }
        row.addView(undo)

        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // 浮窗主体：点一下进入编辑。代码小框与「撤回」按钮都有各自的触摸处理，会先吃掉落在它们上面的点按。
        isClickable = true
        setOnClickListener { trigger(onTap) }

        // 取件码小框：单击延迟到双击间隔确认后再开编辑，双击直接复制。
        // 小框里的文字也要可点，否则点按会穿透到外面一层（误开编辑）。
        val detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                trigger(onTap)
                return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!done) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                trigger(onCopy)
                return true
            }
        })
        codeBox.setOnTouchListener { _, e ->
            detector.onTouchEvent(e)
            true
        }
    }

    /** 只响应第一次交互；浮窗已被移出窗口时忽略还没执行完的单击确认。 */
    private fun trigger(action: () -> Unit) {
        if (done || !isAttachedToWindow) return
        done = true
        action()
    }
}
