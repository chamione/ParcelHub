package com.parcelhub.app.ui.settings

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.reminder.ReminderManager
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.wrap

// ======================= 3. 取件提醒 =======================

internal class ReminderSettingsPage(private val activity: Activity, private val pal: Palette, private val host: SettingsHost, private val nav: SettingsNavigator) {
    fun build(): View = pageRoot(activity, pal, activity.getString(R.string.settings_page_reminder_title), activity.getString(R.string.settings_page_reminder_sub), onBack = { if (!nav.back()) activity.finish() }) { content ->
        val c = activity
        val g1 = SettingsUi.newGroup(c, pal)
        g1.addView(switchRow(c, pal, R.drawable.ic_timer, pal.iconOrange, c.getString(R.string.setting_reminder_enabled), c.getString(R.string.setting_reminder_enabled_desc), ReminderManager.isEnabled(c)) { checked ->
            ReminderManager.setEnabled(c, checked)
            val time = ReminderManager.formatTime(ReminderManager.getTimeMinutes(c))
            toast(c, c.getString(if (checked) R.string.reminder_on_toast else R.string.reminder_off_toast, time))
            if (checked) host.requestNotificationPermission()
            nav.refresh()
        }, c.matchWidth())
        g1.addView(SettingsUi.divider(c, pal), c.matchWidth())

        // 提醒模式：平时 / 休假
        g1.addView(segRow(c, pal, R.drawable.ic_row_contrast, pal.iconBlue, c.getString(R.string.setting_reminder_mode),
            listOf(c.getString(R.string.reminder_mode_normal), c.getString(R.string.reminder_mode_holiday)), ReminderManager.getMode(c)) { idx ->
            ReminderManager.setMode(c, if (idx == Prefs.REMINDER_HOLIDAY) Prefs.REMINDER_HOLIDAY else Prefs.REMINDER_NORMAL)
            val time = ReminderManager.formatTime(ReminderManager.getTimeMinutes(c))
            if (ReminderManager.isEnabled(c)) toast(c, c.getString(R.string.reminder_on_toast, time))
            nav.refresh()
        }, c.matchWidth())
        content.addView(g1, c.matchWidth().also { it.topMargin = c.dp(4f) })

        // 平时 / 休假各自的提醒时间
        val g2 = SettingsUi.newGroup(c, pal)
        for ((i, mode) in listOf(Prefs.REMINDER_NORMAL, Prefs.REMINDER_HOLIDAY).withIndex()) {
            if (i > 0) g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
            val holiday = mode == Prefs.REMINDER_HOLIDAY
            val row = SettingsUi.rowBase(c, pal, R.drawable.ic_row_contrast, if (holiday) pal.iconPurple else pal.iconBlueLight, 12f)
            val col = LinearLayout(c)
            col.orientation = LinearLayout.VERTICAL
            col.addView(tv(c, c.getString(if (holiday) R.string.setting_reminder_holiday_time else R.string.setting_reminder_normal_time), 16f, pal.textPrimary))
            val active = ReminderManager.getMode(c) == mode
            val tag = c.getString(if (holiday) R.string.reminder_mode_holiday else R.string.reminder_mode_normal) + c.getString(R.string.setting_reminder_mode_tag) + (if (active) c.getString(R.string.setting_reminder_current_tag) else "")
            col.addView(tv(c, tag, 11.5f, if (active) pal.accent else pal.textTertiary).also { it.layoutParams = c.matchWidth().margins(c, top = 3f) })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(tv(c, ReminderManager.formatTime(ReminderManager.getTimeMinutes(c, mode)), 15f, pal.textSecondary, bold = true), c.wrap())
            row.addView(SettingsUi.chevron(c, pal), LinearLayout.LayoutParams(c.dp(18f), c.dp(18f)).also { it.leftMargin = c.dp(4f) })
            row.isClickable = true
            row.background = Ui.ripple(c, pal.card, 0f, if (pal.dark) 0x1fffffff else 0x0d000000)
            row.setOnClickListener { pickTime(c, mode, nav) }
            g2.addView(row, c.matchWidth())
        }
        content.addView(g2, c.matchWidth().also { it.topMargin = c.dp(12f) })

        // 当前提醒状态
        val enabled = ReminderManager.isEnabled(c)
        val mode = ReminderManager.getMode(c)
        val time = ReminderManager.formatTime(ReminderManager.getTimeMinutes(c, mode))
        val statusCard = LinearLayout(c)
        statusCard.orientation = LinearLayout.VERTICAL
        statusCard.setPadding(c.dp(16f), c.dp(14f), c.dp(16f), c.dp(14f))
        statusCard.background = Ui.rounded(c, if (enabled) pal.mossBg else pal.card, 20f, 1f, if (enabled) Ui.mix(pal.mossBg, pal.moss, 0.4f) else pal.line)
        val statusText = when {
            !enabled -> c.getString(R.string.reminder_off)
            mode == Prefs.REMINDER_HOLIDAY -> c.getString(R.string.reminder_active_holiday, time)
            else -> c.getString(R.string.reminder_active_normal, time)
        }
        statusCard.addView(tv(c, (if (enabled) "● " else "○ ") + statusText, 14.5f, if (enabled) pal.textPrimary else pal.textSecondary, bold = enabled))
        val desc = tv(c, c.getString(R.string.setting_reminder_section_desc), 12.5f, pal.textSecondary)
        desc.setLineSpacing(0f, 1.25f)
        statusCard.addView(desc, c.matchWidth().also { it.topMargin = c.dp(8f) })
        content.addView(statusCard, c.matchWidth().also { it.topMargin = c.dp(12f) })
    }

    private fun pickTime(c: Activity, mode: Int, nav: SettingsNavigator) {
        val cur = ReminderManager.getTimeMinutes(c, mode)
        val dlg = android.app.TimePickerDialog(c, { _, hour, minute ->
            ReminderManager.setTimeMinutes(c, mode, hour * 60 + minute)
            toast(c, c.getString(R.string.reminder_time_set, ReminderManager.formatTime(hour * 60 + minute)))
            nav.refresh()
        }, cur / 60, cur % 60, true)
        dlg.show()
    }
}
