package com.parcelhub.app.ui.settings

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.parcelhub.app.R
import com.parcelhub.app.data.Parcel
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.component.ToggleView
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.home.ParcelCard
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.sheet.BottomSheet
import com.parcelhub.app.ui.sheet.SheetKit
import com.parcelhub.app.ui.wrap

// ======================= 2. 外观与卡片 =======================

internal class AppearanceSettingsPage(private val activity: Activity, private val pal: Palette, private val host: SettingsHost, private val nav: SettingsNavigator) {
    fun build(): View = pageRoot(activity, pal, activity.getString(R.string.settings_page_appearance_title), activity.getString(R.string.settings_page_appearance_sub), onBack = { if (!nav.back()) activity.finish() }) { content ->
        val c = activity

        // 外观：浅色 / 深色 / 跟随系统
        val g1 = SettingsUi.newGroup(c, pal)
        g1.addView(segRow(c, pal, R.drawable.ic_row_contrast, pal.iconPurple, c.getString(R.string.setting_appearance),
            listOf(c.getString(R.string.mode_light), c.getString(R.string.mode_dark), c.getString(R.string.mode_system)), ThemeManager.getMode(c)) { idx ->
            ThemeManager.setMode(c, idx)
            host.onAppearanceChanged()
            nav.rebuildForTheme()
        }, c.matchWidth())
        content.addView(g1, c.matchWidth().also { it.topMargin = c.dp(4f) })

        // 取件码展示风格
        val g2 = SettingsUi.newGroup(c, pal)
        val styleHead = LinearLayout(c)
        styleHead.orientation = LinearLayout.HORIZONTAL
        styleHead.gravity = Gravity.CENTER_VERTICAL
        styleHead.setPadding(c.dp(14f), c.dp(14f), c.dp(16f), c.dp(2f))
        styleHead.addView(SettingsUi.iconBox(c, pal, R.drawable.ic_row_image, pal.iconPink), LinearLayout.LayoutParams(c.dp(42f), c.dp(42f)).also { it.rightMargin = c.dp(13f) })
        styleHead.addView(tv(c, c.getString(R.string.setting_code_style), 16f, pal.textPrimary))
        g2.addView(styleHead, c.matchWidth())
        val tiles = LinearLayout(c)
        tiles.orientation = LinearLayout.HORIZONTAL
        tiles.setPadding(c.dp(12f), c.dp(8f), c.dp(12f), c.dp(14f))
        val currentStyle = ThemeManager.getCodeStyle(c)
        val labels = listOf(c.getString(R.string.style_plain), c.getString(R.string.style_label), c.getString(R.string.style_soft))
        val accents = listOf(pal.moss, pal.cork, pal.iconPurple)
        for (i in labels.indices) {
            val selected = i == currentStyle
            val tile = LinearLayout(c)
            tile.orientation = LinearLayout.VERTICAL
            tile.gravity = Gravity.CENTER_HORIZONTAL
            tile.setPadding(c.dp(7f), c.dp(7f), c.dp(7f), c.dp(10f))
            tile.background = if (selected) Ui.rounded(c, pal.card, 16f, 2f, pal.textPrimary) else Ui.rounded(c, pal.card, 16f, 1f, pal.line)
            tile.isClickable = true
            val preview = FrameLayout(c)
            preview.background = Ui.rounded(c, if (pal.dark) pal.field else Ui.mix(pal.card, accents[i], 0.22f), 10f)
            preview.clipToOutline = true
            val center = LinearLayout(c)
            center.orientation = LinearLayout.VERTICAL
            center.gravity = Gravity.CENTER
            when (i) {
                Prefs.STYLE_PLAIN -> center.addView(tv(c, "31-7-5190", 16f, pal.textPrimary, bold = true).also { it.maxLines = 1 })
                Prefs.STYLE_LABEL -> {
                    val lab = tv(c, ThemeManager.getCustomLabel(c).ifBlank { c.getString(R.string.style_label_sample) }, 9.5f, pal.textSecondary, bold = true)
                    lab.maxLines = 1
                    center.addView(lab)
                    center.addView(tv(c, "31-7-5190", 15f, pal.textPrimary, bold = true).also { it.maxLines = 1 })
                }
                else -> {
                    val emoji = tv(c, "🍜", 26f, pal.textPrimary)
                    emoji.includeFontPadding = false
                    center.addView(emoji)
                    center.addView(tv(c, c.getString(R.string.tag_food), 10f, pal.iconOrange, bold = true).also { it.layoutParams = c.wrap().margins(c, top = 2f) })
                }
            }
            preview.addView(center, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            tile.addView(preview, c.matchWidth().also { it.height = c.dp(74f) })
            val labelRow = LinearLayout(c)
            labelRow.orientation = LinearLayout.HORIZONTAL
            labelRow.gravity = Gravity.CENTER
            labelRow.addView(tv(c, labels[i], 13.5f, if (selected) pal.textPrimary else pal.textSecondary, bold = selected))
            tile.addView(labelRow, c.matchWidth().also { it.topMargin = c.dp(8f) })
            tile.setOnClickListener {
                ThemeManager.setCodeStyle(c, i)
                if (i == Prefs.STYLE_LABEL) editLabel(c) else {
                    host.onAppearanceChanged()
                    nav.rebuildForTheme()
                }
            }
            tiles.addView(tile, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { if (i > 0) it.leftMargin = c.dp(8f) })
        }
        g2.addView(tiles, c.matchWidth())
        content.addView(g2, c.matchWidth().also { it.topMargin = c.dp(12f) })

        // 效果预览：ParcelHub 自己的卡片（不用参考截图的样式），随下面开关实时变化
        val holder = FrameLayout(c)
        var infoMask = ThemeManager.getCardInfo(c)
        val toggles = LinkedHashMap<Int, ToggleView>()
        fun rebuildCardPreview() {
            holder.removeAllViews()
            val sample = Parcel(0, "申通快递 · 集贤路144", "申通快递", "31-7-5190", CaptureParser.Type.PICKUP, false, System.currentTimeMillis(), 0L, "2号柜")
            val card = ParcelCard(c)
            card.isClickable = false
            card.bind(sample, pal, ThemeManager.getCodeStyle(c), ThemeManager.getCustomLabel(c), infoMask)
            card.check.bind(false, pal.accent)
            holder.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).also { it.bottomMargin = c.dp(6f) })
        }
        // 卡片右侧内容：取件地址 / 快递公司 / 快递柜·货架 三项可各自开关（左侧驿站简称列已去掉，「显示驿站」不再单独提供）
        val visibleMask = Prefs.INFO_ADDRESS or Prefs.INFO_COMPANY or Prefs.INFO_LOCKER
        fun syncToggles() {
            for ((key, t) in toggles) {
                if (key == 0) t.bind((infoMask and visibleMask) == visibleMask, pal) else t.bind(infoMask and key != 0, pal)
            }
        }
        fun setInfoMask(mask: Int) {
            infoMask = mask and visibleMask
            ThemeManager.setCardInfo(c, infoMask)
            syncToggles()
            rebuildCardPreview()
        }
        fun infoRow(key: Int, labelRes: Int, iconRes: Int, tint: Int): LinearLayout {
            val row = SettingsUi.rowBase(c, pal, iconRes, tint, paddingV = 10f)
            row.addView(tv(c, c.getString(labelRes), 16f, pal.textPrimary), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val toggle = ToggleView(c)
            toggle.bind(false, pal)
            toggle.onToggle = { on ->
                if (key == 0) setInfoMask(if (on) visibleMask else 0) else setInfoMask(if (on) infoMask or key else infoMask and key.inv())
            }
            row.addView(toggle, LinearLayout.LayoutParams(c.dp(52f), c.dp(32f)).also { it.leftMargin = c.dp(10f) })
            row.setOnClickListener { toggle.onToggle?.invoke(!toggle.checked) }
            toggles[key] = toggle
            return row
        }
        val gPrev = SettingsUi.newGroup(c, pal)
        gPrev.clipToOutline = false
        val pTitle = tv(c, c.getString(R.string.card_info_preview_title), 15f, pal.textPrimary, bold = true)
        pTitle.setPadding(c.dp(16f), c.dp(14f), c.dp(16f), c.dp(8f))
        gPrev.addView(pTitle, c.matchWidth())
        gPrev.addView(holder, c.matchWidth().margins(c, start = 12f, end = 12f, bottom = 12f))
        content.addView(gPrev, c.matchWidth().also { it.topMargin = c.dp(14f) })
        val pHint = tv(c, c.getString(R.string.card_info_sample_hint), 11.5f, pal.textTertiary)
        pHint.gravity = Gravity.CENTER
        content.addView(pHint, c.matchWidth().also { it.topMargin = c.dp(6f) })

        val showTitle = tv(c, c.getString(R.string.card_info_show_title), 13f, pal.textSecondary, bold = true)
        content.addView(showTitle, c.matchWidth().also { it.topMargin = c.dp(16f); it.leftMargin = c.dp(6f) })

        val gInfo = SettingsUi.newGroup(c, pal)
        gInfo.addView(infoRow(0, R.string.card_info_full, R.drawable.ic_clipboard, pal.iconBlue), c.matchWidth())
        gInfo.addView(SettingsUi.divider(c, pal), c.matchWidth())
        gInfo.addView(infoRow(Prefs.INFO_ADDRESS, R.string.card_info_address, R.drawable.ic_location, pal.iconBlueLight), c.matchWidth())
        gInfo.addView(SettingsUi.divider(c, pal), c.matchWidth())
        gInfo.addView(infoRow(Prefs.INFO_COMPANY, R.string.card_info_company, R.drawable.ic_truck, pal.iconPurple), c.matchWidth())
        gInfo.addView(SettingsUi.divider(c, pal), c.matchWidth())
        gInfo.addView(infoRow(Prefs.INFO_LOCKER, R.string.card_info_locker, R.drawable.ic_row_grid, pal.iconGreen), c.matchWidth())
        content.addView(gInfo, c.matchWidth().also { it.topMargin = c.dp(8f) })
        syncToggles()
        rebuildCardPreview()
        val note = tv(c, c.getString(R.string.card_info_note), 12.5f, pal.textSecondary)
        note.setLineSpacing(0f, 1.25f)
        content.addView(note, c.matchWidth().also { it.topMargin = c.dp(10f); it.leftMargin = c.dp(4f); it.rightMargin = c.dp(4f) })
    }

    private fun editLabel(c: Activity) {
        val sheet = BottomSheet(c, pal)
        sheet.title(c.getString(R.string.style_label), c.getString(R.string.style_label_desc))
        val f = SheetKit.field(c, pal, c.getString(R.string.label_hint), ThemeManager.getCustomLabel(c))
        sheet.content.addView(f, c.matchWidth().margins(c, top = 14f))
        sheet.twoButtons(c.getString(R.string.btn_cancel), c.getString(R.string.btn_save), pal.navActive) {
            ThemeManager.setCustomLabel(c, f.text.toString().trim())
            host.onAppearanceChanged()
            nav.refresh()
        }
        sheet.showKeyboardOnOpen = true
        sheet.show()
    }
}
