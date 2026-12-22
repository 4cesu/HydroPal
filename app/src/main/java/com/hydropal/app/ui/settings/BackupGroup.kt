package com.hydropal.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hydropal.app.data.Backup
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.QuietButton
import com.hydropal.app.ui.theme.hydroColors
import java.time.LocalDate

@Composable
fun BackupGroup(viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        file?.let(viewModel::save)
    }
    val restore = rememberRestore(viewModel)

    Group("Backup") {
        SettingRow("Save backup", null) { save.launch("HydroPal-backup-${LocalDate.now()}.json") }
        Line()
        SettingRow("Restore backup", null, onClick = restore)
        Note("Keep a backup file somewhere safe. If you lose this device or uninstall the app, it is the only way to get your history back. The file is not encrypted, so anyone who has it can read it.")
        state.message?.let { Note(it, state.failed) }
    }
}

/** Returns an action that picks a backup file, checks it, and asks before replacing anything. */
@Composable
private fun rememberRestore(viewModel: BackupViewModel): () -> Unit {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        file?.let(viewModel::open)
    }
    state.toRestore?.let { RestoreDialog(it, viewModel::cancelRestore, viewModel::confirmRestore) }
    // Some file apps do not know the JSON type, so every file can be picked. It is checked before use.
    return { open.launch(arrayOf("*/*")) }
}

/** For the welcome screen, so a new device does not need the questions first. */
@Composable
fun RestoreInstead(viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    QuietButton("I have a backup file", rememberRestore(viewModel))
    state.message?.let { Note(it, state.failed) }
}

@Composable
private fun RestoreDialog(backup: Backup, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    HydroDialog("Replace your data?", "Replace", onDismiss, onConfirm, danger = true) {
        val drinks = backup.drinks.size
        val days = backup.drinks.map { it.day }
        val content = if (days.isEmpty()) {
            "This backup has settings but no drinks."
        } else {
            "This backup has $drinks drinks, from ${days.min()} to ${days.max()}."
        }
        Text(content, style = MaterialTheme.typography.bodyLarge)
        Text("Everything now in the app is replaced by it.", style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun DeleteEverything(viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory)) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Panel { SettingRow("Delete all data", null, hydroColors.danger) { asking = true } }
    if (!asking) return
    HydroDialog("Delete all data?", "Delete everything", { asking = false }, {
        asking = false
        viewModel.deleteEverything()
    }, danger = true) {
        Text(
            "This removes your drinks, streaks, badges and settings from this device. It cannot be undone. Save a backup first if you may want them back.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
