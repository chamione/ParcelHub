package com.parcelhub.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context

/** 刷新桌面上所有 ParcelHub 小组件；没有放置小组件时什么都不做。 */
object WidgetUpdater {

    fun refresh(context: Context) {
        val ids = ParcelWidgetProvider.ids(context)
        if (ids.isEmpty()) return
        val mgr = AppWidgetManager.getInstance(context) ?: return
        for (id in ids) {
            mgr.updateAppWidget(id, WidgetViews.build(context))
        }
    }
}
