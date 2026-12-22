package com.hydropal.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hydropal.app.data.Today
import com.hydropal.app.ui.badges.BadgesScreen
import com.hydropal.app.ui.components.HydroIcons
import com.hydropal.app.ui.history.HistoryScreen
import com.hydropal.app.ui.settings.SettingsScreen
import com.hydropal.app.ui.theme.hydroColors

private val RAIL_WIDTH = 600.dp

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", HydroIcons.Home),
    HISTORY("History", HydroIcons.History),
    BADGES("Badges", HydroIcons.Badges),
    SETTINGS("Settings", HydroIcons.Settings),
}

/** Bottom bar on narrow windows, side rail on wide ones. */
@Composable
fun MainShell(today: Today, viewModel: AppViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val saved = rememberSaveableStateHolder()
    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(hydroColors.card)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        val wide = maxWidth >= RAIL_WIDTH
        // The content has one place in the code for both layouts, or turning the device would lose typed input.
        Row {
            if (wide) SideRail(tab) { tab = it }
            Column(Modifier.weight(1f)) {
                Box(if (wide) Modifier.weight(1f).navigationBarsPadding() else Modifier.weight(1f)) {
                    saved.SaveableStateProvider(tab) { TabContent(tab, today, viewModel) }
                }
                if (!wide) BottomBar(tab) { tab = it }
            }
        }
    }
}

@Composable
private fun TabContent(tab: Tab, today: Today, viewModel: AppViewModel) {
    val totals by viewModel.dayTotals.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    when (tab) {
        Tab.HOME -> HomeTab(today, viewModel)
        Tab.HISTORY -> totals?.let { HistoryScreen(today, it, viewModel) }
        Tab.BADGES -> {
            val loadedTotals = totals ?: return
            val loadedCounts = counts ?: return
            BadgesScreen(today.streaks, loadedCounts, loadedTotals.count { it.goalMet })
        }
        Tab.SETTINGS -> SettingsScreen(today.settings, viewModel)
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    val colors = hydroColors
    NavigationBar(containerColor = colors.card, tonalElevation = 0.dp) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, null) },
                label = { TabLabel(tab, tab == current) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.teal, selectedTextColor = colors.teal,
                    indicatorColor = colors.background,
                    unselectedIconColor = colors.softInk, unselectedTextColor = colors.softInk,
                ),
            )
        }
    }
}

@Composable
private fun SideRail(current: Tab, onSelect: (Tab) -> Unit) {
    val colors = hydroColors
    NavigationRail(containerColor = colors.card) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Tab.entries.forEach { tab ->
                NavigationRailItem(
                    selected = tab == current,
                    onClick = { onSelect(tab) },
                    icon = { Icon(tab.icon, null) },
                    label = { TabLabel(tab, tab == current) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = colors.teal, selectedTextColor = colors.teal,
                        indicatorColor = colors.background,
                        unselectedIconColor = colors.softInk, unselectedTextColor = colors.softInk,
                    ),
                )
            }
        }
    }
}

@Composable
private fun TabLabel(tab: Tab, selected: Boolean) {
    val style = MaterialTheme.typography.labelMedium
    Text(tab.label, style = if (selected) style.copy(fontWeight = FontWeight.ExtraBold) else style, maxLines = 1)
}
