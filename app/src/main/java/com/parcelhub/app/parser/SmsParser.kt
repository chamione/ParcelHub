package com.parcelhub.app.parser

import java.util.Locale

/**
 * 取件短信解析：
 * `【小米有品】取货码 4-1-8663，您有极兔包裹已到铂金湾12栋底商，询17854321098`
 * → 取件码 4-1-8663 / 快递公司 极兔 / 驿站·店铺 小米有品 / 地址 铂金湾12栋底商 / 手机号 17854321098。
 */
object SmsParser {

    // 常见快递公司：别名 → 显示名（别名长的排在前面，优先匹配）
    private val COURIERS: List<Pair<String, String>> = listOf(
        "极兔速递" to "极兔", "极兔" to "极兔",
        "顺丰速运" to "顺丰", "顺丰" to "顺丰",
        "中通快递" to "中通", "中通" to "中通",
        "圆通速递" to "圆通", "圆通" to "圆通",
        "申通快递" to "申通", "申通" to "申通",
        "韵达快递" to "韵达", "韵达" to "韵达",
        "京东物流" to "京东", "京东快递" to "京东", "京东" to "京东",
        "邮政快递包裹" to "邮政", "中国邮政" to "邮政", "邮政" to "邮政", "EMS" to "EMS",
        "德邦快递" to "德邦", "德邦" to "德邦",
        "菜鸟速递" to "菜鸟速递", "丹鸟" to "丹鸟",
        "丰网速运" to "丰网", "丰网" to "丰网",
        "天天快递" to "天天", "百世快递" to "百世", "百世" to "百世",
        "宅急送" to "宅急送", "安能物流" to "安能", "安能" to "安能",
        "跨越速运" to "跨越", "优速快递" to "优速", "速尔快递" to "速尔",
        "全峰快递" to "全峰", "国通快递" to "国通", "中铁快运" to "中铁",
    )

    private val KEYWORD_CODE = Regex("""(?:取货码|取件码|取餐码|取件号|取货号|取餐号|提货码|餐码)\s*[:：]?\s*([A-Za-z]?\d[\d\-—–−_]{2,10}\d)""")
    // 手机号 / 座机 / 400 电话：前后不能紧挨着字母数字或连字符，避免从物流单号（如 JDVA01234567890）里截出一段
    private val PHONE = Regex("""(?<![A-Za-z0-9\-])(1[3-9]\d{9}|0\d{2,3}-?\d{7,8}|400-?\d{3}-?\d{4})(?![A-Za-z0-9\-])""")
    private val TRACKING_KW = Regex("""(?:运单号|物流单号|快递单号|快递单编号|单号)\s*[:：]?\s*([A-Za-z0-9]{8,24})""")
    private val TRACKING_TOKEN = Regex("""(?<![A-Za-z0-9])[A-Za-z]{1,4}\d{8,20}(?![A-Za-z0-9])|(?<![A-Za-z0-9])\d{12,20}(?![A-Za-z0-9])""")
    private val URL = Regex("""https?://[A-Za-z0-9\-._~:/?#\[@!$&'()*+,;=%]+|(?:(?:t\.cn|url\.cn|dwz\.cn|tb\.cn|m\.tb\.cn|u\.jd\.com|v\.douyin\.com|p\.pinduoduo\.com|s\.click\.taobao\.com)/[A-Za-z0-9]+)""")
    private val BRACKET = Regex("""【([^】]{2,16})】""")
    private val STATION_RE = Regex("""([\u4e00-\u9fa5A-Za-z0-9]{2,14}(?:驿站|代收点|服务点|快递柜|丰巢柜|快递超市|自提点|门店))""")
    private val ADDRESS_AFTER = Regex("""(?:已到|到达|已送至|已放至|已放在|放至|放到|放在|位于|地址[:：]?|送至)\s*([^，,。；;！!？?\n]{2,30})""")
    private val ADDRESS_CUT = Regex("""(?:咨询|联系|客服|电话|手机|请|凭|取件码|取货码|询|详询|致电).*$""")
    private val BRACKET_NOISE = listOf("取件", "提醒", "通知", "短信", "快递", "包裹", "验证码")

    private fun cleanCode(raw: String): String {
        var s = raw.trim().uppercase(Locale.ROOT)
        s = s.replace('—', '-').replace('–', '-').replace('−', '-').replace('_', '-')
        s = s.replace(Regex("""\s*-\s*"""), "-")
        s = s.replace(Regex("""^-+|-+$"""), "")
        return s
    }

    private fun courierOf(text: String): String? {
        for ((alias, name) in COURIERS) if (text.contains(alias)) return name
        return null
    }

