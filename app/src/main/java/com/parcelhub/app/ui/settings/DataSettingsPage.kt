package com.parcelhub.app.ui.settings

import android.app.Activity
import android.view.View
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sheet.BottomSheet
import com.parcelhub.app.ui.sheet.InfoSheets
import com.parcelhub.app.ui.sheet.SheetKit
import com.parcelhub.app.widget.WidgetUpdater

// ======================= 5. 数据与关于 =======================

internal class DataSettingsPage(private val activity: Activity, private val pal: Palette, private val host: SettingsHost, private val nav: SettingsNavigator) {
    fun build(): View = pageRoot(activity, pal, activity.getString(R.string.settings_page_data_title), activity.getString(R.string.settings_page_data_sub), onBack = { if (!nav.back()) activity.finish() }) { content ->
        val c = activity
        // 本机数据
        val g1 = SettingsUi.newGroup(c, pal)
        val all = ParcelStore.load(c)
        val pending = all.count { !it.taken }
        val s = tv(c, if (all.isEmpty()) c.getString(R.string.data_summary_empty) else c.getString(R.string.settings_data_summary, pending, all.size - pending), 15f, pal.textPrimary, bold = true)
        s.setPadding(c.dp(16f), c.dp(16f), c.dp(16f), c.dp(14f))
        g1.addView(s, c.matchWidth())
        g1.addView(SettingsUi.divider(c, pal, 16f), c.matchWidth())
        g1.addView(SettingsUi.navRow(c, pal, R.drawable.ic_row_box, pal.iconOrange, c.getString(R.string.action_refresh_widget), c.getString(R.string.setting_refresh_widget_desc), null) {
            WidgetUpdater.refresh(c)
            toast(c, c.getString(R.string.toast_widget_refreshed))
        }, c.matchWidth())
        g1.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g1.addView(SettingsUi.navRow(c, pal, R.drawable.ic_row_box, pal.textSecondary, c.getString(R.string.setting_clear_picked), c.getString(R.string.confirm_clear_picked_msg), null) {
            SheetKit.confirm(c, pal, c.getString(R.string.action_clear_picked), c.getString(R.string.confirm_clear_picked_msg), c.getString(R.string.confirm_ok), pal.danger) {
                ParcelStore.clearPicked(c)
                WidgetUpdater.refresh(c)
                host.onDataCleared()
                nav.refresh()
            }
        }, c.matchWidth())
        g1.addView(SettingsUi.divider(c, pal), c.matchWidth())
        val clearAll = SettingsUi.navRow(c, pal, R.drawable.ic_row_box, pal.danger, c.getString(R.string.setting_clear_all), c.getString(R.string.confirm_clear_msg), null, titleColor = pal.danger) {
            SheetKit.confirm(c, pal, c.getString(R.string.confirm_clear_title), c.getString(R.string.confirm_clear_msg), c.getString(R.string.confirm_ok), pal.danger) {
                ParcelStore.clearAll(c)
                WidgetUpdater.refresh(c)
                host.onDataCleared()
                nav.refresh()
            }
        }
        g1.addView(clearAll, c.matchWidth())
        content.addView(g1, c.matchWidth().also { it.topMargin = c.dp(4f) })

        // 帮助、隐私与关于
        val g2 = SettingsUi.newGroup(c, pal)
        g2.addView(SettingsUi.navRow(c, pal, R.drawable.ic_help, pal.accent, c.getString(R.string.help_title), c.getString(R.string.help_sub), null) {
            InfoSheets.showHelp(c, pal) { InfoSheets.showTutorial(c, pal) }
        }, c.matchWidth())
        g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g2.addView(SettingsUi.navRow(c, pal, R.drawable.ic_scan, pal.iconGreen, c.getString(R.string.tutorial_title), c.getString(R.string.tutorial_sub), null) {
            InfoSheets.showTutorial(c, pal)
        }, c.matchWidth())
        g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g2.addView(SettingsUi.navRow(c, pal, R.drawable.ic_info, pal.accent, c.getString(R.string.settings_privacy_row), c.getString(R.string.settings_privacy_sub), null) {
            showPrivacy(c)
        }, c.matchWidth())
        g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g2.addView(SettingsUi.navRow(c, pal, R.drawable.ic_gift, pal.iconPink, c.getString(R.string.about_title), c.getString(R.string.about_version), null) {
            InfoSheets.showAbout(c, pal)
        }, c.matchWidth())
        content.addView(g2, c.matchWidth().also { it.topMargin = c.dp(12f) })
    }

    private fun showPrivacy(c: Activity) {
        val sheet = BottomSheet(c, pal)
        sheet.title(c.getString(R.string.settings_privacy_row), c.getString(R.string.settings_privacy_sub))
        sheet.paragraph(c.getString(R.string.about_line1), pal.textSecondary, 14f, top = 10f)
        sheet.paragraph(c.getString(R.string.about_ocr_note), pal.textSecondary, 14f, top = 8f)
        sheet.paragraph(c.getString(R.string.about_line2), pal.textSecondary, 14f, top = 8f)
        sheet.paragraph(c.getString(R.string.about_thanks), pal.textTertiary, 13f, top = 10f)
        sheet.actionButton(c.getString(R.string.help_close), primary = true) { sheet.dialog.dismiss() }
        sheet.show()
    }
}
