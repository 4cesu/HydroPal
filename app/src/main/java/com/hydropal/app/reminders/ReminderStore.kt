package com.hydropal.app.reminders

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Instant
import kotlinx.coroutines.flow.first

/** What happened with recent reminders. [unanswered] counts reminders shown since the last reaction. */
data class ReminderHistory(
    val enabledAt: Instant? = null,
    val lastShownAt: Instant? = null,
    val snoozedUntil: Instant? = null,
    val unanswered: Int = 0,
)

class ReminderStore(private val store: DataStore<Preferences>) {
    suspend fun read(): ReminderHistory {
        val saved = store.data.first()
        return ReminderHistory(
            enabledAt = saved[ENABLED_AT]?.let(Instant::ofEpochMilli),
            lastShownAt = saved[LAST_SHOWN_AT]?.let(Instant::ofEpochMilli),
            snoozedUntil = saved[SNOOZED_UNTIL]?.let(Instant::ofEpochMilli),
            unanswered = saved[UNANSWERED] ?: 0,
        )
    }

    suspend fun save(history: ReminderHistory) {
        store.edit { saved ->
            history.enabledAt?.let { saved[ENABLED_AT] = it.toEpochMilli() } ?: saved.remove(ENABLED_AT)
            history.lastShownAt?.let { saved[LAST_SHOWN_AT] = it.toEpochMilli() } ?: saved.remove(LAST_SHOWN_AT)
            history.snoozedUntil?.let { saved[SNOOZED_UNTIL] = it.toEpochMilli() } ?: saved.remove(SNOOZED_UNTIL)
            saved[UNANSWERED] = history.unanswered
        }
    }

    private companion object {
        val ENABLED_AT = longPreferencesKey("reminder_enabled_at")
        val LAST_SHOWN_AT = longPreferencesKey("reminder_last_shown_at")
        val SNOOZED_UNTIL = longPreferencesKey("reminder_snoozed_until")
        val UNANSWERED = intPreferencesKey("reminder_unanswered")
    }
}
