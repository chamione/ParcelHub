package com.parcelhub.app.parser

/**
 * 从一条取件短信 / 页面文字里识别出的完整取件信息（「文字识别」页使用）。
 * 纯 Kotlin、无 Android 依赖，便于单元测试。
 */
data class SmsInfo(
    val code: String = "",
    val company: String = "",
    val station: String = "",
    val address: String = "",
    val tracking: String = "",
    val phone: String = "",
    val url: String = "",
    val source: String = "",
) {
    val hasCode: Boolean get() = code.isNotBlank()
}
