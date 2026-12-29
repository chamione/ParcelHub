package com.parcelhub.app.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import com.parcelhub.app.MainActivity
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.data.Prefs
import java.util.Calendar

/**
 * 未取件定时提醒：每天在设定时间检查本机是否还有「待取」记录，有就发一条本地通知。
 * - 平时模式（默认 18:00）与休假模式（默认 10:00）各自保存提醒时间，可随时切换；
 * - 用 AlarmManager 的 setAndAllowWhileIdle 定时（不需要精确闹钟权限，系统可能延迟几分钟）；
 * - 设备重启后由 [ReminderReceiver] 的 BOOT_COMPLETED 重新安排；所有设置只存本机 SharedPreferences。
 */
object ReminderManager {

    private const val CHANNEL_ID = "parcel_reminder"
    private const val NOTIFY_ID = 2001
    private const val REQ_ALARM = 2001
    private const val REQ_OPEN = 2002

    fun isEnabled(context: Context): Boolean = Prefs.sp(context).getBoolean(Prefs.KEY_REMINDER_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        Prefs.sp(context).edit().putBoolean(Prefs.KEY_REMINDER_ENABLED, enabled).apply()
        if (enabled) scheduleNext(context) else cancel(context)
    }

    /** 0 平时 / 1 休假。 */
    fun getMode(context: Context): Int {
        val m = Prefs.sp(context).getInt(Prefs.KEY_REMINDER_MODE, Prefs.REMINDER_NORMAL)
        return if (m == Prefs.REMINDER_HOLIDAY) Prefs.REMINDER_HOLIDAY else Prefs.REMINDER_NORMAL
    }

    fun setMode(context: Context, mode: Int) {
        Prefs.sp(context).edit().putInt(Prefs.KEY_REMINDER_MODE, if (mode == Prefs.REMINDER_HOLIDAY) Prefs.REMINDER_HOLIDAY else Prefs.REMINDER_NORMAL).apply()
        if (isEnabled(context)) scheduleNext(context)
    }

    /** 当前模式下每天的提醒时间（从 0 点起的分钟数）。 */
    fun getTimeMinutes(context: Context, mode: Int = getMode(context)): Int {
        val key = if (mode == Prefs.REMINDER_HOLIDAY) Prefs.KEY_REMINDER_HOLIDAY_MIN else Prefs.KEY_REMINDER_NORMAL_MIN
        val def = if (mode == Prefs.REMINDER_HOLIDAY) Prefs.REMINDER_DEFAULT_HOLIDAY_MIN else Prefs.REMINDER_DEFAULT_NORMAL_MIN
        return Prefs.sp(context).getInt(key, def).coerceIn(0, 23 * 60 + 59)
    }

    fun setTimeMinutes(context: Context, mode: Int, minutes: Int) {
        val key = if (mode == Prefs.REMINDER_HOLIDAY) Prefs.KEY_REMINDER_HOLIDAY_MIN else Prefs.KEY_REMINDER_NORMAL_MIN
        Prefs.sp(context).edit().putInt(key, minutes.coerceIn(0, 23 * 60 + 59)).apply()
        if (isEnabled(context)) scheduleNext(context)
    }

    fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** 纯函数：下一次提醒的时间戳（今天还没到点就是今天，否则明天）。 */
    fun nextTrigger(now: Long, minutesOfDay: Int): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
        c.set(Calendar.MINUTE, minutesOfDay % 60)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    private fun alarmIntent(context: Context): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ALARM)
        return PendingIntent.getBroadcast(context, REQ_ALARM, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** 按当前模式安排下一次提醒。 */
    fun scheduleNext(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val at = nextTrigger(System.currentTimeMillis(), getTimeMinutes(context))
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context)) }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(alarmIntent(context)) }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val ch = NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            nm.createNotificationChannel(ch)
        }
    }

    /** 立即发一条提醒通知（定时到点时由 [ReminderReceiver] 调用）。 */
    fun showReminderNotification(context: Context) {
        val pending = ParcelStore.pending(context)
        if (pending.isEmpty()) return
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val open = Intent().apply {
            component = ComponentName(context.packageName, MainActivity::class.java.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(context, REQ_OPEN, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val first = pending.sortedBy { it.createdAt }.first()
        val title = context.getString(R.string.reminder_notify_title, pending.size)
        val firstLine = if (first.displayShort.isNotBlank()) "【${first.displayShort}】${first.code}" else first.code
        val text = if (pending.size > 1) context.getString(R.string.reminder_notify_text_more, firstLine, pending.size - 1) else firstLine
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, CHANNEL_ID) else @Suppress("DEPRECATION") Notification.Builder(context)
        val n = builder
            .setSmallIcon(R.drawable.ic_notify_parcel)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        runCatching { nm.notify(NOTIFY_ID, n) }
    }
}
