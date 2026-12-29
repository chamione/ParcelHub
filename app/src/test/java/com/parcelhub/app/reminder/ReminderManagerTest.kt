package com.parcelhub.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderManagerTest {

    @Test fun reminderNextTriggerTodayOrTomorrow() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MARCH, 10, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nine = cal.timeInMillis
        val at18 = ReminderManager.nextTrigger(nine, 18 * 60)
        val c18 = java.util.Calendar.getInstance().apply { timeInMillis = at18 }
        assertEquals(10, c18.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(18, c18.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(0, c18.get(java.util.Calendar.MINUTE))
        // 已过点：明天同一时间
        val after = nine + 10 * 60 * 60 * 1000L // 19:00
        val atNext = ReminderManager.nextTrigger(after, 18 * 60)
        val cNext = java.util.Calendar.getInstance().apply { timeInMillis = atNext }
        assertEquals(11, cNext.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(18, cNext.get(java.util.Calendar.HOUR_OF_DAY))
        // 恰好等于当前时间：顺延到明天
        val exactly = ReminderManager.nextTrigger(at18, 18 * 60)
        assertEquals(at18 + 24L * 60 * 60 * 1000, exactly)
        assertEquals("18:30", ReminderManager.formatTime(18 * 60 + 30))
        assertEquals("00:05", ReminderManager.formatTime(5))
    }
}
