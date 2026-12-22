package com.hydropal.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hydropal.app.ui.components.HydroIcons
import com.hydropal.app.ui.theme.hydroColors

/** [goalMl] draws this bar's part of the dashed goal line. [axisLabel] is empty where a label would not fit. */
data class ChartBar(
    val ml: Int,
    val goalMl: Int?,
    val goalMet: Boolean,
    val axisLabel: String,
    val description: String,
)

private const val HEADROOM = 1.12f
private val TICK_SPACE = 18.dp

/** Tap a bar, or slide across them. Every bar is also readable by a screen reader. */
@Composable
fun BarChart(bars: List<ChartBar>, selected: Int?, onSelect: ((Int) -> Unit)?, height: Dp, modifier: Modifier = Modifier) {
    val top = (bars.maxOf { maxOf(it.ml, it.goalMl ?: 0) }.coerceAtLeast(1)) * HEADROOM
    val select by rememberUpdatedState(onSelect)
    val drag = if (onSelect == null) Modifier else Modifier.pointerInput(bars.size) {
        detectHorizontalDragGestures { change, _ ->
            val index = (change.position.x / size.width * bars.size).toInt().coerceIn(bars.indices)
            select?.invoke(index)
        }
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(height).then(drag)) {
            bars.forEachIndexed { index, bar ->
                val choose = if (onSelect == null) Modifier else Modifier.selectable(index == selected) { onSelect(index) }
                Bar(bar, top, index == selected, Modifier.weight(1f).fillMaxHeight().then(choose))
            }
        }
        AxisLabels(bars)
    }
}

@Composable
private fun Bar(bar: ChartBar, top: Float, selected: Boolean, modifier: Modifier) {
    val colors = hydroColors
    BoxWithConstraints(
        modifier.semantics { contentDescription = bar.description }.drawWithContent {
            drawContent()
            val goal = bar.goalMl ?: return@drawWithContent
            val y = size.height - (size.height - TICK_SPACE.toPx()) * goal / top
            drawLine(
                colors.softInk, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
        },
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (bar.ml == 0) return@BoxWithConstraints
        val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        val barHeight = (maxHeight - TICK_SPACE) * (bar.ml / top)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (bar.goalMet) Icon(HydroIcons.Check, null, Modifier.size(minOf(TICK_SPACE - 2.dp, this@BoxWithConstraints.maxWidth)), tint = colors.teal)
            Box(
                Modifier.fillMaxWidth(0.74f).widthIn(max = 56.dp).height(barHeight.coerceAtLeast(3.dp))
                    .background(if (selected) colors.teal else colors.bar, shape)
                    .then(if (selected) Modifier.border(2.dp, colors.accent, shape) else Modifier),
            )
        }
    }
}

@Composable
private fun AxisLabels(bars: List<ChartBar>) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).clearAndSetSemantics {}) {
        bars.forEach { bar ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                // A label may be wider than its narrow bar. Neighbours are empty then.
                Text(
                    bar.axisLabel,
                    Modifier.wrapContentWidth(unbounded = true),
                    color = hydroColors.softInk,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
