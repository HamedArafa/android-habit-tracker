package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.MergePlan
import java.time.YearMonth

/** Which habit the join page is for, and the habit to keep when Rename chose it (012 R36, R46). */
data class MergeRequest(val incomingId: String, val keptId: String?)

/** A habit that can be kept (012 R36): the months that track it, and whether it is archived. */
data class MergeCandidate(val habit: Habit, val months: List<YearMonth>, val archived: Boolean, val lastMonth: YearMonth?)

/** A month that tracks both habits (012 R12): the kept habit's goal there, and each one's ticks. */
data class SharedMonth(
    val month: YearMonth,
    val keptGoal: Goal?,
    val keptTicks: Int,
    val incomingTicks: Int,
    /** Days ticked in both, which become one day each. */
    val bothTicks: Int,
) {
    /** "26 days, not 30" (R36). */
    val daysAfter: Int get() = keptTicks + incomingTicks - bothTicks
    val daysBefore: Int get() = keptTicks + incomingTicks
}

sealed interface MergeUiState {
    data object Loading : MergeUiState
    data object LoadFailed : MergeUiState
    /** The habit is gone (joined, or deleted): the page closes. */
    data object Gone : MergeUiState
    data class Ready(
        val incoming: Habit,
        val incomingMonths: List<YearMonth>,
        val incomingTicks: Int,
        /** Every other habit: tracked this month first, then by their last month, then archived ones (R36). */
        val candidates: List<MergeCandidate>,
        val kept: Habit?,
        val keptMonths: List<YearMonth>,
        val keptGoalByMonth: Map<YearMonth, Goal?>,
        val keptTicks: Int,
        val keptGoals: List<GoalOption>,
        /** The goal read from the incoming name, to fill the editor with (R36). */
        val fromName: GoalTarget?,
        val shared: List<SharedMonth>,
        val month: YearMonth,
        val currentMonth: YearMonth,
    ) : MergeUiState {
        /** The goal each month of the joined habit will have (null: none), for the summary (R36). */
        fun goalsAfter(goal: String?, keepsIncoming: Map<YearMonth, Boolean>): Map<YearMonth, String?> {
            val sharedMonths = shared.associateBy { it.month }
            return (keptMonths + incomingMonths).distinct().sorted().associateWith { m ->
                when {
                    m in sharedMonths -> if (keepsIncoming[m] != false) goal else keptGoalByMonth[m]?.written
                    m in incomingMonths -> goal
                    else -> keptGoalByMonth[m]?.written
                }
            }
        }

        /** Every checkmark after the join: two on one day are one (R12). */
        fun checkmarksAfter(overlap: Int): Int = keptTicks + incomingTicks - overlap

        val overlap: Int get() = shared.sumOf { it.bothTicks }
    }
}

@Composable
fun MergeScreen(viewModel: MonthHabitsViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.mergeState.collectAsStateWithLifecycle()
    MergeScreenContent(
        state,
        onBack = onBack,
        onChooseKept = { incoming, kept -> viewModel.openMerge(incoming, kept) },
        onMerge = { plan -> viewModel.merge(plan).also { if (it == null) onDone() } },
        newGoalId = viewModel::newId,
    )
}

/** Make it a goal of… (012 R36): which habit to keep, the goal this one becomes, shared months, and the summary. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergeScreenContent(
    state: MergeUiState,
    onBack: () -> Unit,
    onChooseKept: (incomingId: String, keptId: String) -> Unit,
    onMerge: (MergePlan) -> HabitError?,
    newGoalId: () -> String,
) {
    if (state == MergeUiState.Gone) LaunchedEffect(Unit) { onBack() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.merge_title), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_to_month)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                MergeUiState.Loading, MergeUiState.Gone -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                MergeUiState.LoadFailed -> LoadFailedMessage {}
                is MergeUiState.Ready -> MergeForm(state, onChooseKept, onMerge, newGoalId)
            }
        }
    }
}

/** What section 2 has chosen: one of the kept habit's goals, or the editor's. */
private const val NEW_GOAL = "\u0000new"

