package com.parcelhub.app.ui.stats

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.data.StatsCalc
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.component.Segmented
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.emptyState
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.sheet.SheetKit
import com.parcelhub.app.ui.wrap

/**
 * 统计页（「统计」标签）的全部内容构建：总览圆环 + 三联面单数字卡 + 汇总 + 热力图 + 每日柱状图 + 按类型。
 * 由 MainActivity 在切换到统计标签时调用；只读本机记录，全部在本机计算。
 */
object StatsView {

    /** 统计页的固定标题栏与它相对状态栏的额外上边距。 */
    class Header(val view: LinearLayout, val extraTop: Int)

    fun render(activity: Activity, pal: Palette, content: LinearLayout, statsRange: Int, onRangeSelected: (Int) -> Unit, onOpenSettings: () -> Unit): Header = with(activity) {
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(dp(22f), 0, dp(8f), 0)
        val title = Ui.tv(this, getString(R.string.stats_title), 30f, pal.textPrimary, bold = true)
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        // 设置入口：只在这里放一个齿轮图标，点开进入独立的设置页面
        val settingsBtn = Ui.iconButton(this, pal, R.drawable.ic_settings, 25f, pal.textPrimary) { onOpenSettings() }
        settingsBtn.contentDescription = getString(R.string.settings_title)
        header.addView(settingsBtn, LinearLayout.LayoutParams(dp(44f), dp(44f)).also { it.rightMargin = dp(6f) })

        val sub = Ui.tv(this, getString(R.string.stats_subtitle), 13f, pal.textSecondary)
        content.addView(sub, matchWidth().also { it.topMargin = dp(4f); it.leftMargin = dp(22f); it.rightMargin = dp(22f) })

        val seg = Segmented(this, listOf(getString(R.string.stats_range_week), getString(R.string.stats_range_month), getString(R.string.stats_range_all)), pal)
        seg.select(statsRange)
        seg.onSelected = { onRangeSelected(it) }
        val segRow = LinearLayout(this)
        segRow.addView(seg, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        content.addView(segRow, matchWidth().also { it.topMargin = dp(16f); it.leftMargin = dp(22f); it.rightMargin = dp(22f) })

        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        content.addView(panel, matchWidth().also { it.topMargin = dp(14f); it.leftMargin = dp(22f); it.rightMargin = dp(22f) })
        val all = ParcelStore.load(this)
        val days = when (statsRange) { 0 -> 7; 1 -> 30; else -> 0 }
        val summary = StatsCalc.summarize(all, System.currentTimeMillis(), days)
        val highlight = kotlin.math.max(summary.picked, summary.pending).coerceAtLeast(1)

        // ---- 总览：圆形图（按快递公司 / 品牌分段）----
        val overviewCard = LinearLayout(this)
        overviewCard.orientation = LinearLayout.VERTICAL
        overviewCard.setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
        overviewCard.background = Ui.rounded(this, pal.card, 20f, 1f, pal.line)
        overviewCard.elevation = dp(1.5f).toFloat()
        overviewCard.addView(Ui.tv(this, getString(R.string.stats_overview), 16f, pal.textPrimary, bold = true))
        overviewCard.addView(Ui.tv(this, getString(R.string.stats_overview_sub), 12.5f, pal.textSecondary).also { it.layoutParams = matchWidth().margins(this, top = 4f) })
        // 品牌 → 颜色：按数量从多到少依次分配一组区分度高的颜色，超过 8 段的合并为「其他」（灰色）
        val brandList = if (all.isEmpty()) emptyList() else StatsCalc.brandCounts(all)
        val ringPalette = ChartColors.ringColors()
        val ringOther = ChartColors.ringOther
        fun brandColor(name: String): Int {
            val idx = brandList.indexOfFirst { it.first == name }
            return if (idx in ringPalette.indices) ringPalette[idx] else ringOther
        }
        val ringSegs = ArrayList<RingChartView.Seg>()
        var otherCount = 0
        for ((i, e) in brandList.withIndex()) {
            if (i < 8) ringSegs.add(RingChartView.Seg(e.second, brandColor(e.first))) else otherCount += e.second
        }
        if (otherCount > 0) ringSegs.add(RingChartView.Seg(otherCount, ringOther))
        if (all.isEmpty()) {
            overviewCard.addView(emptyState(this, pal, getString(R.string.stats_overview_empty), getString(R.string.stats_unknown)), matchWidth().also { it.topMargin = dp(10f) })
        } else {
            val ringBox = FrameLayout(this)
            val ring = RingChartView(this)
            ring.setSegments(ringSegs, pal.field)
            ringBox.addView(ring, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            // 中心：总件数 + 说明 + 完成率胶囊（重要数字放在最上面）
            val center = LinearLayout(this)
            center.orientation = LinearLayout.VERTICAL
            center.gravity = Gravity.CENTER_HORIZONTAL
            val rate = summary.pickedTotal * 100 / all.size
            center.addView(Ui.tv(this, all.size.toString(), 36f, pal.textPrimary, bold = true))
            center.addView(Ui.tv(this, getString(R.string.stats_total_count), 12f, pal.textSecondary).also { it.layoutParams = wrap().margins(this, top = 2f) })
            // 完成率胶囊：带左上箭头的圆角文字（用 compound drawable，避免嵌套横向布局在 wrap_content 下被压缩）
            val pill = Ui.tv(this, getString(R.string.stats_overview_rate) + " " + "$rate%", 12.5f, pal.moss, bold = true)
            pill.gravity = Gravity.CENTER
            pill.setCompoundDrawablesWithIntrinsicBounds(Ui.tinted(this, R.drawable.ic_arrow_up_right, pal.moss), null, null, null)
            pill.compoundDrawablePadding = dp(3f)
            pill.setPadding(dp(10f), dp(5f), dp(11f), dp(5f))
            pill.background = Ui.rounded(this, pal.mossBg, 14f)
            center.addView(pill, wrap().margins(this, top = 8f))
            ringBox.addView(center, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            overviewCard.addView(ringBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(210f)).also { it.topMargin = dp(12f) })
            // 图例列表（颜色点 + 名称 + 数量 + 进度条）
            if (otherCount > 0) {
                val row = legendRow(this, pal, getString(R.string.stats_other), otherCount, otherCount, ringOther, all.size)
                overviewCard.addView(row, matchWidth().also { it.topMargin = dp(12f) })
            }
            val maxCount = brandList.firstOrNull()?.second ?: 1
            for ((i, entry) in brandList.withIndex()) {
                val row = legendRow(this, pal, entry.first, entry.second, maxCount, brandColor(entry.first), all.size)
                overviewCard.addView(row, matchWidth().also { it.topMargin = if (i == 0 && otherCount == 0) dp(12f) else dp(10f) })
            }
        }
        panel.addView(overviewCard, matchWidth())

        // ---- 数字卡：一张「三联面单」（已取 / 待取 / 全部），用细线分隔成三格 ----
        val cardsRow = LinearLayout(this)
        cardsRow.orientation = LinearLayout.HORIZONTAL
        cardsRow.background = Ui.rounded(this, pal.card, 20f, 1f, pal.line)
        cardsRow.elevation = dp(1.5f).toFloat()
        val dividers = ArrayList<View>()
        val cardDefs = listOf(
            Triple(getString(R.string.stat_picked), summary.picked, pal.moss),
            Triple(getString(R.string.stat_pending), summary.pending, pal.cork),
            Triple(getString(R.string.stat_total), summary.picked + summary.pending, pal.textPrimary),
        )
        for ((i, def) in cardDefs.withIndex()) {
            val c = LinearLayout(this)
            c.orientation = LinearLayout.VERTICAL
            c.setPadding(dp(14f), dp(14f), dp(12f), dp(14f))
            c.addView(Ui.tv(this, def.first, 13f, pal.textSecondary))
            c.addView(Ui.tv(this, def.second.toString(), 30f, def.third, bold = true), wrap().also { it.topMargin = dp(6f) })
            cardsRow.addView(c, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (i < cardDefs.size - 1) {
                val divider = View(this)
                divider.setBackgroundColor(pal.line)
                cardsRow.addView(divider, LinearLayout.LayoutParams(dp(1f), dp(40f)))
                dividers.add(divider)
            }
        }
        // 竖分隔线高度跟随卡片实际高度（上下各留 12dp），不用 MATCH_PARENT，避免在 wrap_content 的横排里被拉成整屏高
        cardsRow.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val h = (v.height - dp(24f)).coerceAtLeast(dp(1f))
            for (d in dividers) {
                val lp = d.layoutParams as LinearLayout.LayoutParams
                if (lp.height != h) { lp.height = h; d.layoutParams = lp }
            }
        }
        panel.addView(cardsRow, matchWidth().also { it.topMargin = dp(12f) })

        // 汇总卡
        val summaryCard = LinearLayout(this)
        summaryCard.orientation = LinearLayout.VERTICAL
        summaryCard.setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
        summaryCard.background = Ui.rounded(this, pal.card, 20f, 1f, pal.line)
        summaryCard.elevation = dp(1.5f).toFloat()
        summaryCard.addView(Ui.tv(this, getString(R.string.stats_taken, summary.picked), 16f, pal.textPrimary, bold = true))
        summaryCard.addView(Ui.tv(this, getString(R.string.stats_pending_left, summary.pending), 13.5f, pal.textSecondary).also { it.layoutParams = matchWidth().margins(this, top = 6f) })
        val avgLine = Ui.tv(this, getString(R.string.stats_avg, summary.averagePerDay) + "，" + getString(R.string.stats_busiest) + "：" + (summary.busiestDay?.let { getString(R.string.stats_busiest_value, it, summary.busiestCount) } ?: getString(R.string.stats_none)), 12.5f, pal.textTertiary)
        summaryCard.addView(avgLine, matchWidth().margins(this, top = 10f))
        panel.addView(summaryCard, matchWidth().also { it.topMargin = dp(12f) })

        // 取件热力图（最近 12 周）
        val heatCard = LinearLayout(this)
        heatCard.orientation = LinearLayout.VERTICAL
        heatCard.setPadding(dp(18f), dp(16f), dp(18f), dp(14f))
        heatCard.background = Ui.rounded(this, pal.card, 20f, 1f, pal.line)
        heatCard.elevation = dp(1.5f).toFloat()
        heatCard.addView(Ui.tv(this, getString(R.string.stats_heatmap_title), 16f, pal.textPrimary, bold = true))
        heatCard.addView(Ui.tv(this, getString(R.string.stats_heatmap_sub), 12.5f, pal.textSecondary).also { it.layoutParams = matchWidth().margins(this, top = 4f) })
        val heat = HeatmapView(this, pal)
        heat.setData(StatsCalc.heatmap(all, System.currentTimeMillis(), 12))
        heatCard.addView(heat, matchWidth().also { it.topMargin = dp(12f) })
        panel.addView(heatCard, matchWidth().also { it.topMargin = dp(12f) })

        if (summary.picked == 0) {
            val none = emptyState(this, pal, getString(R.string.stats_empty), getString(R.string.stats_unknown))
            panel.addView(none, matchWidth().also { it.topMargin = dp(12f) })
            val emptyPrivacy = Ui.tv(this, getString(R.string.stats_privacy), 12f, pal.textTertiary)
            emptyPrivacy.gravity = Gravity.CENTER
            panel.addView(emptyPrivacy, matchWidth().also { it.topMargin = dp(14f) })
            return@with Header(header, 14)
        }

        // 每日已取柱状图
        val chartCard = LinearLayout(this)
        chartCard.orientation = LinearLayout.VERTICAL
        chartCard.setPadding(dp(18f), dp(16f), dp(18f), dp(14f))
        chartCard.background = Ui.rounded(this, pal.card, 20f, 1f, pal.line)
        chartCard.elevation = dp(1.5f).toFloat()
        chartCard.addView(Ui.tv(this, getString(R.string.stats_by_day), 16f, pal.textPrimary, bold = true))
        val chart = DailyBarChart(this, pal)
        chart.setData(summary.pickedByDay, if (days > 0) days else 0)
        chartCard.addView(chart, matchWidth().also { it.height = dp(170f); it.topMargin = dp(14f) })
        panel.addView(chartCard, matchWidth().also { it.topMargin = dp(12f) })

        // 按类型
        val typeCard = LinearLayout(this)
        typeCard.orientation = LinearLayout.VERTICAL
        typeCard.setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
        typeCard.background = Ui.rounded(this, pal.card, 20f, 1f, pal.line)
        typeCard.elevation = dp(1.5f).toFloat()
        typeCard.addView(Ui.tv(this, getString(R.string.stats_by_type), 16f, pal.textPrimary, bold = true))
        val typeColors = mapOf(
            CaptureParser.Type.PICKUP to pal.moss,
            CaptureParser.Type.FOOD to pal.cork,
        )
        for ((type, count) in summary.byType) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            val dot = View(this)
            dot.background = Ui.oval(this, typeColors[type] ?: pal.textPrimary)
            row.addView(dot, LinearLayout.LayoutParams(dp(10f), dp(10f)))
            val name = Ui.tv(this, SheetKit.typeLabel(type), 14.5f, pal.textPrimary)
            row.addView(name, LinearLayout.LayoutParams(dp(56f), ViewGroup.LayoutParams.WRAP_CONTENT).also { it.leftMargin = dp(10f) })
            val track = FrameLayout(this)
            track.background = Ui.rounded(this, pal.field, 4f)
            val fill = View(this)
            fill.background = Ui.rounded(this, typeColors[type] ?: pal.textPrimary, 4f)
            track.addView(fill, FrameLayout.LayoutParams(dp(8f), dp(8f)))
            val frac = count.toFloat() / summary.picked
            track.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> (fill.layoutParams as FrameLayout.LayoutParams).apply { width = (v.width * frac).toInt().coerceAtLeast(dp(8f)) }.also { fill.layoutParams = it } }
            row.addView(track, LinearLayout.LayoutParams(0, dp(8f), 1f).also { it.leftMargin = dp(8f); it.rightMargin = dp(10f) })
            val n = Ui.tv(this, "$count", 14f, pal.textPrimary, bold = true)
            n.width = dp(28f)
            n.gravity = Gravity.END
            row.addView(n)
            typeCard.addView(row, matchWidth().also { it.topMargin = dp(12f) })
        }
        panel.addView(typeCard, matchWidth().also { it.topMargin = dp(12f) })

        val privacy = Ui.tv(this, getString(R.string.stats_privacy), 12f, pal.textTertiary)
        privacy.gravity = Gravity.CENTER
        panel.addView(privacy, matchWidth().also { it.topMargin = dp(14f) })
        Header(header, 14)
    }

