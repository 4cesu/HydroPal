package com.hydropal.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hydropal.app.data.ThemeChoice
import com.hydropal.app.data.Today
import com.hydropal.app.ui.home.DrinkEditor
import com.hydropal.app.ui.home.HomeScreen
import com.hydropal.app.ui.home.RemindersOffCard
import com.hydropal.app.ui.home.TodayPane
import com.hydropal.app.ui.home.TodayScreen
import com.hydropal.app.ui.home.rememberNotificationsAllowed
import com.hydropal.app.ui.home.rememberTurnOnReminders
import com.hydropal.app.ui.onboarding.OnboardingScreen
import com.hydropal.app.ui.settings.UpdateCard
import com.hydropal.app.ui.theme.HydroPalTheme
import com.hydropal.app.ui.theme.hydroColors
import com.hydropal.app.ui.theme.isDark

internal val TWO_PANE_WIDTH = 840.dp

@Composable
fun HydroPalApp(onDarkChanged: @Composable (Boolean) -> Unit = {}, viewModel: AppViewModel = viewModel(factory = AppViewModel.Factory)) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val dark = isDark(settings?.theme ?: ThemeChoice.SYSTEM)
    onDarkChanged(dark)

    HydroPalTheme(dark) {
        CompositionLocalProvider(LocalContentColor provides hydroColors.ink) {
            Box(Modifier.fillMaxSize().background(hydroColors.background)) {
                val loadedSettings = settings
                val loadedToday = today
                when {
                    loadedSettings == null -> Unit
                    !loadedSettings.onboardingDone -> OnboardingScreen(loadedSettings, viewModel::changeSettings)
                    loadedToday != null -> MainShell(loadedToday, viewModel)
                }
            }
        }
    }
}

@Composable
internal fun HomeTab(today: Today, viewModel: AppViewModel) {
    val justLogged by viewModel.justLogged.collectAsStateWithLifecycle()
    val nextReminder by viewModel.nextReminder.collectAsStateWithLifecycle()
    val update by viewModel.updater.state.collectAsStateWithLifecycle()
    val allowed = rememberNotificationsAllowed()
    val turnOnReminders = rememberTurnOnReminders { viewModel.changeSettings { it.copy(remindersOn = true) } }
    var showToday by rememberSaveable { mutableStateOf(false) }

    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    DrinkEditor(editingId, today.drinks, today.settings.volumeUnit, viewModel::update, viewModel::delete) { editingId = null }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoPane = maxWidth >= TWO_PANE_WIDTH
        if (showToday && !twoPane) {
            BackHandler { showToday = false }
            TodayScreen(today, { editingId = it }, { showToday = false })
            return@BoxWithConstraints
        }
        Row {
            HomeScreen(
                today = today,
                justLogged = justLogged,
                onLog = viewModel::log,
                onUndo = viewModel::undo,
                onUndoExpired = viewModel::undoExpired,
                onOpenToday = if (twoPane) null else ({ showToday = true }),
                modifier = Modifier.weight(1f),
                nextReminder = nextReminder.takeIf { allowed },
                notice = {
                    // One card at a time, so the add buttons stay in view.
                    val off = !allowed || !today.settings.remindersOn
                    if (update.hasRelease) {
                        UpdateCard(viewModel.updater, Modifier.padding(top = 14.dp))
                    } else if (off && !today.settings.hideReminderCard) {
                        RemindersOffCard(
                            blockedByAndroid = today.settings.remindersOn,
                            onTurnOn = turnOnReminders,
                            onHide = { viewModel.changeSettings { it.copy(hideReminderCard = true) } },
                        )
                    }
                },
            )
            if (twoPane) TodayPane(today, { editingId = it }, Modifier.width(380.dp).fillMaxHeight())
        }
    }
}