@Composable
private fun MergeForm(
    state: MergeUiState.Ready,
    onChooseKept: (incomingId: String, keptId: String) -> Unit,
    onMerge: (MergePlan) -> HabitError?,
    newGoalId: () -> String,
) {
    val colors = MaterialTheme.colorScheme
    val kept = state.kept
    // Section 2 starts with the goal the name says: one of the kept habit's when written the same way (R36).
    var draft by remember(kept?.id) { mutableStateOf(GoalDraft.of(state.fromName)) }
    var chosenGoal by remember(kept?.id) {
        val same = state.fromName?.let { target -> state.keptGoals.firstOrNull { it.goal.written.equals(target.written, ignoreCase = true) } }
        mutableStateOf(same?.goal?.id ?: NEW_GOAL)
    }
    val keepsIncoming = remember(kept?.id) { mutableStateMapOf<YearMonth, Boolean>() }
    var tried by remember(kept?.id) { mutableStateOf(false) }
    var failed by remember { mutableStateOf<HabitError?>(null) }
    var sent by remember { mutableStateOf(false) }

    val goalWritten: String? = if (chosenGoal == NEW_GOAL) draft.target.written.takeIf { draft.canSave(kept) }
    else state.keptGoals.firstOrNull { it.goal.id == chosenGoal }?.goal?.written
    val complete = kept != null && goalWritten != null

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "hint") {
            Text(stringResource(R.string.merge_hint, state.incoming.name), Modifier.padding(horizontal = 4.dp), fontSize = 14.sp, color = colors.onSurfaceVariant)
        }
        item(key = "keep") {
            Section(stringResource(R.string.merge_keep)) {
                state.candidates.forEach { candidate ->
                    RadioRow(
                        selected = candidate.habit.id == kept?.id,
                        title = candidate.habit.name,
                        subtitle = candidate.subtitle(state.month, state.currentMonth),
                        onSelect = { onChooseKept(state.incoming.id, candidate.habit.id) },
                    )
                }
            }
        }
        if (kept != null) {
            item(key = "goal") {
                Section(stringResource(R.string.merge_becomes, state.incoming.name)) {
                    state.keptGoals.forEach { option ->
                        RadioRow(chosenGoal == option.goal.id, option.goal.written, null, onSelect = { chosenGoal = option.goal.id })
                    }
                    if (state.keptGoals.isNotEmpty()) {
                        RadioRow(chosenGoal == NEW_GOAL, stringResource(R.string.new_goal), null, onSelect = { chosenGoal = NEW_GOAL })
                    }
                    if (chosenGoal == NEW_GOAL) {
                        val error = draft.error(kept, tried = tried)
                        GoalEditor(draft, { draft = it }, goalErrorText(error, kept, draft), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        if (state.fromName != null) {
                            Text(
                                stringResource(R.string.merge_from_name, state.incoming.name),
                                Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                                fontSize = 13.sp, color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            state.shared.forEach { shared ->
                item(key = "shared-${shared.month}") {
                    val monthName = shared.month.format(monthNameFormat)
                    Section(stringResource(R.string.merge_both_in, monthName)) {
                        Text(
                            stringResource(R.string.merge_which_goal, kept.name, monthName),
                            Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 14.sp,
                        )
                        val incomingChosen = keepsIncoming[shared.month] != false
                        RadioRow(
                            incomingChosen,
                            goalWritten ?: stringResource(R.string.no_goal),
                            pluralStringResource(R.plurals.merge_from_habit, shared.incomingTicks, state.incoming.name, shared.incomingTicks),
                            onSelect = { keepsIncoming[shared.month] = true },
                        )
                        RadioRow(
                            !incomingChosen,
                            shared.keptGoal?.written ?: stringResource(R.string.no_goal),
                            pluralStringResource(R.plurals.merge_from_habit, shared.keptTicks, kept.name, shared.keptTicks),
                            onSelect = { keepsIncoming[shared.month] = false },
                        )
                    }
                }
            }
            if (complete) {
                item(key = "summary") {
                    SageNote(summary(state, kept, goalWritten, keepsIncoming), Modifier.padding(top = 8.dp))
                }
            }
        }
        item(key = "confirm") {
            failed?.let {
                Text(stringResource(R.string.merge_failed), Modifier.padding(4.dp), color = colors.error, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            GoalButton(stringResource(R.string.merge_confirm), enabled = complete && !sent, onClick = {
                tried = true
                val keptHabit = kept ?: return@GoalButton
                val goal = if (chosenGoal == NEW_GOAL) {
                    if (!draft.canSave(keptHabit)) return@GoalButton
                    GoalChoice.New(newGoalId(), draft.target)
                } else GoalChoice.Existing(chosenGoal)
                val plan = MergePlan(state.incoming.id, keptHabit.id, goal, state.shared.associate { it.month to (keepsIncoming[it.month] != false) })
                sent = true
                failed = onMerge(plan)
                if (failed != null) sent = false
            }, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** A numbered section: a 14 sp moss heading over a paper card (012 R36). */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            Modifier.padding(horizontal = 4.dp).semantics { heading() },
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(18.dp)).padding(vertical = 4.dp),
        ) { content() }
    }
}

/** "Tracked Sep to Dec", "Last tracked in October" or "Archived" (R36). */
@Composable
private fun MergeCandidate.subtitle(month: YearMonth, current: YearMonth): String = when {
    archived -> stringResource(R.string.merge_archived)
    month in months && months.size > 1 ->
        stringResource(R.string.merge_tracked_span, months.first().format(shortMonthNameFormat), months.last().format(shortMonthNameFormat))
    month in months -> stringResource(R.string.merge_tracked_one, month.format(shortMonthNameFormat))
    lastMonth != null -> lastTrackedText(lastMonth, current)
    else -> stringResource(R.string.status_never)
}

/**
 * The summary (R36): "Project, tracked Sep to Dec: no goal in Sep and Oct, 1 h in Nov and Dec. All 70 checkmarks
 * stay on their days. The name “Project 1 hour” will be free." and, for each shared month with days ticked in both,
 * what it costs.
 */
@Composable
private fun summary(state: MergeUiState.Ready, kept: Habit, goal: String?, keepsIncoming: Map<YearMonth, Boolean>): AnnotatedString {
    val after = state.goalsAfter(goal, keepsIncoming)
    val months = after.keys.toList()
    val span = if (months.isEmpty()) "" else monthsText(listOf(months.first(), months.last()).distinct(), { it.format(shortMonthNameFormat) }, and = " to ")
    val noGoal = stringResource(R.string.merge_summary_no_goal)
    val partTemplate = stringResource(R.string.merge_summary_part)
    // Goals in the order they first come.
    val parts = after.entries.groupBy({ it.value }, { it.key }).entries.sortedBy { it.value.first() }.map { (written, ms) ->
        partTemplate.format(written ?: noGoal, monthsText(ms, { it.format(shortMonthNameFormat) }))
    }
    val head = stringResource(R.string.merge_summary_head, kept.name, span)
    val checkmarks = state.checkmarksAfter(state.overlap)
    val kept1 = pluralStringResource(R.plurals.merge_summary_kept, checkmarks, checkmarks)
    val free = stringResource(R.string.merge_summary_free, state.incoming.name)
    val costTemplate = stringResource(R.string.merge_shared_cost)
    val costs = state.shared.filter { it.bothTicks > 0 }.map { costTemplate.format(it.month.format(monthNameFormat), it.daysAfter, it.daysBefore) }
    return buildAnnotatedString {
        val text = "$head ${parts.joinToString(", ")}. $kept1 $free" + costs.joinToString("") { "\n$it" }
        append(bold(text, kept.name))
    }
}
