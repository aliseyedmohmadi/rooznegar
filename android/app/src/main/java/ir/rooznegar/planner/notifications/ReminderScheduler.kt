package ir.rooznegar.planner.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.FormatHelper
import java.util.Calendar
import kotlin.math.abs

object ReminderScheduler {
    fun rescheduleAll(context: Context, data: AppData) {
        val enabled = data.getSetting("reminders_enabled", "1") == "1"
        val leadMin = data.getIntSetting("reminder_lead_minutes", 10, 0, 120)
        val lang = data.getSetting("language", "fa")
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val today = Jalali.todayIso()
        val nowMs = System.currentTimeMillis()

        data.tasks
            .filter { it.type == "hourly" && FormatHelper.isValidTimeHHmm(it.startTime) && it.date >= today }
            .take(50)
            .forEach { task ->
                val reqCode = abs(task.id.hashCode()) % 100000 + 2000
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    putExtra(ReminderReceiver.EXTRA_NOTIF_ID, reqCode)
                    putExtra(
                        ReminderReceiver.EXTRA_TITLE,
                        Loc.t(lang, "یادآور کار ساعتی", "Scheduled Task Reminder")
                    )
                    putExtra(
                        ReminderReceiver.EXTRA_BODY,
                        "${task.title} (${Loc.digits(lang, task.startTime ?: "")})"
                    )
                }
                val pi = PendingIntent.getBroadcast(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                if (!enabled || task.isDone) {
                    am.cancel(pi)
                    return@forEach
                }
                val cal = Jalali.parseIso(task.date)
                val parts = task.startTime!!.split(":")
                cal.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                cal.set(Calendar.MINUTE, parts[1].toInt())
                cal.set(Calendar.SECOND, 0)
                cal.add(Calendar.MINUTE, -leadMin)
                val triggerMs = cal.timeInMillis
                if (triggerMs > nowMs + 5000L) {
                    try {
                        am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                    } catch (_: SecurityException) {
                    }
                } else {
                    am.cancel(pi)
                }
            }
    }

    fun showImmediate(context: Context, title: String, body: String, id: Int = 9001) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ReminderReceiver.ensureChannel(nm)
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_BODY, body)
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, id)
        }
        context.sendBroadcast(intent)
    }
}
