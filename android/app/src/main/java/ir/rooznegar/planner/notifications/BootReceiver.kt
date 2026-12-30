package ir.rooznegar.planner.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.rooznegar.planner.data.Storage
import ir.rooznegar.planner.widget.RooznegarWidgetProvider

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                val pending = goAsync()
                Thread {
                    try {
                        val data = Storage.load(context)
                        ReminderScheduler.rescheduleAll(context, data)
                        RooznegarWidgetProvider.refreshAll(context)
                        RooznegarWidgetProvider.scheduleAutoRefresh(context)
                    } catch (_: Exception) {
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
        }
    }
}
