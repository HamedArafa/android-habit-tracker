package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

enum class HabitError {
    BlankName, NameTooLong, DuplicateName, UnknownHabit, NotReady,
    /** The day or the month can't be changed now (004 R4, R7). */
    NotEditable,
    /** It was ticked, so it can't be deleted (006 R11). */
    HasCheckmarks,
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

/** Why a name can't be used, and the habit it clashes with, if any (006 R13). */
data class NameProblem(val error: HabitError, val existing: Habit? = null)

/** A deleted habit and where it was, so Undo can put it back (004 R9). */
data class DeletedHabit(
    val habit: Habit,
    val index: Int,
    val columns: Map<YearMonth, Int>,
    /** Habits that had its name already, which only older data has. They don't stand in the way of Undo. */
    val sameName: Set<String> = emptySet(),
)

/**
 * All business rules as pure functions of (data, today, input) -> Outcome. No clock, no IO, no
 * randomness (ids are passed in), so every rule is trivially testable.
 *
 * Rules:
 *  - The last three days can always be ticked and unticked, and every day up to today of the month
 *    being edited; days still to come never can (004 R4, R7). Only a habit that the month tracks can be
 *    ticked.
 *  - No rule removes a checkmark except unticking it, so a habit can be unlinked at any time (006 R8).
 *  - A habit that was never ticked can always be deleted. One that was ticked never can (006 R11).
 *  - Creating, linking, unlinking and reordering apply to the current month, and to a past month while it is
 *    being edited. They never change another month (004 R6, R11, 006 R1, 009 R20, R24).
 *  - Nothing archives a habit: it is archived while no month tracks it, see [TrackerData.isArchived]
 *    (006 R7).
 *  - Names are trimmed, 1–40 characters and unique ignoring case (003 R3).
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
        if (!data.isLinked(YearMonth.from(date), habitId)) return Outcome.Failed(HabitError.UnknownHabit)
        val completion = Completion(date, habitId)
        return Outcome.Ok(
            data.copy(completions = if (completed) data.completions + completion else data.completions - completion),
        )
    }

    /**
     * Creates a habit that [month] tracks, as its last column (006 R1). It is one change: without the
     * month there is no habit either. [month] is the current month, or a past one while it is being edited.
     */
    fun createHabit(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        name: String,
        editing: YearMonth? = null,
    ): Outcome {
        val clean = name.trim()
        nameProblem(data.habits, clean)?.let { return Outcome.Failed(it.error) }
        if (data.habit(id) != null) return Outcome.Failed(HabitError.DuplicateName)
        return insertColumn(data.copy(habits = data.habits + Habit(id, clean)), today, month, id, Int.MAX_VALUE, editing)
    }

    /** Renames a habit everywhere, past months included (002 R10), whether or not a month tracks it (006 R2). */
    fun renameHabit(data: TrackerData, id: String, name: String): Outcome {
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        val clean = name.trim()
        nameProblem(data.habits, clean, renaming = habit)?.let { return Outcome.Failed(it.error) }
        return Outcome.Ok(data.copy(habits = data.habits.map { if (it.id == id) habit.copy(name = clean) else it }))
    }

