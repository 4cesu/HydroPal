package com.hydropal.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hydropal.app.data.MAX_AGE
import com.hydropal.app.data.MAX_NICKNAME
import com.hydropal.app.data.MAX_WEIGHT_KG
import com.hydropal.app.data.MIN_AGE
import com.hydropal.app.data.MIN_WEIGHT_KG
import com.hydropal.app.data.Settings
import com.hydropal.app.domain.Activity
import com.hydropal.app.domain.CUSTOM_GOAL_RANGE_ML
import com.hydropal.app.domain.Climate
import com.hydropal.app.domain.DropletMood
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.domain.WeightUnit
import com.hydropal.app.domain.cupsLeft
import com.hydropal.app.ui.components.ChipRow
import com.hydropal.app.ui.components.ChoiceCard
import com.hydropal.app.ui.components.Droplet
import com.hydropal.app.ui.components.HydroIcons
import com.hydropal.app.ui.components.MainButton
import com.hydropal.app.ui.components.NumberStepper
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.QuietButton
import com.hydropal.app.ui.components.ScreenTitle
import com.hydropal.app.ui.components.TimeRow
import com.hydropal.app.ui.rememberTimeFormat
import com.hydropal.app.ui.settings.RestoreInstead
import com.hydropal.app.ui.theme.hydroColors
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class Step { WELCOME, NICKNAME, UNITS, WEIGHT, AGE, SEX, ACTIVITY, CLIMATE, HOURS, GOAL, REMINDERS }

val AGE_INPUT_RANGE = 1..MAX_AGE
private const val GOAL_STEP_ML = 50

fun weightRange(unit: WeightUnit): IntRange = ceil(MIN_WEIGHT_KG / unit.toKg(1)).toInt()..(MAX_WEIGHT_KG / unit.toKg(1)).toInt()

val Sex.label: String
    get() = when (this) {
        Sex.MALE -> "Male"
        Sex.FEMALE -> "Female"
        Sex.UNSPECIFIED -> "Skip this"
    }

val Activity.label: String
    get() = when (this) {
        Activity.LOW -> "Low"
        Activity.MODERATE -> "Moderate"
        Activity.HIGH -> "High"
    }

val Activity.detail: String
    get() = when (this) {
        Activity.LOW -> "Mostly sitting"
        Activity.MODERATE -> "On your feet, or some exercise"
        Activity.HIGH -> "Hard exercise or physical work"
    }

val Climate.label: String
    get() = when (this) {
        Climate.MILD -> "Mild"
        Climate.WARM -> "Warm"
        Climate.HOT -> "Hot"
    }

val Climate.detail: String
    get() = when (this) {
        Climate.MILD -> "Cool, or air-conditioned most of the day"
        Climate.WARM -> "Warm on most days"
        Climate.HOT -> "Hot, or humid, and you sweat easily"
    }

/** Every answer is saved as soon as you continue, so closing the app keeps your place. */
@Composable
fun OnboardingScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, modifier: Modifier = Modifier) {
    val step = Step.entries[settings.onboardingStep.coerceIn(Step.entries.indices)]
    fun next(transform: (Settings) -> Settings = { it }) =
        onChange { transform(it).copy(onboardingStep = step.ordinal + 1) }
    fun back() = onChange { it.copy(onboardingStep = step.ordinal - 1) }

    BackHandler(enabled = step != Step.WELCOME) { back() }
    Box(modifier.fillMaxSize().background(hydroColors.background), contentAlignment = Alignment.TopCenter) {
        // The key gives each question fresh input state.
        key(step) {
            when (step) {
                Step.WELCOME -> Welcome { next() }
                Step.NICKNAME -> NicknameStep(settings, ::back) { name -> next { it.copy(nickname = name) } }
                Step.UNITS -> UnitsStep(settings, ::back, onChange) { next() }
                Step.WEIGHT -> WeightStep(settings, ::back) { kg -> next { it.copy(weightKg = kg) } }
                Step.AGE -> AgeStep(settings, ::back) { age -> next { it.copy(age = age) } }
                Step.SEX -> ChoiceStep(
                    step, "What is your sex?", "Average water needs differ, so this sets your starting point.",
                    Sex.entries, settings.sex, { it.label }, { null }, ::back,
                ) { choice -> next { it.copy(sex = choice) } }
                Step.ACTIVITY -> ChoiceStep(
                    step, "How active are you most days?", null,
                    Activity.entries, settings.activity, { it.label }, { it.detail }, ::back,
                ) { choice -> next { it.copy(activity = choice) } }
                Step.CLIMATE -> ChoiceStep(
                    step, "What is the weather usually like?", null,
                    Climate.entries, settings.climate, { it.label }, { it.detail }, ::back,
                ) { choice -> next { it.copy(climate = choice) } }
                Step.HOURS -> HoursStep(settings, ::back, onChange) { next() }
                Step.GOAL -> GoalStep(settings, ::back) { goal ->
                    next { it.copy(goalMl = goal, goalIsCustom = goal != it.calculatedGoal().totalMl) }
                }
                Step.REMINDERS -> RemindersStep(settings, ::back) { on ->
                    onChange { it.copy(remindersOn = on, onboardingDone = true) }
                }
            }
        }
    }
}

