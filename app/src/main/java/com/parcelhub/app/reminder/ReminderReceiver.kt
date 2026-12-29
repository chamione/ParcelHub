package com.parcelhub.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 定时提醒的广播接收器：到点检查待取件并发通知，然后安排下一天；开机后恢复定时。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_ALARM -> {
                if (!ReminderManager.isEnabled(context)) return
                ReminderManager.showReminderNotification(context)
                ReminderManager.scheduleNext(context)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                if (ReminderManager.isEnabled(context)) ReminderManager.scheduleNext(context)
            }
        }
    }

    companion object {
        const val ACTION_ALARM = "com.parcelhub.app.action.REMINDER_ALARM"
    }
}
