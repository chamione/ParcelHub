package com.parcelhub.app.ui.sheet

import android.app.Activity
import android.content.Context
import com.parcelhub.app.R
import com.parcelhub.app.links.JumpManager
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sectionHeader
import com.parcelhub.app.ui.settings.toast

object InfoSheets {
    private fun toast(ctx: Context, text: CharSequence) = SheetKit.toast(ctx, text)

    fun showEntries(activity: Activity, pal: Palette, onEntriesChanged: (() -> Unit)? = null) {
        val sheet = BottomSheet(activity, pal)
        sheet.title(activity.getString(R.string.entries_title), activity.getString(R.string.entries_subtitle))
        val hidden = JumpManager.hiddenEntries(activity)
        fun addGroup(title: String, entries: List<JumpManager.Entry>, topDp: Float = 10f) {
            sheet.content.addView(sectionHeader(activity, pal, title), activity.matchWidth().margins(activity, top = topDp, start = 4f, bottom = 2f))
            for (entry in entries) {
                val isHidden = entry in hidden
                val row = sheet.row(
                    activity.getString(entry.titleRes),
                    activity.getString(entry.subtitleRes),
                    entry.iconRes,
                    null,
                    right = if (isHidden) activity.getString(R.string.entry_hidden) else null,
                    labelColor = if (isHidden) pal.textTertiary else null,
                    chevron = true,
                    onClick = { sheet.dialog.dismiss(); JumpManager.jump(activity, entry) },
                )
                if (isHidden) row.alpha = 0.6f
                row.setOnLongClickListener {
                    JumpManager.setEntryHidden(activity, entry, !isHidden)
                    sheet.dialog.dismiss()
                    onEntriesChanged?.invoke()
                    toast(activity, activity.getString(if (isHidden) R.string.entry_shown_toast else R.string.entry_hidden_toast, activity.getString(entry.titleRes)))
                    true
                }
            }
        }
        addGroup(activity.getString(R.string.home_section_code), JumpManager.codeEntries())
        addGroup(activity.getString(R.string.home_section_query), JumpManager.orderedEntries(activity))
        sheet.paragraph(activity.getString(R.string.entries_hint), pal.textTertiary, 12f, top = 10f)
        sheet.show()
    }

    // ---------- 帮助 / 教程 / 关于 ----------

    fun showTutorial(activity: Activity, pal: Palette) {
        val sheet = BottomSheet(activity, pal)
        sheet.title(activity.getString(R.string.tutorial_title))
        sheet.paragraph(activity.getString(R.string.tutorial_body), pal.textSecondary, 14.5f, top = 12f)
        sheet.actionButton(activity.getString(R.string.tutorial_ok), primary = true) { sheet.dialog.dismiss() }
        sheet.show()
    }

    fun showHelp(activity: Activity, pal: Palette, onTutorial: () -> Unit) {
        val sheet = BottomSheet(activity, pal)
        sheet.title(activity.getString(R.string.help_title), activity.getString(R.string.help_sub))
        sheet.paragraph(activity.getString(R.string.help_body), pal.textPrimary, 14.5f, top = 10f)
        sheet.actionButton(activity.getString(R.string.setting_ocr_view), primary = false) { sheet.dialog.dismiss(); onTutorial() }
        sheet.actionButton(activity.getString(R.string.help_close), primary = true) { sheet.dialog.dismiss() }
        sheet.show()
    }

    /** 控制中心「截屏识别」磁贴的使用方法（不保存图片到相册的说明）。 */
    fun showCaptureHelp(activity: Activity, pal: Palette) {
        val sheet = BottomSheet(activity, pal)
        sheet.title(activity.getString(R.string.setting_capture_howto), activity.getString(R.string.tile_capture_sub_ready))
        sheet.paragraph(activity.getString(R.string.capture_howto_body), pal.textSecondary, 14f, top = 12f)
        sheet.actionButton(activity.getString(R.string.help_close), primary = true) { sheet.dialog.dismiss() }
        sheet.show()
    }

    fun showAbout(activity: Activity, pal: Palette) {
        val sheet = BottomSheet(activity, pal)
        sheet.title(activity.getString(R.string.about_title))
        sheet.paragraph(activity.getString(R.string.about_version), pal.textPrimary, 15f, top = 8f).bold()
        sheet.paragraph(activity.getString(R.string.about_line1), pal.textSecondary, 14f, top = 8f)
        sheet.paragraph(activity.getString(R.string.about_ocr_note), pal.textSecondary, 14f, top = 8f)
        sheet.paragraph(activity.getString(R.string.about_line2), pal.textSecondary, 14f, top = 8f)
        sheet.paragraph(activity.getString(R.string.about_thanks), pal.textTertiary, 13f, top = 12f)
        sheet.actionButton(activity.getString(R.string.help_close), primary = true) { sheet.dialog.dismiss() }
        sheet.show()
    }
}