    /** 总览图例的一行：颜色点 + 名称 + 进度条 + 「N 件，P%」。 */
    private fun legendRow(ctx: Context, pal: Palette, name: String, count: Int, maxCount: Int, color: Int, total: Int): LinearLayout {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val dot = View(ctx)
        dot.background = Ui.oval(ctx, color)
        row.addView(dot, LinearLayout.LayoutParams(ctx.dp(10f), ctx.dp(10f)))
        val nameView = Ui.tv(ctx, name, 14f, pal.textPrimary)
        nameView.maxLines = 1
        nameView.ellipsize = android.text.TextUtils.TruncateAt.END
        row.addView(nameView, LinearLayout.LayoutParams(ctx.dp(78f), ViewGroup.LayoutParams.WRAP_CONTENT).also { it.leftMargin = ctx.dp(9f) })
        val track = FrameLayout(ctx)
        track.background = Ui.rounded(ctx, pal.field, 4f)
        val fill = View(ctx)
        fill.background = Ui.rounded(ctx, color, 4f)
        track.addView(fill, FrameLayout.LayoutParams(ctx.dp(8f), ctx.dp(8f)))
        val frac = count.toFloat() / maxCount.coerceAtLeast(1)
        track.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> (fill.layoutParams as FrameLayout.LayoutParams).apply { width = (v.width * frac).toInt().coerceAtLeast(ctx.dp(8f)) }.also { fill.layoutParams = it } }
        row.addView(track, LinearLayout.LayoutParams(0, ctx.dp(8f), 1f).also { it.leftMargin = ctx.dp(4f); it.rightMargin = ctx.dp(10f) })
        val pct = count * 100 / total.coerceAtLeast(1)
        val n = Ui.tv(ctx, "$count 件，$pct%", 13f, pal.textSecondary, bold = true)
        n.gravity = Gravity.END
        row.addView(n, ctx.wrap())
        return row
    }
}
