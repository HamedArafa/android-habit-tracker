package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

data class Habit(val id: String, val name: String)

/** One entry per habit ticked on a given day. Absence means "not done". */
data class Completion(val date: LocalDate, val habitId: String)

/**
 * Everything the app persists.
 *
 * [plans] holds the habit list defined for a month. A month with no entry of its own *inherits* the
 * most recent earlier plan (see [habitsFor]); an entry with an empty list is an explicit "no habits
 * this month" and is NOT overridden by inheritance.
 *
 * Plans are snapshots: renaming a habit this month never rewrites how a past month looked.
 */
data class TrackerData(
    val plans: Map<YearMonth, List<Habit>> = emptyMap(),
    val completions: Set<Completion> = emptySet(),
) {
    fun habitsFor(month: YearMonth): List<Habit> {
        plans[month]?.let { return it }
        val previous = plans.keys.filter { it < month }.maxOrNull() ?: return emptyList()
        return plans.getValue(previous)
    }

    fun completedOn(date: LocalDate): Set<String> =
        completions.filter { it.date == date }.mapTo(HashSet()) { it.habitId }
}
