package com.parcelhub.app.parser

import java.util.Locale

/** 购物 / 外卖平台识别：用于列表的来源筛选与文字识别时自动归类。 */
object Platforms {
    /** 固定顺序（筛选栏里优先按这个顺序显示）。 */
    val ORDER = listOf("淘宝", "天猫", "京东商城", "拼多多", "抖音", "快手", "得物", "唯品会", "小米有品", "美团", "饿了么")
    const val OTHER = "其他"

    private val KEYS: List<Pair<String, List<String>>> = listOf(
        "京东商城" to listOf("京东", "京东商城", "京东快递", "JINGDONG"),
        "天猫" to listOf("天猫", "天猫超市", "猫超"),
        "淘宝" to listOf("淘宝", "淘特", "淘宝买菜"),
        "拼多多" to listOf("拼多多", "多多买菜", "多多驿站"),
        "抖音" to listOf("抖音", "抖店", "抖音商城"),
        "快手" to listOf("快手", "快手小店"),
        "得物" to listOf("得物"),
        "唯品会" to listOf("唯品会"),
        "小米有品" to listOf("小米有品"),
        "美团" to listOf("美团", "美团优选", "美团买菜", "小象超市"),
        "饿了么" to listOf("饿了么"),
    )

    /** 从文字里找平台名，找不到返回空字符串。 */
    fun detect(text: String?): String {
        val t = text?.uppercase(Locale.ROOT) ?: return ""
        if (t.isBlank()) return ""
        for ((name, keys) in KEYS) {
            if (keys.any { key -> if (key.all { it.code < 128 }) t.contains(key.uppercase(Locale.ROOT)) else t.contains(key) }) return name
        }
        return ""
    }
}
