package com.parcelhub.app.ui.settings

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.data.StatsCalc
import com.parcelhub.app.links.JumpManager
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sheet.BottomSheet
import com.parcelhub.app.ui.sheet.InfoSheets
import com.parcelhub.app.widget.WidgetUpdater
import com.parcelhub.app.widget.WidgetViews

// ======================= 4. 入口与小组件 =======================

internal class EntriesSettingsPage(private val activity: Activity, private val pal: Palette, private val host: SettingsHost, private val nav: SettingsNavigator) {
    fun build(): View = pageRoot(activity, pal, activity.getString(R.string.settings_page_entries_title), activity.getString(R.string.settings_page_entries_sub), onBack = { if (!nav.back()) activity.finish() }) { content ->
        val c = activity
        // 取件入口 / 入口顺序
        val g1 = SettingsUi.newGroup(c, pal)
        g1.addView(SettingsUi.navRow(c, pal, R.drawable.ic_qr, pal.iconBlue, c.getString(R.string.setting_entries_row), c.getString(R.string.settings_entries_inline_desc), c.getString(R.string.setting_entries_value)) {
            InfoSheets.showEntries(c, pal) { nav.refresh() }
        }, c.matchWidth())
        g1.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g1.addView(SettingsUi.navRow(c, pal, R.drawable.ic_row_sort, pal.iconPurple, c.getString(R.string.setting_reorder), c.getString(R.string.reorder_sub), c.getString(R.string.setting_reorder_value)) {
            showReorder(c)
        }, c.matchWidth())
        content.addView(g1, c.matchWidth().also { it.topMargin = c.dp(4f) })

        // 小组件：真实预览 + 两个开关
        val g2 = SettingsUi.newGroup(c, pal)
        val wTitle = tv(c, c.getString(R.string.widget_section_title), 17f, pal.textPrimary, bold = true)
        wTitle.gravity = Gravity.CENTER
        g2.addView(wTitle, c.matchWidth().margins(c, top = 16f, start = 14f, end = 14f))
        val wSub = tv(c, c.getString(R.string.widget_section_desc), 12.5f, pal.textSecondary)
        wSub.gravity = Gravity.CENTER
        g2.addView(wSub, c.matchWidth().margins(c, top = 4f, start = 14f, end = 14f))
        val previewHolder = FrameLayout(c)
        g2.addView(previewHolder, c.matchWidth().margins(c, top = 12f, start = 14f, end = 14f))
        val hint = tv(c, c.getString(R.string.widget_preview_hint), 11.5f, pal.textTertiary)
        hint.gravity = Gravity.CENTER
        g2.addView(hint, c.matchWidth().margins(c, top = 6f, start = 14f, end = 14f, bottom = 6f))
        g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g2.addView(switchRow(c, pal, R.drawable.ic_row_box, pal.iconOrange, c.getString(R.string.setting_widget_pending), c.getString(R.string.setting_widget_pending_desc), ThemeManager.isWidgetShowPending(c)) { checked ->
            Prefs.sp(c).edit().putBoolean(Prefs.KEY_WIDGET_PENDING, checked).apply()
            WidgetUpdater.refresh(c)
            nav.refresh()
        }, c.matchWidth())
        g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g2.addView(switchRow(c, pal, R.drawable.ic_location, pal.iconBlue, c.getString(R.string.setting_widget_address), c.getString(R.string.setting_widget_address_desc), ThemeManager.isWidgetShowAddress(c)) { checked ->
            Prefs.sp(c).edit().putBoolean(Prefs.KEY_WIDGET_ADDRESS, checked).apply()
            WidgetUpdater.refresh(c)
            nav.refresh()
        }, c.matchWidth())
        content.addView(g2, c.matchWidth().also { it.topMargin = c.dp(12f) })
        rebuildPreview(c, previewHolder)
    }

    /** 首页「查询快递」6 个入口的排序（上移 / 下移 / 恢复默认）。 */
    private fun showReorder(c: Activity) {
        val sheet = BottomSheet(c, pal)
        sheet.title(c.getString(R.string.reorder_title), c.getString(R.string.reorder_sub))
        val listCol = LinearLayout(c)
        listCol.orientation = LinearLayout.VERTICAL
        sheet.content.addView(listCol, c.matchWidth().margins(c, top = 14f))
        fun rebuild() {
            listCol.removeAllViews()
            val entries = JumpManager.orderedEntries(c)
            for ((i, e) in entries.withIndex()) {
                val row = LinearLayout(c)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(c.dp(10f), c.dp(8f), c.dp(6f), c.dp(8f))
                row.background = Ui.rounded(c, pal.field, 14f)
                row.addView(Ui.ImageView(c, e.iconRes, null, 30f), LinearLayout.LayoutParams(c.dp(30f), c.dp(30f)).also { it.rightMargin = c.dp(12f) })
                val col = LinearLayout(c)
                col.orientation = LinearLayout.VERTICAL
                col.addView(tv(c, c.getString(e.titleRes), 15f, pal.textPrimary, bold = true))
                col.addView(tv(c, c.getString(if (e.ordinal < JumpManager.CODE_COUNT) R.string.entry_kind_code else R.string.entry_kind_query), 11.5f, pal.textSecondary).also { it.layoutParams = c.matchWidth().margins(c, top = 3f) })
                row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                val up = tv(c, "↑", 20f, if (i == 0) pal.textTertiary else pal.textPrimary)
                up.setPadding(c.dp(12f), c.dp(4f), c.dp(12f), c.dp(4f))
                up.isClickable = i != 0
                up.setOnClickListener {
                    val l = JumpManager.orderedEntries(c).toMutableList()
                    val t = l[i]; l[i] = l[i - 1]; l[i - 1] = t
                    JumpManager.setEntryOrder(c, l)
                    rebuild()
                }
                val down = tv(c, "↓", 20f, if (i == entries.lastIndex) pal.textTertiary else pal.textPrimary)
                down.setPadding(c.dp(12f), c.dp(4f), c.dp(12f), c.dp(4f))
                down.isClickable = i != entries.lastIndex
                down.setOnClickListener {
                    val l = JumpManager.orderedEntries(c).toMutableList()
                    val t = l[i]; l[i] = l[i + 1]; l[i + 1] = t
                    JumpManager.setEntryOrder(c, l)
                    rebuild()
                }
                row.addView(up)
                row.addView(down)
                listCol.addView(row, c.matchWidth().margins(c, top = 8f))
            }
        }
        rebuild()
        sheet.actionButton(c.getString(R.string.reset_order), primary = false) {
            JumpManager.setEntryOrder(c, JumpManager.queryEntries())
            rebuild()
        }
        sheet.actionButton(c.getString(R.string.help_close), primary = true) { sheet.dialog.dismiss() }
        sheet.show()
    }

