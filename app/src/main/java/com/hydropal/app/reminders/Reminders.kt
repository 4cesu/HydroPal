package com.hydropal.app.reminders

import android.app.AlarmManager
import android.content.Context
import com.hydropal.app.data.Hydration
import com.hydropal.app.data.TimeSource
import com.hydropal.app.data.Today
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.ReminderState
import com.hydropal.app.domain.nextReminder
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps exactly one alarm set for the next reminder. The rules themselves are in the domain package. */
class Reminders(
    private val context: Context,
    private val hydration: Hydration,
    private val store: ReminderStore,
    private val notifier: ReminderNotifier,
    private val time: TimeSource,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()
    private val _nextAt = MutableStateFlow<Instant?>(null)

    /** Null when no reminder is planned. */
    val nextAt: StateFlow<Instant?> = _nextAt.asStateFlow()

    /** Call after anything that could change the next reminder. */
    suspend fun reschedule() = mutex.withLock { plan(hydration.observeToday().first()) }

    suspend fun onAlarm() = mutex.withLock {
        val today = hydration.observeToday().first()
        val history = refreshed(today) ?: return@withLock plan(today)
        // The alarm may be out of date, for example when something was logged a moment ago.
        val isDue = !today.goalMet && next(today, history) <= time.now().plus(EARLY_ALARM_TOLERANCE)
        if (isDue && notifier.canShow()) {
            notifier.show(today)
            store.save(
                history.copy(lastShownAt = time.now(), snoozedUntil = null, unanswered = history.unanswered + 1),
            )
        } else if (isDue) {
            // Notifications are blocked. Move on without counting it as ignored.
            store.save(history.copy(lastShownAt = time.now(), snoozedUntil = null))
        }
        plan(today)
    }

    suspend fun addUsualCup() {
        notifier.hide()
        hydration.log(DrinkType.WATER, hydration.settings.first().cupMl)
    }

    suspend fun snooze() {
        notifier.hide()
        mutex.withLock {
            store.save(store.read().copy(snoozedUntil = time.now().plus(SNOOZE), unanswered = 0))
            plan(hydration.observeToday().first())
        }
    }

    suspend fun showTest() = notifier.show(hydration.observeToday().first())

    private suspend fun plan(today: Today) {
        val intent = ReminderReceiver.pendingIntent(context, ReminderReceiver.ACTION_ALARM)
        val history = refreshed(today)
        if (history == null) {
            alarms.cancel(intent)
            notifier.hide()
            _nextAt.value = null
            return
        }
        val next = next(today, history)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), intent)
        _nextAt.value = next
    }

    /** Brings the history up to date with what was drunk since. Null when reminders are off. */
    private suspend fun refreshed(today: Today): ReminderHistory? {
        val saved = store.read()
        if (!today.settings.remindersOn || !today.settings.onboardingDone) {
            if (saved != ReminderHistory()) store.save(ReminderHistory())
            return null
        }
        val lastShown = saved.lastShownAt
        val drank = lastShown != null && today.drinks.any { it.time > lastShown }
        if (drank || today.goalMet) notifier.hide()
        val current = saved.copy(
            enabledAt = saved.enabledAt ?: time.now(),
            snoozedUntil = saved.snoozedUntil.takeUnless { drank },
            unanswered = if (drank) 0 else saved.unanswered,
        )
        if (current != saved) store.save(current)
        return current
    }

    private fun next(today: Today, history: ReminderHistory): Instant = nextReminder(
        ReminderState(
            now = time.now(),
            zone = time.zone(),
            schedule = today.settings.schedule,
            goalMl = today.goalMl,
            cupMl = today.settings.cupMl,
            drinksToday = today.drinks,
            lastReminderAt = history.lastShownAt,
            enabledAt = history.enabledAt,
            // The newest reminder may still be answered, so it does not count as ignored yet.
            ignoredInARow = (history.unanswered - 1).coerceAtLeast(0),
            snoozedUntil = history.snoozedUntil,
        ),
    )

    private companion object {
        val SNOOZE: Duration = Duration.ofMinutes(15)
        val EARLY_ALARM_TOLERANCE: Duration = Duration.ofMinutes(1)
    }
}
