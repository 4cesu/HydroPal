package com.hydropal.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hydropal.app.data.MAX_AGE
import com.hydropal.app.data.MAX_NICKNAME
import com.hydropal.app.data.MIN_AGE
import com.hydropal.app.data.Settings
import com.hydropal.app.domain.Activity
import com.hydropal.app.domain.Climate
import com.hydropal.app.domain.DRINK_AMOUNT_RANGE_ML
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.ui.components.ChoiceCard
import com.hydropal.app.ui.components.NumberStepper
import com.hydropal.app.ui.components.QuietButton
import com.hydropal.app.ui.onboarding.GoalSlider
import com.hydropal.app.ui.onboarding.detail
import com.hydropal.app.ui.onboarding.label
import com.hydropal.app.ui.onboarding.weightRange
import com.hydropal.app.ui.theme.hydroColors

enum class Editor(val changesSuggestedGoal: Boolean) {
    GOAL(false), CUP(false), NICKNAME(false), WEIGHT(true), AGE(false), SEX(true), ACTIVITY(true), CLIMATE(true),
}

@Composable
fun SettingsEditor(editor: Editor, settings: Settings, onDismiss: () -> Unit, onSave: ((Settings) -> Settings) -> Unit) {
    when (editor) {
        Editor.GOAL -> GoalDialog(settings, onDismiss, onSave)
        Editor.CUP -> CupDialog(settings, onDismiss, onSave)
        Editor.NICKNAME -> NicknameDialog(settings, onDismiss, onSave)
        Editor.WEIGHT -> {
            val unit = settings.weightUnit
            NumberDialog("Weight", unit.fromKg(settings.weightKg), weightRange(unit), 1, unit.label, onDismiss) { value ->
                onSave { it.copy(weightKg = unit.toKg(value)) }
            }
        }
        Editor.AGE -> NumberDialog("Age", settings.age, MIN_AGE..MAX_AGE, 1, "years", onDismiss) { value ->
            onSave { it.copy(age = value) }
        }
        Editor.SEX -> ChoiceDialog(
            "Sex", Sex.entries, settings.sex, { if (it == Sex.UNSPECIFIED) "Not set" else it.label }, { null }, onDismiss,
        ) { value -> onSave { it.copy(sex = value) } }
        Editor.ACTIVITY -> ChoiceDialog(
            "Activity", Activity.entries, settings.activity, { it.label }, { it.detail }, onDismiss,
        ) { value -> onSave { it.copy(activity = value) } }
        Editor.CLIMATE -> ChoiceDialog(
            "Climate", Climate.entries, settings.climate, { it.label }, { it.detail }, onDismiss,
        ) { value -> onSave { it.copy(climate = value) } }
    }
}

/** Asked after a profile change. The current goal, hand-set or not, is only replaced on a yes. */
@Composable
fun GoalOffer(settings: Settings, onDone: () -> Unit, onAccept: () -> Unit) {
    val suggested = settings.calculatedGoal().totalMl
    if (suggested == settings.goalMl) return
    val unit = settings.volumeUnit
    HydroDialog(
        "Change your goal too?",
        confirm = "Use ${unit.format(suggested)}",
        dismiss = "Keep ${unit.format(settings.goalMl)}",
        onDismiss = onDone,
        onConfirm = {
            onAccept()
            onDone()
        },
    ) {
        Text(
            "With these changes, the suggested daily goal is ${unit.format(suggested)}.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
fun HydroDialog(
    title: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    dismiss: String = "Cancel",
    canConfirm: Boolean = true,
    danger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = hydroColors.card,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        },
        confirmButton = {
            TextButton(onConfirm, enabled = canConfirm) {
                Text(confirm, color = if (danger) hydroColors.danger else androidx.compose.ui.graphics.Color.Unspecified)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(dismiss) } },
    )
}

@Composable
private fun GoalDialog(settings: Settings, onDismiss: () -> Unit, onSave: ((Settings) -> Settings) -> Unit) {
    val unit = settings.volumeUnit
    val suggested = settings.calculatedGoal().totalMl
    var goal by rememberSaveable { mutableStateOf(settings.goalMl) }
    HydroDialog("Daily goal", "Save", onDismiss, {
        onSave { it.copy(goalMl = goal, goalIsCustom = goal != suggested) }
    }) {
        Text(unit.format(goal), style = MaterialTheme.typography.displaySmall)
        GoalSlider(goal, unit) { goal = it }
        QuietButton("Use the suggested ${unit.format(suggested)}", { goal = suggested })
    }
}

@Composable
private fun CupDialog(settings: Settings, onDismiss: () -> Unit, onSave: ((Settings) -> Settings) -> Unit) {
    val unit = settings.volumeUnit
    val step = if (unit == VolumeUnit.ML) 50 else 1
    val range = 1..unit.fromMl(DRINK_AMOUNT_RANGE_ML.last)
    NumberDialog("Usual cup", unit.fromMl(settings.cupMl), range, step, unit.label, onDismiss) { value ->
        onSave { it.copy(cupMl = unit.toMl(value).coerceIn(DRINK_AMOUNT_RANGE_ML)) }
    }
}

@Composable
private fun NicknameDialog(settings: Settings, onDismiss: () -> Unit, onSave: ((Settings) -> Settings) -> Unit) {
    var name by rememberSaveable { mutableStateOf(settings.nickname) }
    HydroDialog("Nickname", "Save", onDismiss, { onSave { it.copy(nickname = name.trim()) } }) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.replace("\n", "").take(MAX_NICKNAME) },
            label = { Text("Nickname") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun NumberDialog(
    title: String,
    initial: Int,
    range: IntRange,
    step: Int,
    unit: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf<Int?>(initial) }
    HydroDialog(title, "Save", onDismiss, { value?.let(onSave) }, canConfirm = value != null) {
        NumberStepper(
            initial, range, step, unit, title, { value = it },
            style = MaterialTheme.typography.displaySmall, buttonColor = hydroColors.background,
        )
    }
}

@Composable
private fun <T : Any> ChoiceDialog(
    title: String,
    options: List<T>,
    current: T?,
    label: (T) -> String,
    explain: (T) -> String?,
    onDismiss: () -> Unit,
    onSave: (T) -> Unit,
) {
    var index by rememberSaveable { mutableStateOf(options.indexOf(current)) }
    HydroDialog(title, "Save", onDismiss, { options.getOrNull(index)?.let(onSave) }, canConfirm = index >= 0) {
        options.forEachIndexed { i, option ->
            ChoiceCard(label(option), explain(option), i == index, { index = i })
        }
    }
}
