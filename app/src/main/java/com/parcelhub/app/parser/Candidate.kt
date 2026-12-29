package com.parcelhub.app.parser

/** 一条从截屏 / 扫码 / 文本里识别出来的候选取件码。 */
data class Candidate(
    val station: String,
    val shortName: String,
    val code: String,
    val type: CaptureParser.Type,
)
