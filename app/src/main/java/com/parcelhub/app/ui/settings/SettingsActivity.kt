package com.parcelhub.app.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.Toast
import com.parcelhub.app.MainActivityHooks
import com.parcelhub.app.R
import com.parcelhub.app.capture.ScreenshotAccessibilityService
import com.parcelhub.app.reminder.ReminderManager
import com.parcelhub.app.scan.ScanActivity
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.sheet.SheetKit

/**
 * 设置中心：从「统计」页右上角的齿轮进入的独立页面（不透明的 Activity，从右侧滑入、向右滑出）。
 *
 * 里面是一个页面栈：
 *   设置中心首页（分组卡片）
 *     → 识别与录入 / 外观与卡片 / 取件提醒 / 入口与小组件 / 数据与关于（二级页面，[buildSettingsPage]）
 *
 * 返回键逐级退回设置中心；在设置中心再返回（或点左上角返回）就关闭设置页回到主界面。
 * 设置页的全部内容都在 [SettingsNavigator] / [SettingsHubPage] 里构建，本 Activity 只负责窗口、主题、页面栈与
 * 需要主界面配合的动作（扫码结果、打开文字识别页、外观变更后重建主界面等，通过 [MainActivityHooks] 交还）。
 *
 * 新增设置页：在 [SettingsPage] 里加一项 → 写一个 *SettingsPage 页面类并加到 [buildSettingsPage] 的 when 分发里
 * → 在设置中心首页（[SettingsHubPage]）的分组列表里加入口即可。
 */
class SettingsActivity : Activity(), SettingsHost {

    lateinit var contentHolder: FrameLayout
        private set
    private lateinit var nav: SettingsNavigator
    private var firstResume = true

