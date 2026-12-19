package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

/** A habit. Names are global: there is one name per habit, shown in every month (002 R10). */
data class Habit(val id: String, val name: String)

/** One entry per habit ticked on a given day. Absence means "not done". */
data class Completion(val date: LocalDate, val habitId: String)

/**
 * Everything the app persists (data format version 3).
 *
 * [habits] are all habits in creation order, tracked or not.
 *
 * [links] holds, per month, the ids of the habits linked to it, in column order: those are the habits the
 * month tracks, and the only ones it shows (006 R9). A month with no entry of its own *inherits* the
 * nearest earlier month's links (002 R9, as 001 R1); an entry with an empty list is an explicit "no habits
 * this month" and is NOT overridden by inheritance (001 R2). Changing a past month gives the next one its
 * own entry first, so it doesn't change too (004 R11).
 *
 * Checkmarks are stored per date and habit id and are never removed by unlinking (002 R5), so linking a
 * habit again in the same month brings them back.
 */
data class TrackerData(
    val habits: List<Habit> = emptyList(),
    val links: Map<YearMonth, List<String>> = emptyMap(),
    val completions: Set<Completion> = emptySet(),
) {
    private val byId: Map<String, Habit> by lazy { habits.associateBy { it.id } }

    fun habit(id: String): Habit? = byId[id]

    fun linkedIds(month: YearMonth): List<String> {
        links[month]?.let { return it }
        val previous = links.keys.filter { it < month }.maxOrNull() ?: return emptyList()
        return links.getValue(previous)
    }

    fun isLinked(month: YearMonth, id: String): Boolean = id in linkedIds(month)

    /** The habits linked to [month], in column order, with their current (global) names. */
    fun habitsFor(month: YearMonth): List<Habit> = linkedIds(month).mapNotNull { byId[it] }

    /** Archived means that no month tracks it, past months included (006 R7). It is worked out, never set. */
    fun isArchived(id: String): Boolean = links.values.none { id in it }

    /** Used means ticked at least once, in any month (004 R9). */
    fun isUsed(id: String): Boolean = completions.any { it.habitId == id }

    fun completedOn(date: LocalDate): Set<String> =
        completions.filter { it.date == date }.mapTo(HashSet()) { it.habitId }

    /** Every checkmark of [id] from [from] to [to], oldest first, whether or not a month tracks it. */
    fun history(id: String, from: YearMonth, to: YearMonth): List<LocalDate> =
        completions.filter { it.habitId == id && YearMonth.from(it.date) in from..to }.map { it.date }.sorted()

    /** Checkmarks of [id] in [month], up to and including [until]. */
    fun checkmarks(id: String, month: YearMonth, until: LocalDate = month.atEndOfMonth()): Int =
        completions.count { it.habitId == id && YearMonth.from(it.date) == month && !it.date.isAfter(until) }

    /** The latest month before [month] that tracks [id] or has checkmarks of it (006 R5), or null. */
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
