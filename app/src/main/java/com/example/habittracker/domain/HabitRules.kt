package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

enum class HabitError { BlankName, NameTooLong, DuplicateName, NotToday, UnknownHabit, NotReady }

sealed interface Outcome {
    data class Ok(val data: TrackerData) : Outcome
    data class Failed(val error: HabitError) : Outcome
}

/**
 * All business rules as pure functions of (data, today, input) -> Outcome. No clock, no IO, no
 * randomness (ids are passed in), so every rule is trivially testable.
 *
 * Rules:
 *  - Only *today* can be checked/unchecked, and only for a habit in today's month.
 *  - Habits can only be edited for the *current* month; past months are history.
 *  - The first edit in a month materialises that month's plan from the inherited one.
 */
object HabitRules {
    const val MAX_NAME_LENGTH = 40

    fun setCompleted(
        data: TrackerData,
        today: LocalDate,
        date: LocalDate,
        habitId: String,
        completed: Boolean,
    ): Outcome {
        if (date != today) return Outcome.Failed(HabitError.NotToday)
        if (data.habitsFor(YearMonth.from(date)).none { it.id == habitId }) {
            return Outcome.Failed(HabitError.UnknownHabit)
        }
        val completion = Completion(date, habitId)
        val updated = if (completed) data.completions + completion else data.completions - completion
        return Outcome.Ok(data.copy(completions = updated))
    }

    fun addHabit(data: TrackerData, today: LocalDate, id: String, name: String): Outcome {
        val month = YearMonth.from(today)
        val plan = data.habitsFor(month)
        val clean = name.trim()
        nameError(clean, plan, ignoreId = null)?.let { return Outcome.Failed(it) }
        return Outcome.Ok(data.withPlan(month, plan + Habit(id, clean)))
    }

    fun renameHabit(data: TrackerData, today: LocalDate, id: String, name: String): Outcome {
        val month = YearMonth.from(today)
        val plan = data.habitsFor(month)
        if (plan.none { it.id == id }) return Outcome.Failed(HabitError.UnknownHabit)
        val clean = name.trim()
        nameError(clean, plan, ignoreId = id)?.let { return Outcome.Failed(it) }
        return Outcome.Ok(data.withPlan(month, plan.map { if (it.id == id) it.copy(name = clean) else it }))
    }

    /** Removes the habit from this month and discards this month's ticks for it. Earlier months are untouched. */
    fun removeHabit(data: TrackerData, today: LocalDate, id: String): Outcome {
        val month = YearMonth.from(today)
        val plan = data.habitsFor(month)
        if (plan.none { it.id == id }) return Outcome.Failed(HabitError.UnknownHabit)
        val updated = data.withPlan(month, plan.filterNot { it.id == id })
        return Outcome.Ok(
            updated.copy(
                completions = updated.completions
                    .filterNot { it.habitId == id && YearMonth.from(it.date) == month }
                    .toSet(),
            ),
        )
    }

    private fun TrackerData.withPlan(month: YearMonth, plan: List<Habit>) =
        copy(plans = plans + (month to plan))

    private fun nameError(clean: String, plan: List<Habit>, ignoreId: String?): HabitError? = when {
        clean.isEmpty() -> HabitError.BlankName
        clean.length > MAX_NAME_LENGTH -> HabitError.NameTooLong
        plan.any { it.id != ignoreId && it.name.equals(clean, ignoreCase = true) } -> HabitError.DuplicateName
        else -> null
    }
}