    override fun onCreate(savedInstanceState: Bundle?) {
        // 不透明 Activity + 当前外观的主题（浅色 AppTheme.Light / 深色 AppTheme.Dark），
        // 这样状态栏、导航栏与主界面完全一致，进入 / 退出时不会透出底下主界面的内容
        ThemeManager.applyTheme(this)
        super.onCreate(savedInstanceState)
        Ui.setupWindow(this, ThemeManager.isDark(this))
        contentHolder = FrameLayout(this)
        // 根容器统一按系统栏 / 刘海 / 输入法的 insets 留白：设置页与所有二级页面从第一帧起就不会与状态栏、
        // 导航栏重叠，也不需要在各页面里各自计算高度
        contentHolder.setOnApplyWindowInsetsListener { v, insets ->
            val l: Int
            val t: Int
            val r: Int
            val b: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout() or android.view.WindowInsets.Type.ime())
                l = bars.left; t = bars.top; r = bars.right; b = bars.bottom
            } else {
                @Suppress("DEPRECATION")
                l = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                t = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                r = insets.systemWindowInsetRight
                @Suppress("DEPRECATION")
                b = insets.systemWindowInsetBottom
            }
            if (v.paddingLeft != l || v.paddingTop != t || v.paddingRight != r || v.paddingBottom != b) {
                v.setPadding(l, t, r, b)
            }
            insets
        }
        setContentView(contentHolder)
        contentHolder.requestApplyInsets()
        nav = SettingsNavigator(this)
        // 深链：直接打开某个二级页面（例如 EXTRA_PAGE = "capture"）
        if (savedInstanceState == null) {
            SettingsPage.fromKey(intent?.getStringExtra(EXTRA_PAGE))?.let { nav.open(it) } ?: nav.refresh()
        } else {
            nav.refresh()
        }
    }

    /** 按当前外观重新套用主题、窗口背景与系统栏图标（外观切换后调用；随后由 Navigator 重建页面）。 */
    fun applyThemeNow() {
        val dark = ThemeManager.isDark(this)
        ThemeManager.applyTheme(this)
        Ui.setupWindow(this, dark)
    }

    /** 清空页面栈，只保留设置中心首页。 */
    private fun resetToHub() {
        nav.resetToHub()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val page = SettingsPage.fromKey(intent.getStringExtra(EXTRA_PAGE)) ?: return
        resetToHub()
        nav.open(page)
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) {
            // 首次进入：保留打开时的滑入 / 深链页面
            firstResume = false
            return
        }
        // 从系统无障碍设置 / 扫码页 / 权限弹窗回来：状态可能变了，用当前主题重建当前页面
        nav.rebuildForTheme()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!nav.back()) closeNow()
    }

    /** 关闭设置页回到主界面（与打开时的右侧滑入对应，退出时向右滑出）。 */
    private fun closeNow() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.settings_page_hold, R.anim.settings_page_out)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQ_NOTIF_PERMISSION -> {
                val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    if (ReminderManager.isEnabled(this)) ReminderManager.scheduleNext(this)
                } else {
                    Toast.makeText(applicationContext, getString(R.string.reminder_notif_denied), Toast.LENGTH_SHORT).show()
                }
                nav.refresh()
            }
            REQ_SCAN_PERMISSION -> {
                // 相机权限申请结果：允许了就继续去扫码；拒绝时留在设置页
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startScan()
                nav.refresh()
            }
            REQ_OCR_PERMISSION -> nav.refresh()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SCAN && resultCode == RESULT_OK) {
            // 把扫码结果交还主界面：设置页关闭，主界面回来后弹出识别结果
            MainActivityHooks.pendingScanResult = data?.getStringExtra(ScanActivity.EXTRA_SCAN_VALUE).orEmpty()
            MainActivityHooks.pendingOpenTextRecognize = false
            closeNow()
        }
    }

    // ======================= SettingsHost =======================

    override fun close(openTextRecognize: Boolean) {
        if (openTextRecognize) {
            MainActivityHooks.pendingOpenTextRecognize = true
            MainActivityHooks.pendingScanResult = null
        }
        closeNow()
    }

    override fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF_PERMISSION)
        }
    }

    override fun onAppearanceChanged() {
        // 外观 / 取件码风格变了：主界面回到前台时重建；设置页自己马上换肤（由调用方 rebuildForTheme 完成）
        MainActivityHooks.pendingAppearanceRebuild = true
    }

    override fun onDataCleared() {
        MainActivityHooks.pendingAppearanceRebuild = true
    }

    override fun startScan(): Boolean {
        if (checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(this, ScanActivity::class.java), REQ_SCAN)
            return true
        }
        // 没有相机权限：先解释用途再申请；拿到权限后在 onRequestPermissionsResult 里继续 startScan
        val p = Palette.of(this)
        SheetKit.confirm(
            this, p,
            getString(R.string.scan_permission_title),
            getString(R.string.scan_permission_msg),
            getString(R.string.scan_permission_grant),
            p.accent
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), REQ_SCAN_PERMISSION)
        }
        return false
    }

    override fun openAccessibilitySettings() {
        val i = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
        runCatching { startActivity(i) }.onFailure {
            runCatching { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
        }
    }

    override fun isCaptureServiceEnabled(): Boolean = ScreenshotAccessibilityService.isConnected()

    companion object {
        const val EXTRA_PAGE = "settings_page"
        const val REQ_NOTIF_PERMISSION = 104
        const val REQ_OCR_PERMISSION = 102
        private const val REQ_SCAN = 301
        private const val REQ_SCAN_PERMISSION = 302

        /** 打开设置页（可选直接进入某个二级页面，例如 "capture"）。 */
        fun launch(from: Context, page: SettingsPage? = null) {
            val i = Intent(from, SettingsActivity::class.java)
            if (page != null) i.putExtra(EXTRA_PAGE, page.key)
            if (from !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            from.startActivity(i)
            if (from is Activity) {
                @Suppress("DEPRECATION")
                from.overridePendingTransition(R.anim.settings_page_in, R.anim.settings_page_hold)
            }
        }
    }
}
