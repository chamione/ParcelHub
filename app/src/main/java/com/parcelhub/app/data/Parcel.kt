package com.parcelhub.app.data

import com.parcelhub.app.parser.CaptureParser

/**
 * 一条取件码记录。全部字段都是纯数据，便于单元测试与序列化。
 *
 * @param id 自增 id，用于增删改
 * @param station 驿站 / 门店，例如「申通快递 · 集贤路144」
 * @param shortName 短名（卡片左侧与小组件【】里的名字），为空时由 [displayShort] 推导
 * @param code 取件码，例如「31-7-5190」
 * @param type 取件 / 取餐
 * @param taken 是否已取
 * @param createdAt 添加时间（毫秒）
 * @param takenAt 标记为已取的时间（毫秒），未取时为 0
 * @param locker 快递柜 / 货架，例如「2号柜」「A3 货架」，可选
 * @param source 来源平台，例如「京东」「天猫」「拼多多」，用于列表筛选，可选
 */
data class Parcel(
    val id: Long,
    val station: String,
    val shortName: String,
    val code: String,
    val type: CaptureParser.Type,
    val taken: Boolean,
    val createdAt: Long,
    val takenAt: Long,
    val locker: String = "",
    val source: String = "",
) {
    val typeLabel: String
        get() = when (type) {
            CaptureParser.Type.PICKUP -> "取件"
            CaptureParser.Type.FOOD -> "取餐"
        }

    /** 卡片左侧与小组件里显示的短名：优先用保存的短名，否则取驿站的第一段。 */
    val displayShort: String
        get() = shortName.ifBlank {
            station.trim().split('·', ' ', '　').firstOrNull { it.isNotBlank() }?.trim().orEmpty().ifBlank { "取件" }
        }

    /** 卡片地址行：驿站全名，统一用「 · 」分隔品牌与地址。 */
    val displayStation: String
        get() = station.trim().split('·').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")

    /** 品牌 / 快递公司部分（卡片标题）。 */
    val brand: String
        get() = station.substringBefore("·").trim()

    /** 地址部分（左列第二行）。 */
    val address: String
        get() = station.substringAfter("·", "").trim()

    /** 驿站名：驿站全名里的地址段（例如「菜鸟驿站」「集贤路144」），没有则退回品牌。 */
    val stationName: String
        get() = address.ifBlank { brand }

    companion object {
        const val FLAG_TAKEN = 1
        private const val VERSION = 3
        private const val V2_VERSION = 2
        private const val LEGACY_VERSION = 1

        /**
         * 序列化为一行一条记录的文本：
         * `v3|id|station|short|code|type|flags|createdAt|takenAt|locker|source`（没有的字段为空）。
         * 字段内的 `\` 与 `|` 会被转义，换行替换为空格。旧版 `v1`（9 段）/ `v2`（10 段）记录仍可读取。
         */
        fun encode(list: List<Parcel>): String {
            val sb = StringBuilder()
            for (p in list) {
                sb.append('v').append(VERSION).append('|')
                sb.append(p.id).append('|')
                sb.append(escape(p.station)).append('|')
                sb.append(escape(p.shortName)).append('|')
                sb.append(escape(p.code)).append('|')
                sb.append(p.type.name).append('|')
                sb.append(if (p.taken) FLAG_TAKEN else 0).append('|')
                sb.append(p.createdAt).append('|')
                sb.append(p.takenAt).append('|')
                sb.append(escape(p.locker)).append('|')
                sb.append(escape(p.source)).append('\n')
            }
            return sb.toString()
        }

        fun decode(raw: String?): List<Parcel> {
            if (raw.isNullOrBlank()) return emptyList()
            val out = ArrayList<Parcel>()
            for (line in raw.split('\n')) {
                if (line.isBlank()) continue
                val f = splitFields(line)
                if (f.isEmpty()) continue
                val version = when (f[0]) {
                    "v$LEGACY_VERSION" -> LEGACY_VERSION
                    "v$V2_VERSION" -> V2_VERSION
                    "v$VERSION" -> VERSION
                    else -> continue
                }
                val need = when (version) { LEGACY_VERSION -> 9; V2_VERSION -> 10; else -> 11 }
                if (f.size != need) continue
                val id = f[1].toLongOrNull() ?: continue
                // 旧数据里的 SEND（寄件）类型已不再支持，按取件读取，不丢失记录
                val type = runCatching { CaptureParser.Type.valueOf(f[5]) }.getOrNull() ?: CaptureParser.Type.PICKUP
                val flags = f[6].toIntOrNull() ?: 0
                val created = f[7].toLongOrNull() ?: 0L
                val takenAt = f[8].toLongOrNull() ?: 0L
                val taken = flags and FLAG_TAKEN != 0
                out.add(
                    Parcel(
                        id = id,
                        station = f[2],
                        shortName = f[3],
                        code = f[4],
                        type = type,
                        taken = taken,
                        createdAt = created,
                        takenAt = if (taken) takenAt else 0L,
                        locker = if (version >= V2_VERSION) f[9].trim() else "",
                        source = if (version >= VERSION) f[10].trim() else "",
                    )
                )
            }
            return out
        }

        private fun escape(s: String): String {
            val sb = StringBuilder(s.length)
            for (c in s) {
                when (c) {
                    '\\' -> sb.append("\\\\")
                    '|' -> sb.append("\\p")
                    '\n', '\r' -> sb.append(' ')
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun splitFields(line: String): List<String> {
            val out = ArrayList<String>()
            val cur = StringBuilder()
            var i = 0
            while (i < line.length) {
                val c = line[i]
                if (c == '\\' && i + 1 < line.length) {
                    val n = line[i + 1]
                    cur.append(if (n == 'p') '|' else n)
                    i += 2
                    continue
                }
                if (c == '|') {
                    out.add(cur.toString())
                    cur.setLength(0)
                } else {
                    cur.append(c)
                }
                i++
            }
            out.add(cur.toString())
            return out
        }
    }
}
