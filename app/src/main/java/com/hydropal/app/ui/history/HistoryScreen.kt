package com.hydropal.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hydropal.app.data.Today
import com.hydropal.app.data.TypeTotal
import com.hydropal.app.domain.DayTotal
import com.hydropal.app.domain.Drink
import com.hydropal.app.domain.HistoryBar
import com.hydropal.app.domain.HistoryRange
import com.hydropal.app.domain.Period
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.domain.amountsByHour
import com.hydropal.app.domain.firstHour
import com.hydropal.app.domain.historyBars
import com.hydropal.app.domain.summarize
import com.hydropal.app.ui.AppViewModel
import com.hydropal.app.ui.TWO_PANE_WIDTH
import com.hydropal.app.ui.components.ChipRow
import com.hydropal.app.ui.components.HydroIcons
import com.hydropal.app.ui.components.Panel
import com.hydropal.app.ui.components.ScreenTitle
import com.hydropal.app.ui.components.label
import com.hydropal.app.ui.home.DrinkEditor
import com.hydropal.app.ui.home.DrinkList
import com.hydropal.app.ui.rememberTimeFormat
import com.hydropal.app.ui.theme.hydroColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private val DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val DAY_AND_YEAR = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.US)
private val MONTH_LETTER = DateTimeFormatter.ofPattern("MMMMM", Locale.US)
private const val MONTH_LABEL_EVERY = 5
private const val HOUR_LABEL_EVERY = 6
private val DETAILS_WIDTH = 380.dp

private val HistoryRange.label: String get() = name.lowercase().replaceFirstChar(Char::uppercase)

@Composable
fun HistoryScreen(today: Today, totals: List<DayTotal>, viewModel: AppViewModel) {
    var range by rememberSaveable { mutableStateOf(HistoryRange.WEEK) }
    // Null follows today, also when a new day starts.
    var savedDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = savedDay?.let(LocalDate::ofEpochDay) ?: today.day
    val select: (LocalDate) -> Unit = { day -> savedDay = day.toEpochDay().takeIf { day < today.day } }

    val period = range.periodWith(selected, today.day)
    val bars = remember(range, period, totals, today.goalMl) { historyBars(range, period, totals, today.goalMl) }
    val drinks by remember(selected) { viewModel.drinksOn(selected) }.collectAsStateWithLifecycle(emptyList())
    val types by remember(period) { viewModel.typeTotals(period) }.collectAsStateWithLifecycle(emptyList())
    val unit = today.settings.volumeUnit

    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    DrinkEditor(editingId, drinks, unit, viewModel::update, viewModel::delete) { editingId = null }
    BoxWithConstraints(Modifier.fillMaxSize().background(hydroColors.background)) {
        val twoPane = maxWidth >= TWO_PANE_WIDTH
        val chart: @Composable (Dp) -> Unit = { height ->
            ScreenTitle("History")
            ChipRow(HistoryRange.entries, range, { it.label }, { range = it }, container = hydroColors.card)
            PeriodRow(range, period, today.day) { select(range.move(selected, it, today.day)) }
            Panel {
                if (range == HistoryRange.DAY) {
                    DayChart(today, selected, drinks, bars.single(), height)
                } else {
                    PeriodChart(range, bars, selected, today.day, unit, select, height)
                }
            }
        }
        val details: @Composable () -> Unit = {
            if (range != HistoryRange.DAY) Summary(bars, unit)
            TypeShares(types)
            if (range != HistoryRange.YEAR) {
                Panel {
                    PanelTitle(if (selected == today.day) "Today's drinks" else "Drinks on ${DAY.format(selected)}")
                    DrinkList(drinks, unit, { editingId = it }, "No drinks logged.")
                }
            }
        }
        if (twoPane) {
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Pane(Modifier.weight(1f)) { chart(380.dp) }
                Pane(Modifier.width(DETAILS_WIDTH)) { details() }
            }
        } else {
            Pane(Modifier.padding(horizontal = 20.dp)) {
                chart(190.dp)
                details()
            }
        }
    }
}

@Composable
private fun Pane(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun PeriodRow(range: HistoryRange, period: Period, today: LocalDate, onMove: (Int) -> Unit) {
    val name = range.label.lowercase()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onMove(-1) }) { Icon(HydroIcons.Back, "Previous $name") }
        Text(
            when {
                range == HistoryRange.DAY && period.to == today -> "Today"
                range == HistoryRange.DAY -> "${DAY.format(period.from)}, ${period.from.year}"
                range == HistoryRange.YEAR -> "${MONTH.format(period.from)} to ${MONTH.format(period.to)}"
                else -> "${DAY_AND_YEAR.format(period.from)} to ${DAY_AND_YEAR.format(period.to)}"
            },
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
        )
        IconButton({ onMove(1) }, enabled = period.to < today) { Icon(HydroIcons.Forward, "Next $name") }
    }
}

