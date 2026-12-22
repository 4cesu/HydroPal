package com.hydropal.app.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hydropal.app.ui.rememberTimeFormat
import com.hydropal.app.ui.theme.hydroColors
import java.time.LocalTime

/** Shows a time and lets you change it. [problemWith] returns why a time cannot be used, or null. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeRow(label: String, time: LocalTime, problemWith: (LocalTime) -> String?, onChange: (LocalTime) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val timeText = rememberTimeFormat()

    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Change") { open = true }.heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(timeText(time), style = MaterialTheme.typography.titleLarge, color = hydroColors.teal)
    }
    if (!open) return

    val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    val picked = LocalTime.of(state.hour, state.minute)
    val problem = problemWith(picked)
    AlertDialog(
        onDismissRequest = { open = false },
        containerColor = hydroColors.card,
        title = { Text(label, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TimeInput(state)
                if (problem != null) Text(problem, color = hydroColors.danger, style = MaterialTheme.typography.bodyLarge)
            }
        },
        confirmButton = {
            TextButton({ open = false; onChange(picked) }, enabled = problem == null) { Text("Set time") }
        },
        dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
    )
}
