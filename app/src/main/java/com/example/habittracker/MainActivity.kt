package com.example.habittracker

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.habittracker.ui.HabitsScreen
import com.example.habittracker.ui.HabitsViewModel
import com.example.habittracker.ui.HabitChartScreen
import com.example.habittracker.ui.InsightsScreen
import com.example.habittracker.ui.InsightsViewModel
import com.example.habittracker.ui.MergeScreen
import com.example.habittracker.ui.MonthHabitsScreen
import com.example.habittracker.ui.MonthHabitsViewModel
import com.example.habittracker.ui.MonthScreen
import com.example.habittracker.ui.MonthViewModel
import com.example.habittracker.ui.Screen
import com.example.habittracker.ui.SettingsScreen
import com.example.habittracker.ui.theme.HabitTrackerTheme

class MainActivity : ComponentActivity() {
    companion object {
        /** The [Screen] to open on, by name. The Today widget sends it (007 R8). */
        const val EXTRA_SCREEN = "screen"
    }

    private val app by lazy { application as HabitTrackerApp }
    private val repository by lazy { app.repository }
    private val viewModels: ViewModelProvider by lazy {
        ViewModelProvider(
            this,
            viewModelFactory {
                initializer { MonthViewModel(repository) }
                initializer { HabitsViewModel(repository) }
                initializer { InsightsViewModel(repository) }
                initializer {
                    val month = viewModels[MonthViewModel::class.java]
                    MonthHabitsViewModel(repository, shownMonth = month.shownMonth, unlocked = month.unlocked)
                }
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_HabitTracker) // the start screen was the window's background until now (006 R14)
        super.onCreate(savedInstanceState)
        val phoneIsDark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        edgeToEdge(app.theme.choice.value.isDark(phoneIsDark))
        setContent {
            // Read before the first frame, so the app never flashes the other theme (009 R16).
            val choice by app.theme.choice.collectAsState()
            val dark = choice.isDark(isSystemInDarkTheme())
            // The status and navigation bar icons follow the app's theme, not the phone's.
            LaunchedEffect(dark) { edgeToEdge(dark) }
            HabitTrackerTheme(dark) { App() }
        }
    }

    /** Edge to edge, with bar icons that can be seen on the app's theme. */
    private fun edgeToEdge(dark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun versionName(): String =
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

    private fun startScreen(): Screen =
        intent.getStringExtra(EXTRA_SCREEN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.Month

    @Composable
    private fun App() {
        // Month, unless the Today widget asks for the month's habits (006 R10, 007 R8).
        var screen by rememberSaveable { mutableStateOf(startScreen()) }
        // A habit whose name was tapped in Month, to show it in the month's habits (008 R20).
        var focus by rememberSaveable { mutableStateOf<String?>(null) }
        // The habit whose chart is open, from Habits (010 R18).
        var chart by rememberSaveable { mutableStateOf<String?>(null) }
        val monthViewModel = viewModels[MonthViewModel::class.java]
        val monthHabitsViewModel = viewModels[MonthHabitsViewModel::class.java]
        val insightsViewModel = viewModels[InsightsViewModel::class.java]
        // Habits keeps its scroll and its open Archived while a habit's chart is open, so Back returns to the same
        // place (010 R18); a tab opens it afresh, as before (003 R15).
        val saved = rememberSaveableStateHolder()
        fun select(tab: Screen) {
            saved.removeState(Screen.Habits.name)
            screen = tab
        }
        /** The current month's habits, from Insights or a habit's page with nothing to draw (010 R16, R21). */
        fun openMonthHabits() {
            monthViewModel.showCurrentMonth()
            screen = Screen.MonthHabits
        }

        BackHandler(enabled = screen.back != null) {
            val back = screen.back ?: return@BackHandler
            if (screen.tab != Screen.Habits || back != Screen.Habits) saved.removeState(Screen.Habits.name)
            screen = back
        }
        Column(Modifier.fillMaxSize()) {
            // The tabs below already keep clear of the system navigation bar.
            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))) {
                when (screen) {
                    Screen.Month -> MonthScreen(
                        monthViewModel,
                        monthHabitsViewModel,
                        // For the month on screen: the current one, or a past one while unlocked (008 R20).
                        onOpenHabits = { habit ->
                            focus = habit
                            screen = Screen.MonthHabits
                        },
                    )
                    Screen.Insights -> InsightsScreen(insightsViewModel, onAddHabits = ::openMonthHabits)
                    Screen.Habits -> saved.SaveableStateProvider(Screen.Habits.name) {
                        HabitsScreen(viewModels[HabitsViewModel::class.java], onOpen = { id ->
                            chart = id
                            insightsViewModel.open(id)
                            screen = Screen.HabitChart
                        })
                    }
                    Screen.HabitChart -> {
                        // After a rotation or a restart of the app's process, the page asks for its habit again.
                        LaunchedEffect(chart) { chart?.let(insightsViewModel::open) }
                        HabitChartScreen(insightsViewModel, onBack = { screen = Screen.Habits }, onOpenMonthHabits = ::openMonthHabits)
                    }
                    Screen.MonthHabits -> MonthHabitsScreen(
                        monthHabitsViewModel, focus, onFocusShown = { focus = null }, onBack = { screen = Screen.Month },
                        onOpenMerge = { incoming, kept ->
                            monthHabitsViewModel.openMerge(incoming, kept)
                            screen = Screen.Merge
                        },
                    )
                    // After a rotation the page still has its habit: the ViewModel lives as long as the activity's.
                    Screen.Merge -> MergeScreen(monthHabitsViewModel, onBack = { screen = Screen.MonthHabits }, onDone = { screen = Screen.MonthHabits })
                    Screen.Settings -> SettingsScreen(app.theme, versionName())
                }
            }
            Tabs(screen, onSelect = ::select)
        }
    }
}

