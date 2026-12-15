package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

enum class HabitError {
    BlankName, NameTooLong, DuplicateName, UnknownHabit, NotReady,
    /** The day or the month can't be changed now (004 R4, R7). */
    NotEditable,
    /** Tracked in the current month, so it can't be archived (003 R14). */
    InUse,
    /** It has checkmarks, so it can't be deleted, or removed from that past month (004 R9, R12). */
    HasCheckmarks,
    /** It was never ticked, so it is deleted, not archived (004 R9). */
    NeverTicked,
}

sealed interface Outcome {
    data class Ok(val data: TrackerData) : Outcome
    data class Failed(val error: HabitError) : Outcome
}

/** Applies [next] to the result, so that two rules make one change: both happen, or neither. */
inline fun Outcome.then(next: (TrackerData) -> Outcome): Outcome = when (this) {
    is Outcome.Ok -> next(data)
    is Outcome.Failed -> this
}

/** Why a name can't be used, and the habit it clashes with, if any (it may be archived, 003 R3). */
data class NameProblem(val error: HabitError, val existing: Habit? = null)

/** A deleted habit and where it was, so Undo can put it back (004 R9). */
data class DeletedHabit(val habit: Habit, val index: Int, val columns: Map<YearMonth, Int>)

/**
 * All business rules as pure functions of (data, today, input) -> Outcome. No clock, no IO, no
 * randomness (ids are passed in), so every rule is trivially testable.
 *
 * Rules:
 *  - The last three days can always be ticked and unticked, and every day up to today of the month
 *    being edited; days still to come never can (004 R4, R7). Only a habit whose column the month shows
 *    can be ticked.
 *  - No rule removes a checkmark except unticking it: not unlinking, not archiving (002 R5, 003 R18).
 *  - A habit that was never ticked can always be deleted, and is never archived. One that was ticked can
 *    be archived while it isn't linked to the current month, and is never deleted (003 R14, 005 R12).
 *  - Linking and unlinking apply to the current month, and to a past month while it is being edited. They
 *    never change another month (004 R6, R11).
 *  - Names are trimmed, 1–40 characters and unique ignoring case, archived habits included (003 R3).
 *  - The first change to a month's links materialises that month's list from the inherited one.
 *
 * `editing` is the month being edited, if any (004 R5).
 */
object HabitRules {
    const val MAX_NAME_LENGTH = 40

    /** Today, yesterday and the day before (004 R4). */
    private const val ALWAYS_EDITABLE_DAYS = 3L

    /** Whether checkmarks on [date] can be changed (004 R4, R7). */
    fun isEditable(today: LocalDate, date: LocalDate, editing: YearMonth?): Boolean =
        !date.isAfter(today) &&
            (date.isAfter(today.minusDays(ALWAYS_EDITABLE_DAYS)) || YearMonth.from(date) == editing)

    fun setCompleted(
        data: TrackerData,
        today: LocalDate,
        date: LocalDate,
        habitId: String,
        completed: Boolean,
        editing: YearMonth? = null,
    ): Outcome {
        if (!isEditable(today, date, editing)) return Outcome.Failed(HabitError.NotEditable)
        val month = YearMonth.from(date)
        val current = YearMonth.from(today)
        val columns = data.columnsFor(month, current)
        val habit = columns.firstOrNull { it.id == habitId } ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (!canTick(habit, month, current, editing)) return Outcome.Failed(HabitError.UnknownHabit)
        val completion = Completion(date, habitId)
        val updated = data.copy(
            completions = if (completed) data.completions + completion else data.completions - completion,
        )
        // A column that only showed because of its checkmarks stays when the last one goes (004 R13).
        val vanished = updated.columnsFor(month, current).none { it.id == habitId }
        return Outcome.Ok(if (vanished) updated.withColumns(month, current, columns.map { it.id }) else updated)
    }

    /**
     * Whether [habit]'s column in [month] can be ticked, on the days that can be changed. Only an archived
     * habit left in the current month by a clock change can't, unless that month is being edited (004 R13).
     */
    fun canTick(habit: Habit, month: YearMonth, current: YearMonth, editing: YearMonth?): Boolean =
        !habit.archived || month < current || month == editing

