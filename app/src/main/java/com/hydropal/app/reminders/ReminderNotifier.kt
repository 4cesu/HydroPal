package com.hydropal.app.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.hydropal.app.MainActivity
import com.hydropal.app.R
import com.hydropal.app.data.Today

/** Shows and removes the one reminder notification. */
class ReminderNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun canShow(): Boolean {
        createChannel()
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID).importance != NotificationManager.IMPORTANCE_NONE
    }

    fun show(today: Today) {
        createChannel()
        val unit = today.settings.volumeUnit
        val name = today.settings.nickname
        val cups = today.cupsLeft
        val text = when {
            today.goalMet -> "You reached your goal today. Nice work."
            cups == 1 -> "${unit.format(today.leftMl)} to go. That's 1 cup."
            else -> "${unit.format(today.leftMl)} to go. That's $cups cups."
        }
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(if (name.isBlank()) "Time for a sip" else "Time for a sip, $name")
            .setContentText(text)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .addAction(action("Add ${unit.format(today.settings.cupMl)}", ReminderReceiver.ACTION_ADD))
            .addAction(action("Snooze 15 min", ReminderReceiver.ACTION_SNOOZE))
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun hide() = manager.cancel(NOTIFICATION_ID)

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Drink reminders", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Tells you when it is time for a drink"
        manager.createNotificationChannel(channel)
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(title: String, action: String): Notification.Action =
        Notification.Action.Builder(null, title, ReminderReceiver.pendingIntent(context, action)).build()

    companion object {
        const val CHANNEL_ID = "reminders"
        const val NOTIFICATION_ID = 1
    }
}
