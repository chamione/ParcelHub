package com.parcelhub.app.widget

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.parcelhub.app.MainActivity
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.data.StatsCalc
import java.util.Calendar

/**
 * 桌面小组件的 RemoteViews 构建。
 *
 * 与参考截图一致：暖橙 → 玫红渐变的圆角卡片，顶部左侧「☀/☾ · 星期」，右侧「今日新增 N 件」，
 * 下面最多两行待取件（空心圆圈 + 【驿站】取件码 + 地址），底部是「打开 ParcelHub」按钮。
 * 是否显示取件内容、是否显示地址由设置页里的两个开关决定；没有待取件时显示空状态。
 */
object WidgetViews {

    private val WEEKDAYS = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

    fun build(context: Context, now: Long = System.currentTimeMillis()): RemoteViews {
        val sp = Prefs.sp(context)
        val showPending = sp.getBoolean(Prefs.KEY_WIDGET_PENDING, true)
        val showAddress = sp.getBoolean(Prefs.KEY_WIDGET_ADDRESS, true)
        val parcels = ParcelStore.load(context)
        val pending = parcels.filter { !it.taken }.sortedByDescending { it.createdAt }
        val todayAdded = parcels.count { it.createdAt >= StatsCalc.dayStart(now) }

        val views = RemoteViews(context.packageName, R.layout.widget_layout)
        views.setTextViewText(R.id.widget_weather, "${if (isDay(now)) "☀ " else "☾ "}${if (isDay(now)) context.getString(R.string.widget_sun) else context.getString(R.string.widget_moon)} · ${weekdayOf(now)}")
        views.setTextViewText(R.id.widget_count, context.getString(R.string.widget_today, todayAdded))
        views.setOnClickPendingIntent(R.id.widget_root, openIntent(context))
        views.setOnClickPendingIntent(R.id.widget_open, openIntent(context))

        if (!showPending) {
            showEmpty(views, context.getString(R.string.widget_off_title), context.getString(R.string.widget_off_sub))
            return views
        }
        if (pending.isEmpty()) {
            showEmpty(views, context.getString(R.string.widget_empty_title), context.getString(R.string.widget_empty_sub))
            return views
        }

        showEmpty(views, "", "", visible = false)
        val slots = intArrayOf(R.id.widget_row_1, R.id.widget_row_2)
        val codeIds = intArrayOf(R.id.widget_code_1, R.id.widget_code_2)
        val addrIds = intArrayOf(R.id.widget_addr_1, R.id.widget_addr_2)
        for (i in slots.indices) {
            val p = pending.getOrNull(i)
            if (p == null) {
                views.setViewVisibility(slots[i], android.view.View.GONE)
                continue
            }
            views.setViewVisibility(slots[i], android.view.View.VISIBLE)
            val prefix = if (p.shortName.isNotBlank()) "【${p.shortName}】" else ""
            views.setTextViewText(codeIds[i], prefix + p.code)
            val addr = p.displayStation
            if (showAddress && addr.isNotBlank()) {
                views.setViewVisibility(addrIds[i], android.view.View.VISIBLE)
                views.setTextViewText(addrIds[i], "📍 $addr")
            } else {
                views.setViewVisibility(addrIds[i], android.view.View.GONE)
            }
        }
        if (pending.size > 2) {
            views.setViewVisibility(R.id.widget_more, android.view.View.VISIBLE)
            views.setTextViewText(R.id.widget_more, context.getString(R.string.widget_more, pending.size - 2))
        } else {
            views.setViewVisibility(R.id.widget_more, android.view.View.GONE)
        }
        return views
    }

    private fun showEmpty(views: RemoteViews, title: String, sub: String, visible: Boolean = true) {
        val v = if (visible) android.view.View.VISIBLE else android.view.View.GONE
        views.setViewVisibility(R.id.widget_title, v)
        views.setViewVisibility(R.id.widget_sub, v)
        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_sub, sub)
        views.setViewVisibility(R.id.widget_row_1, android.view.View.GONE)
        views.setViewVisibility(R.id.widget_row_2, android.view.View.GONE)
        views.setViewVisibility(R.id.widget_more, android.view.View.GONE)
    }

    private fun openIntent(context: Context): PendingIntent {
        val intent = Intent().apply {
            component = ComponentName(context.packageName, MainActivity::class.java.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 404, intent, flags)
    }

    fun weekdayOf(now: Long): String {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        return WEEKDAYS[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    /** 「晴/夜 · 周X」里的后半段供界面复用。 */
    fun weatherLine(context: Context, now: Long): String {
        val w = if (isDay(now)) context.getString(R.string.widget_sun) else context.getString(R.string.widget_moon)
        return "$w · ${weekdayOf(now)}"
    }

    fun isDay(now: Long): Boolean {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        val h = c.get(Calendar.HOUR_OF_DAY)
        return h in 6..18
    }
}
