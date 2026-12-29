package com.parcelhub.app.parser

import java.util.Locale

/**
 * 取件码解析：纯 Kotlin、无 Android 依赖，便于单元测试。
 *
 * 输入是多行文本（OCR 结果、剪贴板文字或扫码内容），输出候选取件码。
 * 规则来自对常见取件短信 / 驿站页面 / 取餐码的观察：
 * - 取件码常见形态：31-7-5190、39-5-0509、12-3-4567、5-2-0771、1-1-1234；
 * - 带关键词的取件码：取件码 3-2-1024、取件号 12-3456、取餐码 A128 / 8392；
 * - 驿站 / 门店名：优先取带「驿站、快递、超市、门店」等关键词的行或【】里的名字，
 *   没有时取「取件码」所在行往上最近的短文字（例如「集贤路144」）。
 */
object CaptureParser {

    /** 只有取件与取餐两种类型（「寄件」已移除）。 */
    enum class Type { PICKUP, FOOD }

    private const val MAX_CANDIDATES = 12

    private val STATION_KEYWORDS = listOf(
        "驿站", "菜鸟", "快递", "速递", "物流", "超市", "便利店", "小卖部", "门店", "食堂", "餐厅",
        "奶茶", "咖啡", "外卖", "自提", "代收", "丰巢", "云柜", "便民", "服务点", "服务站", "水果", "生鲜",
    )

    private val FOOD_WORDS = listOf(
        "取餐", "餐码", "取餐号", "餐号", "饮品", "瑞幸", "星巴克", "蜜雪", "喜茶", "霸王茶姬", "库迪",
        "奶茶", "咖啡", "外卖", "美团", "饿了么", "肯德基", "麦当劳", "汉堡", "食堂", "自提",
    )
    // 寄件相关的词：不再支持「寄件」类型，这些行会被直接跳过，避免把寄件单号误识别成取件码
    private val SEND_WORDS = listOf("寄件", "寄出", "已寄", "寄件码")
    private val TYPE_WORDS = setOf("取件", "取餐", "寄件", "待取", "已取", "全部", "取件码", "取餐码", "取件号", "取餐号")
    private val FOOD_BRANDS = listOf(
        "蜜雪", "瑞幸", "星巴克", "喜茶", "霸王茶姬", "库迪", "奈雪", "茶百道", "古茗", "沪上阿姨", "一点点",
        "塔斯汀", "华莱士", "肯德基", "麦当劳", "汉堡王", "德克士", "海底捞", "茶颜悦色", "书亦", "益禾堂",
        "甜啦啦", "达美乐", "必胜客", "萨莉亚", "老乡鸡", "真功夫", "乡村基", "大米先生", "和府捞面", "袁记云饺",
        "蜜雪冰城", "正新", "绝味", "周黑鸭", "紫燕", "杨国福", "张亮", "麻辣烫", "沙县", "兰州拉面",
    )

    private fun isFoodBrand(line: String): Boolean = line.length <= 12 && FOOD_BRANDS.any { line.contains(it) }

    // 31-7-5190 这种「数字-数字-数字」的取件码（OCR 可能把 - 识别成 — – _ . 或空格）
    private val TRIPLE = Regex("""(?<![0-9A-Za-z])(\d{1,2})\s*[-—–−_.·]\s*(\d{1,2})\s*[-—–−_.·]\s*(\d{3,5})(?![0-9A-Za-z])""")

    // 两段式取件码：12-3456（排除日期 01-14 与时间 17:30 之类的近似形态）
    private val DOUBLE = Regex("""(?<![0-9A-Za-z:./])(\d{1,2})\s*[-—–−]\s*(\d{3,5})(?![0-9A-Za-z:./])""")

    // 带关键词的取件码 / 取餐码
    private val KEYWORD_CODE = Regex("""(?:取件码|取件号|取餐码|取餐号|餐码|取货码|密码|货号)\s*[:：]?\s*([A-Za-z]?\d[\d\-—–−]{2,10}\d)""")

    // 独立 4 位 / 5 位数字（取餐码、部分驿站取件码常见）
    private val FOUR_DIGITS = Regex("""(?<![0-9A-Za-z\-—–−.:/])(\d{4})(?![0-9A-Za-z\-—–−.:/])""")
    private val FIVE_DIGITS = Regex("""(?<![0-9A-Za-z\-—–−.:/])(\d{5})(?![0-9A-Za-z\-—–−.:/])""")

    // 字母 + 数字的取餐号，例如 A128、C305
    private val FOOD_ALNUM = Regex("""(?:取餐码|取餐号|餐码|餐号)\s*[:：]?\s*([A-Za-z]\d{2,4})(?![0-9A-Za-z])""")

