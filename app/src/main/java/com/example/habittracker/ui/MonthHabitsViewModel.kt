package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Goals
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.MergePlan
import com.example.habittracker.domain.Merged
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.RemovedGoal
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

/** What a join did, for the snackbar on <Month> habits and its Undo (012 R37). */
data class MergeNotice(val merged: Merged, val goal: String?, val checkmarks: Int)

/** What Create or Track in the Create habit sheet led to. */
sealed interface CreateResult {
    /** [trackedIn] is the month that was being managed when the button was tapped (006 R16). */
    data class Created(val habit: Habit, val trackedIn: YearMonth) : CreateResult
    data class Rejected(val error: HabitError) : CreateResult
}

sealed interface MonthHabitsUiState {
    data object Loading : MonthHabitsUiState
    data object LoadFailed : MonthHabitsUiState
    data class Ready(
        /** The month on Month's screen: the current one, or a past one (008 R20). */
        val month: YearMonth,
        val currentMonth: YearMonth,
        /** For the goal sheet's "the 1st to the 14th too" (012 R33). */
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

        /** "Make it a goal of…" needs another habit to join (012 R27). */
        val canMerge: Boolean get() = linked.size + notTracked.size >= 2

        /** Goals change like the month's habits: in the current month, or a past one while unlocked (012 R7). */
        val canChangeGoals: Boolean get() = !isPast || isUnlocked

        /** Ticks of [id] in the month, up to today: with some, the goal sheet says they all count at the new goal (R33). */
        fun ticks(id: String): Int = (linked.firstOrNull { it.habit.id == id }?.status as? HabitStatus.Tracking)?.done ?: 0
        val isPast: Boolean get() = month < currentMonth

        /** The tracked habits can be put in another order: always in the current month, in a past one while
         *  unlocked (009 R24), and only with two or more (009 R22). */
        val canReorder: Boolean get() = linked.size >= 2 && (!isPast || isUnlocked)

        fun tracks(id: String): Boolean = linked.any { it.habit.id == id }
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

    // ---- Make it a goal of… (012 R11, R36, R46) ---------------------------------------------------------

    private val merging = MutableStateFlow<MergeRequest?>(null)

    /** The join page's state, for the habit [openMerge] was given. */
    val mergeState: StateFlow<MergeUiState> = combine(repository.state, merging, todayFlow(clock, clockPollMillis)) { repoState, request, today ->
        when (repoState) {
            RepositoryState.Loading -> MergeUiState.Loading
            RepositoryState.LoadFailed -> MergeUiState.LoadFailed
            is RepositoryState.Loaded -> request?.let { buildMerge(repoState.data, it, today) } ?: MergeUiState.Gone
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MergeUiState.Loading)

    /** Opens the join page for [incomingId], with [keptId] already chosen when it comes from Rename (R46). */
    fun openMerge(incomingId: String, keptId: String? = null) {
        merging.value = MergeRequest(incomingId, keptId)
    }

    private val notices = MutableStateFlow<MergeNotice?>(null)

    /** The last join, until <Month> habits has shown its snackbar (R37). */
    val mergeNotice: StateFlow<MergeNotice?> get() = notices

    fun noticeShown() {
        notices.value = null
    }

    /** Joins as [plan] says, as one save (R11, R12). Returns null when done, after which the page closes. */
    fun merge(plan: MergePlan): HabitError? {
        val today = today()
        var notice: MergeNotice? = null
        val error = repository.apply { data ->
            HabitRules.merge(data, today, plan).also { outcome ->
                if (outcome is Outcome.Ok) {
                    val incoming = checkNotNull(data.habit(plan.incomingId))
                    val kept = checkNotNull(data.habit(plan.keptId))
                    val after = outcome.data
                    val goal = after.goalOf(today.let { YearMonth.from(it) }, kept.id)?.written
                        ?: (plan.goal as? GoalChoice.New)?.target?.written
                        ?: after.habit(kept.id)?.goal((plan.goal as? GoalChoice.Existing)?.goalId)?.written
                    notice = MergeNotice(Merged(data, after, incoming, kept), goal, after.completions.count { it.habitId == kept.id })
                }
            }
        }
        if (error == null) notices.value = notice
        return error
    }

    fun undoMerge(merged: Merged): HabitError? = repository.apply { HabitRules.undoMerge(it, merged) }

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

    fun renameHabit(id: String, name: String): HabitError? =
        repository.apply { HabitRules.renameHabit(it, id, name) }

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

    /** A new id, for a goal made on the join page. */
    fun newId(): String = idGenerator()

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

    private fun buildMerge(data: TrackerData, request: MergeRequest, today: LocalDate): MergeUiState {
        val incoming = data.habit(request.incomingId) ?: return MergeUiState.Gone
        val current = YearMonth.from(today)
        val month = monthFor(shownMonth.value, today)
        fun span(id: String): List<YearMonth> {
            val first = data.links.keys.minOrNull() ?: return emptyList()
            return generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= current }.filter { data.isLinked(it, id) }.toList()
        }
        // Tracked this month first, in their order; then the others by their last month; then archived ones (R36).
        val others = data.habits.filter { it.id != incoming.id }
        val tracked = data.habitsFor(month).filter { it.id != incoming.id }
        val rest = (others - tracked.toSet()).sortedByDescending { data.lastTrackedBefore(current.plusMonths(1), it.id) ?: YearMonth.of(0, 1) }
        val candidates = (tracked + rest.filterNot { data.isArchived(it.id) } + rest.filter { data.isArchived(it.id) }).map {
            MergeCandidate(it, span(it.id), data.isArchived(it.id), data.lastTrackedBefore(current.plusMonths(1), it.id))
        }
        val keptId = request.keptId?.takeIf { id -> candidates.any { it.habit.id == id } }
        val kept = keptId?.let { data.habit(it) }
        val shared = if (kept == null) emptyList() else HabitRules.sharedMonths(data, today, incoming.id, kept.id).map { m ->
            SharedMonth(
                month = m,
                keptGoal = data.goalOf(m, kept.id),
                keptTicks = data.checkmarks(kept.id, m),
                incomingTicks = data.checkmarks(incoming.id, m),
                bothTicks = data.completions.filter { it.habitId == incoming.id && YearMonth.from(it.date) == m }
                    .count { Completion(it.date, kept.id) in data.completions },
            )
        }
        return MergeUiState.Ready(
            incoming = incoming,
            incomingMonths = span(incoming.id),
            incomingTicks = data.completions.count { it.habitId == incoming.id },
            candidates = candidates,
            kept = kept,
            keptMonths = kept?.let { span(it.id) }.orEmpty(),
            keptGoalByMonth = kept?.let { k -> span(k.id).associateWith { data.goalOf(it, k.id) } }.orEmpty(),
            keptTicks = kept?.let { k -> data.completions.count { it.habitId == k.id } } ?: 0,
            keptGoals = kept?.let { data.goalOptions(it.id, current) }.orEmpty(),
            fromName = kept?.let { Goals.fromName(incoming.name, it.name) },
            shared = shared,
            month = month,
            currentMonth = current,
        )
    }
}
