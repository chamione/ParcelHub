package com.parcelhub.app.ui.settings

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.parcelhub.app.theme.Palette

/** 设置页的页面栈：空栈 = 设置中心首页。 */
class SettingsNavigator(private val activity: SettingsActivity) {
    private val stack = ArrayDeque<SettingsPage>()
    val current: SettingsPage? get() = stack.lastOrNull()

    fun open(page: SettingsPage) {
        stack.addLast(page)
        render(forward = true)
    }

    /** 返回上一级；已在设置中心首页时返回 false（调用方应关闭设置页）。 */
    fun back(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeLast()
        render(forward = false)
        return true
    }

    fun refresh() {
        render(forward = null)
    }

    /** 清空页面栈回到设置中心首页（不带动画）。 */
    fun resetToHub() {
        stack.clear()
        render(forward = null)
    }

    /** 换了浅色 / 深色主题后：重新套用主题、系统栏图标，再重建当前页面。 */
    fun rebuildForTheme() {
        activity.applyThemeNow()
        render(forward = null)
    }

    /**
     * 页面切换动画（单层、不重叠）：
     * - [forward] = true：新页面（不透明背景）从右侧滑入盖住旧页面，结束后移除旧页面；
     * - false：旧页面在上层向右滑出，露出已经铺在下面的上一级页面；
     * - null：原地重建，直接替换。
     */
    private fun render(forward: Boolean?) {
        val host: SettingsHost = activity
        val pal = Palette.of(activity)
        val page = current
        val view: View = if (page == null) {
            SettingsHubPage(activity, pal, host, this).build()
        } else {
            buildSettingsPage(activity, pal, host, page, this)
        }
        val holder = activity.contentHolder
        val old = holder.getChildAt(0)
        if (old == null) {
            holder.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            return
        }
        val w = activity.resources.displayMetrics.widthPixels.toFloat()
        val full = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        when (forward) {
            true -> {
                holder.addView(view, full)
                view.translationX = w
                view.animate().translationX(0f).setDuration(260).withEndAction { holder.removeView(old) }.start()
            }
            false -> {
                holder.addView(view, 0, full)
                old.animate().translationX(w).setDuration(220).withEndAction { holder.removeView(old) }.start()
            }
            null -> {
                holder.removeView(old)
                holder.addView(view, full)
            }
        }
    }
}

private fun buildSettingsPage(activity: Activity, pal: Palette, host: SettingsHost, page: SettingsPage, nav: SettingsNavigator): View = when (page) {
    SettingsPage.CAPTURE -> CaptureSettingsPage(activity, pal, host, nav).build()
    SettingsPage.APPEARANCE -> AppearanceSettingsPage(activity, pal, host, nav).build()
    SettingsPage.REMINDER -> ReminderSettingsPage(activity, pal, host, nav).build()
    SettingsPage.ENTRIES -> EntriesSettingsPage(activity, pal, host, nav).build()
    SettingsPage.DATA -> DataSettingsPage(activity, pal, host, nav).build()
}
