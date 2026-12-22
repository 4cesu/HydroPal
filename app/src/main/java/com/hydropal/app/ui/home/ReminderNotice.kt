package com.hydropal.app.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hydropal.app.reminders.ReminderNotifier
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.QuietButton

/** Whether Android lets us show reminders. Rechecked when returning from the system settings. */
@Composable
fun rememberNotificationsAllowed(): Boolean {
    val context = LocalContext.current
    val notifier = remember(context) { ReminderNotifier(context) }
    var allowed by remember { mutableStateOf(notifier.canShow()) }
    LifecycleResumeEffect(notifier) {
        allowed = notifier.canShow()
        onPauseOrDispose {}
    }
    return allowed
}

fun openNotificationSettings(context: Context) {
    context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
}

/** Returns an action that turns reminders on, asking Android first or opening its settings if it said no. */
@Composable
fun rememberTurnOnReminders(onTurnedOn: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Also when only the reminder channel is switched off, which Android does not ask about.
        if (!ReminderNotifier(context).canShow()) openNotificationSettings(context)
    }
    return {
        onTurnedOn()
        val allowed = ReminderNotifier(context).canShow()
        when {
            allowed -> Unit
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> openNotificationSettings(context)
        }
    }
}

@Composable
fun RemindersOffCard(blockedByAndroid: Boolean, onTurnOn: () -> Unit, onHide: () -> Unit) {
    Panel(Modifier.padding(top = 14.dp)) {
        Column {
            Text("Reminders are off", style = MaterialTheme.typography.titleMedium)
            Text(
                if (blockedByAndroid) "Android is blocking notifications from HydroPal." else "I can't tell you when to drink.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row {
                QuietButton("Turn on", onTurnOn)
                QuietButton("Hide", onHide)
            }
        }
    }
}
