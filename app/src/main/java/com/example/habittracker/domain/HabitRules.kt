package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

enum class HabitError { BlankName, NameTooLong, DuplicateName, NotToday, NotCurrentMonth, UnknownHabit, InUse, NotReady }

sealed interface Outcome {
    data class Ok(val data: TrackerData) : Outcome
    data class Failed(val error: HabitError) : Outcome
}

/** Why a name can't be used, and the habit it clashes with, if any (it may be archived, 003 R3). */
data class NameProblem(val error: HabitError, val existing: Habit? = null)

/**
 * All business rules as pure functions of (data, today, input) -> Outcome. No clock, no IO, no
 * randomness (ids are passed in), so every rule is trivially testable.
 *
 * Rules:
 *  - Only *today* can be checked/unchecked, and only for a library habit linked to today's month
 *    (001 R4–R5); an archived habit can't be ticked.
 *  - No rule removes a checkmark except unticking today: not unlinking, not archiving (002 R5, 003 R18).
 *  - Only a habit that isn't linked to the current month can be archived (003 R14).
 *  - Linking and unlinking apply to the *current* month only; past months are history (002 R11).
 *  - Names are trimmed, 1–40 characters and unique ignoring case, archived habits included (003 R3).
 *  - The first change to a month's links materialises that month's list from the inherited one.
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
        if (data.libraryHabit(habitId) == null) return Outcome.Failed(HabitError.UnknownHabit)
        if (!data.isLinked(YearMonth.from(date), habitId)) return Outcome.Failed(HabitError.UnknownHabit)
        val completion = Completion(date, habitId)
        val updated = if (completed) data.completions + completion else data.completions - completion
        return Outcome.Ok(data.copy(completions = updated))
    }

    /** Adds a habit to the library. It isn't linked to any month (003 R3, R4). */
    fun createHabit(data: TrackerData, id: String, name: String): Outcome {
        val clean = name.trim()
        nameProblem(data.habits, clean)?.let { return Outcome.Failed(it.error) }
        if (data.habit(id) != null) return Outcome.Failed(HabitError.DuplicateName)
        return Outcome.Ok(data.copy(habits = data.habits + Habit(id, clean)))
    }

    /** Renames a habit everywhere, past months included (002 R10). */
    fun renameHabit(data: TrackerData, id: String, name: String): Outcome {
        val habit = data.libraryHabit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        val clean = name.trim()
        nameProblem(data.habits, clean, renaming = habit)?.let { return Outcome.Failed(it.error) }
        return Outcome.Ok(data.withHabit(habit.copy(name = clean)))
    }

    /**
     * Archives a habit that isn't in use, i.e. not linked to the current month (003 R14). Only its
     * state changes: no checkmark and no month's links are touched (003 R16, R18).
     */
    fun archiveHabit(data: TrackerData, today: LocalDate, id: String): Outcome {
        val habit = data.libraryHabit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (data.isLinked(YearMonth.from(today), id)) return Outcome.Failed(HabitError.InUse)
        return Outcome.Ok(data.withHabit(habit.copy(archived = true)))
    }

    /**
     * Brings an archived habit back to the library with all its history, not linked to the current
     * month (003 R17). Older data can hold a library habit with the same name; then it fails with
     * [HabitError.DuplicateName] until a free [newName] is given.
     */
    fun restoreHabit(data: TrackerData, id: String, newName: String? = null): Outcome {
        val habit = data.habit(id)?.takeIf { it.archived } ?: return Outcome.Failed(HabitError.UnknownHabit)
        val name = newName?.trim() ?: habit.name
        // With its own name only the library can clash; a new name must be free everywhere.
        val others = (if (newName == null) data.library else data.habits).filter { it.id != id }
        nameProblem(others, name)?.let { return Outcome.Failed(it.error) }
        return Outcome.Ok(data.withHabit(habit.copy(name = name, archived = false)))
    }

    /**
     * Links a library habit to [month], which must be the current month (002 R4, R11). It becomes the
     * last column, or goes back to [position] when undoing an unlink.
     */
    fun link(data: TrackerData, today: LocalDate, month: YearMonth, id: String, position: Int? = null): Outcome {
        if (month != YearMonth.from(today)) return Outcome.Failed(HabitError.NotCurrentMonth)
        if (data.libraryHabit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        return linkIn(data, month, id, position)
    }

    /** Unlinks a habit from [month], which must be the current month. Checkmarks are kept (002 R5). */
    fun unlink(data: TrackerData, today: LocalDate, month: YearMonth, id: String): Outcome {
        if (month != YearMonth.from(today)) return Outcome.Failed(HabitError.NotCurrentMonth)
        if (data.libraryHabit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        if (!data.isLinked(month, id)) return Outcome.Ok(data)
        return Outcome.Ok(data.withLinks(month, data.linkedIds(month) - id))
    }

    /**
     * Checks a candidate name against [habits], archived ones included (003 R3); also used for live
     * validation as the user types. A library habit is reported before an archived one, then the first
     * in the list. A habit being [renaming] can always keep its own name, in any case. Blank is
     * reported too; the UI decides when to show it.
     */
    fun nameProblem(habits: List<Habit>, name: String, renaming: Habit? = null): NameProblem? {
        val clean = name.trim()
        if (clean.isEmpty()) return NameProblem(HabitError.BlankName)
        if (clean.length > MAX_NAME_LENGTH) return NameProblem(HabitError.NameTooLong)
        if (renaming != null && clean.equals(renaming.name, ignoreCase = true)) return null
        return habits.filter { it.id != renaming?.id && it.name.equals(clean, ignoreCase = true) }
            .minByOrNull { it.archived } // false sorts before true
            ?.let { NameProblem(HabitError.DuplicateName, existing = it) }
    }

    private fun linkIn(data: TrackerData, month: YearMonth, id: String, position: Int? = null): Outcome {
        if (data.isLinked(month, id)) return Outcome.Ok(data)
        val ids = data.linkedIds(month).toMutableList()
        ids.add((position ?: ids.size).coerceIn(0, ids.size), id)
        return Outcome.Ok(data.withLinks(month, ids))
    }

    private fun TrackerData.withHabit(habit: Habit) =
        copy(habits = habits.map { if (it.id == habit.id) habit else it })

    private fun TrackerData.withLinks(month: YearMonth, ids: List<String>) =
        copy(links = links + (month to ids))
}
