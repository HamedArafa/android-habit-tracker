package com.example.habittracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.ui.HabitsScreen
import com.example.habittracker.ui.HabitsViewModel
import com.example.habittracker.ui.MonthHabitsScreen
import com.example.habittracker.ui.MonthHabitsViewModel
import com.example.habittracker.ui.MonthScreen
import com.example.habittracker.ui.MonthViewModel
import com.example.habittracker.ui.Screen
import com.example.habittracker.ui.startScreen
import com.example.habittracker.ui.theme.HabitTrackerTheme

class MainActivity : ComponentActivity() {
    private val repository by lazy { (application as HabitTrackerApp).repository }
    private val viewModels: ViewModelProvider by lazy {
        ViewModelProvider(
            this,
            viewModelFactory {
                initializer { MonthViewModel(repository) }
                initializer { HabitsViewModel(repository) }
                initializer { MonthHabitsViewModel(repository, editing = viewModels[MonthViewModel::class.java].editing) }
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HabitTrackerTheme { App() } }
    }

    @Composable
    private fun App() {
        val monthViewModel = viewModels[MonthViewModel::class.java]
        // null until the data has loaded and the start screen is known, or a tab is tapped (003 R7).
        var chosen by rememberSaveable { mutableStateOf<Screen?>(null) }
        val repositoryState by repository.state.collectAsStateWithLifecycle()
        val start = (repositoryState as? RepositoryState.Loaded)?.let { startScreen(it.data) }
        LaunchedEffect(start) { if (chosen == null) chosen = start }
        val screen = chosen ?: start ?: Screen.Month

        fun chooseCurrentMonthHabits() {
            monthViewModel.showCurrentMonth() // so Back shows the month that was just set up (003 R2)
            chosen = Screen.MonthHabits
        }

        BackHandler(enabled = screen != Screen.Month) { chosen = Screen.Month }
        Column(Modifier.fillMaxSize()) {
            // The tabs below already keep clear of the system navigation bar.
            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))) {
                when (screen) {
                    Screen.Month -> MonthScreen(
                        monthViewModel,
                        // For the month on screen: the current one, or a past one being edited (004 R6).
                        onChooseHabits = { chosen = Screen.MonthHabits },
                        onOpenHabits = { chosen = Screen.Habits },
                    )
                    Screen.Habits -> HabitsScreen(
                        viewModels[HabitsViewModel::class.java],
                        onTrackHabits = ::chooseCurrentMonthHabits,
                        onOpenMonth = {
                            monthViewModel.showCurrentMonth()
                            chosen = Screen.Month
                        },
                    )
                    Screen.MonthHabits -> MonthHabitsScreen(
                        viewModels[MonthHabitsViewModel::class.java],
                        onBack = { chosen = Screen.Month },
                        onOpenHabits = { chosen = Screen.Habits },
                    )
                }
            }
            Tabs(screen, onSelect = { chosen = it })
        }
    }
}

/** On every screen, so Habits is always one tap away (003 R2). */
@Composable
private fun Tabs(screen: Screen, onSelect: (Screen) -> Unit) {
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
                selected = screen != Screen.Habits,
                onClick = { onSelect(Screen.Month) },
                icon = { Icon(painterResource(R.drawable.ic_month), contentDescription = null) },
                label = { TabLabel(stringResource(R.string.tab_month), screen != Screen.Habits) },
                colors = itemColors,
            )
            NavigationBarItem(
                selected = screen == Screen.Habits,
                onClick = { onSelect(Screen.Habits) },
                icon = { Icon(painterResource(R.drawable.ic_habits), contentDescription = null) },
                label = { TabLabel(stringResource(R.string.tab_habits), screen == Screen.Habits) },
                colors = itemColors,
            )
        }
    }
}

@Composable
private fun TabLabel(text: String, selected: Boolean) =
    Text(text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
