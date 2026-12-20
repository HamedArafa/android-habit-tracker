package com.example.habittracker.ui

/**
 * The screens (003, 009 R16, 010 R4). [Month], [Insights], [Habits] and [Settings] are tabs; [MonthHabits] opens
 * from Month, and [HabitChart] from Habits (010 R18). The app always opens on [Month], also without any habits
 * (006 R10).
 */
enum class Screen { Month, Insights, Habits, MonthHabits, HabitChart, Settings,
    /** Make it a goal of…, opened from <Month> habits (012 R36). */
    Merge;

    /** The tab a screen belongs to: a page opened from a tab keeps it selected. */
    val tab: Screen get() = when (this) {
        MonthHabits, Merge -> Month
        HabitChart -> Habits
        else -> this
    }

    /** Where Back goes: a page back to its tab, a tab to Month, and Month leaves the app. */
    val back: Screen? get() = when (this) {
        Month -> null
        HabitChart -> Habits
        Merge -> MonthHabits
        else -> Month
    }
}
