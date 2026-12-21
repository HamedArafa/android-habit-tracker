package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.RemovedGoal
import com.example.habittracker.domain.Renamed
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.domain.then
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/** What a removal did, so the snackbar can describe it and Undo can reverse it (003 R9). */
data class Unlinked(
    val id: String,
    val name: String,
    val month: YearMonth,
    val checkmarksKept: Int,
    /** Its column before removing, so Undo puts it back where it was. */
    val position: Int,
    /** Its goal there, which Undo brings back too (012). */
    val goalId: String? = null,
)

/**
 * One of a habit's goals on the goal sheet (012 R29, R30): the months that use it, up to the current one, oldest
 * first. A goal no month uses can be removed (R10).
 */
data class GoalOption(val goal: Goal, val months: List<YearMonth>) {
    val lastUsed: YearMonth? get() = months.lastOrNull()
    val inUse: Boolean get() = months.isNotEmpty()
}

/** A habit's goals, the most recently used first, then those no month uses, newest first (012 R7, AC7). */
internal fun TrackerData.goalOptions(id: String, current: YearMonth): List<GoalOption> {
    val habit = habit(id) ?: return emptyList()
    val options = habit.goals.map { GoalOption(it, monthsUsing(id, it.id, current)) }
    val used = options.filter { it.inUse }.sortedByDescending { it.lastUsed }
    return used + options.filterNot { it.inUse }.asReversed()
}

/** What Save on the rename sheet led to (014 R3): [renamed] is null when nothing changed. */
sealed interface RenameResult {
    data class Done(val renamed: Renamed?) : RenameResult
    data class Refused(val error: HabitError) : RenameResult
}

/** What Create or Track in the Create habit sheet led to. */
sealed interface CreateResult {
    /** [trackedIn] is the month that was being managed when the button was tapped (006 R16). */
    data class Created(val habit: Habit, val trackedIn: YearMonth) : CreateResult
    data class Rejected(val error: HabitError) : CreateResult
}

/** The items of a habit's ⋯ on <Month> habits (014 R19). [Move] is Move up and Move down. */
enum class RowAction { Goal, Rename, Move, Delete }

sealed interface MonthHabitsUiState {
    data object Loading : MonthHabitsUiState
    data object LoadFailed : MonthHabitsUiState
    data class Ready(
        /** The month on Month's screen: the current one, or a past one (008 R20). */
        val month: YearMonth,
        val currentMonth: YearMonth,
        /** Today, as the screen was last built. */
        val today: LocalDate = currentMonth.atDay(1),
        /** In column order. */
        val linked: List<HabitRow>,
        /** Every other habit, archived ones included (006 R7), in creation order. */
        val notTracked: List<HabitRow>,
        /**
         * Every habit, for checking names with [HabitRules.nameProblem], which reports the first match. Only
         * older data has a name twice. Then it is the one this month tracks, or else the one that was tracked
         * most recently (006 R13).
         */
        val names: List<Habit>,
        /** Habits with a checkmark in any month: these can't be deleted (006 R11). */
        val usedIds: Set<String>,
        val saveFailed: Boolean,
        /** Older days are unlocked, so a past month's habits can be changed (008 R22). */
        val isUnlocked: Boolean = false,
        /** The month's goal of each tracked habit that has one (012 R26, R27). */
        val goals: Map<String, Goal> = emptyMap(),
        /** Each tracked habit's goals for the goal sheet, in its order (012 R29). */
        val goalOptions: Map<String, List<GoalOption>> = emptyMap(),
    ) : MonthHabitsUiState {
        /** "Set goal" without a goal this month, "Change goal" with one (012 R27, AC21). */
        fun hasGoal(id: String): Boolean = id in goals

        /** Goals change like the month's habits: in the current month, or a past one while unlocked (012 R7). */
        val canChangeGoals: Boolean get() = !isPast || isUnlocked

        /** Ticks of [id] in the month, up to today: with some, the goal sheet says they all count at the new goal (R33). */
        fun ticks(id: String): Int = (linked.firstOrNull { it.habit.id == id }?.status as? HabitStatus.Tracking)?.done ?: 0
        val isPast: Boolean get() = month < currentMonth

        /** The tracked habits can be put in another order: always in the current month, in a past one while
         *  unlocked (009 R24), and only with two or more (009 R22). */
        val canReorder: Boolean get() = linked.size >= 2 && (!isPast || isUnlocked)

        fun tracks(id: String): Boolean = linked.any { it.habit.id == id }

        /**
         * What a row's ⋯ holds, in order (014 R19): a tracked habit has its goal, Rename, the moves (with two or more)
         * and Delete when never ticked; a "Not tracked" one only Delete, when never ticked (R6). Empty: no ⋯ at all.
         */
        fun actions(id: String): List<RowAction> = buildList {
            val tracked = tracks(id)
            if (tracked) {
                add(RowAction.Goal)
                add(RowAction.Rename)
                if (linked.size >= 2) add(RowAction.Move)
            }
            if (id !in usedIds) add(RowAction.Delete)
        }

        /** The names a rename can't take: those of the month's other habits (014 R4, R21). */
        val monthHabits: List<Habit> get() = linked.map { it.habit }
    }
}