    /** Adds a habit to the library. It isn't linked to any month; [link] does that (003 R3, 005 R2). */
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
     * Archives a habit that isn't in use, i.e. not linked to the current month (003 R14), and that has
     * checkmarks (004 R9). Only its state changes: no checkmark and no month's links are touched (003 R16,
     * R18).
     */
    fun archiveHabit(data: TrackerData, today: LocalDate, id: String): Outcome {
        val habit = data.libraryHabit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (data.isLinked(YearMonth.from(today), id)) return Outcome.Failed(HabitError.InUse)
        if (!data.isUsed(id)) return Outcome.Failed(HabitError.NeverTicked)
        return Outcome.Ok(data.withHabit(habit.copy(archived = true)))
    }

    /**
     * Deletes a habit that was never ticked, also while it is tracked (005 R12). Its empty columns go too,
     * in every month. [locate] it first to be able to undo this.
     */
    fun deleteHabit(data: TrackerData, id: String): Outcome {
        if (data.libraryHabit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        if (data.isUsed(id)) return Outcome.Failed(HabitError.HasCheckmarks)
        return Outcome.Ok(
            data.copy(habits = data.habits.filterNot { it.id == id }, links = data.links.mapValues { (_, ids) -> ids - id }),
        )
    }

    /** Where habit [id] is in the library and in every month that lists it. */
    fun locate(data: TrackerData, id: String): DeletedHabit? {
        val habit = data.habit(id) ?: return null
        return DeletedHabit(
            habit = habit,
            index = data.habits.indexOf(habit),
            columns = data.links.mapValues { (_, ids) -> ids.indexOf(id) }.filterValues { it >= 0 },
        )
    }

    /** Puts a deleted habit back in its old places, unless its name has been taken since (004 R9). */
    fun undoDelete(data: TrackerData, deleted: DeletedHabit): Outcome {
        val habit = deleted.habit
        if (data.habit(habit.id) != null) return Outcome.Failed(HabitError.DuplicateName)
        nameProblem(data.habits, habit.name)?.let { return Outcome.Failed(it.error) }
        return Outcome.Ok(
            data.copy(
                habits = data.habits.insert(deleted.index, habit),
                links = data.links.mapValues { (month, ids) ->
                    deleted.columns[month]?.let { ids.insert(it, habit.id) } ?: ids
                },
            ),
        )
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
     * Links a library habit to [month], as its last column (002 R4). [month] is the current month, or a
     * past one while it is being edited (004 R6).
     */
    fun link(data: TrackerData, today: LocalDate, month: YearMonth, id: String, editing: YearMonth? = null): Outcome {
        if (data.libraryHabit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        return insertColumn(data, today, month, id, position = Int.MAX_VALUE, editing)
    }

    /**
     * Removes a habit from [month]. In the current month its checkmarks are kept (002 R5). In a past month
     * being edited, a habit with checkmarks in it can't be removed (004 R12).
     */
    fun unlink(data: TrackerData, today: LocalDate, month: YearMonth, id: String, editing: YearMonth? = null): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        // An archived habit can still be a column of a past month, and can be taken out of it (004 R13).
        val known = if (month < current) data.habit(id) else data.libraryHabit(id)
        if (known == null) return Outcome.Failed(HabitError.UnknownHabit)
        if (month < current && data.checkmarks(id, month) > 0) return Outcome.Failed(HabitError.HasCheckmarks)
        val columns = data.columnsFor(month, current).map { it.id }
        return Outcome.Ok(if (id in columns) data.withColumns(month, current, columns - id) else data)
    }

    /** Undo of [unlink]: back to [position]. In a past month the habit may be archived (004 R12, R13). */
    fun undoUnlink(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        position: Int,
        editing: YearMonth? = null,
    ): Outcome {
        val known = if (month < YearMonth.from(today)) data.habit(id) else data.libraryHabit(id)
        if (known == null) return Outcome.Failed(HabitError.UnknownHabit)
        return insertColumn(data, today, month, id, position, editing)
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

    private fun canChangeHabits(month: YearMonth, current: YearMonth, editing: YearMonth?): Boolean =
        month == current || (month < current && month == editing)

    private fun insertColumn(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        position: Int,
        editing: YearMonth?,
    ): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        val columns = data.columnsFor(month, current).map { it.id }
        return Outcome.Ok(if (id in columns) data else data.withColumns(month, current, columns.insert(position, id)))
    }

    private fun <T> List<T>.insert(index: Int, item: T): List<T> =
        toMutableList().apply { add(index.coerceIn(0, size), item) }

    private fun TrackerData.withHabit(habit: Habit) =
        copy(habits = habits.map { if (it.id == habit.id) habit else it })

    /**
     * Sets [month]'s own list. The month after a past month may still inherit that list, so it first gets
     * its own copy of what it has now: changing one month never changes another (004 R11).
     */
    private fun TrackerData.withColumns(month: YearMonth, current: YearMonth, ids: List<String>): TrackerData {
        val next = month.plusMonths(1)
        val others = if (month < current && next !in links) links + (next to linkedIds(next)) else links
        return copy(links = others + (month to ids))
    }
}
