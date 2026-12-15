package com.example.habittracker.ui

import com.example.habittracker.domain.TrackerData

/** The three screens (003). [Month] and [Habits] are tabs; [MonthHabits] opens from Month. */
enum class Screen { Month, Habits, MonthHabits }

/** Where the app opens once data has loaded: on Habits until there is a habit to track (003 R7). */
fun startScreen(data: TrackerData): Screen = if (data.library.isEmpty()) Screen.Habits else Screen.Month