    /** 从短信里找快递公司：优先「极兔包裹」这类紧邻包裹 / 快递 / 物流 / 速递的写法，其次是【极兔】或其它出现。 */
    private fun detectCompany(text: String, bracket: String): String {
        for ((alias, name) in COURIERS) {
            var from = 0
            while (true) {
                val idx = text.indexOf(alias, from)
                if (idx < 0) break
                val after = text.substring(idx + alias.length).take(4)
                if (after.startsWith("包裹") || after.startsWith("快递") || after.startsWith("速递") || after.startsWith("物流") ||
                    alias.endsWith("快递") || alias.endsWith("速递") || alias.endsWith("物流") || alias.endsWith("速运")) {
                    return name
                }
                from = idx + alias.length
            }
        }
        if (bracket.isNotEmpty()) courierOf(bracket)?.let { return it }
        return courierOf(text) ?: ""
    }

    private val DASH_SPACES = Regex("""(\d)\s*[-—–−_－]\s*(?=\d)""")

    fun parse(raw: String?): SmsInfo {
        val original = raw?.trim().orEmpty()
        if (original.isEmpty()) return SmsInfo()
        // 「4 - 1 - 8663」「4—1—8663」这类带空格或长横线的取件码先统一成 4-1-8663
        val text = DASH_SPACES.replace(original, "$1-")

        // 短链接 / 手机号先找出来，后面用来排除误判
        val url = URL.find(text)?.value?.trimEnd('。', '，', ',', '.', '；', ';') ?: ""
        val phone = PHONE.find(text)?.value ?: ""

        // 取件码：先找「取货码 / 取件码 / 取餐码」等关键词后面的码，找不到再用通用解析器兜底
        var code = ""
        KEYWORD_CODE.find(text)?.let { code = cleanCode(it.groupValues[1]) }
        val generic = CaptureParser.parse(text)
        if (code.isEmpty()) {
            code = generic.firstOrNull { it.code != phone && it.code.length >= 3 }?.code ?: ""
        }

        // 驿站 / 店铺：优先【】里的名字（排除「取件提醒」之类的标题），其次「XX驿站 / 代收点」
        val bracket = BRACKET.find(text)?.groupValues?.get(1)?.trim().orEmpty()
            .takeIf { it.length in 2..16 && BRACKET_NOISE.none { w -> it.contains(w) } }
            ?: ""
        var station = bracket
        if (station.isEmpty()) station = STATION_RE.find(text)?.groupValues?.get(1).orEmpty()

        val company = detectCompany(text, station)

        // 地址：「已到 / 到达 / 送至 / 地址：」后面到标点或「询 / 联系 / 客服」之前
        var address = ""
        ADDRESS_AFTER.find(text)?.let { m ->
            val a = ADDRESS_CUT.replace(m.groupValues[1], "").trim().trim('，', ',', '。', '.', '；', ';', ' ')
            if (a.length in 2..30) address = a
        }
        if (address.isEmpty()) {
            val parts = generic.firstOrNull()?.station?.split("·")?.map { it.trim() } ?: emptyList()
            if (parts.size >= 2) address = parts[1]
        }
        if (station.isEmpty()) {
            val s = generic.firstOrNull()?.shortName.orEmpty()
            // 排除「取件 / 取餐 / 待取 / 已取 / xx待取」这类界面标签被当成驿站名
            val noise = listOf("取件", "取餐", "待取", "已取", "寄件")
            station = if (s.isBlank() || noise.any { s.contains(it) }) "" else s
        }

        // 物流单号：关键词后面的编号，其次字母 + 长数字的编号
        var tracking = TRACKING_KW.find(text)?.groupValues?.get(1).orEmpty()
        if (tracking.isEmpty()) {
            tracking = TRACKING_TOKEN.findAll(text).map { it.value }
                .firstOrNull { it != phone && it != code.replace("-", "") && !url.contains(it) }
                ?: ""
        }

        return SmsInfo(code = code, company = company, station = station, address = address, tracking = tracking, phone = phone, url = url, source = Platforms.detect(text))
    }

    /**
     * 来源平台：优先看原文识别的结果；原文没有识别出平台时（例如用户只填了字段），再看快递公司 / 驿站店铺，
     * 例如快递公司「京东」→ 京东商城、店铺「小米有品」→ 小米有品。
     */
    fun detectSource(rawText: String, company: String, station: String): String {
        val fromText = Platforms.detect(rawText)
        if (fromText.isNotEmpty()) return fromText
        val fromCompany = Platforms.detect(company)
        if (fromCompany.isNotEmpty()) return fromCompany
        return Platforms.detect(station)
    }

    /**
     * 把 SMS 字段映射成 Parcel 的两个字段：
     * 快递公司作为卡片标题（品牌），地址拼在其后「公司 · 地址」；驿站 / 店铺作为左侧简称（只有和公司不同时才覆盖）。
     */
    fun composeStation(info: SmsInfo): Pair<String, String> {
        val company = info.company.trim()
        val station = info.station.trim()
        val address = info.address.trim()
        val brand = when {
            company.isNotEmpty() -> company
            station.isNotEmpty() -> station
            else -> "取件"
        }
        val (full, short) = CaptureParser.composeStation(brand, address)
        val shortName = if (station.isNotEmpty() && station != brand) station else short
        return full to shortName
    }
}
