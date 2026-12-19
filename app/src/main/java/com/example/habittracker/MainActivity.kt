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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.habittracker.ui.MonthHabitsScreen
import com.example.habittracker.ui.MonthHabitsViewModel
import com.example.habittracker.ui.MonthScreen
import com.example.habittracker.ui.MonthViewModel
import com.example.habittracker.ui.Screen
import com.example.habittracker.ui.theme.HabitTrackerTheme

class MainActivity : ComponentActivity() {
    companion object {
        /** The [Screen] to open on, by name. The Today widget sends it (007 R8). */
        const val EXTRA_SCREEN = "screen"
    }

    private val repository by lazy { (application as HabitTrackerApp).repository }
    private val viewModels: ViewModelProvider by lazy {
        ViewModelProvider(
            this,
            viewModelFactory {
                initializer { MonthViewModel(repository) }
                initializer { HabitsViewModel(repository) }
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
        enableEdgeToEdge()
        setContent { HabitTrackerTheme { App() } }
    }

    private fun startScreen(): Screen =
        intent.getStringExtra(EXTRA_SCREEN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.Month

    @Composable
    private fun App() {
        // Month, unless the Today widget asks for the month's habits (006 R10, 007 R8).
        var screen by rememberSaveable { mutableStateOf(startScreen()) }
        // A habit whose name was tapped in Month, to show it in the month's habits (008 R20).
        var focus by rememberSaveable { mutableStateOf<String?>(null) }
        val monthHabitsViewModel = viewModels[MonthHabitsViewModel::class.java]

        BackHandler(enabled = screen != Screen.Month) { screen = Screen.Month }
        Column(Modifier.fillMaxSize()) {
            // The tabs below already keep clear of the system navigation bar.
            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))) {
                when (screen) {
                    Screen.Month -> MonthScreen(
                        viewModels[MonthViewModel::class.java],
                        monthHabitsViewModel,
                        // For the month on screen: the current one, or a past one while unlocked (008 R20).
                        onOpenHabits = { habit ->
                            focus = habit
                            screen = Screen.MonthHabits
                        },
                    )
                    Screen.Habits -> HabitsScreen(viewModels[HabitsViewModel::class.java])
                    Screen.MonthHabits -> MonthHabitsScreen(monthHabitsViewModel, focus, onFocusShown = { focus = null }, onBack = { screen = Screen.Month })
                }
            }
            Tabs(screen, onSelect = { screen = it })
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
