package com.parcelhub.app.capture

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import com.parcelhub.app.MainActivity
import com.parcelhub.app.R
import com.parcelhub.app.parser.Candidate
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.parser.Platforms
import com.parcelhub.app.parser.SmsParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.settings.toast
import com.parcelhub.app.ui.sheet.BottomSheet
import com.parcelhub.app.ui.sheet.OcrResultSheet

/**
 * 控制中心「截屏识别」磁贴点击后的透明过渡页（不显示任何内容、不压暗原界面）：
 * 1. 等控制中心收起后，通过 [ScreenshotAccessibilityService.takeScreenshot] 把整块屏幕截到内存位图；
 * 2. 位图只留在内存里交给 ML Kit 离线识字与 [CaptureParser] / [SmsParser] 解析，不写入相册；
 * 3. 在当前应用上方弹出识别结果（可逐条修改后添加到 ParcelHub），关闭后回到原来的应用。
 */
class CaptureActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var pal: Palette
    private var started = false
    private var capturing = false
    private var retried = false
    private var waitingForSettings = false
    private var enableSheet: BottomSheet? = null
    private var waitTries = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 保留透明的窗口主题，只叠加调色板属性（弹层 / 文本取色用）
        theme.applyStyle(if (ThemeManager.isDark(this)) R.style.ThemeOverlay_ParcelHub_Dark else R.style.ThemeOverlay_ParcelHub_Light, true)
        pal = Palette.of(this)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        setContentView(android.widget.FrameLayout(this))
    }

    override fun onResume() {
        super.onResume()
        if (started) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            started = true
            toast(getString(R.string.capture_need_android11))
            finish()
            return
        }
        if (!ScreenshotAccessibilityService.isEnabled()) {
            if (waitingForSettings) {
                // 刚从系统设置返回：无障碍服务可能还要一点时间才连上，多等几次
                if (waitTries < 6) {
                    waitTries++
                    handler.postDelayed({ if (!started && !ScreenshotAccessibilityService.isEnabled()) onResume() }, 400L)
                } else {
                    waitingForSettings = false
                    waitTries = 0
                    showEnableSheet()
                }
            } else {
                showEnableSheet()
            }
            return
        }
        started = true
        // 等控制中心收起、前一个应用回到前台后再截屏
        handler.postDelayed({ doCapture() }, if (waitingForSettings) 500L else 650L)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { enableSheet?.dialog?.dismiss() }
        super.onDestroy()
    }

    private fun showEnableSheet() {
        val sheet = BottomSheet(this, pal)
        enableSheet = sheet
        sheet.title(getString(R.string.capture_enable_title), getString(R.string.capture_enable_sub))
        sheet.paragraph(getString(R.string.capture_enable_body), pal.textSecondary, 14f, top = 10f)
        sheet.actionButton(getString(R.string.capture_enable_go), primary = true) {
            waitingForSettings = true
            sheet.dialog.dismiss()
            runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        sheet.actionButton(getString(R.string.btn_cancel), primary = false) {
            sheet.dialog.dismiss()
        }
        sheet.dialog.setOnDismissListener {
            enableSheet = null
            if (!waitingForSettings && !started) finish()
        }
        sheet.show()
    }

    private fun doCapture() {
        if (capturing) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        capturing = true
        ScreenshotAccessibilityService.capture { bmp ->
            if (bmp == null) {
                if (!retried) {
                    // 系统对连续截屏有最短间隔限制：稍等片刻重试一次
                    retried = true
                    capturing = false
                    handler.postDelayed({ doCapture() }, 420L)
                } else {
                    toast(getString(R.string.capture_failed))
                    finish()
                }
            } else {
                runOcr(bmp)
            }
        }
    }

    private fun runOcr(bitmap: Bitmap) {
        Thread {
            val scaled = OcrEngine.scaleDown(bitmap, 2400)
            OcrEngine.recognize(scaled) { text ->
                runOnUiThread { handleText(text) }
            }
        }.start()
    }

    private fun toast(text: CharSequence) {
        Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    private fun handleText(text: String?) {
        if (text == null) {
            toast(getString(R.string.parse_failed))
            finish()
            return
        }
        if (text.isBlank()) {
            toast(getString(R.string.capture_no_text))
            finish()
            return
        }
        val generic = CaptureParser.parse(text)
        val info = SmsParser.parse(text)
        // 短信式文字能识别出快递公司 / 驿站 / 地址时，用短信解析的完整结果（「公司 · 地址」+ 驿站短名）；
        // 否则（或短信解析只得到「极兔 · 极兔」这类重复信息时）退回通用解析结果
        val hasRichInfo = info.company.isNotBlank() || info.station.isNotBlank() || info.address.isNotBlank()
        val degenerate = info.address.isBlank() && info.company.isNotBlank() && info.station == info.company
        val sms = if (info.hasCode && (generic.isEmpty() || (hasRichInfo && !degenerate))) {
            val (full, short) = SmsParser.composeStation(info)
            val type = if (generic.firstOrNull()?.type == CaptureParser.Type.FOOD) CaptureParser.Type.FOOD else CaptureParser.Type.PICKUP
            listOf(Candidate(full, short, info.code, type))
        } else null
        val list = sms ?: generic
        OcrResultSheet.show(
            this, pal, list, getString(R.string.source_capture),
            onRetry = { retryCapture() },
            onManual = { openManualEdit() },
            detectedSource = Platforms.detect(text),
            onDismiss = { finish() },
        ) { finish() }
    }

    private fun retryCapture() {
        retried = false
        capturing = false
        handler.postDelayed({ doCapture() }, 450L)
    }

    private fun openManualEdit() {
        finish()
        val i = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_MANUAL, true)
        }
        startActivity(i)
    }
}
