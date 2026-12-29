package com.parcelhub.app.data

import com.parcelhub.app.parser.CaptureParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsCalcTest {

    @Test fun statsSummarizeCountsPickedInRange() {
        val day = 24L * 60 * 60 * 1000
        val now = StatsCalc.dayStart(1_800_000_000_000L) + 12 * 60 * 60 * 1000
        val parcels = listOf(
            Parcel(1, "a", "a", "1-1-1111", CaptureParser.Type.PICKUP, true, now - day, now - day),
            Parcel(2, "a", "a", "1-1-2222", CaptureParser.Type.PICKUP, true, now - day, now - day),
            Parcel(3, "b", "b", "8392", CaptureParser.Type.FOOD, true, now - 20 * day, now - 20 * day),
            Parcel(4, "c", "c", "1-1-3333", CaptureParser.Type.PICKUP, false, now, 0L),
        )
        val week = StatsCalc.summarize(parcels, now, 7)
        assertEquals(2, week.picked)
        assertEquals(1, week.pending)
        assertEquals(2.0 / 7.0, week.averagePerDay, 0.001)
        assertEquals(2, week.busiestCount)
        assertEquals(mapOf(CaptureParser.Type.PICKUP to 2), week.byType)

        val all = StatsCalc.summarize(parcels, now, 0)
        assertEquals(3, all.picked)
        assertEquals(3, all.pickedByDay.sumOf { it.second })
        assertEquals(mapOf(CaptureParser.Type.PICKUP to 2, CaptureParser.Type.FOOD to 1), all.byType)
    }

    @Test fun brandCountsSortedByCountThenName() {
        val parcels = listOf(
            Parcel(1, "极兔 · 东门", "极兔", "1-1-1111", CaptureParser.Type.PICKUP, false, 0L, 0L),
            Parcel(2, "申通快递 · 西门", "申通", "1-1-2222", CaptureParser.Type.PICKUP, true, 0L, 0L),
            Parcel(3, "极兔 · 东门", "极兔", "1-1-3333", CaptureParser.Type.PICKUP, true, 0L, 0L),
            Parcel(4, "瑞幸", "瑞幸", "8392", CaptureParser.Type.FOOD, true, 0L, 0L),
        )
        val counts = StatsCalc.brandCounts(parcels)
        assertEquals(listOf("极兔" to 2, "瑞幸" to 1, "申通快递" to 1), counts)
        assertEquals(4, counts.sumOf { it.second })
    }

    @Test fun heatmapCountsTakenByDayWithFutureMasked() {
        val day = 24L * 60 * 60 * 1000
        val now = StatsCalc.dayStart(1_800_000_000_000L) + 12 * 60 * 60 * 1000
        val today = StatsCalc.dayStart(now)
        val parcels = listOf(
            Parcel(1, "a", "a", "1-1-1111", CaptureParser.Type.PICKUP, true, now - 2 * day, today),
            Parcel(2, "a", "a", "1-1-2222", CaptureParser.Type.PICKUP, true, now - 2 * day, today),
            Parcel(3, "a", "a", "1-1-3333", CaptureParser.Type.PICKUP, true, now - 10 * day, now - 10 * day),
            Parcel(4, "a", "a", "1-1-4444", CaptureParser.Type.PICKUP, false, today, 0L), // 待取不计入
            Parcel(5, "a", "a", "1-1-5555", CaptureParser.Type.PICKUP, true, now, now - 24 * day),
        )
        val data = StatsCalc.heatmap(parcels, now, 12)
        assertEquals(12, data.weeks)
        assertEquals(12, data.cells.size)
        assertEquals(12, data.monthLabels.size)
        assertEquals(7, data.cells[0].size)
        // 本周列：今天之前 0，今天 2，未来 -1
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = today }
        val todayRow = (cal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
        val thisWeek = data.cells[11]
        assertEquals(2, thisWeek[todayRow])
        for (r in todayRow + 1 until 7) assertEquals(-1, thisWeek[r])
        // 合计等于窗口内的已取件数（3 件：今天 2 件 + 10 天前 1 件；5 的 takenAt 在 1 天前也在窗口内 → 4 件）
        val total = data.cells.sumOf { col -> col.filter { it > 0 }.sum() }
        assertEquals(4, total)
        // 12 周约跨 3 个月：每个新月份的第一列有标签，其余为 null
        assertTrue(data.monthLabels.count { it != null } in 3..4)
        assertTrue(data.monthLabels[0] != null)
    }
}
