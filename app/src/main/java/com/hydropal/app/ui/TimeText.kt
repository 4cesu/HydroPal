package com.hydropal.app.ui

import android.content.Context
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
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    return remember(is24Hour) { timeFormat(context) }
}

/** The same format for places without Compose, such as the widget. */
fun timeFormat(context: Context): (LocalTime) -> String {
    val format = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", Locale.US)
    return { it.format(format) }
}
