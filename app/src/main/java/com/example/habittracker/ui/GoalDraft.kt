package com.example.habittracker.ui

import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Goals
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import java.time.LocalDate
import java.time.YearMonth

/** The goal editor's two kinds, "Words | Time" (012 R31). */
enum class GoalKind { Words, Time }

/**
 * What the goal editor holds (012 R31): the kind chosen, and what was typed in each, kept when switching. Pure, so
 * its errors are tested on the JVM.
 */
data class GoalDraft(
    val kind: GoalKind = GoalKind.Words,
    val words: String = "",
    val hours: String = "",
    val minutes: String = "",
) {
    /** Empty hours or minutes count as 0 (R31). */
    val totalMinutes: Int get() = (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)

    val target: GoalTarget get() = when (kind) {
        GoalKind.Words -> GoalTarget.Words(words)
        GoalKind.Time -> GoalTarget.Time(totalMinutes)
    }

    /**
     * Why it can't be saved for [habit] (R32): words empty after trimming, shown only once [tried]; a time outside 1
     * minute to 24 hours; a goal of [habit] written the same way, other than [editing]. Null when it can.
     */
    fun error(habit: Habit?, editing: String? = null, tried: Boolean = false): HabitError? {
        val problem = Goals.problem(target)
        return when {
            problem == HabitError.GoalEmpty -> if (tried) problem else null
            problem != null -> problem
            habit != null && Goals.sameWriting(habit, target, except = editing) != null -> HabitError.DuplicateGoal
            else -> null
        }
    }

    /** Whether the button can save it: nothing wrong, words not empty (R32). */
    fun canSave(habit: Habit?, editing: String? = null): Boolean = error(habit, editing, tried = true) == null

    /** Typing past 30 characters is stopped (R31). */
    fun withWords(text: String): GoalDraft = copy(words = text.take(Goals.MAX_WORDS))

    /** Only digits, hours 0–24 and minutes 0–59 as typed (R31). */
    fun withHours(text: String): GoalDraft = copy(hours = text.filter { it.isDigit() }.take(2))
    fun withMinutes(text: String): GoalDraft = copy(minutes = text.filter { it.isDigit() }.take(2))

    companion object {
        /** The editor filled with [goal], to edit it, or with what a joined habit's name says (R30, R36). */
        fun of(target: GoalTarget?): GoalDraft = when (target) {
            null -> GoalDraft()
            is GoalTarget.Words -> GoalDraft(GoalKind.Words, words = target.text)
            is GoalTarget.Time -> GoalDraft(
                GoalKind.Time,
                hours = (target.minutes / 60).takeIf { it > 0 }?.toString().orEmpty(),
                minutes = (target.minutes % 60).takeIf { it > 0 }?.toString().orEmpty(),
            )
        }

        fun of(goal: Goal): GoalDraft = of(goal.target)
    }
}

/**
 * Whether the goal sheet says that all of the month's ticks will count at the chosen goal (012 R33): only when the
 * month has ticks of the habit and the choice differs from the month's goal.
 */
fun showsWholeMonthLine(ticks: Int, monthGoalId: String?, chosenGoalId: String?, choosingNew: Boolean): Boolean =
    ticks > 0 && (choosingNew || chosenGoalId != monthGoalId)

/**
 * The last day before today in [month], for "the 1st to the 14th too" (R33): null when the month is over or today is
 * the 1st, where the line says "All of …'s ticks" only.
 */
fun wholeMonthUntil(month: YearMonth, today: LocalDate): Int? =
    if (YearMonth.from(today) == month && today.dayOfMonth > 1) today.dayOfMonth - 1 else null

/** "1st", "2nd", "3rd", "14th", "21st" (English, as the texts are for now). */
fun ordinal(day: Int): String {
    val suffix = if (day % 100 in 11..13) "th" else when (day % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$day$suffix"
}

/** "Sep", "Sep and Oct", "Sep to Dec", runs joined with ", " (012 R29, R36). [name] writes one month. */
fun monthsText(months: List<YearMonth>, name: (YearMonth) -> String, and: String = " and ", to: String = " to "): String {
    val runs = mutableListOf<MutableList<YearMonth>>()
    months.sorted().forEach { if (runs.isNotEmpty() && runs.last().last().plusMonths(1) == it) runs.last() += it else runs += mutableListOf(it) }
    return runs.joinToString(", ") { run ->
        when (run.size) {
            1 -> name(run.first())
            2 -> name(run.first()) + and + name(run.last())
            else -> name(run.first()) + to + name(run.last())
        }
    }
}
