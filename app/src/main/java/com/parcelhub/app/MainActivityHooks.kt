package com.parcelhub.app

/**
 * 主界面与设置页之间的一次性交还信号（设置页关闭后由 [MainActivity.onResume] 读取并清零）：
 * - pendingAppearanceRebuild：外观 / 取件码风格 / 数据有变动 → 主界面 recreate() 重新套用主题并重绘
 * - pendingOpenTextRecognize：在设置里点了「文字识别」→ 主界面回来后弹出文字识别页
 * - pendingScanResult：在设置里点了「扫一扫」并扫到内容 → 主界面回来后按扫码结果处理
 */
object MainActivityHooks {
    @Volatile var pendingAppearanceRebuild: Boolean = false
    @Volatile var pendingOpenTextRecognize: Boolean = false
    @Volatile var pendingScanResult: String? = null
}
