package com.parcelhub.app.data

import android.content.Context
import android.content.SharedPreferences

/** 本地偏好的文件与键名。所有数据都只存在这一个 SharedPreferences 文件里。 */
object Prefs {
    const val FILE = "parcelhub_prefs"

    const val KEY_MODE = "appearance_mode"        // 0 浅色 / 1 深色 / 2 跟随系统
    const val KEY_ICON_STYLE = "icon_style"
    const val KEY_OCR_ENABLED = "screenshot_ocr_enabled"
    const val KEY_CODE_STYLE = "code_style"        // 0 默认 / 1 自定义名称 / 2 柔和
    const val KEY_CUSTOM_LABEL = "custom_label"
    const val KEY_WIDGET_PENDING = "widget_show_pending"
    const val KEY_WIDGET_ADDRESS = "widget_show_address"
    const val KEY_PARCELS = "parcels_v1"
    const val KEY_HIDDEN_ENTRIES = "hidden_entries"
    const val KEY_ENTRY_ORDER = "entry_order"
    const val KEY_HOME_ENTRIES = "home_entries_enabled"
    // 取件卡片显示哪些信息（位掩码，默认全部显示；取件码永远显示）
    const val KEY_CARD_INFO = "card_info_mask"
    // 未取件定时提醒
    const val KEY_REMINDER_ENABLED = "reminder_enabled"
    const val KEY_REMINDER_MODE = "reminder_mode"             // 0 平时 / 1 休假
    const val KEY_REMINDER_NORMAL_MIN = "reminder_normal_min"   // 平时提醒时间（当天第几分钟）
    const val KEY_REMINDER_HOLIDAY_MIN = "reminder_holiday_min" // 休假提醒时间

    const val REMINDER_NORMAL = 0
    const val REMINDER_HOLIDAY = 1
    const val REMINDER_DEFAULT_NORMAL_MIN = 18 * 60
    const val REMINDER_DEFAULT_HOLIDAY_MIN = 10 * 60

    const val MODE_LIGHT = 0
    const val MODE_DARK = 1
    const val MODE_SYSTEM = 2

    const val STYLE_PLAIN = 0
    const val STYLE_LABEL = 1
    const val STYLE_SOFT = 2

    // CardInfo 位：地址 / 快递公司 / 驿站 / 快递柜·货架
    const val INFO_ADDRESS = 1
    const val INFO_COMPANY = 2
    const val INFO_STATION = 4
    const val INFO_LOCKER = 8
    const val INFO_ALL = INFO_ADDRESS or INFO_COMPANY or INFO_STATION or INFO_LOCKER

    fun sp(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
