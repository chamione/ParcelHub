package com.parcelhub.app.ui.settings

/** 设置中心的分组页面（每个分组是一个独立的二级页面，点击进入）。 */
enum class SettingsPage(val key: String) {
    CAPTURE("capture"),
    APPEARANCE("appearance"),
    REMINDER("reminder"),
    ENTRIES("entries"),
    DATA("data");

    companion object {
        /** 解析 Intent / 深链里的页面 key；无法识别时返回 null（显示设置中心首页）。 */
        fun fromKey(key: String?): SettingsPage? = values().firstOrNull { it.key == key }
    }
}
