package com.hydropal.app.ui.badges

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hydropal.app.data.DrinkCounts
import com.hydropal.app.domain.Badge
import com.hydropal.app.domain.BadgeProgress
import com.hydropal.app.domain.Streaks
import com.hydropal.app.domain.calculateBadges
import com.hydropal.app.ui.components.DropletBody
import com.hydropal.app.ui.components.ScreenTitle
import com.hydropal.app.ui.components.Water
import com.hydropal.app.ui.theme.hydroColors

private val STREAK_BADGES = listOf(Badge.STREAK_3, Badge.STREAK_7, Badge.STREAK_30, Badge.STREAK_100)

private val Badge.title: String
    get() = when (this) {
        Badge.FIRST_DRINK -> "First drink"
        Badge.FIRST_GOAL -> "First goal"
        Badge.STREAK_3, Badge.STREAK_7, Badge.STREAK_30, Badge.STREAK_100 -> "$target-day streak"
        Badge.DRINKS_100 -> "100 drinks"
        Badge.DRINK_TYPES_5 -> "5 drink types"
    }

private val Badge.mark: String get() = if (this == Badge.FIRST_GOAL) "\u2713" else target.toString()

@Composable
fun BadgesScreen(streaks: Streaks, counts: DrinkCounts, goalsMet: Int) {
    val badges = calculateBadges(streaks, counts.drinks, counts.types, goalsMet)
    LazyVerticalGrid(
        GridCells.Adaptive(104.dp),
        Modifier.fillMaxSize().background(hydroColors.background).statusBarsPadding(),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                ScreenTitle(if (streaks.current == 0) "Badges" else "${streaks.current}-day streak")
                Text(streakText(streaks, badges), style = MaterialTheme.typography.bodyLarge)
            }
        }
        items(badges) { BadgeItem(it) }
    }
}

private fun streakText(streaks: Streaks, badges: List<BadgeProgress>): String {
    val next = badges.firstOrNull { it.badge in STREAK_BADGES && !it.earned }
    val best = if (streaks.best > 0) " Best so far: ${days(streaks.best)}." else ""
    return when {
        next == null -> "You earned every streak badge.$best"
        streaks.current == 0 -> "Reach your daily goal to start a streak.$best"
        else -> "${moreDays(next.badge.target - streaks.current)} to the next streak badge.$best"
    }
}

private fun moreDays(count: Int) = if (count == 1) "1 more day" else "$count more days"

private fun days(count: Int) = if (count == 1) "1 day" else "$count days"

@Composable
private fun BadgeItem(item: BadgeProgress) {
    val colors = hydroColors
    val status = if (item.earned) "Earned" else "${item.progress} of ${item.badge.target}"
    Column(
        Modifier.clearAndSetSemantics { contentDescription = "${item.badge.title}. $status" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.width(84.dp).aspectRatio(220f / 260f)) {
                withTransform({ scale(size.width / 220f, size.width / 220f, Offset.Zero) }) {
                    if (item.earned) {
                        drawPath(DropletBody, Color.White, style = Stroke(14f, join = StrokeJoin.Round))
                        drawPath(DropletBody, Water)
                    } else {
                        val dashes = PathEffect.dashPathEffect(floatArrayOf(16f, 14f))
                        drawPath(DropletBody, colors.softInk, style = Stroke(8f, join = StrokeJoin.Round, pathEffect = dashes))
                    }
                }
            }
            Text(
                item.badge.mark,
                Modifier.padding(top = 32.dp),
                color = if (item.earned) colors.onAccent else colors.softInk,
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        Text(item.badge.title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        Text(status, color = colors.softInk, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
