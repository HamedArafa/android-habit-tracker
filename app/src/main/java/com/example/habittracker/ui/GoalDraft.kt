package com.example.habittracker.ui

import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Goals
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError

/** The goal editor's two kinds, "Value | Time" (012 R31, 014 R10). Words is the value: any few words. */
enum class GoalKind { Words, Time }

/** Hours or Minutes, the time field that is out of range (014 R24). */
enum class TimeField { Hours, Minutes }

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

    /** Nothing given yet: a value empty after trimming, or no time (both empty, or 0 h 0 min) (014 R9). */
    val isEmpty: Boolean get() = when (kind) {
        GoalKind.Words -> words.isBlank()
        GoalKind.Time -> totalMinutes == 0
    }

    /**
     * Why it can't be saved for [habit] (R32): nothing given, said only once [tried], so nothing is red before anything
     * is typed (014 R9); a time over 24 hours; a goal of [habit] written the same way, other than [editing]. Null when
     * it can.
     */
    fun error(habit: Habit?, editing: String? = null, tried: Boolean = false): HabitError? {
        if (isEmpty) return if (!tried) null else if (kind == GoalKind.Words) HabitError.GoalEmpty else HabitError.GoalTime
        val problem = Goals.problem(target)
        return when {
            problem != null -> problem
            habit != null && Goals.sameWriting(habit, target, except = editing) != null -> HabitError.DuplicateGoal
            else -> null
        }
    }

    /** Whether the button can save it: something given and nothing wrong (R32, 014 R9). */
    fun canSave(habit: Habit?, editing: String? = null): Boolean = error(habit, editing, tried = true) == null

    /** The field that takes the time over 24 hours (014 R24): Hours past 24, or else Minutes. Null when in range. */
    val fieldOutOfRange: TimeField? get() = when {
        kind != GoalKind.Time || totalMinutes <= Goals.MAX_MINUTES -> null
        (hours.toIntOrNull() ?: 0) > Goals.MAX_MINUTES / 60 -> TimeField.Hours
        else -> TimeField.Minutes
    }

    /** Typing past 30 characters is stopped (R31). */
    fun withWords(text: String): GoalDraft = copy(words = text.take(Goals.MAX_WORDS))

    /** Only digits, hours 0–24 and minutes 0–59 as typed (R31). */
    fun withHours(text: String): GoalDraft = copy(hours = text.filter { it.isDigit() }.take(2))
    fun withMinutes(text: String): GoalDraft = copy(minutes = text.filter { it.isDigit() }.take(2))

    companion object {
        /** The editor filled with [target], to edit it (R30). */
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
