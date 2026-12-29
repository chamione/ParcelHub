package com.parcelhub.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡片滑动松手判定：位移阈值 / 快速甩动 / 方向不一致回弹。 */
class SwipeRuleTest {

    private val width = 1000
    private val slop = 24f
    private val fling = 100f

    @Test
    fun `滑够三分之一直径提交`() {
        assertEquals(SwipeDirection.RIGHT, SwipeRule.decide(320f, 0f, width, slop, fling))
        assertEquals(SwipeDirection.LEFT, SwipeRule.decide(-300f, 0f, width, slop, fling))
        assertEquals(300f, SwipeRule.commitDistance(width), 0.01f)
    }

    @Test
    fun `没滑够且没甩动回弹`() {
        assertNull(SwipeRule.decide(120f, 0f, width, slop, fling))
        assertNull(SwipeRule.decide(-120f, 0f, width, slop, fling))
        assertNull(SwipeRule.decide(0f, 0f, width, slop, fling))
    }

    @Test
    fun `短距离快速甩动也提交，但方向必须一致`() {
        assertEquals(SwipeDirection.RIGHT, SwipeRule.decide(80f, 400f, width, slop, fling))
        assertEquals(SwipeDirection.LEFT, SwipeRule.decide(-80f, -400f, width, slop, fling))
        // 手往右滑但速度是往左（急刹 / 回拉）：位移没过线，回弹
        assertNull(SwipeRule.decide(80f, -400f, width, slop, fling))
        assertNull(SwipeRule.decide(-80f, 400f, width, slop, fling))
    }

    @Test
    fun `位移太小连甩动也不算`() {
        assertNull(SwipeRule.decide(20f, 900f, width, slop, fling))
        assertNull(SwipeRule.decide(-20f, -900f, width, slop, fling))
    }

    @Test
    fun `宽度未知时不提交`() {
        assertNull(SwipeRule.decide(500f, 900f, 0, slop, fling))
        assertTrue(SwipeRule.commitDistance(0) == 0f)
    }
}
