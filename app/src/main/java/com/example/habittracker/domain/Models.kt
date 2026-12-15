package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * A habit in the library (002 R1). Names are global: there is one name per habit, shown in every
 * month (002 R10).
 *
 * [archived] is a state, not a removal (003 R18): an archived habit is out of the library, but its
 * checkmarks, its id and every month's links stay as they are, so it can be restored at any time.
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
 * Changing a past month gives the next one its own entry first, so it doesn't change too (004 R11).
 *
 * Checkmarks are stored per date and habit id and are never removed by unlinking or archiving (002 R5,
 * 003 R18), so linking a habit again in the same month brings them back.
 */
data class TrackerData(
    val habits: List<Habit> = emptyList(),
    val links: Map<YearMonth, List<String>> = emptyMap(),
    val completions: Set<Completion> = emptySet(),
) {
    private val byId: Map<String, Habit> by lazy { habits.associateBy { it.id } }

    /** Active habits, in creation order: the ones that can be linked, ticked and renamed. */
    val library: List<Habit> get() = habits.filterNot { it.archived }

    val archived: List<Habit> get() = habits.filter { it.archived }

    fun habit(id: String): Habit? = byId[id]

    fun libraryHabit(id: String): Habit? = byId[id]?.takeUnless { it.archived }

    fun linkedIds(month: YearMonth): List<String> {
        links[month]?.let { return it }
        val previous = links.keys.filter { it < month }.maxOrNull() ?: return emptyList()
        return links.getValue(previous)
    }

    fun isLinked(month: YearMonth, id: String): Boolean = id in linkedIds(month)

    /** The habits linked to [month], in column order, with their current (global) names. */
    fun habitsFor(month: YearMonth): List<Habit> = linkedIds(month).mapNotNull { byId[it] }

    /**
     * The columns [month] shows. A month that has ended never hides history (003 R19): after its
     * linked habits come the others with a checkmark in it, in creation order, archived or not. They
     * were removed during that month. While a month is [current], a removed habit stays hidden.
     */
    fun columnsFor(month: YearMonth, current: YearMonth): List<Habit> {
        val linked = habitsFor(month)
        if (month >= current) return linked
        val linkedIds = linked.mapTo(HashSet()) { it.id }
        val ticked = completions.filter { YearMonth.from(it.date) == month }.mapTo(HashSet()) { it.habitId }
        return linked + habits.filter { it.id in ticked && it.id !in linkedIds }
    }

    /** Used means ticked at least once, in any month (004 R9). */
    fun isUsed(id: String): Boolean = completions.any { it.habitId == id }

    fun completedOn(date: LocalDate): Set<String> =
        completions.filter { it.date == date }.mapTo(HashSet()) { it.habitId }

    /** Every checkmark of [id] from [from] to [to], oldest first, archived or not (003 R18). */
    fun history(id: String, from: YearMonth, to: YearMonth): List<LocalDate> =
        completions.filter { it.habitId == id && YearMonth.from(it.date) in from..to }.map { it.date }.sorted()

    /** Checkmarks of [id] in [month], up to and including [until]. */
    fun checkmarks(id: String, month: YearMonth, until: LocalDate = month.atEndOfMonth()): Int =
        completions.count { it.habitId == id && YearMonth.from(it.date) == month && !it.date.isAfter(until) }

    /** The latest month before [month] that shows [id]'s column (003 R5, R19), or null if none does. */
    fun lastTrackedBefore(month: YearMonth, id: String): YearMonth? {
        val first = links.keys.minOrNull() ?: return null
        var candidate = month.minusMonths(1)
        while (candidate >= first) {
            if (isLinked(candidate, id) || checkmarks(id, candidate) > 0) return candidate
            candidate = candidate.minusMonths(1)
        }
        return null
    }
}
