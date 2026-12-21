package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * A habit. A habit has one name, shown in every month that tracks it (002 R10); renaming it in one month gives that
 * month to another habit, of the new name (014 R2). Its [goals] are the habit's too, in
 * the order they were made; which one a month uses is in [TrackerData.monthGoals] (012 R3, R5).
 */
data class Habit(val id: String, val name: String, val goals: List<Goal> = emptyList()) {
    fun goal(id: String?): Goal? = id?.let { goalId -> goals.firstOrNull { it.id == goalId } }
}

/** One of a habit's goals: what counts as done for it in the months that use it (012 R1, R2). */
data class Goal(val id: String, val target: GoalTarget) {
    /** How it is written everywhere (012 R21). */
    val written: String get() = target.written
}

/** A goal is a value or a duration, never both (012 R2). */
sealed interface GoalTarget {
    val written: String

    /** A few words, as typed and trimmed: "2 rubʿ", "in the mosque". */
    data class Words(val text: String) : GoalTarget {
        override val written: String get() = text.trim()
    }

    /** A time from 1 minute to 24 hours, written by 012 R2's table. */
    data class Time(val minutes: Int) : GoalTarget {
        override val written: String get() = Goals.writeMinutes(minutes)
    }
}

/** One entry per habit ticked on a given day. Absence means "not done". */
data class Completion(val date: LocalDate, val habitId: String)

/**
 * Everything the app persists (data format version 4).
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
 *
 * [monthGoals] holds, per month, the goal of each tracked habit that has one there: habit id to goal id (012 R5).
 * Its months are months of [links], and a month uses the goals of the entry it takes its links from, so a new
 * month keeps the goals of the month before as it keeps its habits (012 R6). A habit without an entry has no goal.
 */
data class TrackerData(
    val habits: List<Habit> = emptyList(),
    val links: Map<YearMonth, List<String>> = emptyMap(),
    val completions: Set<Completion> = emptySet(),
    val monthGoals: Map<YearMonth, Map<String, String>> = emptyMap(),
) {
    private val byId: Map<String, Habit> by lazy { habits.associateBy { it.id } }

    fun habit(id: String): Habit? = byId[id]

    /** The month whose entry in [links] (and [monthGoals]) [month] uses: its own, or the nearest earlier one. */
    fun entryMonth(month: YearMonth): YearMonth? =
        if (month in links) month else links.keys.filter { it < month }.maxOrNull()

    fun linkedIds(month: YearMonth): List<String> = entryMonth(month)?.let { links.getValue(it) } ?: emptyList()

    /** The goals of [month]'s tracked habits that have one: habit id to goal id (012 R5). */
    fun monthGoalIds(month: YearMonth): Map<String, String> = entryMonth(month)?.let { monthGoals[it] } ?: emptyMap()

    /** [id]'s goal in [month], or null when it has none there or isn't tracked (012 R5). */
    fun goalOf(month: YearMonth, id: String): Goal? = habit(id)?.goal(monthGoalIds(month)[id])

    /** The months from the first one with habits to [through] that use goal [goalId] of habit [id] (012 R10). */
    fun monthsUsing(id: String, goalId: String, through: YearMonth): List<YearMonth> {
        val first = links.keys.minOrNull() ?: return emptyList()
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= through }
            .filter { monthGoalIds(it)[id] == goalId }.toList()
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
