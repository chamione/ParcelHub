package com.parcelhub.app.links

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JumpManagerTest {

    @Test fun eightEntriesTwoCodesSixQueriesWithoutJdCode() {
        val entries = JumpManager.allEntries()
        assertEquals(8, entries.size)
        assertEquals(2, JumpManager.CODE_COUNT)
        assertEquals(listOf("taobao_code", "pdd_code"), JumpManager.codeEntries().map { it.key })
        assertEquals(
            listOf("taobao_pending", "pdd_pending", "jd_pending", "douyin_pending", "kuaishou_pending", "dewu_pending"),
            JumpManager.queryEntries().map { it.key },
        )
        assertTrue(entries.none { it.key == "jd_code" })
        val keys = entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        for (e in entries) assertEquals(e, JumpManager.fromKey(e.key))
    }

    @Test fun entryOrderParsingFillsMissingAndDropsDuplicates() {
        val order = JumpManager.parseEntryOrder("dewu_pending,bogus,dewu_pending,taobao_pending,taobao_code")
        assertEquals(6, order.size)
        assertEquals(JumpManager.Entry.DEWU_PENDING, order[0])
        assertEquals(JumpManager.Entry.TAOBAO_PENDING, order[1])
        assertEquals(JumpManager.queryEntries().toSet(), order.toSet())
        // 身份码入口（taobao_code）不属于首页查询快递顺序，会被忽略
        assertTrue(order.none { it.key == "taobao_code" })
        assertEquals(JumpManager.queryEntries(), JumpManager.parseEntryOrder(null))
    }
}
