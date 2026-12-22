package com.hydropal.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hydropal.app.domain.DRINK_AMOUNT_RANGE_ML
import com.hydropal.app.domain.Drink
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.ui.theme.hydroColors

/** Adds a drink, or edits [editing] when given. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkSheet(
    unit: VolumeUnit,
    defaultMl: Int,
    onSave: (DrinkType, Int) -> Unit,
    onDismiss: () -> Unit,
    editing: Drink? = null,
    onDelete: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = hydroColors.card,
        contentColor = hydroColors.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        var type by rememberSaveable { mutableStateOf(editing?.type ?: DrinkType.WATER) }
        var amountMl by rememberSaveable { mutableStateOf<Int?>(editing?.amountMl ?: defaultMl) }

        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ScreenTitle(
                if (editing == null) "What did you drink?" else "Change this drink",
                style = MaterialTheme.typography.headlineSmall,
            )
            DrinkGrid(type) { type = it }
            NumberStepper(
                initial = unit.fromMl(editing?.amountMl ?: defaultMl),
                range = 1..unit.fromMl(DRINK_AMOUNT_RANGE_ML.last),
                step = if (unit == VolumeUnit.ML) 50 else 1,
                unit = unit.label,
                label = "Amount",
                onValue = { value -> amountMl = value?.let { unit.toMl(it).coerceIn(DRINK_AMOUNT_RANGE_ML) } },
                style = MaterialTheme.typography.displayMedium,
                buttonColor = hydroColors.background,
            )
            val amount = amountMl
            if (type.countsPercent < 100 && amount != null) {
                Text(
                    "${type.label} counts ${type.countsPercent}%, so this is ${unit.format(type.countedMl(amount))} toward your goal",
                    Modifier.fillMaxWidth(),
                    color = hydroColors.softInk,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            Column {
                MainButton(
                    when {
                        editing != null -> "Save changes"
                        amount == null -> "Add drink"
                        else -> "Add ${unit.format(amount)} ${type.label.lowercase()}"
                    },
                    onClick = { amount?.let { onSave(type, it) } },
                    enabled = amount != null,
                )
                if (editing != null) {
                    QuietButton("Delete drink", onDelete, Modifier.fillMaxWidth(), hydroColors.danger)
                } else {
                    Spacer(Modifier.padding(6.dp))
                }
            }
        }
    }
}

@Composable
private fun DrinkGrid(selected: DrinkType, onSelect: (DrinkType) -> Unit) {
    val columns = if (LocalDensity.current.fontScale > LARGE_TEXT) 2 else 4
    val colors = hydroColors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DrinkType.entries.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { type ->
                    val isOn = type == selected
                    Surface(
                        selected = isOn,
                        onClick = { onSelect(type) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isOn) colors.teal else colors.background,
                        contentColor = if (isOn) colors.card else colors.ink,
                        modifier = Modifier.weight(1f).heightIn(min = 84.dp),
                    ) {
                        Column(
                            Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        ) {
                            Icon(HydroIcons.of(type), contentDescription = null)
                            Text(type.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

const val LARGE_TEXT = 1.3f