@Composable
private fun Welcome(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Droplet(DropletMood.HAPPY, 0.62f, Modifier.width(210.dp))
        ScreenTitle("Hi, I'm your HydroPal")
        Text(
            "Answer a few questions and I'll work out how much you should drink each day. It takes about a minute.",
            Modifier.widthIn(max = 440.dp),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        MainButton("Get started", onStart, Modifier.widthIn(max = 440.dp))
        RestoreInstead()
        Text(
            "No account. Your answers stay on this device.",
            color = hydroColors.softInk,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** Shared layout: back, progress, question, answer, button. */
@Composable
private fun StepLayout(
    step: Step,
    title: String,
    detail: String?,
    action: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    canContinue: Boolean = true,
    secondary: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.widthIn(max = 560.dp).fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(HydroIcons.Back, "Back") }
            LinearProgressIndicator(
                progress = { step.ordinal / (Step.entries.size - 1f) },
                modifier = Modifier.weight(1f).height(10.dp)
                    .semantics { contentDescription = "Step ${step.ordinal} of ${Step.entries.size - 1}" },
                color = hydroColors.bar,
                trackColor = hydroColors.card,
                strokeCap = StrokeCap.Round,
                gapSize = (-10).dp,
                drawStopIndicator = {},
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ScreenTitle(title)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyLarge)
            content()
        }
        MainButton(action, onNext, Modifier.padding(vertical = 10.dp), canContinue)
        secondary?.invoke()
    }
}

