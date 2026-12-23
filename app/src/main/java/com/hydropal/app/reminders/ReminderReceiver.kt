package com.hydropal.app.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hydropal.app.container
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Handles the alarm, the notification buttons, and system events that clear or shift alarms. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        val pending = goAsync()
        container.scope.launch {
            try {
                when (intent.action) {
                    ACTION_ALARM -> {
                        container.reminders.onAlarm()
                        container.widget.update()
                    }
                    ACTION_ADD -> container.reminders.addUsualCup()
                    ACTION_SNOOZE -> {
                        container.reminders.snooze()
                        container.widget.update()
                    }
                    else -> container.refreshOutsideApp() // Restart, app update, clock, time zone or exact alarm change.
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not handle ${intent.action}", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "HydroPalReminder"
        const val ACTION_ALARM = "com.hydropal.app.REMINDER_ALARM"
        const val ACTION_ADD = "com.hydropal.app.REMINDER_ADD"
        const val ACTION_SNOOZE = "com.hydropal.app.REMINDER_SNOOZE"

        fun pendingIntent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