    // 日期 / 时间，用来过滤干扰
    private val DATE_TIME = Regex("""\d{1,2}[-/月]\d{1,2}日?|\d{1,2}:\d{2}""")
    private val BRACKET_NAME = Regex("""【([^】]{2,14})】""")

    private fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (c in raw) {
            when (c) {
                '\u00A0', '\u3000', '\t', '\u200B', '\uFEFF' -> sb.append(' ')
                '－', '‐', '‑', '‒', '–', '—', '―', '−', '﹣', '〜' -> sb.append('-')
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun cleanCode(code: String): String {
        var s = code.trim().uppercase(Locale.ROOT)
        s = s.replace('—', '-').replace('–', '-').replace('−', '-').replace('_', '-').replace('.', '-')
        s = s.replace(Regex("""\s*-\s*"""), "-")
        s = s.replace(Regex("""^-+|-+$"""), "")
        return s
    }

    private fun looksLikeDateTime(s: String): Boolean = DATE_TIME.containsMatchIn(s)

    private fun isStationLine(line: String): Boolean {
        if (line.length > 30) return false
        if (KEYWORD_CODE.containsMatchIn(line)) return false
        return STATION_KEYWORDS.any { line.contains(it) }
    }

    private fun isNoiseLine(line: String): Boolean {
        val t = line.trim()
        if (t.isEmpty()) return true
        if (t.length > 40) return true
        if (t.all { it.isDigit() || it in "-:./ " }) return true
        if (looksLikeDateTime(t) && !isStationLine(t)) return true
        if (t in TYPE_WORDS) return true
        if (TRIPLE.matches(t) || DOUBLE.matches(t)) return true
        if (FOOD_ALNUM.matches(t)) return true
        return false
    }

    /** 从驿站全名推导短名：优先「品牌 · 地址」结构里的品牌。 */
    fun shortNameOf(station: String): String {
        val s = station.trim()
        if (s.isEmpty()) return ""
        val parts = s.split("·", "|", "-", " ", "　").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            val brand = parts.first()
            if (brand.length in 2..8) return brand
        }
        val paren = Regex("""^(.{2,10}?)[(（].*$""").find(s)
        if (paren != null) return paren.groupValues[1].trim()
        return s.take(8)
    }

    private fun stripTailKeywords(text: String): String =
        text.replace(Regex("""(取件码|取件号|取餐码|取餐号|取货码|取件|取餐|寄件|码|[:：\s])+$"""), "").trim()

    /**
     * 解析多行文本，返回去重后的候选列表（顺序与出现顺序一致）。
     * [fallbackStation] / [fallbackShort] 用于调用方已知来源（例如扫到的二维码带上驿站名）。
     */
    fun parse(rawText: String, fallbackStation: String = "", fallbackShort: String = ""): List<Candidate> {
        val text = normalize(rawText)
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val result = LinkedHashMap<String, Candidate>()

        fun stationFor(codeLineIndex: Int, matched: String?): Pair<String, String> {
            val found = inferStation(lines, codeLineIndex, matched)
            if (found != null) return found
            return fallbackStation to (fallbackShort.ifBlank { shortNameOf(fallbackStation) })
        }

        fun add(codeRaw: String, lineIndex: Int, type: Type, matched: String? = null) {
            val code = cleanCode(codeRaw)
            if (code.length < 3) return
            if (code.length > 14) return
            if (result.containsKey(code)) return
            if (result.size >= MAX_CANDIDATES) return
            val station = stationFor(lineIndex, matched)
            result[code] = Candidate(station.first, station.second, code, type)
        }

        fun isSendLine(line: String): Boolean = SEND_WORDS.any { line.contains(it) }

        // 第一遍：三段的取件码（31-7-5190）
        for ((idx, line) in lines.withIndex()) {
            if (isSendLine(line)) continue
            val type = typeOfLine(line)
            for (m in TRIPLE.findAll(line)) {
                val g = m.groupValues
                if (g[1].length == 4) continue
                add(m.value, idx, type, m.value)
            }
        }

        // 第二遍：带关键词的取件码 / 取餐码，以及字母+数字的取餐号
        for ((idx, line) in lines.withIndex()) {
            if (isSendLine(line)) continue
            for (m in KEYWORD_CODE.findAll(line)) {
                val code = cleanCode(m.groupValues[1])
                val digits = code.replace("-", "")
                if (digits.length in 3..7 && digits.all { it.isDigit() }) {
                    add(code, idx, typeOfLine(line), m.value)
                }
            }
            for (m in FOOD_ALNUM.findAll(line)) {
                add(m.groupValues[1], idx, Type.FOOD, m.value)
            }
        }

        // 第三遍：两段式取件码 12-3456
        for ((idx, line) in lines.withIndex()) {
            if (isSendLine(line)) continue
            if (TRIPLE.containsMatchIn(line)) continue
            val type = typeOfLine(line)
            for (m in DOUBLE.findAll(line)) {
                if (looksLikeDateTime(m.value)) continue
                add(m.value, idx, type, m.value)
            }
        }

        // 第四遍：取餐 / 取件关键词附近的 4 位、5 位纯数字
        for ((idx, line) in lines.withIndex()) {
            if (isSendLine(line)) continue
            val foodLine = FOOD_WORDS.any { line.contains(it) } || line.contains("取件码") || line.contains("取件号") || line.contains("取件")
            val type = typeOfLine(line)
            if (!foodLine) continue
            for (m in FOUR_DIGITS.findAll(line)) {
                val v = m.value
                if (v.startsWith("20") && Regex("""20\d{2}\s*年""").containsMatchIn(line)) continue
                add(v, idx, if (type == Type.FOOD) Type.FOOD else Type.PICKUP, m.value)
            }
            for (m in FIVE_DIGITS.findAll(line)) {
                add(m.value, idx, if (type == Type.FOOD) Type.FOOD else Type.PICKUP, m.value)
            }
        }

        // 第五遍：整段文字里只有一行孤立数字（4-6 位）且没有其它候选时，按取件码处理
        if (result.isEmpty()) {
            for ((idx, line) in lines.withIndex()) {
                val t = line.trim()
                if (Regex("""^[A-Za-z]?\d{4,6}$""").matches(t)) {
                    add(t, idx, if (FOOD_WORDS.any { text.contains(it) }) Type.FOOD else Type.PICKUP, t)
                }
            }
        }

        return result.values.toList()
    }

    private fun typeOfLine(line: String): Type {
        if (FOOD_WORDS.any { line.contains(it) }) return Type.FOOD
        return Type.PICKUP
    }

    /**
     * 根据出现位置推断驿站：
     * 1. 同一行里的【菜鸟驿站】或「取件码」之前的文字；
     * 2. 向上最多找 6 行：品牌关键词行（快递 / 驿站 / …）+ 地址行（如「集贤路144」）组合成「品牌 · 地址」。
     */
    private fun inferStation(lines: List<String>, codeLineIndex: Int, matched: String?): Pair<String, String>? {
        val line = lines[codeLineIndex]

        // 1) 【菜鸟驿站】……
        BRACKET_NAME.find(line)?.let { m ->
            val inside = m.groupValues[1].trim()
            if (inside.length in 2..14 && !matched.isNullOrEmpty()) {
                return parseStationLine(inside)
            }
        }

        // 2) 同一行里取件码之前的文字：「申通快递 取件 取件码 31-7-5190」
        if (!matched.isNullOrEmpty()) {
            val pos = line.indexOf(matched)
            if (pos > 0) {
                val head = stripTailKeywords(line.substring(0, pos))
                if (head.length in 2..16 && !isNoiseLine(head) && !head.all { it.isDigit() }) {
                    return parseStationLine(head)
                }
            }
        }

        // 3) 优先找同一屏幕块（下一个取件码之前）里最近的「品牌行 + 地址行」：
        //    多张卡片连续出现时，每张卡片的驿站不应串到第一张去。
        var i = codeLineIndex - 1
        var steps = 0
        var brandLine: String? = null
        var addrLine: String? = null
        var barrierIndex = -1
        while (i >= 0 && steps < 8) {
            val prev = lines[i].trim()
            val idx = i
            i--
            steps++
            if (prev.isEmpty() || prev in TYPE_WORDS) continue
            if (prev == matched) continue
            if (TRIPLE.containsMatchIn(prev) || KEYWORD_CODE.containsMatchIn(prev)) {
                // 遇到上一个取件码就停：这里就是当前卡片所在块的顶部
                barrierIndex = idx
                break
            }
            if (isNoiseLine(prev) && !isStationLine(prev) && !isFoodBrand(prev)) continue
            if (isStationLine(prev) || isFoodBrand(prev)) {
                // 同一块里先遇到地址再遇到品牌时，两者顺序可能颠倒；
                // 往上第一条含品牌关键词的行作为品牌（它本身也可能是「品牌 · 地址」整行），再往上遇到的下一条作为地址
                if (brandLine == null) {
                    brandLine = prev
                } else if (addrLine == null && prev != brandLine) {
                    addrLine = sanitizeAddress(stripTailKeywords(prev))
                }
            } else if (addrLine == null && prev.length in 2..20 && !DOUBLE.containsMatchIn(prev) && prev.count { it.isDigit() } <= 4 && !FOOD_WORDS.any { prev.contains(it) } && !SEND_WORDS.any { prev.contains(it) }) {
                addrLine = sanitizeAddress(stripTailKeywords(prev))
            }
            if (brandLine != null && addrLine != null) break
            if (brandLine != null && steps >= 3) break
        }
        if (brandLine != null) {
            var b = brandLine
            var a = addrLine
            // 「菜鸟驿站」+「东门菜鸟驿站」这类：短的那行才是品牌，长的那行去掉品牌后剩下的就是地址
            if (!a.isNullOrBlank() && b.contains(a)) {
                val rest = sanitizeAddress(b.replace(a, ""))
                b = a
                a = rest.ifBlank { null }
            }
            val (bName, bShort) = parseStationLine(b)
            val addr = a?.let { sanitizeAddress(it) }?.takeIf { it.isNotBlank() && it != bName && !bName.contains(it) }
            return if (addr != null) "$bName · $addr" to bShort else bName to bShort
        }
        if (addrLine != null && addrLine.isNotBlank()) return parseStationLine(addrLine)
        if (barrierIndex >= 0) return null
        return null
    }

    private val TIME_TOKEN = Regex("""\b\d{1,2}:\d{2}\b""")
    private val DATE_TOKEN = Regex("""\b\d{1,2}[-/月]\d{1,2}日?\b""")
    private val TAG_TOKEN = Regex("""^(取件|取餐|寄件|待取|已取|今日|昨天|全部)$""")

    // OCR 偶尔把分隔点「·」或空白识别成竖线、标点，清理地址两端的噪声符号
    private val EDGE_NOISE = charArrayOf('|', '｜', '丨', '·', '•', '・', ':', '：', ',', '，', '.', '。', '、', ';', '；', '-', '—', '_', '~', ' ', '　', '(', ')', '（', '）')

    private fun sanitizeAddress(text: String): String = text.trim(*EDGE_NOISE).trim()

    /** 把「申通快递 取件 01-14 17:30」这类整行拆成「品牌」与干净的地址。 */
    private fun splitBrandAndAddress(line: String, brand: String): String {
        val rest = line.substringAfter(brand, "").trim()
        if (rest.isEmpty()) return ""
        val cleaned = rest.split(' ', '　', '·', '|', '｜', '丨')
            .map { sanitizeAddress(it) }
            .filter { it.isNotEmpty() && !TAG_TOKEN.matches(it) && !TIME_TOKEN.matches(it) && !DATE_TOKEN.matches(it) && !DATE_TIME.matches(it) }
            .filter { t -> !TAG_TOKEN.containsMatchIn(t) || t.length > 3 }
            .joinToString(" ")
            .trim()
        return cleaned
    }

    private fun parseStationLine(line: String): Pair<String, String> {
        val s = line.trim()
        // 1) 显式分隔：品牌 | 地址、品牌 · 地址（OCR 常把间隔点识别成竖线等符号）
        val parts = s.split('|', '｜', '丨', '·', '•', '・').map { sanitizeAddress(it) }.filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            val name = parts[0]
            val addr = sanitizeAddress(parts.drop(1).joinToString(" "))
            if (name.length in 2..14 && addr.isNotEmpty() && addr.length <= 20 && addr != name && !TAG_TOKEN.containsMatchIn(addr) && !FOOD_WORDS.any { addr == it }) {
                return "$name · $addr" to shortNameOf(name)
            }
            return name to shortNameOf(name)
        }
        // 2) 常见「驿站名 + 地址」空格分隔，或「申通快递 取件 01-14 17:30」这类混排行
        val compact = Regex("""^(.{2,14}?(?:驿站|快递|超市|便利店|代收点|服务点|丰巢|云柜))(?:\s+|(?=[\u4e00-\u9fa5\d]))(.*)$""").find(s)
        if (compact != null) {
            val name = compact.groupValues[1].trim()
            val addr = sanitizeAddress(splitBrandAndAddress(compact.groupValues[2].trim(), name))
            if (addr.isNotEmpty() && addr.length <= 20 && !name.contains(addr) && !TAG_TOKEN.containsMatchIn(addr)) {
                return "$name · $addr" to shortNameOf(name)
            }
            return name to shortNameOf(name)
        }
        val clean = sanitizeAddress(s)
        return clean to shortNameOf(clean)
    }

    /** 由「品牌」「地址」两部分组装驿站字段，返回 (完整驿站名, 短名)。 */
    fun composeStation(brand: String, address: String): Pair<String, String> {
        val b = brand.trim()
        val a = address.trim()
        return when {
            b.isNotEmpty() && a.isNotEmpty() -> "$b · $a" to shortNameOf(b)
            b.isNotEmpty() -> b to shortNameOf(b)
            a.isNotEmpty() -> a to shortNameOf(a)
            else -> "" to ""
        }
    }
}
