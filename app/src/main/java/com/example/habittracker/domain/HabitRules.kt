package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

enum class HabitError { BlankName, NameTooLong, DuplicateName, NotToday, NotCurrentMonth, UnknownHabit, NotReady }

sealed interface Outcome {
    data class Ok(val data: TrackerData) : Outcome
    data class Failed(val error: HabitError) : Outcome
}

/** Why a name can't be used, and the library habit it clashes with, if any. */
data class NameProblem(val error: HabitError, val existing: Habit? = null)

/**
 * All business rules as pure functions of (data, today, input) -> Outcome. No clock, no IO, no
 * randomness (ids are passed in), so every rule is trivially testable.
 *
 * Rules:
 *  - Only *today* can be checked/unchecked, and only for a habit linked to today's month (001 R4–R5).
 *  - Linking and unlinking apply to the *current* month only; past months are history (002 R11).
 *  - Names are trimmed, 1–40 characters and unique across the library, ignoring case (002 R6).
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
        if (!data.isLinked(YearMonth.from(date), habitId)) return Outcome.Failed(HabitError.UnknownHabit)
        val completion = Completion(date, habitId)
        val updated = if (completed) data.completions + completion else data.completions - completion
        return Outcome.Ok(data.copy(completions = updated))
    }

    /** Adds a habit to the library and, if [link] is set, links it to the current month (002 R2, R12). */
    fun createHabit(data: TrackerData, today: LocalDate, id: String, name: String, link: Boolean): Outcome {
        val clean = name.trim()
        nameProblem(data, clean, ignoreId = null)?.let { return Outcome.Failed(it.error) }
        if (data.habit(id) != null) return Outcome.Failed(HabitError.DuplicateName)
        val created = data.copy(habits = data.habits + Habit(id, clean))
        return if (link) linkIn(created, YearMonth.from(today), id) else Outcome.Ok(created)
    }

    /**
     * One-tap starter chip (002 R13): links the library habit with this name if there is one,
     * otherwise creates it and links it. Never creates a duplicate.
     */
    fun quickStart(data: TrackerData, today: LocalDate, id: String, name: String): Outcome {
        val existing = findByName(data, name.trim())
        return if (existing != null) link(data, today, YearMonth.from(today), existing.id)
        else createHabit(data, today, id, name, link = true)
    }

    /** Renames a habit everywhere, past months included (002 R10). */
    fun renameHabit(data: TrackerData, id: String, name: String): Outcome {
        if (data.libraryHabit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        val clean = name.trim()
        nameProblem(data, clean, ignoreId = id)?.let { return Outcome.Failed(it.error) }
        return Outcome.Ok(data.copy(habits = data.habits.map { if (it.id == id) it.copy(name = clean) else it }))
    }

    /**
     * Removes a habit from the library and from the current month, with its checkmarks this month
     * (002 R3, AC12). Earlier months keep showing it and its checkmarks.
     */
    fun deleteHabit(data: TrackerData, today: LocalDate, id: String): Outcome {
        if (data.libraryHabit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        val month = YearMonth.from(today)
        val tombstoned = data.copy(
            habits = data.habits.map { if (it.id == id) it.copy(deleted = true) else it },
            completions = data.completions.filterNot { it.habitId == id && YearMonth.from(it.date) == month }.toSet(),
        )
        return Outcome.Ok(
            if (data.isLinked(month, id)) tombstoned.withLinks(month, data.linkedIds(month) - id) else tombstoned,
        )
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
     * Checks a candidate name against the library (002 R6). [ignoreId] is the habit being renamed,
     * so a change of case to its own name is allowed. Blank is reported too; the UI decides when.
     */
    fun nameProblem(data: TrackerData, name: String, ignoreId: String?): NameProblem? =
        nameProblem(data.library, name, ignoreId)

    /** Same check against a [library] list, for live validation in the UI as the user types. */
    fun nameProblem(library: List<Habit>, name: String, ignoreId: String?): NameProblem? {
        val clean = name.trim()
        return when {
            clean.isEmpty() -> NameProblem(HabitError.BlankName)
            clean.length > MAX_NAME_LENGTH -> NameProblem(HabitError.NameTooLong)
            else -> findByName(library, clean)
                ?.takeIf { it.id != ignoreId }
                ?.let { NameProblem(HabitError.DuplicateName, existing = it) }
        }
    }

    private fun findByName(data: TrackerData, clean: String): Habit? = findByName(data.library, clean)

    private fun findByName(library: List<Habit>, clean: String): Habit? =
        library.firstOrNull { !it.deleted && it.name.equals(clean, ignoreCase = true) }

    private fun linkIn(data: TrackerData, month: YearMonth, id: String, position: Int? = null): Outcome {
        if (data.isLinked(month, id)) return Outcome.Ok(data)
        val ids = data.linkedIds(month).toMutableList()
        ids.add((position ?: ids.size).coerceIn(0, ids.size), id)
        return Outcome.Ok(data.withLinks(month, ids))
    }

    private fun TrackerData.withLinks(month: YearMonth, ids: List<String>) =
        copy(links = links + (month to ids))
}
