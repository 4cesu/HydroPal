package com.hydropal.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.provider.Settings.EXTRA_CHANNEL_ID
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hydropal.app.BuildConfig
import com.hydropal.app.data.Settings
import com.hydropal.app.data.ThemeChoice
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.domain.WeightUnit
import com.hydropal.app.reminders.ReminderNotifier
import com.hydropal.app.ui.AppViewModel
import com.hydropal.app.ui.components.ChipRow
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.ScreenTitle
import com.hydropal.app.ui.components.TimeRow
import com.hydropal.app.ui.components.label
import com.hydropal.app.ui.home.rememberNotificationsAllowed
import com.hydropal.app.ui.home.rememberTurnOnReminders
import com.hydropal.app.ui.onboarding.MEDICAL_NOTE
import com.hydropal.app.ui.onboarding.label
import com.hydropal.app.ui.onboarding.withVolumeUnit
import com.hydropal.app.ui.theme.hydroColors

@Composable
fun SettingsScreen(settings: Settings, viewModel: AppViewModel) {
    var editing by rememberSaveable { mutableStateOf<Editor?>(null) }
    var offerGoal by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(hydroColors.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ScreenTitle("Settings")
            Goal(settings) { editing = it }
            Profile(settings, { editing = it }, viewModel::changeSettings)
            RemindersGroup(settings, viewModel)
            Group("Units and theme") {
                ChipRow(VolumeUnit.entries, settings.volumeUnit, { it.label }, { unit ->
                    viewModel.changeSettings { it.withVolumeUnit(unit) }
                })
                ChipRow(WeightUnit.entries, settings.weightUnit, { it.label }, { unit ->
                    viewModel.changeSettings { it.copy(weightUnit = unit) }
                }, Modifier.padding(vertical = 8.dp))
                ChipRow(ThemeChoice.entries, settings.theme, { it.label }, { theme ->
                    viewModel.changeSettings { it.copy(theme = theme) }
                })
            }
            BackupGroup()
            About()
            DeleteEverything()
        }
    }

    editing?.let { editor ->
        SettingsEditor(
            editor,
            settings,
            onDismiss = { editing = null },
            onSave = { change ->
                editing = null
                viewModel.changeSettings(change)
                offerGoal = editor.changesSuggestedGoal
            },
        )
    }
    if (offerGoal && editing == null) {
        GoalOffer(settings, onDone = { offerGoal = false }, onAccept = {
            viewModel.changeSettings { it.copy(goalMl = it.calculatedGoal().totalMl, goalIsCustom = false) }
        })
    }
}

private val ThemeChoice.label: String get() = name.lowercase().replaceFirstChar(Char::uppercase)

@Composable
private fun Goal(settings: Settings, onEdit: (Editor) -> Unit) {
    val unit = settings.volumeUnit
    Group("Goal") {
        SettingRow("Daily goal", unit.format(settings.goalMl)) { onEdit(Editor.GOAL) }
        Line()
        SettingRow("Usual cup", unit.format(settings.cupMl)) { onEdit(Editor.CUP) }
    }
}

@Composable
private fun Profile(settings: Settings, onEdit: (Editor) -> Unit, onChange: ((Settings) -> Settings) -> Unit) {
    val weight = settings.weightUnit
    Group("About you") {
        SettingRow("Nickname", settings.nickname.ifBlank { "Not set" }) { onEdit(Editor.NICKNAME) }
        Line()
        SettingRow("Weight", "${weight.fromKg(settings.weightKg)} ${weight.label}") { onEdit(Editor.WEIGHT) }
        Line()
        SettingRow("Age", "${settings.age}") { onEdit(Editor.AGE) }
        Line()
        val sex = settings.sex?.takeIf { it != Sex.UNSPECIFIED }?.label ?: "Not set"
        SettingRow("Sex", sex) { onEdit(Editor.SEX) }
        Line()
        SettingRow("Activity", settings.activity?.label ?: "Not set") { onEdit(Editor.ACTIVITY) }
        Line()
        SettingRow("Climate", settings.climate?.label ?: "Not set") { onEdit(Editor.CLIMATE) }
        Line()
        TimeRow("I wake up at", settings.wake, { settings.copy(wake = it).hoursProblem() }) { time ->
            onChange { it.copy(wake = time) }
        }
        Line()
        TimeRow("I go to sleep at", settings.sleep, { settings.copy(sleep = it).hoursProblem() }) { time ->
            onChange { it.copy(sleep = time) }
        }
    }
}

@Composable
private fun RemindersGroup(settings: Settings, viewModel: AppViewModel) {
    val context = LocalContext.current
    val allowed = rememberNotificationsAllowed()
    val turnOn = rememberTurnOnReminders { viewModel.changeSettings { it.copy(remindersOn = true) } }
    val on = settings.remindersOn && allowed

    Group("Reminders") {
        Row(
            Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { wanted ->
                if (wanted) turnOn() else viewModel.changeSettings { it.copy(remindersOn = false) }
            }.heightIn(min = 58.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Remind me to drink", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(
                on, null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = hydroColors.teal, checkedThumbColor = hydroColors.card,
                    uncheckedTrackColor = hydroColors.background, uncheckedThumbColor = hydroColors.softInk,
                    uncheckedBorderColor = hydroColors.softInk,
                ),
            )
        }
        if (on) {
            Line()
            SettingRow("Send a test reminder", null) { viewModel.sendTestReminder() }
            Line()
            SettingRow("Sound and vibration", null) { openChannelSettings(context) }
            Line()
            SettingRow("Reminders arriving late or not at all?", null) { openAppSettings(context) }
            Note("Some phones stop apps to save battery. Open Battery on the next screen and allow HydroPal to run in the background.")
        }
    }
}

private fun openChannelSettings(context: Context) = context.startActivity(
    Intent(ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(EXTRA_CHANNEL_ID, ReminderNotifier.CHANNEL_ID),
)

private fun openAppSettings(context: Context) = context.startActivity(
    Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
)

@Composable
private fun About() {
    Group("About") {
        SettingRow("Version", BuildConfig.VERSION_NAME, onClick = null)
        Line()
        val lines = DrinkType.entries.groupBy { it.countsPercent }.entries.sortedByDescending { it.key }
            .joinToString("\n") { (percent, types) -> "$percent%: ${types.joinToString { it.label.lowercase() }}" }
        Text("How much each drink counts", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge)
        Note("$lines\nThese are our own estimates.")
        Note(MEDICAL_NOTE)
        Note("Everything you enter stays on this device. Lettering: Baloo 2, SIL Open Font License.")
    }
}

@Composable
internal fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title,
        Modifier.padding(start = 18.dp, top = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    Panel(content = content)
}

/** A row with a value. Not tappable when [onClick] is null. */
@Composable
internal fun SettingRow(
    label: String,
    value: String?,
    color: androidx.compose.ui.graphics.Color = hydroColors.ink,
    onClick: (() -> Unit)?,
) {
    val tap = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(tap).heightIn(min = 58.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = color, style = MaterialTheme.typography.bodyLarge)
        if (value != null) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = hydroColors.teal, textAlign = TextAlign.End)
        }
    }
}

@Composable
internal fun Line() = HorizontalDivider(color = hydroColors.line)

@Composable
internal fun Note(text: String, failed: Boolean = false) {
    Text(
        text,
        Modifier.padding(vertical = 6.dp),
        color = if (failed) hydroColors.danger else hydroColors.softInk,
        style = MaterialTheme.typography.bodyMedium,
    )
}
