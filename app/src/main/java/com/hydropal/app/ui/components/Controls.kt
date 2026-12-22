package com.hydropal.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hydropal.app.ui.theme.hydroColors

val PanelShape = RoundedCornerShape(28.dp)

/** The one main action on a screen. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = hydroColors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.line,
            disabledContentColor = colors.softInk,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp),
    ) { Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center) }
}

/** A small rounded choice. [container] is the colour behind it when not selected. */
@Composable
fun Chip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    container: Color = hydroColors.background,
    description: String? = null,
) {
    val colors = hydroColors
    val isOn = selected == true
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isOn) colors.teal else container,
            contentColor = if (isOn) colors.card else colors.ink,
        ),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        modifier = modifier.heightIn(min = 48.dp).semantics {
            if (selected != null) this.selected = selected
            if (description != null) contentDescription = description
        },
    ) {
        // Shrinks instead of being cut off when the text size is large.
        val style = MaterialTheme.typography.labelLarge
        Text(text, style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, style.fontSize, 0.5.sp))
    }
}

@Composable
fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    container: Color = hydroColors.background,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            Chip(label(option), { onSelect(option) }, Modifier.weight(1f), option == selected, container)
        }
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = hydroColors.teal) {
    TextButton(onClick, modifier.heightIn(min = 48.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, textAlign = TextAlign.Center)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = PanelShape, color = hydroColors.card, contentColor = hydroColors.ink) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.headlineLarge) {
    Text(text, modifier.semantics { heading() }, style = style)
}

/** A big choice with an explanation, used in onboarding and the profile. */
@Composable
fun ChoiceCard(title: String, detail: String?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = hydroColors
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) colors.teal else colors.card,
        contentColor = if (selected) colors.card else colors.ink,
        border = BorderStroke(1.dp, if (selected) colors.teal else colors.line),
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Type a number or use the buttons. Calls [onValue] with null while the number is missing or out of range. */
@Composable
fun NumberStepper(
    initial: Int,
    range: IntRange,
    step: Int,
    unit: String,
    label: String,
    onValue: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    buttonColor: Color = hydroColors.card,
) {
    var text by rememberSaveable(unit) { mutableStateOf(initial.toString()) }
    fun change(new: String) {
        text = new
        onValue(new.toIntOrNull()?.takeIf { it in range })
    }
    fun move(direction: Int) {
        val now = (text.toIntOrNull() ?: range.first).coerceIn(range)
        val next = if (direction > 0) (now / step + 1) * step else (now - 1).floorDiv(step) * step
        change(next.coerceIn(range).toString())
    }

    val fieldWidth = with(LocalDensity.current) { (style.fontSize * DIGIT_WIDTH * MAX_DIGITS).toDp() }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepButton(HydroIcons.Minus, "Less", buttonColor) { move(-1) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicTextField(
                    value = text,
                    onValueChange = { input -> change(input.filter(Char::isDigit).take(MAX_DIGITS)) },
                    textStyle = style.copy(color = hydroColors.ink, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(hydroColors.teal),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(fieldWidth).semantics { contentDescription = "$label in $unit" },
                )
                Text(unit, style = MaterialTheme.typography.titleLarge)
            }
            StepButton(HydroIcons.Plus, "More", buttonColor) { move(1) }
        }
        if (text.toIntOrNull() !in range) {
            Text(
                "Enter a number from ${range.first} to ${range.last}",
                Modifier.padding(top = 8.dp),
                color = hydroColors.danger,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private operator fun IntRange.contains(value: Int?): Boolean = value != null && value >= first && value <= last

@Composable
private fun StepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    container: Color,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(60.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = container, contentColor = hydroColors.ink),
    ) { Icon(icon, label) }
}

private const val MAX_DIGITS = 4
private const val DIGIT_WIDTH = 0.64f
