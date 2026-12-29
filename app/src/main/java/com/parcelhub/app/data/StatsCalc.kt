package com.parcelhub.app.data

import com.parcelhub.app.parser.CaptureParser
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 统计计算：与界面无关的纯函数。 */
object StatsCalc {

    data class Summary(
        val picked: Int,
        val pending: Int,
        val pickedByDay: List<Pair<String, Int>>, // yyyy-MM-dd -> count，按日期升序
        val byType: Map<CaptureParser.Type, Int>,
        val busiestDay: String?,
        val busiestCount: Int,
        val averagePerDay: Double,
        val pickedTotal: Int = picked + pending, // 全部已取件数（不受时间范围影响）
    )

    private const val DAY = 24L * 60 * 60 * 1000

    fun dayKey(timeMillis: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(timeMillis))

    fun dayStart(timeMillis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = timeMillis
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /**
     * 汇总：[days] > 0 时只统计最近 [days] 天（含今天）内的已取记录，[days] <= 0 表示全部。
     * 待取数量始终是当前全部待取件（与时间范围无关）。
     */
    fun summarize(parcels: List<Parcel>, now: Long, days: Int): Summary {
        val today = dayStart(now)
        val from = if (days > 0) today - (days - 1) * DAY else Long.MIN_VALUE
        val picked = parcels.filter { it.taken && (days <= 0 || it.takenAt >= from) }
        val pending = parcels.count { !it.taken }
        val byDay = sortedMapOf<String, Int>()
        for (p in picked) {
            val key = dayKey(if (p.takenAt > 0) p.takenAt else p.createdAt)
            byDay[key] = (byDay[key] ?: 0) + 1
        }
        val byType = LinkedHashMap<CaptureParser.Type, Int>()
        for (t in CaptureParser.Type.values()) {
            val n = picked.count { it.type == t }
            if (n > 0) byType[t] = n
        }
        val busiest = byDay.maxByOrNull { it.value }
        val effectiveDays = if (days > 0) days else {
            if (picked.isEmpty()) 0 else {
                val earliest = picked.minOf { if (it.takenAt > 0) it.takenAt else it.createdAt }
                (((today - dayStart(earliest)) / DAY) + 1).toInt().coerceAtLeast(1)
            }
        }
        val avg = if (effectiveDays > 0) picked.size.toDouble() / effectiveDays else 0.0
        return Summary(
            picked = picked.size,
            pending = pending,
            pickedByDay = byDay.map { it.key to it.value },
            byType = byType,
            busiestDay = busiest?.key,
            busiestCount = busiest?.value ?: 0,
            averagePerDay = avg,
            pickedTotal = parcels.count { it.taken },
        )
    }

    /** 按快递公司 / 店铺（品牌）统计记录数，数量多的在前。 */
    fun brandCounts(parcels: List<Parcel>): List<Pair<String, Int>> {
        val m = LinkedHashMap<String, Int>()
        for (p in parcels) {
            val b = p.brand.ifBlank { p.typeLabel }
            m[b] = (m[b] ?: 0) + 1
        }
        return m.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key to it.value }
    }

    /** 热力图数据：cells[列][行]，行 0 = 周一 … 6 = 周日；count 为 -1 表示未来日期（不画）。 */
    data class HeatmapData(
        val weeks: Int,
        val cells: List<List<Int>>,
        val monthLabels: List<String?>,
    )

    /**
     * 最近 [weeks] 周（含本周）每天「已取」的件数，用于统计页的热力图。
     * 日期按 [Parcel.takenAt]（没有时用 createdAt）归到当天。
     */
    fun heatmap(parcels: List<Parcel>, now: Long, weeks: Int): HeatmapData {
        val w = weeks.coerceIn(1, 53)
        val today = dayStart(now)
        val cal = Calendar.getInstance()
        cal.timeInMillis = today
        // Calendar.DAY_OF_WEEK：周日 = 1 … 周六 = 7 → 周一 = 0 … 周日 = 6
        val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val thisMonday = today - dow * DAY
        val startMonday = thisMonday - (w - 1) * 7 * DAY
        val counts = HashMap<Long, Int>()
        for (p in parcels) {
            if (!p.taken) continue
            val t = if (p.takenAt > 0) p.takenAt else p.createdAt
            val d = dayStart(t)
            counts[d] = (counts[d] ?: 0) + 1
        }
        val cells = ArrayList<List<Int>>(w)
        val labels = ArrayList<String?>(w)
        val c2 = Calendar.getInstance()
        var lastMonth = -1
        for (col in 0 until w) {
            val colDays = ArrayList<Int>(7)
            for (row in 0 until 7) {
                val day = startMonday + (col * 7 + row) * DAY
                colDays.add(if (day > today) -1 else counts[day] ?: 0)
            }
            cells.add(colDays)
            val monday = startMonday + col * 7 * DAY
            c2.timeInMillis = monday
            val month = c2.get(Calendar.MONTH)
            if (month != lastMonth) {
                labels.add("${month + 1}月")
                lastMonth = month
            } else labels.add(null)
        }
        return HeatmapData(w, cells, labels)
    }
}
