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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Redraws every HydroPal widget from the same data as the app and the reminder. */
class WidgetUpdater(private val context: Context, private val hydration: Hydration) {
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)

    suspend fun update() {
        val widgets = manager ?: return // Some devices have no widget support.
        val ids = widgets.getAppWidgetIds(ComponentName(context, HydroWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val today = hydration.observeToday().first()
        val droplet = drawToBitmap(today)
        ids.forEach { id ->
            val width = widgets.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDE_FROM_DP)
            val layout = if (width >= WIDE_FROM_DP) R.layout.widget_wide else R.layout.widget_small
            val height = widgets.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, ROOMY_FROM_DP)
            val roomy = layout == R.layout.widget_wide || height >= ROOMY_FROM_DP * context.resources.configuration.fontScale
            val views = views(layout, today, droplet)
            views.setViewVisibility(R.id.widget_cups, if (roomy) View.VISIBLE else View.GONE)
            widgets.updateAppWidget(id, views)
        }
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
        listOf(R.id.widget_left, R.id.widget_cups).forEach { text ->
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
                container.widget.update()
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