    /** 与桌面小组件同一份 widget_layout.xml 的实时预览（深色主题下强制反色文字）。 */
    private fun rebuildPreview(c: Activity, previewHolder: FrameLayout) {
        previewHolder.removeAllViews()
        val view = android.view.LayoutInflater.from(c).inflate(R.layout.widget_layout, previewHolder, false)
        val pending = ParcelStore.pending(c).sortedByDescending { it.createdAt }
        val all = ParcelStore.load(c)
        val now = System.currentTimeMillis()
        val showPending = ThemeManager.isWidgetShowPending(c)
        val showAddress = ThemeManager.isWidgetShowAddress(c)
        view.findViewById<TextView>(R.id.widget_weather).text = "${if (WidgetViews.isDay(now)) "☀ " else "☾ "}${WidgetViews.weatherLine(c, now)}"
        view.findViewById<TextView>(R.id.widget_count).text = c.getString(R.string.widget_today, all.count { it.createdAt >= StatsCalc.dayStart(now) })
        val title = view.findViewById<TextView>(R.id.widget_title)
        val sub = view.findViewById<TextView>(R.id.widget_sub)
        val rows = listOf<View>(view.findViewById(R.id.widget_row_1), view.findViewById(R.id.widget_row_2))
        val more = view.findViewById<TextView>(R.id.widget_more)
        val codeIds = listOf(R.id.widget_code_1, R.id.widget_code_2)
        val addrIds = listOf(R.id.widget_addr_1, R.id.widget_addr_2)
        fun empty(t: String, s: String) {
            title.visibility = View.VISIBLE; sub.visibility = View.VISIBLE; title.text = t; sub.text = s
            rows.forEach { it.visibility = View.GONE }; more.visibility = View.GONE
        }
        when {
            !showPending -> empty(c.getString(R.string.widget_off_title), c.getString(R.string.widget_off_sub))
            pending.isEmpty() -> empty(c.getString(R.string.widget_empty_title), c.getString(R.string.widget_empty_sub))
            else -> {
                title.visibility = View.GONE; sub.visibility = View.GONE
                for (i in rows.indices) {
                    val p = pending.getOrNull(i)
                    if (p == null) { rows[i].visibility = View.GONE; continue }
                    rows[i].visibility = View.VISIBLE
                    val prefix = if (p.displayShort.isNotBlank()) "【${p.displayShort}】" else ""
                    view.findViewById<TextView>(codeIds[i]).text = prefix + p.code
                    val addr = view.findViewById<TextView>(addrIds[i])
                    if (showAddress && p.displayStation.isNotBlank()) {
                        addr.visibility = View.VISIBLE; addr.text = "📍 ${p.displayStation}"
                    } else addr.visibility = View.GONE
                }
                if (pending.size > 2) { more.visibility = View.VISIBLE; more.text = c.getString(R.string.widget_more, pending.size - 2) } else more.visibility = View.GONE
            }
        }
        view.findViewById<View>(R.id.widget_open).isClickable = false
        view.isClickable = false
        previewHolder.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        // 与桌面小组件的实际高度一致（布局里内容不确定，不能写死高度，否则文字换行时「打开」按钮会被裁掉）：
        // 量一次后把预览卡固定为系统小组件的最小高度，再按内容实际需要的高度取较大值
        val minH = c.dp(110f)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(c.resources.displayMetrics.widthPixels - c.dp(18f + 18f + 14f + 14f), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val lp = view.layoutParams as FrameLayout.LayoutParams
        lp.height = maxOf(minH, view.measuredHeight)
        view.layoutParams = lp
        if (pal.dark) {
            val darkText = 0xff15171a.toInt()
            val labels = intArrayOf(R.id.widget_weather, R.id.widget_count, R.id.widget_title, R.id.widget_sub, R.id.widget_code_1, R.id.widget_code_2, R.id.widget_more, R.id.widget_open)
            for (id in labels) view.findViewById<TextView>(id)?.let { it.setTextColor(darkText); it.alpha = if (id == R.id.widget_count || id == R.id.widget_sub || id == R.id.widget_more) 0.72f else 1f }
            view.findViewById<TextView>(R.id.widget_addr_1)?.setTextColor(0xcc15171a.toInt())
            view.findViewById<TextView>(R.id.widget_addr_2)?.setTextColor(0xcc15171a.toInt())
            view.findViewById<View>(R.id.widget_open)?.background = android.graphics.drawable.GradientDrawable().apply { setColor(0x33ffffff); cornerRadius = c.dp(16f).toFloat() }
        }
    }
}