    /**
     * Deletes a habit that was never ticked, also while it is tracked (006 R11). Its empty columns go too,
     * in every month. [locate] it first to be able to undo this.
     */
    fun deleteHabit(data: TrackerData, id: String): Outcome {
        if (data.habit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        if (data.isUsed(id)) return Outcome.Failed(HabitError.HasCheckmarks)
        return Outcome.Ok(
            data.copy(habits = data.habits.filterNot { it.id == id }, links = data.links.mapValues { (_, ids) -> ids - id }),
        )
    }

    /** Where habit [id] is in the list of habits and in every month that lists it. */
    fun locate(data: TrackerData, id: String): DeletedHabit? {
        val habit = data.habit(id) ?: return null
        return DeletedHabit(
            habit = habit,
            index = data.habits.indexOf(habit),
            columns = data.links.mapValues { (_, ids) -> ids.indexOf(id) }.filterValues { it >= 0 },
            sameName = data.habits.filter { it.id != id && it.name.equals(habit.name, ignoreCase = true) }.mapTo(HashSet()) { it.id },
        )
    }

    /** Puts a deleted habit back in its old places, unless its name has been taken since (004 R9). */
    fun undoDelete(data: TrackerData, deleted: DeletedHabit): Outcome {
        val habit = deleted.habit
        if (data.habit(habit.id) != null) return Outcome.Failed(HabitError.DuplicateName)
        nameProblem(data.habits.filter { it.id !in deleted.sameName }, habit.name)?.let { return Outcome.Failed(it.error) }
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
     * Links a habit to [month], as its last column (002 R4), with the checkmarks it has there. [month] is
     * the current month, or a past one while it is being edited (004 R6).
     *
     * Older data can hold two habits with one name. If [month] already tracks the other one, this fails with
     * [HabitError.DuplicateName] until the habit has a name of its own (006, edge cases).
     */
    fun link(data: TrackerData, today: LocalDate, month: YearMonth, id: String, editing: YearMonth? = null): Outcome {
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (data.habitsFor(month).any { it.id != id && it.name.equals(habit.name, ignoreCase = true) }) {
            return Outcome.Failed(HabitError.DuplicateName)
        }
        return insertColumn(data, today, month, id, position = Int.MAX_VALUE, editing)
    }

    /** Removes a habit from [month], ticked or not. Its checkmarks are kept (006 R3, R8). */
    fun unlink(data: TrackerData, today: LocalDate, month: YearMonth, id: String, editing: YearMonth? = null): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        if (data.habit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        val linked = data.linkedIds(month)
        return Outcome.Ok(if (id in linked) data.withColumns(month, current, linked - id) else data)
    }

    /**
     * Moves a habit of [month] to [to], its new place in the month's order, which is the order of Month's columns,
     * of its habits page and of the widget (009 R20). Only that month changes; a later month that inherits its
     * list keeps the old order (004 R11). [month] is the current month, or a past one while it is unlocked (009 R24).
     */
    fun moveHabit(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        to: Int,
        editing: YearMonth? = null,
    ): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        val linked = data.linkedIds(month)
        if (id !in linked) return Outcome.Failed(HabitError.UnknownHabit)
        val moved = (linked - id).insert(to, id)
        return Outcome.Ok(if (moved == linked) data else data.withColumns(month, current, moved))
    }

    /** Undo of [unlink]: back to [position]. */
    fun undoUnlink(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        position: Int,
        editing: YearMonth? = null,
    ): Outcome {
        if (data.habit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        return insertColumn(data, today, month, id, position, editing)
    }

    /**
     * For data from before 006 only, once. Until then a month that had ended also showed the habits that
     * were removed from it but had checkmarks in it, after its own and in creation order (003 R19). Now a
     * month shows only what it tracks (006 R9), so those columns become links of that month (006 R12). No
     * other month changes, and in the [current] month removed habits stay removed.
     */
    fun linkTickedColumns(data: TrackerData, current: YearMonth): TrackerData {
        val tickedByMonth = data.completions.groupBy({ YearMonth.from(it.date) }, { it.habitId })
        return tickedByMonth.filterKeys { it < current }.toSortedMap().entries.fold(data) { result, (month, ticked) ->
            val linked = result.linkedIds(month)
            val unlinked = ticked.toSet() - linked.toSet()
            val extra = result.habits.map { it.id }.filter { it in unlinked }
            if (extra.isEmpty()) result else result.withColumns(month, current, linked + extra)
        }
    }

    /**
     * Checks a candidate name against [habits] (003 R3); also used for live validation as the user types.
     * If several habits have it, the first one is reported, so the order of [habits] decides. A habit
     * being [renaming] can always keep its own name, in any case. Blank is reported too; the UI decides
     * when to show it.
     */
    fun nameProblem(habits: List<Habit>, name: String, renaming: Habit? = null): NameProblem? {
        val clean = name.trim()
        if (clean.isEmpty()) return NameProblem(HabitError.BlankName)
        if (clean.length > MAX_NAME_LENGTH) return NameProblem(HabitError.NameTooLong)
        if (renaming != null && clean.equals(renaming.name, ignoreCase = true)) return null
        return habits.firstOrNull { it.id != renaming?.id && it.name.equals(clean, ignoreCase = true) }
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
        val linked = data.linkedIds(month)
        return Outcome.Ok(if (id in linked) data else data.withColumns(month, current, linked.insert(position, id)))
    }

    private fun <T> List<T>.insert(index: Int, item: T): List<T> =
        toMutableList().apply { add(index.coerceIn(0, size), item) }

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