/**
 * Managing the habits of one month: creating, renaming, deleting, tracking and no longer tracking them
 * (006 R1 to R3). That is the month on Month's screen, [MonthViewModel.shownMonth], or else the current month. A
 * past month's habits only change while older days are unlocked, [MonthViewModel.unlocked] (004 R6, 008 R20,
 * R22). For the "<Month> habits" screen, and for the first habit, which is created on Month (006 R10).
 */
class MonthHabitsViewModel(
    private val repository: HabitRepository,
    private val shownMonth: StateFlow<YearMonth?> = MutableStateFlow(null),
    private val unlocked: StateFlow<Boolean> = MutableStateFlow(false),
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    val uiState: StateFlow<MonthHabitsUiState> = combine(
        repository.state,
        repository.saveFailed,
        shownMonth,
        unlocked,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, shown, unlocked, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthHabitsUiState.Loading
            RepositoryState.LoadFailed -> MonthHabitsUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, monthFor(shown, today), today, unlocked)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthHabitsUiState.Loading)

    private fun today() = LocalDate.now(clock)

    /** A clock that moved back can leave a month that hasn't started in [shownMonth]; it isn't shown. */
    private fun monthFor(shown: YearMonth?, today: LocalDate): YearMonth {
        val current = YearMonth.from(today)
        return shown?.takeIf { it < current } ?: current
    }

    /**
     * The rules change a past month's habits only while it is "being edited" (004 R6). That is the month
     * managed here, while older days are unlocked (008 R22).
     */
    private val editing: YearMonth? get() = monthFor(shownMonth.value, today()).takeIf { unlocked.value }

    /** Creates a habit that the month tracks, as its last column (006 R1), with its first goal if any (012 R9). */
    fun createHabit(name: String, goal: GoalTarget? = null): CreateResult {
        val id = idGenerator()
        val first = goal?.let { Goal(idGenerator(), it) }
        return add(id) { data, today, month -> HabitRules.createHabit(data, today, month, id, name, editing, first) }
    }

    /** The month's goal for a tracked habit: an earlier one, none, or a new one (012 R7, R34). */
    fun setGoal(id: String, choice: GoalChoice): HabitError? {
        val today = today()
        val month = monthFor(shownMonth.value, today)
        return repository.apply { HabitRules.setGoal(it, today, month, id, choice, editing) }
    }

    /** Sets a new goal, made from what the editor holds (012 R31). */
    fun setNewGoal(id: String, target: GoalTarget): HabitError? = setGoal(id, GoalChoice.New(idGenerator(), target))

    /** Corrects a goal's writing in every month that uses it (012 R3, R30). */
    fun editGoal(id: String, goalId: String, target: GoalTarget): HabitError? =
        repository.apply { HabitRules.editGoal(it, id, goalId, target) }

    /** Removes a goal no month uses; returns what Undo needs, or null if it was refused (012 R10, R30). */
    fun removeGoal(id: String, goalId: String): RemovedGoal? {
        var removed: RemovedGoal? = null
        val error = repository.apply { data ->
            val habit = data.habit(id)
            val index = habit?.goals?.indexOfFirst { it.id == goalId } ?: -1
            if (habit != null && index >= 0) removed = RemovedGoal(id, habit.goals[index], index)
            HabitRules.removeGoal(data, id, goalId)
        }
        return removed.takeIf { error == null }
    }

    fun undoRemoveGoal(removed: RemovedGoal): HabitError? = repository.apply { HabitRules.undoRemoveGoal(it, removed) }

    /** Track in the Create habit sheet: uses a habit that exists again, with its checkmarks (006 R13). */
    fun trackFromSheet(id: String): CreateResult =
        add(id) { data, today, month -> HabitRules.link(data, today, month, id, editing) }

    private fun add(id: String, rule: (TrackerData, LocalDate, YearMonth) -> Outcome): CreateResult {
        val today = today()
        val month = monthFor(shownMonth.value, today)
        var habit: Habit? = null
        val error = repository.apply { data ->
            rule(data, today, month).also { if (it is Outcome.Ok) habit = it.data.habit(id) }
        }
        return if (error != null) CreateResult.Rejected(error) else CreateResult.Created(checkNotNull(habit), month)
    }

    /**
     * "+". Fails with [HabitError.DuplicateName] if the month already tracks another habit of that name,
     * which only older data can have. With a free [newName] the habit is renamed and tracked as one change.
     */
    fun link(id: String, newName: String? = null): HabitError? {
        val today = today()
        val month = monthFor(shownMonth.value, today)
        return repository.apply { data ->
            (if (newName == null) Outcome.Ok(data) else HabitRules.renameHabit(data, id, newName))
                .then { HabitRules.link(it, today, month, id, editing) }
        }
    }

    /** Removes from the month on screen. Returns what the snackbar needs, or null if nothing changed. */
    fun unlink(id: String): Unlinked? {
        val today = today()
        val month = monthFor(shownMonth.value, today)
        var result: Unlinked? = null
        repository.apply { data ->
            HabitRules.unlink(data, today, month, id, editing).also { outcome ->
                val position = data.linkedIds(month).indexOf(id)
                val habit = data.habit(id)
                if (outcome is Outcome.Ok && position >= 0 && habit != null) {
                    result = Unlinked(id, habit.name, month, data.checkmarks(id, month), position, data.monthGoalIds(month)[id])
                }
            }
        }
        return result
    }

    /** Undo of a removal: only while [Unlinked.month] can still be changed (002 edge case, 004 R12). */
    fun undoUnlink(unlinked: Unlinked): HabitError? {
        val today = today()
        return repository.apply {
            HabitRules.undoUnlink(it, today, unlinked.month, unlinked.id, unlinked.position, editing, unlinked.goalId)
        }
    }

    /** Moves a tracked habit to [to] in the month's order, which Month's columns follow (009 R20, R22). */
    fun moveHabit(id: String, to: Int): HabitError? {
        val today = today()
        val month = monthFor(shownMonth.value, today)
        return repository.apply { HabitRules.moveHabit(it, today, month, id, to, editing) }
    }

    /**
     * Renames [id] in the month on screen only (014 R2 to R5). Returns what the snackbar's Undo needs, or the reason it
     * was refused.
     */
    fun renameInMonth(id: String, name: String): RenameResult {
        val today = today()
        val month = monthFor(shownMonth.value, today)
        val newId = idGenerator()
        val newGoalId = idGenerator()
        var renamed: Renamed? = null
        val error = repository.apply { data ->
            HabitRules.renameInMonth(data, today, month, id, name, newId, newGoalId, editing).also { outcome ->
                if (outcome is Outcome.Ok && outcome.data != data) {
                    val toId = outcome.data.linkedIds(month)[data.linkedIds(month).indexOf(id)]
                    renamed = Renamed(data, outcome.data, month, id, toId)
                }
            }
        }
        return if (error != null) RenameResult.Refused(error) else RenameResult.Done(renamed)
    }

    /** Undo of a rename: the month is the old habit's again, with its checkmarks and goal (014 R3, AC7). */
    fun undoRename(renamed: Renamed): HabitError? = repository.apply { HabitRules.undoRename(it, renamed) }

    /** Returns what Undo needs, or null if the rules refused it because it was ticked (006 R11). */
    fun deleteHabit(id: String): DeletedHabit? {
        var deleted: DeletedHabit? = null
        val error = repository.apply { data ->
            deleted = HabitRules.locate(data, id)
            HabitRules.deleteHabit(data, id)
        }
        return deleted.takeIf { error == null }
    }

    fun undoDelete(deleted: DeletedHabit): HabitError? = repository.apply { HabitRules.undoDelete(it, deleted) }

    fun retryLoad() = repository.reload()

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        month: YearMonth,
        today: LocalDate,
        unlocked: Boolean,
    ): MonthHabitsUiState.Ready {
        val current = YearMonth.from(today)
        val linked = data.habitsFor(month)
        val notTracked = data.habits - linked.toSet()
        fun row(habit: Habit) = HabitRow(habit, data.statusOf(habit.id, month, today))
        return MonthHabitsUiState.Ready(
            month = month,
            currentMonth = current,
            today = today,
            linked = linked.map(::row),
            notTracked = notTracked.map(::row),
            names = linked + notTracked.sortedByDescending {
                data.lastTrackedBefore(current.plusMonths(1), it.id) ?: YearMonth.of(0, 1)
            },
            usedIds = data.completions.mapTo(HashSet()) { it.habitId },
            saveFailed = saveFailed,
            isUnlocked = unlocked,
            goals = linked.mapNotNull { habit -> data.goalOf(month, habit.id)?.let { habit.id to it } }.toMap(),
            goalOptions = linked.associate { it.id to data.goalOptions(it.id, current) },
        )
    }
}
