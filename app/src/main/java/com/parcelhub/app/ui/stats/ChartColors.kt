package com.parcelhub.app.ui.stats

/**
 * 统计与来源筛选共用的品牌配色：购物平台用固定色，其余快递公司 / 品牌按名字稳定散列到
 * 一组低饱和颜色（墨蓝 / 陶土橙 / 松绿 / 葡萄紫 / 玫红 / 青 / 赭金 / 石板蓝 / 砖红 / 苔绿 / 蓝紫 / 石墨灰）。
 */
object ChartColors {

    /** 低饱和品牌色板（12 色，与纸张底色协调）。 */
    val brandPalette = intArrayOf(
        0xff1f4e79.toInt(), // 墨蓝
        0xffb8561f.toInt(), // 陶土橙
        0xff15694b.toInt(), // 松绿
        0xff8a4fa8.toInt(), // 葡萄紫
        0xffc2477a.toInt(), // 玫红
        0xff2a8a99.toInt(), // 青
        0xffd39a1e.toInt(), // 赭金
        0xff4d6a8a.toInt(), // 石板蓝
        0xffa3472f.toInt(), // 砖红
        0xff3d7a5c.toInt(), // 苔绿
        0xff6b5fa8.toInt(), // 蓝紫
        0xff7a8087.toInt(), // 石墨灰
    )

    /** 圆环图里超过 8 段合并后的「其他」颜色（米灰）。 */
    val ringOther = 0xffb8b2a6.toInt()

    /** 圆环图前 8 段的颜色（按数量从多到少依次分配）。 */
    fun ringColors(): IntArray = brandPalette.copyOfRange(0, 8)

    /** 平台 / 品牌对应的固定颜色（圆环图与筛选胶囊共用）。 */
    fun of(name: String): Int {
        val fixed = when (name) {
            "京东商城" -> 0xffe5484d.toInt()
            "天猫" -> 0xff5b5be0.toInt()
            "淘宝" -> 0xfff97316.toInt()
            "拼多多" -> 0xffe02e24.toInt()
            "抖音" -> 0xff111827.toInt()
            "快手" -> 0xffff5000.toInt()
            "得物" -> 0xff14b8a6.toInt()
            "唯品会" -> 0xffec4899.toInt()
            "小米有品" -> 0xffff6900.toInt()
            "美团" -> 0xffffc300.toInt()
            "饿了么" -> 0xff36a3ff.toInt()
            else -> null
        }
        if (fixed != null) return fixed
        if (name == "取餐") return 0xfff59e0b.toInt()
        // 尽量避开与上面品牌固定色太接近的重复：按名字稳定散列
        var h = 7
        for (c in name) h = h * 31 + c.code
        return brandPalette[Math.floorMod(h, brandPalette.size)]
    }
}
