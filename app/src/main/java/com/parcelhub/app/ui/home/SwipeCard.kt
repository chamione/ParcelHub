package com.parcelhub.app.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.dp
import kotlin.math.abs
import kotlin.math.min

/**
 * 列表里一张可滑动的取件卡片：里面放一张普通的 [ParcelCard]。
 *
 * - 手指往右滑：卡片右移，露出左侧松绿「已取」动作层 → 松手后提交标记已取；
 * - 手指往左滑：卡片左移，露出右侧危险红「删除」动作层 → 松手后提交删除；
 * - 没滑够且没有快速甩动：卡片弹回原位。
 *
 * 判定阈值见 [SwipeRule]（纯 Kotlin，可单元测试）。只有确认是横向拖动时才拦截手势，
 * 纵向滑动留给外层 ScrollView，点按也照常交给内部卡片（点卡片开菜单、点圆圈切换状态）。
 * 拖动时动作层的内容随位移渐显并轻微放大，像一张贴着彩色标签被揭起的纸。
 *
 * 滑动之外的移走方式（点圆圈标记已取、菜单里删除等）调用 [settleRemoval]，
 * 让卡片同样淡出而不是整页重建时突然消失。
 */
class SwipeCard(
    ctx: Context,
    pal: Palette,
    private val onSwipe: (SwipeDirection) -> Unit,
) : FrameLayout(ctx) {

    /** 里面的取件卡片：绑定数据、点按交互都挂在它身上。 */
    val card: ParcelCard = ParcelCard(ctx)

    private val touchSlop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val flingVelocity = ViewConfiguration.get(ctx).scaledMinimumFlingVelocity * 2
    private val kickOff = PathInterpolator(0.3f, 0.7f, 0.45f, 1f)
    private val reboundCurve = PathInterpolator(0.18f, 0.9f, 0.32f, 1.25f)
    private val density = ctx.resources.displayMetrics.density

    private var tracker: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var verticalScroll = false
    private var committed = false

    private val takenPane: ActionPane
    private val deletePane: ActionPane

    init {
        takenPane = ActionPane(
            ctx, Gravity.START, pal.moss,
            R.drawable.ic_check, Ui.onColor(pal.moss),
            ctx.getString(R.string.card_swipe_taken), Ui.onColor(pal.moss),
        )
        deletePane = ActionPane(
            ctx, Gravity.END, pal.dangerSolid,
            R.drawable.ic_delete, Ui.onColor(pal.dangerSolid),
            ctx.getString(R.string.card_swipe_delete), Ui.onColor(pal.dangerSolid),
        )
        takenPane.visibility = View.INVISIBLE
        deletePane.visibility = View.INVISIBLE
        // FrameLayout 按子 View 顺序叠放：动作层在下、卡片在上
        addView(takenPane, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(deletePane, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    /** [SwipeDirection.RIGHT] = 右滑暴露左侧「已取」层，[SwipeDirection.LEFT] = 左滑暴露右侧「删除」层。 */
    private fun paneFor(dir: SwipeDirection): ActionPane =
        if (dir == SwipeDirection.RIGHT) takenPane else deletePane

    /** 动作层：整块圆角实底，内容贴在外侧边缘（右滑露出的在左侧，左滑露出的在右侧）。 */
    private class ActionPane(
        ctx: Context,
        align: Int,
        bgColor: Int,
        iconRes: Int,
        iconTint: Int,
        label: String,
        labelColor: Int,
    ) : LinearLayout(ctx) {

        val content = LinearLayout(ctx)

        init {
            orientation = HORIZONTAL
            gravity = align or Gravity.CENTER_VERTICAL
            background = Ui.rounded(ctx, bgColor, 20f)
            setPadding(ctx.dp(26f), 0, ctx.dp(26f), 0)

            content.orientation = HORIZONTAL
            content.gravity = Gravity.CENTER_VERTICAL
            content.alpha = 0f

            val icon = ImageView(ctx)
            icon.scaleType = ImageView.ScaleType.FIT_CENTER
            icon.setImageDrawable(Ui.tinted(ctx, iconRes, iconTint))
            content.addView(icon, LayoutParams(ctx.dp(20f), ctx.dp(20f)).also { it.rightMargin = ctx.dp(8f) })
            content.addView(Ui.tv(ctx, label, 14.5f, labelColor, bold = true))
            addView(content, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
    }

    // ---------- 手势 ----------

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (committed) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(ev) }
                downX = ev.x
                downY = ev.y
                dragging = false
                verticalScroll = false
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(ev)
                if (!dragging && !verticalScroll) {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    when {
                        // 横向占优：开始拖动，并告诉外层 ScrollView 别抢这个手势
                        abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.3f -> {
                            dragging = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        abs(dy) > touchSlop -> verticalScroll = true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> releaseTracker()
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // 有时手势从这里开始（例如上下滑一段后又横向滑）：重新记下起点，继续当拖动处理
                downX = ev.x
                downY = ev.y
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(ev) }
                dragging = false
                verticalScroll = false
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(ev)
                if (!dragging && !verticalScroll && !committed) {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    when {
                        abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.3f -> {
                            dragging = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        abs(dy) > touchSlop -> verticalScroll = true
                    }
                }
                if (dragging && !committed) update(clamp(ev.x - downX))
            }
            MotionEvent.ACTION_UP -> {
                tracker?.addMovement(ev)
                if (dragging && !committed) {
                    tracker?.computeCurrentVelocity(1000)
                    val vx = tracker?.xVelocity ?: 0f
                    val dir = SwipeRule.decide(card.translationX, vx, width, touchSlop.toFloat(), flingVelocity.toFloat())
                    if (dir != null) commit(dir) else rebound()
                }
                releaseTracker()
                parent?.requestDisallowInterceptTouchEvent(false)
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging && !committed) rebound()
                releaseTracker()
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun releaseTracker() {
        tracker?.recycle()
        tracker = null
        dragging = false
        verticalScroll = false
    }

    private fun clamp(dx: Float): Float = dx.coerceIn(-width.toFloat(), width.toFloat())

    /** 拖动中：卡片跟手位移，对应方向的动作层渐显并放大。 */
    private fun update(dx: Float) {
        if (width <= 0) return
        card.translationX = dx
        val right = dx >= 0f
        val show = if (right) takenPane else deletePane
        val hide = if (right) deletePane else takenPane
        hide.visibility = View.INVISIBLE
        show.visibility = View.VISIBLE
        val progress = min(1f, abs(dx) / SwipeRule.commitDistance(width))
        show.content.alpha = 0.3f + 0.7f * progress
        val s = 0.8f + 0.2f * progress
        show.content.scaleX = s
        show.content.scaleY = s
    }

    /** 松手提交：卡片顺着手指的方向滑出并淡出，动画结束后交给列表更新数据。 */
    private fun commit(dir: SwipeDirection) {
        committed = true
        val pane = paneFor(dir)
        pane.visibility = View.VISIBLE
        pane.content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(80).start()
        card.animate()
            .translationX(if (dir == SwipeDirection.RIGHT) width.toFloat() else -width.toFloat())
            .alpha(0f)
            .setInterpolator(kickOff)
            .setDuration(200)
            .withEndAction { onSwipe(dir) }
            .start()
    }

    /** 没滑够：卡片带一点回弹地归位，动作层淡出隐藏。 */
    private fun rebound() {
        val show = if (card.translationX >= 0f) takenPane else deletePane
        card.animate()
            .translationX(0f)
            .setInterpolator(reboundCurve)
            .setDuration(220)
            .withEndAction { show.visibility = View.INVISIBLE }
            .start()
        show.content.animate().alpha(0f).setDuration(200).start()
    }

    /** 卡片被移走（圆圈点取走、菜单里删除等）后的收尾：淡出并轻轻推开，然后交给列表更新数据。 */
    fun settleRemoval(after: () -> Unit) {
        committed = true
        card.animate()
            .alpha(0f)
            .translationX(card.translationX + 12f * density)
            .setInterpolator(reboundCurve)
            .setDuration(180)
            .withEndAction(after)
            .start()
    }
}