/** On every screen, so each tab is always one tap away (003 R2, 009 R16, 010 R4). */
@Composable
private fun Tabs(screen: Screen, onSelect: (Screen) -> Unit) {
    // A month's habits belong to Month, a habit's chart to Habits.
    val tab = screen.tab
    val colors = MaterialTheme.colorScheme
    val itemColors = NavigationBarItemDefaults.colors(
        indicatorColor = colors.primaryContainer,
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColor = colors.onSurface,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
    Column {
        HorizontalDivider(color = colors.outlineVariant)
        NavigationBar(containerColor = colors.surfaceContainerLowest) {
            NavigationBarItem(
                selected = tab == Screen.Month,
                onClick = { onSelect(Screen.Month) },
                icon = { Icon(painterResource(R.drawable.ic_month), contentDescription = null) },
                label = { TabLabel(stringResource(R.string.tab_month), tab == Screen.Month) },
                colors = itemColors,
            )
            NavigationBarItem(
                selected = tab == Screen.Insights,
                onClick = { onSelect(Screen.Insights) },
                icon = { Icon(painterResource(R.drawable.ic_insights), contentDescription = null) },
                label = { TabLabel(stringResource(R.string.tab_insights), tab == Screen.Insights) },
                colors = itemColors,
            )
            NavigationBarItem(
                selected = tab == Screen.Habits,
                onClick = { onSelect(Screen.Habits) },
                icon = { Icon(painterResource(R.drawable.ic_habits), contentDescription = null) },
                label = { TabLabel(stringResource(R.string.tab_habits), tab == Screen.Habits) },
                colors = itemColors,
            )
            NavigationBarItem(
                selected = tab == Screen.Settings,
                onClick = { onSelect(Screen.Settings) },
                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                label = { TabLabel(stringResource(R.string.settings), tab == Screen.Settings) },
                colors = itemColors,
            )
        }
    }
}

@Composable
private fun TabLabel(text: String, selected: Boolean) =
    Text(text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
