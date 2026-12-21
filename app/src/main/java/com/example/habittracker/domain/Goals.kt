package com.example.habittracker.domain

/**
 * Writing and checking goals (012 R2, R3). Pure, like the rules.
 *
 * Durations are written in English ("1 h 30 min") here, so every screen, the widget and TalkBack write them the
 * same way (012 R21); they move to resources with the rest of the texts when the app is translated.
 */
object Goals {
    const val MAX_WORDS = 30
    const val MAX_MINUTES = 24 * 60

    /** 012 R2's table: "15 min", "1 h", "1 h 30 min". */
    fun writeMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    /** Why [target] can't be a goal, or null (012 R2, R32). */
    fun problem(target: GoalTarget): HabitError? = when (target) {
        is GoalTarget.Words -> when {
            target.text.isBlank() -> HabitError.GoalEmpty
            target.text.trim().length > MAX_WORDS -> HabitError.GoalTooLong
            else -> null
        }
        is GoalTarget.Time -> if (target.minutes in 1..MAX_MINUTES) null else HabitError.GoalTime
    }

    /** The goal of [habit] written like [target], other than [except]: two can't be (012 R3). Case is ignored. */
    fun sameWriting(habit: Habit, target: GoalTarget, except: String? = null): Goal? =
        habit.goals.firstOrNull { it.id != except && it.written.equals(target.written, ignoreCase = true) }

    /** [target] trimmed, as it is saved. */
    fun clean(target: GoalTarget): GoalTarget = when (target) {
        is GoalTarget.Words -> GoalTarget.Words(target.text.trim())
        is GoalTarget.Time -> target
    }
}