@Composable
private fun NicknameStep(settings: Settings, onBack: () -> Unit, onNext: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(settings.nickname) }
    StepLayout(
        Step.NICKNAME, "What should I call you?", "Leave it empty if you prefer.", "Next", onBack, { onNext(name.trim()) },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.replace("\n", "").take(MAX_NICKNAME) },
            label = { Text("Nickname") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            textStyle = MaterialTheme.typography.titleLarge,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

@Composable
private fun UnitsStep(
    settings: Settings,
    onBack: () -> Unit,
    onChange: ((Settings) -> Settings) -> Unit,
    onNext: () -> Unit,
) {
    StepLayout(Step.UNITS, "Which units do you use?", null, "Next", onBack, onNext) {
        Text("Drinks", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        ChipRow(
            VolumeUnit.entries, settings.volumeUnit, { it.label },
            { unit -> onChange { it.withVolumeUnit(unit) } }, container = hydroColors.card,
        )
        Text("Weight", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        ChipRow(
            WeightUnit.entries, settings.weightUnit, { it.label },
            { unit -> onChange { it.copy(weightUnit = unit) } }, container = hydroColors.card,
        )
    }
}

/** Changing units also moves the usual cup to the closest size that is a round number in the new unit. */
fun Settings.withVolumeUnit(unit: VolumeUnit): Settings =
    copy(volumeUnit = unit, cupMl = unit.cupSizesMl.minBy { kotlin.math.abs(it - cupMl) })

@Composable
private fun WeightStep(settings: Settings, onBack: () -> Unit, onNext: (Double) -> Unit) {
    val unit = settings.weightUnit
    var weight by rememberSaveable { mutableStateOf<Int?>(unit.fromKg(settings.weightKg)) }
    StepLayout(
        Step.WEIGHT, "How much do you weigh?", "Bigger bodies need more water.", "Next", onBack,
        { weight?.let { onNext(unit.toKg(it)) } }, weight != null,
    ) {
        NumberStepper(
            unit.fromKg(settings.weightKg), weightRange(unit), 1, unit.label, "Weight", { weight = it },
            Modifier.padding(top = 40.dp),
        )
    }
}

@Composable
private fun AgeStep(settings: Settings, onBack: () -> Unit, onNext: (Int) -> Unit) {
    var age by rememberSaveable { mutableStateOf<Int?>(settings.age) }
    val tooYoung = age?.let { it < MIN_AGE } == true
    StepLayout(
        Step.AGE, "How old are you?", "From age 14 the advice is the same for everyone, so this only checks that it fits you.",
        "Next", onBack, { age?.let(onNext) }, age != null && !tooYoung,
    ) {
        NumberStepper(settings.age, AGE_INPUT_RANGE, 1, "years", "Age", { age = it }, Modifier.padding(top = 40.dp))
        if (tooYoung) {
            Text(
                "HydroPal's advice is made for ages $MIN_AGE and up. Children need different amounts, so please ask a parent or doctor.",
                Modifier.padding(top = 12.dp),
                color = hydroColors.danger,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun <T : Any> ChoiceStep(
    step: Step,
    title: String,
    detail: String?,
    options: List<T>,
    saved: T?,
    label: (T) -> String,
    explain: (T) -> String?,
    onBack: () -> Unit,
    onNext: (T) -> Unit,
) {
    var chosenIndex by rememberSaveable { mutableStateOf(options.indexOf(saved)) }
    val chosen = options.getOrNull(chosenIndex)
    StepLayout(step, title, detail, "Next", onBack, { chosen?.let(onNext) }, chosen != null) {
        options.forEachIndexed { index, option ->
            ChoiceCard(label(option), explain(option), index == chosenIndex, { chosenIndex = index })
        }
    }
}

@Composable
private fun HoursStep(
    settings: Settings,
    onBack: () -> Unit,
    onChange: ((Settings) -> Settings) -> Unit,
    onNext: () -> Unit,
) {
    StepLayout(Step.HOURS, "When are you awake?", "I only remind you while you're up.", "Next", onBack, onNext) {
        Panel {
            TimeRow("I wake up at", settings.wake, { time -> settings.copy(wake = time).hoursProblem() }) { time ->
                onChange { it.copy(wake = time) }
            }
            TimeRow("I go to sleep at", settings.sleep, { time -> settings.copy(sleep = time).hoursProblem() }) { time ->
                onChange { it.copy(sleep = time) }
            }
        }
    }
}

@Composable
private fun GoalStep(settings: Settings, onBack: () -> Unit, onNext: (Int) -> Unit) {
    val breakdown = settings.calculatedGoal()
    val unit = settings.volumeUnit
    var goal by rememberSaveable { mutableStateOf(if (settings.goalIsCustom) settings.goalMl else breakdown.totalMl) }
    StepLayout(Step.GOAL, "Your daily goal", null, "Use this goal", onBack, { onNext(goal) }) {
        Column {
            Text(unit.format(goal), style = MaterialTheme.typography.displayMedium)
            Text(
                "About ${cupsLeft(goal, 0, settings.cupMl)} cups of ${unit.format(settings.cupMl)}",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        GoalSlider(goal, unit) { goal = it }
        Panel {
            GoalLine("Base for your weight", unit.format(breakdown.baseMl))
            settings.activity?.let { GoalLine("${it.label} activity", "+${unit.format(breakdown.activityMl)}") }
            settings.climate?.let { GoalLine("${it.label} climate", "+${unit.format(breakdown.climateMl)}") }
            GoalLine("Suggested, rounded", unit.format(breakdown.totalMl))
        }
        Text(MEDICAL_NOTE, color = hydroColors.softInk, style = MaterialTheme.typography.bodyMedium)
    }
}

const val MEDICAL_NOTE = "This is an estimate, not medical advice. If you are pregnant, breastfeeding, or have a " +
    "heart or kidney condition, use the amount your doctor gave you."

@Composable
fun GoalSlider(goalMl: Int, unit: VolumeUnit, onChange: (Int) -> Unit) {
    Slider(
        value = goalMl.toFloat(),
        onValueChange = { onChange((it / GOAL_STEP_ML).roundToInt() * GOAL_STEP_ML) },
        valueRange = CUSTOM_GOAL_RANGE_ML.first.toFloat()..CUSTOM_GOAL_RANGE_ML.last.toFloat(),
        colors = SliderDefaults.colors(
            thumbColor = hydroColors.teal, activeTrackColor = hydroColors.bar, inactiveTrackColor = hydroColors.card,
        ),
        modifier = Modifier.semantics { contentDescription = "Daily goal, ${unit.format(goalMl)}" },
    )
}

@Composable
private fun GoalLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun RemindersStep(settings: Settings, onBack: () -> Unit, onDone: (Boolean) -> Unit) {
    val timeText = rememberTimeFormat()
    // Saying no to Android's prompt still finishes. Home then explains how to turn reminders on.
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone(true) }
    StepLayout(
        Step.REMINDERS, "Want a nudge to drink?",
        "I'll remind you between ${timeText(settings.wake)} and ${timeText(settings.sleep.minusHours(1))}. " +
            "I skip a turn if you just drank, and stop when you reach your goal.",
        "Turn on reminders", onBack,
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onDone(true)
            }
        },
        secondary = { QuietButton("Not now", { onDone(false) }, Modifier.fillMaxWidth().padding(bottom = 8.dp)) },
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
            Droplet(DropletMood.OKAY, 0.5f, Modifier.width(170.dp))
        }
    }
}
