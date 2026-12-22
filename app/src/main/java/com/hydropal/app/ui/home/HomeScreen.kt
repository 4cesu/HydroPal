package com.hydropal.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hydropal.app.data.Today
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.DropletMood
import com.hydropal.app.ui.LoggedDrink
import com.hydropal.app.ui.components.Chip
import com.hydropal.app.ui.components.DrinkSheet
import com.hydropal.app.ui.components.Droplet
import com.hydropal.app.ui.components.HydroIcons
import com.hydropal.app.ui.components.MainButton
import com.hydropal.app.ui.components.QuietButton
import com.hydropal.app.ui.components.ScreenTitle
import com.hydropal.app.ui.components.label
import com.hydropal.app.ui.theme.hydroColors
import com.hydropal.app.ui.rememberTimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

private const val UNDO_MILLIS = 6_000L
private const val MOST_CUP_ICONS = 10
private val SHORT_SCREEN = 520.dp
private val DROPLET_OVERLAP = 22.dp
private val CONTENT_MAX_WIDTH = 560.dp

/** Water-like top edge of the lower panel. */
private val PoolShape = GenericShape { size, _ ->
    val rise = minOf(size.width * 0.09f, size.height * 0.12f)
    moveTo(0f, rise)
    quadraticTo(size.width * 0.46f, -rise * 0.9f, size.width, rise * 0.8f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
fun HomeScreen(
    today: Today,
    justLogged: LoggedDrink?,
    onLog: (DrinkType, Int) -> Unit,
    onUndo: () -> Unit,
    onUndoExpired: (LoggedDrink) -> Unit,
    onOpenToday: (() -> Unit)?,
    modifier: Modifier = Modifier,
    nextReminder: Instant? = null,
    notice: @Composable () -> Unit = {},
) {
    var choosing by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize().background(hydroColors.background)) {
        val fullHeight = maxHeight
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        if (maxHeight < SHORT_SCREEN && maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().statusBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Header(today)
                    Droplet(today.mood, today.progress, Modifier.weight(1f).padding(bottom = 12.dp))
                }
                Column(
                    Modifier.weight(1.2f).fillMaxHeight().background(hydroColors.card)
                        .statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    notice()
                    Controls(today, onLog, { choosing = true }, onOpenToday, nextReminder)
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                    .heightIn(min = fullHeight - statusBar),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Header(today)
                    Column(Modifier.padding(horizontal = 20.dp)) { notice() }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(-DROPLET_OVERLAP),
                ) {
                    Droplet(today.mood, today.progress, Modifier.width(dropletWidth(fullHeight)))
                    Column(
                        Modifier.fillMaxWidth()
                            .background(hydroColors.card, PoolShape).padding(start = 20.dp, end = 20.dp, top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { Controls(today, onLog, { choosing = true }, onOpenToday, nextReminder.takeIf { fullHeight >= SMALL_PHONE }) }
                }
            }
        }
        UndoBar(justLogged, today, onUndo, onUndoExpired, Modifier.align(Alignment.TopCenter))
    }

    if (choosing) {
        DrinkSheet(
            unit = today.settings.volumeUnit,
            defaultMl = today.settings.cupMl,
            onSave = { type, amount ->
                choosing = false
                onLog(type, amount)
            },
            onDismiss = { choosing = false },
        )
    }
}

/** Smaller on the smallest phones, so the add button stays in view. */
private fun dropletWidth(height: Dp): Dp = if (height < SMALL_PHONE) 84.dp else (height * 0.29f).coerceIn(130.dp, 290.dp)

@Composable
private fun Header(today: Today) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScreenTitle(greeting(today), Modifier.weight(1f), MaterialTheme.typography.headlineMedium)
        if (today.streaks.current > 0) {
            Surface(shape = CircleShape, color = hydroColors.card, contentColor = hydroColors.ink) {
                Text(
                    "${today.streaks.current}-day streak",
                    Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

private val SMALL_PHONE = 560.dp

private fun greeting(today: Today): String {
    val name = today.settings.nickname
    val hi = if (name.isBlank()) "Hi there" else "Hi $name"
    return when (today.mood) {
        DropletMood.THIRSTY -> "$hi,\ntime for a sip"
        DropletMood.OKAY -> "$hi,\nkeep sipping"
        DropletMood.HAPPY -> if (today.drinks.isEmpty()) "$hi,\nready for a sip?" else "$hi,\nnice sipping!"
        DropletMood.CELEBRATING -> if (name.isBlank()) "You did it!" else "You did it,\n$name!"
        DropletMood.SLEEPING -> "$hi,\nrest well"
    }
}

@Composable
private fun Controls(
    today: Today,
    onLog: (DrinkType, Int) -> Unit,
    onOther: () -> Unit,
    onOpenToday: (() -> Unit)?,
    nextReminder: Instant?,
) {
    val unit = today.settings.volumeUnit
    val cup = today.settings.cupMl

    Column(Modifier.widthIn(max = CONTENT_MAX_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
        AmountLeft(today)
        if (nextReminder != null) NextReminder(nextReminder)
        if (today.drinkingTooFast) {
            Text(
                "That's a lot in one hour. Slow down a little, I'll stay quiet for a while.",
                Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = hydroColors.danger,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
        }
        MainButton(
            "Add ${unit.format(cup)} water",
            { onLog(DrinkType.WATER, cup) },
            Modifier.padding(top = 14.dp, bottom = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            unit.cupSizesMl.filter { it != cup }.take(3).forEach { size ->
                Chip(
                    unit.number(size),
                    { onLog(DrinkType.WATER, size) },
                    Modifier.weight(1f),
                    description = "Add ${unit.format(size)} water",
                )
            }
            Chip("Other", onOther, Modifier.weight(1f), description = "Add another drink or amount")
        }
        if (onOpenToday != null) {
            QuietButton("See today's drinks", onOpenToday, Modifier.padding(top = 4.dp))
        } else {
            Box(Modifier.size(20.dp))
        }
    }
}

@Composable
private fun NextReminder(at: Instant) {
    val timeText = rememberTimeFormat()
    val local = at.atZone(ZoneId.systemDefault())
    val day = if (local.toLocalDate() > LocalDate.now()) "tomorrow " else ""
    Text(
        "Next reminder ${day}around ${timeText(local.toLocalTime())}",
        color = hydroColors.softInk,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmountLeft(today: Today) {
    val unit = today.settings.volumeUnit
    val headline = if (today.goalMet) "Goal reached!" else "${unit.format(today.leftMl)} to go"
    Text(
        headline,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.displayMedium,
        textAlign = TextAlign.Center,
    )
    if (today.goalMet) {
        Text("${unit.format(today.countedMl)} today", style = MaterialTheme.typography.titleMedium)
        return
    }
    val cups = today.cupsLeft
    val words = if (cups == 1) "1 cup left" else "$cups cups left"
    FlowRow(
        Modifier.padding(vertical = 4.dp).clearAndSetSemantics { contentDescription = words },
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(if (cups > MOST_CUP_ICONS) 1 else cups) {
            Icon(HydroIcons.Cup, null, Modifier.size(22.dp), tint = hydroColors.teal)
        }
        Text(words, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleMedium)
    }
    Text(
        "${unit.number(today.countedMl)} of ${unit.format(today.goalMl)} today",
        color = hydroColors.softInk,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun UndoBar(
    justLogged: LoggedDrink?,
    today: Today,
    onUndo: () -> Unit,
    onExpired: (LoggedDrink) -> Unit,
    modifier: Modifier,
) {
    var shown by remember { mutableStateOf(justLogged) }
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(justLogged) {
        if (justLogged == null) return@LaunchedEffect
        shown = justLogged
        // Longer when the user asked Android for more time to act.
        delay(accessibility?.calculateRecommendedTimeoutMillis(UNDO_MILLIS, containsText = true, containsControls = true) ?: UNDO_MILLIS)
        onExpired(justLogged)
    }
    AnimatedVisibility(justLogged != null, modifier, enter = fadeIn(), exit = fadeOut()) {
        val drink = shown ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF12454F),
            contentColor = Color.White,
            shadowElevation = 0.dp,
            modifier = Modifier.statusBarsPadding().padding(12.dp).widthIn(max = CONTENT_MAX_WIDTH).fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Added ${today.settings.volumeUnit.format(drink.amountMl)} ${drink.type.label.lowercase()}",
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(onUndo, Modifier.heightIn(min = 48.dp)) {
                    Text("Undo", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
