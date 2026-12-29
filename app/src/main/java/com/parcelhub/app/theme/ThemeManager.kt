package com.parcelhub.app.theme

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowInsetsController
import com.parcelhub.app.R
import com.parcelhub.app.data.Prefs

/**
 * 外观与本地偏好读取：全部保存在 SharedPreferences，不联网、不上传。
 */
object ThemeManager {

    /** 与 AndroidManifest 中的桌面入口别名保持一致（只有默认的快递箱图标） */
    val LAUNCHER_ALIASES = arrayOf(".LauncherDefault")

    // ---------- 外观模式：浅色 / 深色 / 跟随系统 ----------

    fun getMode(context: Context): Int {
        val mode = Prefs.sp(context).getInt(Prefs.KEY_MODE, Prefs.MODE_LIGHT)
        return if (mode in Prefs.MODE_LIGHT..Prefs.MODE_SYSTEM) mode else Prefs.MODE_LIGHT
    }

    fun setMode(context: Context, mode: Int) {
        if (mode !in Prefs.MODE_LIGHT..Prefs.MODE_SYSTEM) return
        Prefs.sp(context).edit().putInt(Prefs.KEY_MODE, mode).apply()
    }

    /** 当前是否使用深色：浅色 / 深色由用户选择决定，只有「系统」才读取系统的深色开关。 */
    fun isDark(context: Context): Boolean = isDarkForMode(getMode(context), isSystemNight(context))

    /** 纯函数：给定模式和系统是否处于深色，返回最终是否深色。 */
    fun isDarkForMode(mode: Int, systemNight: Boolean): Boolean = when (mode) {
        Prefs.MODE_DARK -> true
        Prefs.MODE_SYSTEM -> systemNight
        else -> false
    }

    fun isSystemNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    // ---------- 其它偏好 ----------

    fun isOcrEnabled(context: Context): Boolean = Prefs.sp(context).getBoolean(Prefs.KEY_OCR_ENABLED, true)

    fun setOcrEnabled(context: Context, enabled: Boolean) {
        Prefs.sp(context).edit().putBoolean(Prefs.KEY_OCR_ENABLED, enabled).apply()
    }

    fun getCodeStyle(context: Context): Int {
        val s = Prefs.sp(context).getInt(Prefs.KEY_CODE_STYLE, Prefs.STYLE_PLAIN)
        return if (s in Prefs.STYLE_PLAIN..Prefs.STYLE_SOFT) s else Prefs.STYLE_PLAIN
    }

    fun setCodeStyle(context: Context, style: Int) {
        if (style !in Prefs.STYLE_PLAIN..Prefs.STYLE_SOFT) return
        Prefs.sp(context).edit().putInt(Prefs.KEY_CODE_STYLE, style).apply()
    }

    fun getCustomLabel(context: Context): String = Prefs.sp(context).getString(Prefs.KEY_CUSTOM_LABEL, "") ?: ""

    fun setCustomLabel(context: Context, label: String) {
        Prefs.sp(context).edit().putString(Prefs.KEY_CUSTOM_LABEL, label.trim()).apply()
    }

    fun isWidgetShowPending(context: Context): Boolean = Prefs.sp(context).getBoolean(Prefs.KEY_WIDGET_PENDING, true)

    fun isWidgetShowAddress(context: Context): Boolean = Prefs.sp(context).getBoolean(Prefs.KEY_WIDGET_ADDRESS, true)

    // ---------- 取件卡片显示的信息（取件码永远显示） ----------

    /** 当前卡片信息位掩码（Prefs.INFO_* 的组合），默认四项全开。 */
    fun getCardInfo(context: Context): Int = Prefs.sp(context).getInt(Prefs.KEY_CARD_INFO, Prefs.INFO_ALL) and Prefs.INFO_ALL

    fun setCardInfo(context: Context, mask: Int) {
        Prefs.sp(context).edit().putInt(Prefs.KEY_CARD_INFO, mask and Prefs.INFO_ALL).apply()
    }

    // ---------- 主题 / 系统栏 ----------

    /**
     * 按当前模式设置主题并叠加对应调色板。必须在 super.onCreate() 之前调用。
     */
    fun applyTheme(activity: Activity) {
        val dark = isDark(activity)
        activity.setTheme(if (dark) R.style.AppTheme_Dark else R.style.AppTheme_Light)
        activity.theme.applyStyle(
            if (dark) R.style.ThemeOverlay_ParcelHub_Dark else R.style.ThemeOverlay_ParcelHub_Light,
            true
        )
    }

    /** 设置某个窗口里的系统栏图标是否为深色（用于浅色背景）。 */
    fun setLightBars(window: Window, light: Boolean) {
        // 先确保 DecorView 已经创建（在 setContentView 之前调用也不会空指针）
        val decor = window.decorView
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller: WindowInsetsController? = window.insetsController
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            controller?.setSystemBarsAppearance(if (light) mask else 0, mask)
        } else {
            var flags = decor.systemUiVisibility
            flags = if (light) {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            } else {
                flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                flags = if (light) {
                    flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                } else {
                    flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                }
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }
    }
}
