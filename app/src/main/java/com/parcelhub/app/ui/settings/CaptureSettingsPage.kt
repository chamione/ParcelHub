package com.parcelhub.app.ui.settings

import android.app.Activity
import android.view.View
import com.parcelhub.app.R
import com.parcelhub.app.capture.ScreenshotWatcher
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sheet.InfoSheets

// ======================= 1. 识别与录入 =======================

internal class CaptureSettingsPage(private val activity: Activity, private val pal: Palette, private val host: SettingsHost, private val nav: SettingsNavigator) {
    fun build(): View = pageRoot(activity, pal, activity.getString(R.string.settings_page_capture_title), activity.getString(R.string.settings_page_capture_sub), onBack = { if (!nav.back()) activity.finish() }) { content ->
        val c = activity
        // 截屏识别（打开 App 自动读取最近截图）
        val g1 = SettingsUi.newGroup(c, pal)
        val ocrOn = ThemeManager.isOcrEnabled(c)
        g1.addView(switchRow(c, pal, R.drawable.ic_scan, pal.iconGreen, c.getString(R.string.setting_ocr_screenshot_auto), c.getString(R.string.setting_ocr_screenshot_auto_desc), ocrOn) { checked ->
            ThemeManager.setOcrEnabled(c, checked)
            if (checked && !ScreenshotWatcher.hasPermission(c)) c.requestPermissions(arrayOf(ScreenshotWatcher.readPermission()), SettingsActivity.REQ_OCR_PERMISSION)
            nav.refresh()
        }, c.matchWidth())
        g1.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g1.addView(SettingsUi.navRow(c, pal, R.drawable.ic_help, pal.accent, c.getString(R.string.setting_ocr_view), c.getString(R.string.tutorial_title), null) {
            InfoSheets.showTutorial(c, pal)
        }, c.matchWidth())
        content.addView(g1, c.matchWidth().also { it.topMargin = c.dp(4f) })

        // 控制中心截屏识别磁贴（不在相册保存图片）
        val tileOn = host.isCaptureServiceEnabled()
        val g2 = SettingsUi.newGroup(c, pal)
        g2.addView(switchRow(c, pal, R.drawable.ic_tile_capture, pal.iconBlue, c.getString(R.string.setting_tile_enable), c.getString(R.string.setting_tile_enable_desc), tileOn) {
            // 服务是否启用只能由系统无障碍设置决定：开 / 关都跳到那里，回来后本页重建显示真实状态
            host.openAccessibilitySettings()
        }, c.matchWidth())
        g2.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g2.addView(SettingsUi.navRow(c, pal, R.drawable.ic_info, pal.accent, c.getString(R.string.setting_capture_howto), c.getString(R.string.tile_capture_sub_ready), null) {
            InfoSheets.showCaptureHelp(c, pal)
        }, c.matchWidth())
        content.addView(g2, c.matchWidth().also { it.topMargin = c.dp(12f) })
        val note = tv(c, c.getString(R.string.settings_ocr_inline_desc), 12.5f, pal.textSecondary)
        note.setLineSpacing(0f, 1.3f)
        content.addView(note, c.matchWidth().also { it.topMargin = c.dp(12f); it.leftMargin = c.dp(4f); it.rightMargin = c.dp(4f) })

        // 文字识别（与剪贴板分开的第二种 OCR 录入）与扫一扫
        val g3 = SettingsUi.newGroup(c, pal)
        g3.addView(SettingsUi.navRow(c, pal, R.drawable.ic_sms_message, pal.iconPurple, c.getString(R.string.setting_text_recognize), c.getString(R.string.setting_text_recognize_desc), c.getString(R.string.setting_text_recognize_value)) {
            // 关闭设置页后由主界面打开文字识别页（它需要叠在主界面上，添加完直接刷新列表）
            host.close(openTextRecognize = true)
        }, c.matchWidth())
        g3.addView(SettingsUi.divider(c, pal), c.matchWidth())
        g3.addView(SettingsUi.navRow(c, pal, R.drawable.ic_qr, pal.iconOrange, c.getString(R.string.setting_scan), c.getString(R.string.setting_scan_desc), c.getString(R.string.setting_scan_value)) {
            host.startScan()
        }, c.matchWidth())
        content.addView(g3, c.matchWidth().also { it.topMargin = c.dp(12f) })
    }
}
