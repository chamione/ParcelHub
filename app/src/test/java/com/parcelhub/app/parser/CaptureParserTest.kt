package com.parcelhub.app.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureParserTest {

    @Test fun parsesTripleSegmentCodesWithStationContext() {
        val text = """
            申通快递
            取件
            01-14 17:30
            集贤路144
            取件码 31-7-5190
            申通快递
            取件
            01-14 09:41
            集贤路144
            取件码 39-5-0509
        """.trimIndent()
        val list = CaptureParser.parse(text)
        assertEquals(2, list.size)
        assertEquals("31-7-5190", list[0].code)
        assertEquals("39-5-0509", list[1].code)
        assertEquals(CaptureParser.Type.PICKUP, list[0].type)
        assertEquals("申通快递 · 集贤路144", list[0].station)
        assertEquals("申通快递", list[0].shortName)
        assertEquals("申通快递 · 集贤路144", list[1].station)
    }

    @Test fun parsesFoodCodeAndDoesNotReusePreviousCardsStation() {
        val text = """
            申通快递
            取件
            01-14 17:30
            集贤路144
            取件码 31-7-5190
            蜜雪冰城
            取餐
            东门
            取餐码 8392
        """.trimIndent()
        val list = CaptureParser.parse(text)
        assertEquals(2, list.size)
        assertEquals("8392", list[1].code)
        assertEquals(CaptureParser.Type.FOOD, list[1].type)
        assertEquals("蜜雪冰城 · 东门", list[1].station)
    }

    @Test fun parsesSmsStyleWithBrackets() {
        val text = "【菜鸟驿站】您的包裹已到东门菜鸟驿站，取件码 5-2-0771，请及时取件"
        val list = CaptureParser.parse(text)
        assertEquals(1, list.size)
        assertEquals("5-2-0771", list[0].code)
        assertEquals("菜鸟驿站", list[0].station)
    }

    @Test fun ignoresDatesTimesAndPhoneNumbers() {
        val text = "2026-01-14 17:30 客服电话 400-123-4567 订单 20260114000123456"
        assertTrue(CaptureParser.parse(text).isEmpty())
    }

    @Test fun parsesAlphanumericFoodCode() {
        val list = CaptureParser.parse("瑞幸咖啡 取餐号 A128")
        assertEquals(1, list.size)
        assertEquals("A128", list[0].code)
        assertEquals(CaptureParser.Type.FOOD, list[0].type)
    }

    @Test fun deduplicatesRepeatedCodes() {
        val list = CaptureParser.parse("取件码 31-7-5190\n31-7-5190")
        assertEquals(1, list.size)
    }

    @Test fun cleansOcrNoiseFromStationAddress() {
        val list = CaptureParser.parse("申通快递 | 集贤路144\n取件码 31-7-5190\n蜜雪冰城 | 东门\n取餐码 8392")
        assertEquals(2, list.size)
        assertEquals("申通快递 · 集贤路144", list[0].station)
        assertEquals("蜜雪冰城 · 东门", list[1].station)
        assertEquals(CaptureParser.Type.FOOD, list[1].type)
    }

    @Test fun swapsBrandAndAddressWhenStationLineRepeatsBrand() {
        val text = "菜鸟驿站\n取件\n东门菜鸟驿站\n5-2-0771"
        val list = CaptureParser.parse(text)
        assertEquals(1, list.size)
        assertEquals("菜鸟驿站 · 东门", list[0].station)
        assertEquals("菜鸟驿站", list[0].shortName)
    }

    @Test fun composeStationSplitsBrandAndAddress() {
        val (full, short) = CaptureParser.composeStation("申通快递 · 集贤路144", "")
        assertEquals("申通快递 · 集贤路144", full)
        assertEquals("申通快递", short)
    }
}
