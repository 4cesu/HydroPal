package com.hydropal.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.hydropal.app.MainActivity
import com.hydropal.app.R
import com.hydropal.app.container
import com.hydropal.app.data.Hydration
import com.hydropal.app.data.ThemeChoice
import com.hydropal.app.data.Today
import com.hydropal.app.reminders.ReminderReceiver
import com.hydropal.app.ui.components.drawDroplet
import com.hydropal.app.ui.timeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Redraws every HydroPal widget from the same data as the app and the reminder. */
class WidgetUpdater(
    private val context: Context,
    private val hydration: Hydration,
    /** Null when no reminder will be shown. */
    private val nextReminder: () -> Instant?,
) {
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)

    suspend fun update() {
        val widgets = manager ?: return // Some devices have no widget support.
        val ids = widgets.getAppWidgetIds(ComponentName(context, HydroWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val today = hydration.observeToday().first()
        val droplet = drawToBitmap(today)
        val next = nextReminder().takeIf { today.settings.onboardingDone }
        ids.forEach { id ->
            val options = widgets.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDE_FROM_DP)
            val layout = if (width >= WIDE_FROM_DP) R.layout.widget_wide else R.layout.widget_small
            // Launchers report the landscape height as the minimum and the portrait height as the maximum.
            val landscapeHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, SMALL_TWO_LINES_FROM_DP)
            val portraitHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, landscapeHeight)
            val landscape = views(layout, today, droplet).apply { showDetails(layout, landscapeHeight, next) }
            val portrait = views(layout, today, droplet).apply { showDetails(layout, portraitHeight, next) }
            widgets.updateAppWidget(id, RemoteViews(landscape, portrait))
        }
    }

    private fun RemoteViews.showDetails(layout: Int, height: Int, next: Instant?) {
        if (next != null) setNextReminder(next, wide = layout == R.layout.widget_wide)
        val lines = detailLines(layout, height / context.resources.configuration.fontScale)
        // With room for one line, the reminder wins: the cups only repeat the amount above.
        val cupsFit = lines >= if (next == null) 1 else 2
        setViewVisibility(R.id.widget_next, if (next != null && lines >= 1) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_cups, if (cupsFit) View.VISIBLE else View.GONE)
    }

    /** How many lines of small text fit between the amount and the button. */
    private fun detailLines(layout: Int, height: Float): Int {
        val wide = layout == R.layout.widget_wide
        return when {
            height >= if (wide) WIDE_TWO_LINES_FROM_DP else SMALL_TWO_LINES_FROM_DP -> 2
            wide || height >= ROOMY_FROM_DP -> 1
            else -> 0
        }
    }

    private fun RemoteViews.setNextReminder(at: Instant, wide: Boolean) {
        val local = at.atZone(ZoneId.systemDefault())
        val clock = timeFormat(context)(local.toLocalTime())
        val tomorrow = local.toLocalDate() > LocalDate.now()
        val text = when {
            wide -> if (tomorrow) "Reminder tomorrow ~$clock" else "Reminder ~$clock"
            else -> if (tomorrow) "Tomorrow ~$clock" else "Next ~$clock"
        }
        setTextViewText(R.id.widget_next, text)
        setContentDescription(R.id.widget_next, "Next reminder ${if (tomorrow) "tomorrow " else ""}around $clock")
    }

    private fun views(layout: Int, today: Today, droplet: Bitmap) = RemoteViews(context.packageName, layout).apply {
        val unit = today.settings.volumeUnit
        val started = today.settings.onboardingDone
        val (title, detail) = when {
            !started -> "HydroPal" to "Tap to get started"
            today.goalMet -> "Goal reached!" to "${unit.format(today.countedMl)} today"
            today.cupsLeft == 1 -> "${unit.format(today.leftMl)} to go" to "1 cup left"
            else -> "${unit.format(today.leftMl)} to go" to "${today.cupsLeft} cups left"
        }
        setTextViewText(R.id.widget_left, title)
        setTextViewText(R.id.widget_cups, detail)
        setImageViewBitmap(R.id.widget_droplet, droplet)
        setViewVisibility(R.id.widget_add, if (started) View.VISIBLE else View.GONE)
        val cup = unit.format(today.settings.cupMl)
        setTextViewText(R.id.widget_add, "+$cup")
        setContentDescription(R.id.widget_add, "Add $cup water")
        setOnClickPendingIntent(R.id.widget_add, ReminderReceiver.pendingIntent(context, ReminderReceiver.ACTION_ADD))
        setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
        )
        applyTheme(today.settings.theme)
    }

    /** Always sets every colour, because launchers keep the old ones when a widget is redrawn. */
    private fun RemoteViews.applyTheme(theme: ThemeChoice) {
        val (background, ink) = when (theme) {
            ThemeChoice.SYSTEM -> R.drawable.widget_background to R.color.widget_ink
            ThemeChoice.LIGHT -> R.drawable.widget_background_light to R.color.light_ink
            ThemeChoice.DARK -> R.drawable.widget_background_dark to R.color.dark_ink
        }
        setInt(R.id.widget_root, "setBackgroundResource", background)
        listOf(R.id.widget_left, R.id.widget_cups, R.id.widget_next).forEach { text ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setColor(text, "setTextColor", ink) else setTextColor(text, context.getColor(ink))
        }
    }

    private fun drawToBitmap(today: Today): Bitmap {
        val bitmap = Bitmap.createBitmap(DROPLET_WIDTH, DROPLET_HEIGHT, Bitmap.Config.ARGB_8888)
        val size = Size(DROPLET_WIDTH.toFloat(), DROPLET_HEIGHT.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), size) {
            drawDroplet(today.mood, today.progress)
        }
        return bitmap
    }

    private companion object {
        const val WIDE_FROM_DP = 200
        const val ROOMY_FROM_DP = 150
        const val WIDE_TWO_LINES_FROM_DP = 150
        const val SMALL_TWO_LINES_FROM_DP = 170
        const val DROPLET_WIDTH = 228
        const val DROPLET_HEIGHT = 260
    }
}

class HydroWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    private fun refresh(context: Context) {
        val container = context.container
        val pending = goAsync()
        container.scope.launch {
            try {
                container.refreshOutsideApp() // Also plans the reminder, which a freshly started process does not know yet.
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HydroPalWidget", "Could not update the widget", e)
            } finally {
                pending?.finish()
            }
        }
    }
}
