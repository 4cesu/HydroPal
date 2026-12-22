package com.hydropal.app.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 1:05 PM or 13:05, following the device's own clock setting. */
@Composable
fun rememberTimeFormat(): (LocalTime) -> String {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(is24Hour) {
        val format = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.US)
        val text: (LocalTime) -> String = { it.format(format) }
        text
    }
}
