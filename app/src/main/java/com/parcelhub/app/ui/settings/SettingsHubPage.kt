package com.parcelhub.app.ui.settings

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.links.JumpManager
import com.parcelhub.app.reminder.ReminderManager
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sheet.InfoSheets
import com.parcelhub.app.ui.wrap

// ======================= 设置中心首页 =======================

private class HubItem(val page: SettingsPage, val iconRes: Int, val gradTop: Int, val gradBottom: Int, val value: String)

internal class SettingsHubPage(private val activity: Activity, private val pal: Palette, private val host: SettingsHost, private val nav: SettingsNavigator) {
    fun build(): View = pageRoot(activity, pal, activity.getString(R.string.settings_title), activity.getString(R.string.settings_hub_sub), onBack = { host.close() }, fill = { content ->
        val c = activity

        // 顶部快捷卡片：当前外观 + 截屏识别状态（点一下直接进对应页面）
        val modeLabel = modeLabel(c)
        val ocrOn = ThemeManager.isOcrEnabled(c)
        val quick = LinearLayout(c)
        quick.orientation = LinearLayout.HORIZONTAL
        quick.addView(quickTile(c, R.drawable.ic_row_contrast, pal.iconPurple, c.getString(R.string.setting_appearance), modeLabel) { nav.open(SettingsPage.APPEARANCE) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        quick.addView(quickTile(c, R.drawable.ic_scan, pal.iconGreen, c.getString(R.string.settings_pinned_capture), if (ocrOn) c.getString(R.string.settings_scan_value) else c.getString(R.string.settings_scan_value_off)) { nav.open(SettingsPage.CAPTURE) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.leftMargin = c.dp(10f) })
        content.addView(quick, c.matchWidth().also { it.topMargin = c.dp(6f) })

        val pending = ParcelStore.pending(c)
        val all = ParcelStore.load(c)
        val picked = all.size - pending.size
        val allEntries = JumpManager.allEntries()
        val visibleCount = allEntries.count { it !in JumpManager.hiddenEntries(c) }
        val items = listOf(
            HubItem(SettingsPage.CAPTURE, R.drawable.ic_scan, 0xff1b7a55.toInt(), 0xff3fae7f.toInt(), if (host.isCaptureServiceEnabled()) c.getString(R.string.settings_tile_status_on) else c.getString(R.string.settings_tile_status_off)),
            HubItem(SettingsPage.APPEARANCE, R.drawable.ic_row_image, 0xff5b4dc4.toInt(), 0xff8d7be8.toInt(), modeLabel + "，" + styleLabel(c)),
            HubItem(SettingsPage.REMINDER, R.drawable.ic_timer, 0xffc25a22.toInt(), 0xffe8934f.toInt(), reminderSummary(c)),
            HubItem(SettingsPage.ENTRIES, R.drawable.ic_qr, 0xff235f9e.toInt(), 0xff4a8fd0.toInt(), c.getString(R.string.settings_entries_summary, visibleCount, allEntries.size)),
            HubItem(SettingsPage.DATA, R.drawable.ic_row_box, 0xff4f5b68.toInt(), 0xff7c8a99.toInt(), c.getString(R.string.settings_data_summary, pending.size, picked)),
        )
        for (item in items) {
            val title = c.getString(pageTitle(item.page))
            val desc = c.getString(pageDesc(item.page))
            val card = LinearLayout(c)
            card.orientation = LinearLayout.VERTICAL
            card.background = Ui.ripple(c, pal.card, 20f, if (pal.dark) 0x1fffffff else 0x0d000000, 1f, pal.line)
            card.elevation = c.dp(1.5f).toFloat()
            card.clipToOutline = true
            val row = LinearLayout(c)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(c.dp(12f), c.dp(12f), c.dp(12f), c.dp(12f))
            val box = FrameLayout(c)
            box.background = SettingsUi.gradientBox(c, item.gradTop, item.gradBottom, 14f)
            box.addView(Ui.ImageView(c, item.iconRes, Color.WHITE, 24f), FrameLayout.LayoutParams(c.dp(24f), c.dp(24f), Gravity.CENTER))
            row.addView(box, LinearLayout.LayoutParams(c.dp(44f), c.dp(44f)).also { it.rightMargin = c.dp(13f) })
            val col = LinearLayout(c)
            col.orientation = LinearLayout.VERTICAL
            col.addView(tv(c, title, 16.5f, pal.textPrimary, bold = true))
            col.addView(tv(c, desc, 12f, pal.textSecondary).also { it.layoutParams = c.matchWidth().margins(c, top = 4f) })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val valueTv = tv(c, item.value, 12.5f, pal.textTertiary)
            valueTv.maxLines = 1
            row.addView(valueTv, c.wrap().also { it.leftMargin = c.dp(6f) })
            row.addView(SettingsUi.chevron(c, pal), LinearLayout.LayoutParams(c.dp(18f), c.dp(18f)).also { it.leftMargin = c.dp(2f) })
            row.isClickable = true
            row.setOnClickListener { nav.open(item.page) }
            card.addView(row, c.matchWidth())
            content.addView(card, c.matchWidth().also { it.topMargin = if (item === items.first()) c.dp(14f) else c.dp(12f) })
        }
        val foot = tv(c, c.getString(R.string.about_version), 11.5f, pal.textTertiary)
        foot.gravity = Gravity.CENTER
        foot.isClickable = true
        foot.setOnClickListener { InfoSheets.showAbout(c, pal) }
        content.addView(foot, c.matchWidth().also { it.topMargin = c.dp(20f); it.bottomMargin = c.dp(4f) })
    })

    private fun quickTile(c: Activity, iconRes: Int, iconTint: Int, title: String, value: String, onClick: () -> Unit): LinearLayout {
        val t = LinearLayout(c)
        t.orientation = LinearLayout.VERTICAL
        t.setPadding(c.dp(14f), c.dp(12f), c.dp(14f), c.dp(12f))
        t.background = Ui.ripple(c, pal.card, 20f, if (pal.dark) 0x1fffffff else 0x0d000000, 1f, pal.line)
        t.elevation = c.dp(1.5f).toFloat()
        t.clipToOutline = true
        val head = LinearLayout(c)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(SettingsUi.iconBox(c, pal, iconRes, iconTint, sizeDp = 32f), LinearLayout.LayoutParams(c.dp(36f), c.dp(36f)))
        head.addView(tv(c, title, 13f, pal.textSecondary), c.wrap().also { it.leftMargin = c.dp(8f) })
        t.addView(head, c.matchWidth())
        t.addView(tv(c, value, 16f, pal.textPrimary, bold = true), c.matchWidth().also { it.topMargin = c.dp(9f) })
        t.isClickable = true
        t.setOnClickListener { onClick() }
        return t
    }
}

private fun pageTitle(page: SettingsPage): Int = when (page) {
    SettingsPage.CAPTURE -> R.string.settings_page_capture_title
    SettingsPage.APPEARANCE -> R.string.settings_page_appearance_title
    SettingsPage.REMINDER -> R.string.settings_page_reminder_title
    SettingsPage.ENTRIES -> R.string.settings_page_entries_title
    SettingsPage.DATA -> R.string.settings_page_data_title
}

private fun pageDesc(page: SettingsPage): Int = when (page) {
    SettingsPage.CAPTURE -> R.string.settings_page_capture_sub
    SettingsPage.APPEARANCE -> R.string.settings_page_appearance_sub
    SettingsPage.REMINDER -> R.string.settings_page_reminder_sub
    SettingsPage.ENTRIES -> R.string.settings_page_entries_sub
    SettingsPage.DATA -> R.string.settings_page_data_sub
}

private fun modeLabel(c: Activity): String = when (ThemeManager.getMode(c)) {
    Prefs.MODE_DARK -> c.getString(R.string.mode_dark)
    Prefs.MODE_SYSTEM -> c.getString(R.string.mode_system)
    else -> c.getString(R.string.mode_light)
}

private fun styleLabel(c: Activity): String = when (ThemeManager.getCodeStyle(c)) {
    Prefs.STYLE_LABEL -> c.getString(R.string.style_label)
    Prefs.STYLE_SOFT -> c.getString(R.string.style_soft)
    else -> c.getString(R.string.style_plain)
}

private fun reminderSummary(c: Activity): String = when {
    !ReminderManager.isEnabled(c) -> c.getString(R.string.setting_reminder_summary_off)
    ReminderManager.getMode(c) == Prefs.REMINDER_HOLIDAY -> c.getString(R.string.setting_reminder_summary_on_holiday, ReminderManager.formatTime(ReminderManager.getTimeMinutes(c, Prefs.REMINDER_HOLIDAY)))
    else -> c.getString(R.string.setting_reminder_summary_on_normal, ReminderManager.formatTime(ReminderManager.getTimeMinutes(c, Prefs.REMINDER_NORMAL)))
}
