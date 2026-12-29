package com.parcelhub.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context

/**
 * 桌面小组件：展示最新的待取件与取件码，点一下打开 ParcelHub。
 * 真正的 RemoteViews 由 [WidgetViews] 构建；数据变化时由 [WidgetUpdater] 主动刷新。
 */
class ParcelWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds == null) return
        for (widgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, WidgetViews.build(context))
        }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.refresh(context)
    }

    companion object {
        fun ids(context: Context): IntArray {
            val mgr = AppWidgetManager.getInstance(context) ?: return IntArray(0)
            return mgr.getAppWidgetIds(ComponentName(context, ParcelWidgetProvider::class.java)) ?: IntArray(0)
        }
    }
}
