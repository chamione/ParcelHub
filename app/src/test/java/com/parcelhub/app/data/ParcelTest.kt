package com.parcelhub.app.data

import com.parcelhub.app.parser.CaptureParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcelTest {

    @Test fun parcelEncodeDecodeRoundTrip() {
        val list = listOf(
            Parcel(1, "申通快递 · 集贤路144", "申通快递", "31-7-5190", CaptureParser.Type.PICKUP, false, 1000L, 0L, source = "京东商城"),
            Parcel(2, "菜鸟|驿站", "菜鸟", "5-2-0771", CaptureParser.Type.FOOD, true, 2000L, 3000L, source = "美团"),
            Parcel(3, "丰巢 \\ 3号楼", "", "12-3456", CaptureParser.Type.PICKUP, true, 4000L, 0L, "2号柜"),
            Parcel(4, "菜鸟驿站 · 东门", "菜鸟驿站", "7-1-0001", CaptureParser.Type.PICKUP, false, 5000L, 0L, "A3|货架", "拼多多"),
        )
        val decoded = Parcel.decode(Parcel.encode(list))
        assertEquals(list, decoded)
        assertEquals("2号柜", decoded[2].locker)
        assertEquals("A3|货架", decoded[3].locker)
        assertEquals("京东商城", decoded[0].source)
        assertEquals("拼多多", decoded[3].source)
    }

    @Test fun legacyV2RecordsDecodeWithoutSource() {
        val v2 = "v2|9|极兔 · 铂金湾12栋底商|小米有品|4-1-8663|PICKUP|0|1000|0|2号柜\n"
        val decoded = Parcel.decode(v2)
        assertEquals(1, decoded.size)
        assertEquals("4-1-8663", decoded[0].code)
        assertEquals("2号柜", decoded[0].locker)
        assertEquals("", decoded[0].source)
    }

    @Test fun legacyV1RecordsStillDecodeAndSendBecomesPickup() {
        val v1 = "v1|1|申通快递 · 集贤路144|申通快递|31-7-5190|PICKUP|0|1000|0\n" +
            "v1|2|丰巢 \\p 3号楼||12-3456|SEND|1|4000|5000\n"
        val decoded = Parcel.decode(v1)
        assertEquals(2, decoded.size)
        assertEquals(CaptureParser.Type.PICKUP, decoded[0].type)
        assertEquals("", decoded[0].locker)
        // 旧数据里的「寄件」类型按取件读取，记录不丢失
        assertEquals(CaptureParser.Type.PICKUP, decoded[1].type)
        assertEquals("丰巢 | 3号楼", decoded[1].station)
        assertTrue(decoded[1].taken)
        assertEquals(5000L, decoded[1].takenAt)
    }

    @Test fun onlyPickupAndFoodTypesRemain() {
        assertEquals(listOf(CaptureParser.Type.PICKUP, CaptureParser.Type.FOOD), CaptureParser.Type.values().toList())
        // 含「寄件」关键词的行会被跳过，不再解析成取件码
        val list = CaptureParser.parse("寄件码 88-1234-5678\n圆通寄件 12-3456\n取件码 31-7-5190")
        assertEquals(1, list.size)
        assertEquals("31-7-5190", list[0].code)
        assertEquals(CaptureParser.Type.PICKUP, list[0].type)
    }

    @Test fun cardInfoMaskRoundTrip() {
        assertEquals(Prefs.INFO_ALL, Prefs.INFO_ADDRESS or Prefs.INFO_COMPANY or Prefs.INFO_STATION or Prefs.INFO_LOCKER)
        assertEquals(15, Prefs.INFO_ALL)
        // 完整信息 = 四项全开；只开一项时不是完整信息
        assertTrue((Prefs.INFO_ALL and Prefs.INFO_ALL) == Prefs.INFO_ALL)
        assertTrue((Prefs.INFO_ALL and Prefs.INFO_ADDRESS.inv()) != Prefs.INFO_ALL)
    }

    @Test fun parcelDecodeToleratesGarbage() {
        assertTrue(Parcel.decode(null).isEmpty())
        assertTrue(Parcel.decode("").isEmpty())
        assertTrue(Parcel.decode("garbage\nv1|notanumber|x").isEmpty())
    }

    @Test fun parcelDisplayHelpers() {
        val p = Parcel(1, "申通快递 · 集贤路144", "申通快递", "31-7-5190", CaptureParser.Type.PICKUP, false, 0L, 0L)
        assertEquals("申通快递", p.brand)
        assertEquals("集贤路144", p.address)
        assertEquals("申通快递", p.displayShort)
        assertEquals("取件", p.typeLabel)
    }
}
