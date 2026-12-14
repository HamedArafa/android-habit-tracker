package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * A habit in the library (002 R1). Names are global: there is one name per habit, shown in every
 * month (002 R10).
 *
 * Deleting a habit *archives* it (002 R3): an [archived] habit is no longer in the library or the
 * current month, but nothing is removed. All its checkmarks are kept, and past months that tracked
 * it still show its name and checkmarks.
 */
data class Habit(val id: String, val name: String, val archived: Boolean = false)

/** One entry per habit ticked on a given day. Absence means "not done". */
data class Completion(val date: LocalDate, val habitId: String)

/**
 * Everything the app persists (data format version 2).
 *
 * [habits] is the library in creation order, archived habits included.
 *
 * [links] holds, per month, the ids of the habits linked to it, in column order. A month with no
 * entry of its own *inherits* the nearest earlier month's links (002 R9, as 001 R1); an entry with
 * an empty list is an explicit "no habits this month" and is NOT overridden by inheritance (001 R2).
 *
 * Checkmarks are stored per date and habit id and are never removed by unlinking or deleting (002 R3,
 * R5), so linking a habit again in the same month brings them back.
 */
data class TrackerData(
    val habits: List<Habit> = emptyList(),
    val links: Map<YearMonth, List<String>> = emptyMap(),
    val completions: Set<Completion> = emptySet(),
) {
    private val byId: Map<String, Habit> by lazy { habits.associateBy { it.id } }

    /** Habits the user can see and manage on the Habits screen. */
    val library: List<Habit> get() = habits.filterNot { it.archived }

    fun habit(id: String): Habit? = byId[id]

    fun libraryHabit(id: String): Habit? = byId[id]?.takeUnless { it.archived }

    fun linkedIds(month: YearMonth): List<String> {
        links[month]?.let { return it }
        val previous = links.keys.filter { it < month }.maxOrNull() ?: return emptyList()
        return links.getValue(previous)
    }

    fun isLinked(month: YearMonth, id: String): Boolean = id in linkedIds(month)

    /** The columns of [month]: its linked habits, with their current (global) names. */
    fun habitsFor(month: YearMonth): List<Habit> = linkedIds(month).mapNotNull { byId[it] }

    fun completedOn(date: LocalDate): Set<String> =
        completions.filter { it.date == date }.mapTo(HashSet()) { it.habitId }

    /** Checkmarks of [id] in [month], up to and including [until]. */
    fun checkmarks(id: String, month: YearMonth, until: LocalDate = month.atEndOfMonth()): Int =
        completions.count { it.habitId == id && YearMonth.from(it.date) == month && !it.date.isAfter(until) }

    /** The latest month before [month] in which [id] was linked, or null if it never was. */
    fun lastTrackedBefore(month: YearMonth, id: String): YearMonth? {
        val first = links.keys.minOrNull() ?: return null
        var candidate = month.minusMonths(1)
        while (candidate >= first) {
            if (isLinked(candidate, id)) return candidate
            candidate = candidate.minusMonths(1)
        }
        return null
    }
}
