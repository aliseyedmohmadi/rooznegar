package ir.rooznegar.planner.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ir.rooznegar.planner.core.Jalali
import ir.rooznegar.planner.core.Loc
import ir.rooznegar.planner.model.AppData
import ir.rooznegar.planner.model.FormatHelper
import java.util.Calendar

object ReminderScheduler {
    private const val PREFS_NAME = "rz_scheduled_reminders"
    private const val KEY_REQ_CODES = "req_codes"

    private fun reqCodeForTask(taskId: String): Int =
        (taskId.hashCode() and 0x7FFFFFFF) % 100000 + 2000

    fun rescheduleAll(context: Context, data: AppData) {
        val enabled = data.getSetting("reminders_enabled", "1") == "1"
        val leadMin = data.getIntSetting("reminder_lead_minutes", 10, 0, 120)
        val lang = data.getSetting("language", "fa")
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val oldCodes = prefs.getStringSet(KEY_REQ_CODES, emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

        val today = Jalali.todayIso()
        val nowMs = System.currentTimeMillis()

        val upcoming = if (!enabled) {
            emptyList()
        } else {
            data.tasks
                .filter { !it.isDone && it.type == "hourly" && FormatHelper.isValidTimeHHmm(it.startTime) && it.date >= today }
                .sortedWith(compareBy({ it.date }, { it.startTime ?: "99:99" }, { it.id }))
                .mapNotNull { task ->
                    val cal = Jalali.parseIso(task.date)
                    val parts = task.startTime!!.split(":")
                    cal.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                    cal.set(Calendar.MINUTE, parts[1].toInt())
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.add(Calendar.MINUTE, -leadMin)
                    val triggerMs = cal.timeInMillis
                    if (triggerMs > nowMs + 5000L) task to triggerMs else null
                }
                .take(50)
        }

        val newCodes = mutableSetOf<Int>()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        upcoming.forEach { (task, triggerMs) ->
            val reqCode = reqCodeForTask(task.id)
            newCodes.add(reqCode)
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
            try {
                if (canExact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                }
            } catch (_: SecurityException) {
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                } catch (_: Exception) {
                }
            }
        }

        // Cancel every previously scheduled alarm that is no longer active (deleted/done/past/converted)
        (oldCodes - newCodes).forEach { staleCode ->
            val cancelIntent = Intent(context, ReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context, staleCode, cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }

        prefs.edit().putStringSet(KEY_REQ_CODES, newCodes.map { it.toString() }.toSet()).apply()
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
