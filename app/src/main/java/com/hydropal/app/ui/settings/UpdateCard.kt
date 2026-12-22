package com.hydropal.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hydropal.app.BuildConfig
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.QuietButton
import com.hydropal.app.ui.theme.hydroColors
import com.hydropal.app.update.UpdateState
import com.hydropal.app.update.Updater

/** Shown on Home and in Settings while a new version is waiting. */
@Composable
fun UpdateCard(updater: Updater, modifier: Modifier = Modifier) {
    val state by updater.state.collectAsStateWithLifecycle()
    if (state.hasRelease) Panel(modifier) { UpdateDetails(updater, state) }
}

@Composable
private fun UpdateDetails(updater: Updater, state: UpdateState) {
    when (state) {
        is UpdateState.Available -> {
            Text("HydroPal ${state.release.version} is ready", style = MaterialTheme.typography.titleMedium)
            if (state.release.notes.isNotBlank()) {
                Text(
                    state.release.notes,
                    Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (state.problem != null) {
                Text(
                    state.problem,
                    Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = hydroColors.danger,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Row {
                QuietButton(if (state.problem == null) "Update" else "Try again", rememberUpdate(updater))
                QuietButton("Later", updater::later)
            }
        }
        is UpdateState.Downloading -> {
            Text("Downloading ${state.release.version}", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(10.dp)
                    .semantics { contentDescription = "Download progress" },
                color = hydroColors.bar,
                trackColor = hydroColors.background,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
            )
            QuietButton("Cancel", updater::cancel)
        }
        is UpdateState.Installing ->
            Text("Android asks you to confirm the update. Your data is kept.", style = MaterialTheme.typography.bodyLarge)
        else -> Unit
    }
}

/** Android wants the user to allow installs from HydroPal once. That is asked before downloading. */
@Composable
private fun rememberUpdate(updater: Updater): () -> Unit {
    val context = LocalContext.current
    val askOnce = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) updater.update()
    }
    return {
        if (context.packageManager.canRequestPackageInstalls()) {
            updater.update()
        } else {
            askOnce.launch(
                Intent(ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null)),
            )
        }
    }
}

@Composable
fun UpdateGroup(updater: Updater) {
    val state by updater.state.collectAsStateWithLifecycle()
    Group("Updates") {
        SettingRow("Version", BuildConfig.VERSION_NAME, onClick = null)
        Line()
        when {
            state.hasRelease -> UpdateDetails(updater, state)
            state == UpdateState.Checking -> SettingRow("Checking for updates", null, onClick = null)
            else -> SettingRow("Check for updates", null, onClick = { updater.check() })
        }
        (state as? UpdateState.CheckFailed)?.let { Note(it.message, failed = true) }
        if (state == UpdateState.UpToDate) Note("You have the newest version.")
    }
}
