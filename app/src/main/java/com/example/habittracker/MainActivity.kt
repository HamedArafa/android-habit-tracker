package com.example.habittracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.habittracker.ui.HabitsScreen
import com.example.habittracker.ui.HabitsViewModel
import com.example.habittracker.ui.MonthScreen
import com.example.habittracker.ui.MonthViewModel
import com.example.habittracker.ui.theme.HabitTrackerTheme

/** The two screens (002). Month stays the home screen; Habits opens from its top bar. */
private enum class Screen { Month, Habits }

class MainActivity : ComponentActivity() {
    private val factory by lazy {
        val repository = (application as HabitTrackerApp).repository
        viewModelFactory {
            initializer { MonthViewModel(repository) }
            initializer { HabitsViewModel(repository) }
        }
    }
    private val monthViewModel by lazy { ViewModelProvider(this, factory)[MonthViewModel::class.java] }
    private val habitsViewModel by lazy { ViewModelProvider(this, factory)[HabitsViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HabitTrackerTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.Month) }
                when (screen) {
                    Screen.Month -> MonthScreen(monthViewModel, onOpenHabits = { screen = Screen.Habits })
                    Screen.Habits -> {
                        BackHandler { screen = Screen.Month }
                        HabitsScreen(habitsViewModel, onBack = { screen = Screen.Month })
                    }
                }
            }
        }
    }
}
