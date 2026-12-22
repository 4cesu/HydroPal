package com.hydropal.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hydropal.app.data.Today
import com.hydropal.app.domain.Drink
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.ui.components.DrinkSheet
import com.hydropal.app.ui.components.HydroIcons
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.ScreenTitle
import com.hydropal.app.ui.components.label
import com.hydropal.app.ui.rememberTimeFormat
import com.hydropal.app.ui.theme.hydroColors
import java.time.ZoneId

/** Every drink of a day, latest first. Tapping one edits or deletes it. */
@Composable
fun DrinkList(
    drinks: List<Drink>,
    unit: VolumeUnit,
    onEdit: (Long) -> Unit,
    emptyText: String,
    modifier: Modifier = Modifier,
) {
    val timeText = rememberTimeFormat()

    Column(modifier) {
        if (drinks.isEmpty()) {
            Text(emptyText, style = MaterialTheme.typography.bodyLarge)
        }
        drinks.asReversed().forEachIndexed { index, drink ->
            if (index > 0) HorizontalDivider(color = hydroColors.line)
            Row(
                Modifier.fillMaxWidth()
                    .clickable(onClickLabel = "Change or delete") { onEdit(drink.id) }
                    .heightIn(min = 58.dp).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(HydroIcons.of(drink.type), contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(drink.type.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        timeText(drink.time.atZone(ZoneId.systemDefault()).toLocalTime()),
                        color = hydroColors.softInk,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(unit.format(drink.amountMl), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (drinks.isNotEmpty()) {
            Text(
                "Tap a drink to change or delete it.",
                Modifier.padding(top = 10.dp),
                color = hydroColors.softInk,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Kept outside the lists, because those move when the device is turned. */
@Composable
fun DrinkEditor(
    editingId: Long?,
    drinks: List<Drink>,
    unit: VolumeUnit,
    onUpdate: (Long, DrinkType, Int) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit,
) {
    drinks.firstOrNull { it.id == editingId }?.let { drink ->
        DrinkSheet(
            unit = unit,
            defaultMl = drink.amountMl,
            editing = drink,
            onSave = { type, amount ->
                onClose()
                onUpdate(drink.id, type, amount)
            },
            onDelete = {
                onClose()
                onDelete(drink.id)
            },
            onDismiss = onClose,
        )
    }
}

@Composable
fun TodayScreen(
    today: Today,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = today.settings.volumeUnit
    Column(
        modifier.fillMaxSize().background(hydroColors.background).statusBarsPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(HydroIcons.Back, "Back") }
            ScreenTitle("Today")
        }
        Text(progressText(today), style = MaterialTheme.typography.titleMedium)
        Panel { DrinkList(today.drinks, unit, onEdit, EMPTY_TODAY) }
    }
}

@Composable
fun TodayPane(
    today: Today,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.background(hydroColors.card).statusBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenTitle("Today")
        Text(progressText(today), style = MaterialTheme.typography.titleMedium)
        DrinkList(today.drinks, today.settings.volumeUnit, onEdit, EMPTY_TODAY)
    }
}

private const val EMPTY_TODAY = "No drinks yet. Add your first one and it shows up here."

private fun progressText(today: Today): String {
    val unit = today.settings.volumeUnit
    val left = if (today.goalMet) "goal reached" else "${unit.format(today.leftMl)} to go"
    return "${unit.format(today.countedMl)} so far, $left"
}
