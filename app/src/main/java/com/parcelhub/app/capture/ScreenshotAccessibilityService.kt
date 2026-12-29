package com.parcelhub.app.capture

import android.accessibilityservice.AccessibilityService
import android.annotation.TargetApi
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * 只在用户主动开启后工作的无障碍服务：唯一的用途是给控制中心「截屏识别」磁贴提供系统级的整屏截图
 * （AccessibilityService.takeScreenshot，Android 11+）。不读取界面内容（canRetrieveWindowContent=false）、
 * 不监听输入、不保存图片；应用本身没有联网权限，识别全部在本机完成。
 */
class ScreenshotAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不需要任何界面事件
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: ScreenshotAccessibilityService? = null

        fun isEnabled(): Boolean = instance != null

        /** Android 11+：把默认屏幕截到内存位图（不写入相册），回调在主线程。 */
        @TargetApi(Build.VERSION_CODES.R)
        fun capture(onResult: (Bitmap?) -> Unit) {
            val svc = instance
            if (svc == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                onResult(null)
                return
            }
            runCatching {
                svc.takeScreenshot(
                    android.view.Display.DEFAULT_DISPLAY,
                    svc.mainExecutor,
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                            var bmp: Bitmap? = null
                            val hb = result.hardwareBuffer
                            try {
                                val hw = Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                                bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                            } catch (_: Throwable) {
                                bmp = null
                            } finally {
                                runCatching { hb.close() }
                            }
                            onResult(bmp)
                        }

                        override fun onFailure(errorCode: Int) {
                            onResult(null)
                        }
                    },
                )
            }.onFailure { onResult(null) }
        }

        /** 供设置页展示「服务是否在系统里启用」：以服务是否已连接为准。 */
        fun isConnected(): Boolean = instance != null
    }
}
