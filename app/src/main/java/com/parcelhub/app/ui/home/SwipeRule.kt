package com.parcelhub.app.ui.home

import kotlin.math.abs

/** 卡片滑动的方向：RIGHT = 手指往右滑，LEFT = 手指往左滑。 */
enum class SwipeDirection { RIGHT, LEFT }

/**
 * 卡片滑动松手时的判定（纯 Kotlin、无 Android 依赖，便于单元测试）：
 * - 滑过 [commitDistance]（卡片宽度的 [COMMIT_FRACTION]）→ 提交该方向；
 * - 没滑够但朝同一方向快速甩动（速度 ≥ [flingVelocity]，且已滑过 2 倍 [slop]）→ 也提交；
 * - 其余情况返回 null，卡片回弹原位。
 */
object SwipeRule {

    /** 提交所需的最小位移占卡片宽度的比例。 */
    const val COMMIT_FRACTION = 0.30f

    fun commitDistance(width: Int): Float = width * COMMIT_FRACTION

    fun decide(dx: Float, velocityX: Float, width: Int, slop: Float, flingVelocity: Float): SwipeDirection? {
        if (width <= 0) return null
        val distance = commitDistance(width)
        val moved = abs(dx)
        // 位移过线，或没滑够但朝同一方向甩得够快；方向必须和位移一致
        if (dx > 0f && (dx >= distance || (moved > slop * 2f && velocityX >= flingVelocity))) return SwipeDirection.RIGHT
        if (dx < 0f && (-dx >= distance || (moved > slop * 2f && -velocityX >= flingVelocity))) return SwipeDirection.LEFT
        return null
    }
}
