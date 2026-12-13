package com.example.habittracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider
import com.example.habittracker.ui.HabitScreen
import com.example.habittracker.ui.HabitViewModel
import com.example.habittracker.ui.theme.HabitTrackerTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HabitViewModel by lazy {
        val repository = (application as HabitTrackerApp).repository
        ViewModelProvider(
            this,
            viewModelFactory { initializer { HabitViewModel(repository) } },
        )[HabitViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HabitTrackerTheme {
                HabitScreen(viewModel)
            }
        }
    }
}
