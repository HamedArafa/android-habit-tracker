package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth

enum class HabitError {
    BlankName, NameTooLong, DuplicateName, UnknownHabit, NotReady,
    /** The day or the month can't be changed now (004 R4, R7). */
    NotEditable,
    /** It was ticked, so it can't be deleted (006 R11). */
    HasCheckmarks,
    /** A goal in words that is empty after trimming (012 R32). */
    GoalEmpty,
    /** A goal in words over 30 characters (012 R2). */
    GoalTooLong,
    /** A time under 1 minute or over 24 hours (012 R32). */
    GoalTime,
    /** The habit has a goal written that way already (012 R3). */
    DuplicateGoal,
    /** A month uses the goal, so it can't be removed (012 R10). */
    GoalInUse,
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
    /** Its goal in each month entry that had one (012). */
    val goals: Map<YearMonth, String> = emptyMap(),
)

/** A month's goal for a habit, as chosen on the goal sheet (012 R7, R29). */
sealed interface GoalChoice {
    data object None : GoalChoice
    data class Existing(val goalId: String) : GoalChoice
    /** A new goal of the habit, with the [id] it gets. */
    data class New(val id: String, val target: GoalTarget) : GoalChoice
}

/**
 * Joining [incomingId] into [keptId] as one of its goals (012 R11, R12): [goal] is the goal the incoming habit's
 * months get. In a month that tracks both, [sharedKeepsIncoming] says which goal the joined habit has there: the
 * incoming one ([goal], the default) or the kept habit's own.
 */
data class MergePlan(
    val incomingId: String,
    val keptId: String,
    val goal: GoalChoice,
    val sharedKeepsIncoming: Map<YearMonth, Boolean> = emptyMap(),
)

/** What a join changed, so Undo can put both habits back as they were (012 R11, AC12). */
data class Merged(val before: TrackerData, val after: TrackerData, val incoming: Habit, val kept: Habit)

