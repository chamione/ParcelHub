package com.parcelhub.app.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserTest {

    @Test fun smsParserParsesXiaomiExample() {
        val info = SmsParser.parse("【小米有品】取货码 4-1-8663，您有极兔包裹已到铂金湾12栋底商，询17854321098")
        assertEquals("4-1-8663", info.code)
        assertEquals("极兔", info.company)
        assertEquals("小米有品", info.station)
        assertEquals("铂金湾12栋底商", info.address)
        assertEquals("17854321098", info.phone)
        assertEquals("", info.tracking)
        assertEquals("", info.url)
        assertEquals("小米有品", info.source)
        val (full, short) = SmsParser.composeStation(info)
        assertEquals("极兔 · 铂金湾12栋底商", full)
        assertEquals("小米有品", short)
    }

    @Test fun smsParserExtractsTrackingAndShortUrl() {
        val text = "【菜鸟驿站】您的京东快递已到东门菜鸟驿站，取件码 5-2-0771，运单号 JDVA01234567890，详情 t.cn/A6abc123 ，客服 400-123-4567"
        val info = SmsParser.parse(text)
        assertEquals("5-2-0771", info.code)
        assertEquals("京东", info.company)
        assertEquals("菜鸟驿站", info.station)
        assertEquals("JDVA01234567890", info.tracking)
        assertEquals("t.cn/A6abc123", info.url)
        assertEquals("400-123-4567", info.phone)
        assertEquals("京东商城", info.source)
        assertEquals("京东 · 东门菜鸟驿站", SmsParser.composeStation(info).first)
    }

    @Test fun smsParserHandlesSpacedDashesAndEmptyText() {
        val info = SmsParser.parse("取件码 4 - 1 - 8663")
        assertEquals("4-1-8663", info.code)
        assertTrue(info.hasCode)
        assertFalse(SmsParser.parse("").hasCode)
        assertFalse(SmsParser.parse("你好，今天天气不错").hasCode)
    }

    @Test fun smsDetectSourceFallsBackToCompanyOrStation() {
        assertEquals("京东商城", SmsParser.detectSource("", "京东", ""))
        assertEquals("小米有品", SmsParser.detectSource("", "", "小米有品"))
        assertEquals("天猫", SmsParser.detectSource("【天猫】取件码 1-2-3456", "", ""))
        assertEquals("", SmsParser.detectSource("取件码 1-2-3456", "极兔", "菜鸟驿站"))
    }

    @Test fun platformDetectionOrderedAndSafe() {
        assertEquals("京东商城", Platforms.detect("京东快递 已到"))
        assertEquals("天猫", Platforms.detect("天猫超市订单"))
        assertEquals("拼多多", Platforms.detect("【拼多多】您的包裹"))
        assertEquals("得物", Platforms.detect("得物 App 通知"))
        // 单字「毒」「有品」不再误判
        assertEquals("", Platforms.detect("消毒湿巾 2 元"))
        assertEquals("", Platforms.detect("本品为赠品"))
        assertEquals("", Platforms.detect(null))
        assertEquals("其他", Platforms.OTHER)
    }
}