@Composable
private fun PeriodChart(
    range: HistoryRange,
    bars: List<HistoryBar>,
    selected: LocalDate,
    today: LocalDate,
    unit: VolumeUnit,
    onSelect: (LocalDate) -> Unit,
    height: Dp,
) {
    val index = bars.indexOfFirst { selected >= it.from && selected <= it.to }.coerceAtLeast(0)
    val chartBars = bars.mapIndexed { i, bar ->
        val label = when (range) {
            HistoryRange.YEAR -> MONTH_LETTER.format(bar.from)
            HistoryRange.MONTH -> if ((bars.lastIndex - i) % MONTH_LABEL_EVERY == 0) "${bar.from.dayOfMonth}" else ""
            else -> WEEKDAY.format(bar.from)
        }
        ChartBar(bar.averageMl, bar.goalMl, bar.goalMet, label, describe(range, bar, today, unit))
    }
    BarChart(chartBars, index, { onSelect(bars[it].to) }, height)
    Text(
        chartBars[index].description,
        Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium,
    )
    GoalKey(bars[index].goalMl, unit)
}

private fun describe(range: HistoryRange, bar: HistoryBar, today: LocalDate, unit: VolumeUnit): String {
    if (range == HistoryRange.YEAR) {
        val month = MONTH.format(bar.from)
        if (bar.days.isEmpty()) return "$month: no drinks logged"
        val met = bar.days.count { it.goalMet }
        return "$month: ${unit.format(bar.averageMl)} a day, goal met on $met of ${bar.days.size} days"
    }
    val day = DAY.format(bar.from) + if (bar.from == today) " (today)" else ""
    if (bar.days.isEmpty()) return "$day: no drinks logged"
    val result = when {
        bar.goalMet -> "goal met"
        bar.from == today -> "${unit.format(bar.goalMl - bar.averageMl)} to go"
        else -> "${unit.format(bar.goalMl - bar.averageMl)} short"
    }
    return "$day: ${unit.format(bar.averageMl)}, $result"
}

@Composable
private fun DayChart(today: Today, day: LocalDate, drinks: List<Drink>, bar: HistoryBar, height: Dp) {
    val unit = today.settings.volumeUnit
    val zone = ZoneId.systemDefault()
    val timeText = rememberTimeFormat()
    val start = today.settings.schedule.firstHour(day, zone)
    val hours = amountsByHour(drinks, start).mapIndexed { i, ml ->
        val time: LocalTime = start.plus(i.toLong(), ChronoUnit.HOURS).atZone(zone).toLocalTime()
        val label = if (i % HOUR_LABEL_EVERY == 0) timeText(time) else ""
        ChartBar(ml, null, false, label, "${timeText(time)}: ${unit.format(ml)}")
    }
    BarChart(hours, null, null, height)
    Text(
        describe(HistoryRange.DAY, bar, today.day, unit),
        Modifier.padding(top = 10.dp),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun GoalKey(goalMl: Int, unit: VolumeUnit) {
    Text(
        "Dashed line: goal, ${unit.format(goalMl)}. A tick means it was met.",
        color = hydroColors.softInk,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Summary(bars: List<HistoryBar>, unit: VolumeUnit) {
    val summary = summarize(bars)
    Panel {
        if (summary == null) {
            Text("Nothing logged in this time. Drinks you add on Home show up here.", style = MaterialTheme.typography.bodyLarge)
            return@Panel
        }
        Fact("Daily average", unit.format(summary.averageMl))
        HorizontalDivider(color = hydroColors.line)
        Fact("Goal met", "${summary.daysMet} of ${summary.days} days")
        HorizontalDivider(color = hydroColors.line)
        Fact("Best day", "${DAY.format(summary.best.day)}, ${unit.format(summary.best.countedMl)}")
        if (summary.days < bars.sumOf { ChronoUnit.DAYS.between(it.from, it.to) + 1 }) {
            Text(
                "Days without drinks are left out.",
                color = hydroColors.softInk,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
    }
}

@Composable
private fun TypeShares(types: List<TypeTotal>) {
    val total = types.sumOf { it.amountMl }
    if (total == 0) return
    Panel {
        PanelTitle("What you drank")
        types.forEach { (type, amount) ->
            val share = amount.toFloat() / total
            val percent = (share * 100).roundToInt()
            Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(type.label, Modifier.widthIn(min = 104.dp), style = MaterialTheme.typography.bodyLarge)
                Box(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(share).height(12.dp).background(hydroColors.bar, CircleShape))
                }
                Text(
                    if (percent == 0) "<1%" else "$percent%",
                    Modifier.widthIn(min = 52.dp),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun PanelTitle(text: String) {
    Text(text, Modifier.padding(bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}
