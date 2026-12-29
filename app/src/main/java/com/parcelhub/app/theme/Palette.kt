package com.parcelhub.app.theme

import android.content.Context
import android.util.TypedValue
import com.parcelhub.app.R

/**
 * 当前模式解析后的调色板，来源是 attrs.xml 中 ThemeOverlay.ParcelHub.Light / Dark 里的自定义属性。
 * 所有界面（代码构建或 XML）都从这里取色，切换外观时只需重建页面。
 */
data class Palette(
    val dark: Boolean,
    val page: Int,
    val sheet: Int,
    val card: Int,
    val field: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textTertiary: Int,
    val divider: Int,
    val accent: Int,
    val segTrack: Int,
    val segAccent: Int,
    val segAccentText: Int,
    val navBg: Int,
    val navActive: Int,
    val navInactive: Int,
    val tagBg: Int,
    val tagText: Int,
    val code: Int,
    val link: Int,
    val switchOn: Int,
    val switchOff: Int,
    val switchThumb: Int,
    val iconBlue: Int,
    val iconOrange: Int,
    val iconPurple: Int,
    val iconGreen: Int,
    val iconPink: Int,
    val iconBlueLight: Int,
    val cork: Int,
    val corkBg: Int,
    val moss: Int,
    val mossBg: Int,
    val danger: Int,
    val dangerBg: Int,
    val paperLabel: Int,
    val line: Int,
    /** 滑动删除动作层：危险红实心底（上面的图标 / 文字用 Ui.onColor 取米白）。 */
    val dangerSolid: Int,
) {
    companion object {
        fun of(context: Context): Palette {
            val theme = context.theme
            fun c(attr: Int): Int {
                val tv = TypedValue()
                theme.resolveAttribute(attr, tv, true)
                return tv.data
            }
            return Palette(
                dark = ThemeManager.isDark(context),
                page = c(R.attr.cPage),
                sheet = c(R.attr.cSheet),
                card = c(R.attr.cCard),
                field = c(R.attr.cField),
                textPrimary = c(R.attr.cTextPrimary),
                textSecondary = c(R.attr.cTextSecondary),
                textTertiary = c(R.attr.cTextTertiary),
                divider = c(R.attr.cDivider),
                accent = c(R.attr.cAccent),
                segTrack = c(R.attr.cSegTrack),
                segAccent = c(R.attr.cSegAccent),
                segAccentText = c(R.attr.cSegAccentText),
                navBg = c(R.attr.cNavBg),
                navActive = c(R.attr.cNavActive),
                navInactive = c(R.attr.cNavInactive),
                tagBg = c(R.attr.cTagBg),
                tagText = c(R.attr.cTagText),
                code = c(R.attr.cCode),
                link = c(R.attr.cLink),
                switchOn = c(R.attr.cSwitchOn),
                switchOff = c(R.attr.cSwitchOff),
                switchThumb = c(R.attr.cSwitchThumb),
                iconBlue = c(R.attr.cIconBlue),
                iconOrange = c(R.attr.cIconOrange),
                iconPurple = c(R.attr.cIconPurple),
                iconGreen = c(R.attr.cIconGreen),
                iconPink = c(R.attr.cIconPink),
                iconBlueLight = c(R.attr.cIconBlueLight),
                cork = c(R.attr.cCork),
                corkBg = c(R.attr.cCorkBg),
                moss = c(R.attr.cMoss),
                mossBg = c(R.attr.cMossBg),
                danger = c(R.attr.cDanger),
                dangerBg = c(R.attr.cDangerBg),
                paperLabel = c(R.attr.cPaperLabel),
                line = c(R.attr.cLine),
                dangerSolid = c(R.attr.cDangerSolid),
            )
        }
    }
}