/** A removed goal and its place in the habit's list, for Undo (012 R30). */
data class RemovedGoal(val habitId: String, val goal: Goal, val index: Int)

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
        goal: Goal? = null,
    ): Outcome {
        val clean = name.trim()
        nameProblem(data.habits, clean)?.let { return Outcome.Failed(it.error) }
        if (data.habit(id) != null) return Outcome.Failed(HabitError.DuplicateName)
        // Its first goal, if any, is this month's (012 R9, R35).
        val first = goal?.let { Goal(it.id, Goals.clean(it.target)) }
        first?.let { Goals.problem(it.target)?.let { error -> return Outcome.Failed(error) } }
        val habit = Habit(id, clean, listOfNotNull(first))
        return insertColumn(data.copy(habits = data.habits + habit), today, month, id, Int.MAX_VALUE, editing, first?.id)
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
            data.copy(
                habits = data.habits.filterNot { it.id == id },
                links = data.links.mapValues { (_, ids) -> ids - id },
                monthGoals = data.monthGoals.mapValues { (_, goals) -> goals - id }.filterValues { it.isNotEmpty() },
            ),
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
            goals = data.monthGoals.mapNotNull { (month, goals) -> goals[id]?.let { month to it } }.toMap(),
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
                monthGoals = deleted.goals.entries.fold(data.monthGoals) { goals, (month, goalId) ->
                    if (month in data.links) goals + (month to (goals[month].orEmpty() + (habit.id to goalId))) else goals
                },
            ),
        )
    }

    /**
     * Links a habit to [month], as its last column (002 R4), with the checkmarks it has there. [month] is
     * the current month, or a past one while it is being edited (004 R6). It takes the goal it had in the last
     * month before that tracked it, if any (012 R9).
     *
     * Older data can hold two habits with one name. If [month] already tracks the other one, this fails with
     * [HabitError.DuplicateName] until the habit has a name of its own (006, edge cases).
     */
    fun link(data: TrackerData, today: LocalDate, month: YearMonth, id: String, editing: YearMonth? = null): Outcome {
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (data.habitsFor(month).any { it.id != id && it.name.equals(habit.name, ignoreCase = true) }) {
            return Outcome.Failed(HabitError.DuplicateName)
        }
        return insertColumn(data, today, month, id, position = Int.MAX_VALUE, editing, lastGoalBefore(data, month, id))
    }

    /** The goal [id] had in the latest month before [month] that tracked it (012 R9). */
    private fun lastGoalBefore(data: TrackerData, month: YearMonth, id: String): String? {
        val first = data.links.keys.minOrNull() ?: return null
        var candidate = month.minusMonths(1)
        while (candidate >= first) {
            if (data.isLinked(candidate, id)) return data.monthGoalIds(candidate)[id]
            candidate = candidate.minusMonths(1)
        }
        return null
    }

    /** Removes a habit from [month], ticked or not. Its checkmarks are kept (006 R3, R8). */
    fun unlink(data: TrackerData, today: LocalDate, month: YearMonth, id: String, editing: YearMonth? = null): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        if (data.habit(id) == null) return Outcome.Failed(HabitError.UnknownHabit)
        val linked = data.linkedIds(month)
        return Outcome.Ok(if (id in linked) data.withMonth(month, current, linked - id) else data)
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
        return Outcome.Ok(if (moved == linked) data else data.withMonth(month, current, moved))
    }

    /** Undo of [unlink]: back to [position], with the goal [goalId] it had there (012). */
    fun undoUnlink(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        position: Int,
        editing: YearMonth? = null,
        goalId: String? = null,
    ): Outcome {
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        return insertColumn(data, today, month, id, position, editing, goalId?.takeIf { habit.goal(it) != null })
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
            if (extra.isEmpty()) result else result.withMonth(month, current, linked + extra)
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
        goalId: String? = null,
    ): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        val linked = data.linkedIds(month)
        if (id in linked) return Outcome.Ok(data)
        val goals = data.monthGoalIds(month).let { if (goalId != null) it + (id to goalId) else it - id }
        return Outcome.Ok(data.withMonth(month, current, linked.insert(position, id), goals))
    }

    private fun <T> List<T>.insert(index: Int, item: T): List<T> =
        toMutableList().apply { add(index.coerceIn(0, size), item) }

    /**
     * Sets [month]'s own list, and its goals (012 R5; those of habits not in [ids] go). The month after a past month
     * may still inherit that list and its goals, so it first gets its own copy of what it has now: changing one
     * month never changes another (004 R11, 012 R7).
     */
    private fun TrackerData.withMonth(
        month: YearMonth,
        current: YearMonth,
        ids: List<String>,
        goals: Map<String, String> = monthGoalIds(month),
    ): TrackerData {
        val next = month.plusMonths(1)
        var newLinks = links
        var newGoals = monthGoals
        if (month < current && next !in links) {
            newLinks = newLinks + (next to linkedIds(next))
            newGoals = newGoals.withEntry(next, monthGoalIds(next))
        }
        return copy(links = newLinks + (month to ids), monthGoals = newGoals.withEntry(month, goals.filterKeys { it in ids }))
    }

    private fun Map<YearMonth, Map<String, String>>.withEntry(month: YearMonth, goals: Map<String, String>) =
        if (goals.isEmpty()) this - month else this + (month to goals)

    // ---- goals (012) -------------------------------------------------------------------------------------

    /**
     * Sets [id]'s goal in [month] only (012 R7, R8): an earlier goal, none, or a new one, which joins the habit's
     * goals. Other months keep theirs; the next month, if it took its goals from this one, keeps what it had.
     * [month] is the current month, or a past one while it is being edited, and the habit must be tracked there.
     */
    fun setGoal(
        data: TrackerData,
        today: LocalDate,
        month: YearMonth,
        id: String,
        choice: GoalChoice,
        editing: YearMonth? = null,
    ): Outcome {
        val current = YearMonth.from(today)
        if (!canChangeHabits(month, current, editing)) return Outcome.Failed(HabitError.NotEditable)
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        val linked = data.linkedIds(month)
        if (id !in linked) return Outcome.Failed(HabitError.UnknownHabit)
        val (withGoal, goalId) = when (val result = resolve(data, habit, choice)) {
            is Resolved.Failed -> return Outcome.Failed(result.error)
            is Resolved.Ok -> result.data to result.goalId
        }
        val goals = data.monthGoalIds(month).let { if (goalId == null) it - id else it + (id to goalId) }
        if (goals == data.monthGoalIds(month) && withGoal === data) return Outcome.Ok(data)
        return Outcome.Ok(withGoal.withMonth(month, current, linked, goals))
    }

    private sealed interface Resolved {
        data class Ok(val data: TrackerData, val goalId: String?) : Resolved
        data class Failed(val error: HabitError) : Resolved
    }

    /** The goal id [choice] stands for, adding a new goal to [habit] when it is one. */
    private fun resolve(data: TrackerData, habit: Habit, choice: GoalChoice): Resolved = when (choice) {
        GoalChoice.None -> Resolved.Ok(data, null)
        is GoalChoice.Existing ->
            if (habit.goal(choice.goalId) == null) Resolved.Failed(HabitError.UnknownHabit) else Resolved.Ok(data, choice.goalId)
        is GoalChoice.New -> {
            val target = Goals.clean(choice.target)
            val problem = Goals.problem(target)
                ?: HabitError.DuplicateGoal.takeIf { Goals.sameWriting(habit, target) != null }
                ?: HabitError.DuplicateGoal.takeIf { habit.goal(choice.id) != null }
            if (problem != null) {
                Resolved.Failed(problem)
            } else {
                val updated = habit.copy(goals = habit.goals + Goal(choice.id, target))
                Resolved.Ok(data.copy(habits = data.habits.map { if (it.id == habit.id) updated else it }), choice.id)
            }
        }
    }

    /** Corrects how a goal is written, in every month that uses it, past months included (012 R3, R30). */
    fun editGoal(data: TrackerData, id: String, goalId: String, target: GoalTarget): Outcome {
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (habit.goal(goalId) == null) return Outcome.Failed(HabitError.UnknownHabit)
        val clean = Goals.clean(target)
        Goals.problem(clean)?.let { return Outcome.Failed(it) }
        if (Goals.sameWriting(habit, clean, except = goalId) != null) return Outcome.Failed(HabitError.DuplicateGoal)
        val updated = habit.copy(goals = habit.goals.map { if (it.id == goalId) it.copy(target = clean) else it })
        return Outcome.Ok(data.copy(habits = data.habits.map { if (it.id == id) updated else it }))
    }

    /** Whether a month uses [goalId] of habit [id] (012 R10). */
    fun isGoalUsed(data: TrackerData, id: String, goalId: String): Boolean =
        data.monthGoals.values.any { it[id] == goalId }

    /** Removes a goal that no month uses (012 R10, R30). */
    fun removeGoal(data: TrackerData, id: String, goalId: String): Outcome {
        val habit = data.habit(id) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (habit.goal(goalId) == null) return Outcome.Failed(HabitError.UnknownHabit)
        if (isGoalUsed(data, id, goalId)) return Outcome.Failed(HabitError.GoalInUse)
        val updated = habit.copy(goals = habit.goals.filterNot { it.id == goalId })
        return Outcome.Ok(data.copy(habits = data.habits.map { if (it.id == id) updated else it }))
    }

    /** Undo of [removeGoal], unless the habit has a goal written that way again. */
    fun undoRemoveGoal(data: TrackerData, removed: RemovedGoal): Outcome {
        val habit = data.habit(removed.habitId) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (habit.goal(removed.goal.id) != null) return Outcome.Ok(data)
        if (Goals.sameWriting(habit, removed.goal.target) != null) return Outcome.Failed(HabitError.DuplicateGoal)
        val updated = habit.copy(goals = habit.goals.insert(removed.index, removed.goal))
        return Outcome.Ok(data.copy(habits = data.habits.map { if (it.id == removed.habitId) updated else it }))
    }

    // ---- joining two habits (012 R11 to R13) ------------------------------------------------------------

    /**
     * Months where both habits are tracked, so the join asks which goal the joined habit has there (012 R12),
     * from the first month with habits to the current one.
     */
    fun sharedMonths(data: TrackerData, today: LocalDate, incomingId: String, keptId: String): List<YearMonth> =
        months(data, YearMonth.from(today)).filter { data.isLinked(it, incomingId) && data.isLinked(it, keptId) }

    private fun months(data: TrackerData, current: YearMonth): List<YearMonth> {
        val first = data.links.keys.minOrNull() ?: return emptyList()
        val last = maxOf(current, data.links.keys.max())
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= last }.toList()
    }

    /**
     * Joins habit [MergePlan.incomingId] into [MergePlan.keptId], as one change (012 R11 to R13, 001 R18):
     *  - every month that tracked the incoming habit tracks the kept one in its place, with [MergePlan.goal];
     *  - a month that tracked both keeps the kept habit's place, with the goal [MergePlan.sharedKeepsIncoming] says;
     *  - every checkmark of the incoming habit becomes the kept habit's, on its day (two on one day are one);
     *  - the incoming habit goes, so its name is free; the kept one keeps its place among the habits.
     * An archived kept habit is tracked again where the other was. Months keep their order otherwise.
     */
    fun merge(data: TrackerData, today: LocalDate, plan: MergePlan): Outcome {
        val incoming = data.habit(plan.incomingId) ?: return Outcome.Failed(HabitError.UnknownHabit)
        val kept = data.habit(plan.keptId) ?: return Outcome.Failed(HabitError.UnknownHabit)
        if (incoming.id == kept.id) return Outcome.Failed(HabitError.UnknownHabit)
        val (withGoal, goalId) = when (val result = resolve(data, kept, plan.goal)) {
            is Resolved.Failed -> return Outcome.Failed(result.error)
            is Resolved.Ok -> result.data to result.goalId
        }
        val keptNow = checkNotNull(withGoal.habit(kept.id))

        // Every month gets its own entry while it is rewritten, then entries equal to the one before go again.
        val rewritten = months(data, YearMonth.from(today)).map { month ->
            val ids = data.linkedIds(month)
            val goals = data.monthGoalIds(month).filterKeys { it in ids }.toMutableMap()
            val newIds = when {
                incoming.id !in ids -> ids
                kept.id !in ids -> ids.map { if (it == incoming.id) kept.id else it }.also {
                    goals.remove(incoming.id)
                    if (goalId != null) goals[kept.id] = goalId else goals.remove(kept.id)
                }
                else -> (ids - incoming.id).also {
                    goals.remove(incoming.id)
                    if (plan.sharedKeepsIncoming[month] != false) {
                        if (goalId != null) goals[kept.id] = goalId else goals.remove(kept.id)
                    }
                }
            }
            Triple(month, newIds, goals.toMap())
        }
        val links = LinkedHashMap<YearMonth, List<String>>()
        val monthGoals = LinkedHashMap<YearMonth, Map<String, String>>()
        var previous: Pair<List<String>, Map<String, String>>? = null
        for ((month, ids, goals) in rewritten) {
            if (previous == ids to goals) continue
            previous = ids to goals
            links[month] = ids
            if (goals.isNotEmpty()) monthGoals[month] = goals
        }
        val completions = data.completions.mapTo(HashSet()) {
            if (it.habitId == incoming.id) it.copy(habitId = kept.id) else it
        }
        return Outcome.Ok(
            withGoal.copy(
                habits = withGoal.habits.filterNot { it.id == incoming.id }.map { if (it.id == kept.id) keptNow else it },
                links = links,
                monthGoals = monthGoals,
                completions = completions,
            ),
        )
    }

    /**
     * Undo of [merge] (012 R11, AC12): both habits, their months, goals and checkmarks as before. Only while the
     * habits and months are as the join left them; checkmarks of other habits made since are kept.
     */
    fun undoMerge(data: TrackerData, merged: Merged): Outcome {
        val after = merged.after
        if (data.habits != after.habits || data.links != after.links || data.monthGoals != after.monthGoals) {
            return Outcome.Failed(HabitError.NotEditable)
        }
        val ids = setOf(merged.incoming.id, merged.kept.id)
        val completions = data.completions.filterNot { it.habitId in ids }.toSet() +
            merged.before.completions.filter { it.habitId in ids }
        return Outcome.Ok(
            data.copy(
                habits = merged.before.habits,
                links = merged.before.links,
                monthGoals = merged.before.monthGoals,
                completions = completions,
            ),
        )
    }
}
