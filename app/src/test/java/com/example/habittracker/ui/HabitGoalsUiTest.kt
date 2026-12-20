package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.MergePlan
import com.example.habittracker.domain.Ranking
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.domain.Year
import com.example.habittracker.domain.YearProgress
import com.example.habittracker.widget.TodayWidgetContent
import com.example.habittracker.widget.TodayWidgetModel
import com.example.habittracker.data.RepositoryState
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 012 on the screens' states: <Month> habits and its goal sheet, the join page, Month, Insights and the widget. */
@OptIn(ExperimentalCoroutinesApi::class)
class HabitGoalsUiTest {
    private val dec15 = LocalDate.of(2026, 12, 15)
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val oct = YearMonth.of(2026, 10)
    private val english = Ranking.names(Locale.ENGLISH)

    private val two = Goal("g2", GoalTarget.Words("2 rubʿ"))
    private val four = Goal("g4", GoalTarget.Words("4 rubʿ"))

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.opened(data: TrackerData, today: LocalDate = dec15): Pair<MonthHabitsViewModel, MemoryStore> {
        val store = MemoryStore(data)
        val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
        val vm = MonthHabitsViewModel(
            HabitRepository(store, backgroundScope), MutableStateFlow(null), MutableStateFlow(false), MutableClock(today), { ids.next() }, clockPollMillis = 1_000,
        )
        vm.uiState.launchIn(backgroundScope)
        vm.mergeState.launchIn(backgroundScope)
        runCurrent()
        return vm to store
    }

    private fun MonthHabitsViewModel.ready() = uiState.value as MonthHabitsUiState.Ready

    /** Quran with "2 rubʿ" in October and November, "4 rubʿ" in December, ticked on December 1st to 10th. */
    private val quran = TrackerData(
        habits = listOf(Habit("q", "Quran", listOf(two, four)), Habit("w", "Walk")),
        links = mapOf(oct to listOf("q", "w")),
        monthGoals = mapOf(oct to mapOf("q" to "g2")),
        completions = (1..10).map { Completion(dec.atDay(it), "q") }.toSet(),
    ).let { it.copy(links = it.links + (dec to listOf("q", "w")), monthGoals = it.monthGoals + (dec to mapOf("q" to "g4"))) }

    // ---- <Month> habits and the goal sheet ------------------------------------------------------------------

    @Test fun `012 AC7 - Change goal offers the most recent goal first, then the earlier, then No goal`() = runTest {
        val (vm, _) = opened(quran)
        assertEquals(listOf("4 rubʿ", "2 rubʿ"), vm.ready().goalOptions.getValue("q").map { it.goal.written })
        assertEquals(four, vm.ready().goals["q"])
    }

    @Test fun `012 AC5 - changing December's goal shows on its row, November keeps its own, one card on Insights`() = runTest {
        val (vm, store) = opened(quran)
        assertNull(vm.setGoal("q", GoalChoice.Existing("g2")))
        runCurrent()
        assertEquals("2 rubʿ", vm.ready().goals.getValue("q").written)
        assertEquals("2 rubʿ", store.data.goalOf(nov, "q")!!.written)
        val cards = InsightsViewModel.insights(store.data, dec15, names = english).cards
        assertEquals(1, cards.count { it.habit.id == "q" })
        assertEquals("2 rubʿ", cards.first { it.habit.id == "q" }.goal!!.written)
    }

    @Test fun `012 AC8 - with 10 ticks the sheet says they all count, and after it they are kept`() = runTest {
        val (vm, store) = opened(quran)
        assertEquals(10, vm.ready().ticks("q"))
        assertTrue(showsWholeMonthLine(vm.ready().ticks("q"), "g4", chosenGoalId = "g2", choosingNew = false))
        assertNull(vm.setGoal("q", GoalChoice.Existing("g2")))
        runCurrent()
        assertEquals(10, store.data.checkmarks("q", dec))
    }

    @Test fun `012 AC9 - Create with a goal tracks it with that goal, without one it has none`() = runTest {
        val (vm, store) = opened(quran)
        val created = vm.createHabit("Reading", GoalTarget.Time(60)) as CreateResult.Created
        runCurrent()
        assertEquals("1 h", store.data.goalOf(dec, created.habit.id)!!.written)
        val plain = vm.createHabit("Run") as CreateResult.Created
        runCurrent()
        assertNull(store.data.goalOf(dec, plain.habit.id))
    }

    @Test fun `012 AC10 - a goal no month uses can be removed and brought back, one in use can't`() = runTest {
        val three = Goal("g3", GoalTarget.Words("3 rubʿ"))
        val (vm, store) = opened(quran.copy(habits = listOf(Habit("q", "Quran", listOf(two, four, three)), Habit("w", "Walk"))))
        assertNull(vm.removeGoal("q", "g2"))
        val removed = vm.removeGoal("q", "g3")
        assertNotNull(removed)
        runCurrent()
        assertEquals(listOf("g2", "g4"), store.data.habit("q")!!.goals.map { it.id })
        assertNull(vm.undoRemoveGoal(removed!!))
        runCurrent()
        assertEquals(listOf("g2", "g4", "g3"), store.data.habit("q")!!.goals.map { it.id })
    }

    @Test fun `012 AC21 - the menu says Set goal without a goal, Change goal with one, and offers the join`() = runTest {
        val (vm, _) = opened(quran)
        assertTrue(vm.ready().hasGoal("q"))
        assertFalse(vm.ready().hasGoal("w"))
        assertTrue(vm.ready().canMerge)
        val (alone, _) = opened(TrackerData(habits = listOf(Habit("w", "Walk")), links = mapOf(dec to listOf("w"))))
        assertFalse(alone.ready().canMerge)
    }

    @Test fun `012 AC22 - a goal used by 4 months can't be removed, and Edit saves it trimmed everywhere`() = runTest {
        val data = TrackerData(
            habits = listOf(Habit("q", "Quran", listOf(two))),
            links = mapOf(YearMonth.of(2026, 9) to listOf("q")),
            monthGoals = mapOf(YearMonth.of(2026, 9) to mapOf("q" to "g2")),
        )
        val (vm, store) = opened(data)
        val option = vm.ready().goalOptions.getValue("q").single()
        assertEquals(4, option.months.size)
        assertTrue(option.inUse)
        assertNull(vm.editGoal("q", "g2", GoalTarget.Words("2 rubʿ ")))
        runCurrent()
        assertEquals("2 rubʿ", (store.data.habit("q")!!.goals.single().target as GoalTarget.Words).text)
        assertEquals("2 rubʿ", store.data.goalOf(YearMonth.of(2026, 9), "q")!!.written)
    }

    @Test fun `012 AC23 - the Time editor writes the time and refuses 0, Words refuses a goal the habit has`() {
        val time = GoalDraft(GoalKind.Time, hours = "1", minutes = "30")
        assertEquals("1 h 30 min", time.target.written)
        val zero = GoalDraft(GoalKind.Time, hours = "0", minutes = "0")
        assertEquals(HabitError.GoalTime, zero.error(null))
        assertFalse(zero.canSave(null))
        val habit = Habit("q", "Quran", listOf(two))
        assertEquals(HabitError.DuplicateGoal, GoalDraft(words = "2 rubʿ").error(habit))
        // Empty words only say so after a tap (R32); typing stops at 30; switching keeps both.
        assertNull(GoalDraft().error(habit))
        assertEquals(HabitError.GoalEmpty, GoalDraft().error(habit, tried = true))
        assertEquals(30, GoalDraft().withWords("x".repeat(40)).words.length)
        assertEquals("30", GoalDraft(words = "a").withMinutes("30").copy(kind = GoalKind.Words).minutes)
        assertEquals(GoalDraft(GoalKind.Time, hours = "1"), GoalDraft.of(GoalTarget.Time(60)))
    }

    @Test fun `012 AC24 - the whole-month line names the days before today, and isn't shown without ticks`() {
        assertTrue(showsWholeMonthLine(12, "g2", chosenGoalId = "g4", choosingNew = false))
        assertFalse(showsWholeMonthLine(0, "g2", chosenGoalId = "g4", choosingNew = false))
        assertFalse(showsWholeMonthLine(12, "g2", chosenGoalId = "g2", choosingNew = false))
        assertTrue(showsWholeMonthLine(12, null, chosenGoalId = null, choosingNew = true))
        assertEquals(14, wholeMonthUntil(dec, dec15))
        assertEquals("14th", ordinal(14))
        assertEquals(listOf("1st", "2nd", "3rd", "11th", "21st", "22nd"), listOf(1, 2, 3, 11, 21, 22).map(::ordinal))
        assertNull(wholeMonthUntil(nov, dec15))
        assertNull(wholeMonthUntil(dec, dec.atDay(1)))
    }

    @Test fun `012 AC25 - Add a goal hides when the name is an existing habit's`() {
        val names = listOf(Habit("r", "Read"))
        assertFalse(showsGoalRow(names, "read "))
        assertTrue(showsGoalRow(names, "Reading"))
    }

    // ---- the join (R11, R36, R37, R46) -------------------------------------------------------------------

    private val projects = TrackerData(
        habits = listOf(Habit("w", "Walk"), Habit("p", "Project"), Habit("p1", "Project 1 hour"), Habit("f", "Fajr"), Habit("fm", "Fajr in the mosque")),
        links = mapOf(oct to listOf("w", "p", "f", "fm"), nov to listOf("w", "p1", "f", "fm")),
        completions = setOf(Completion(oct.atDay(1), "p"), Completion(nov.atDay(1), "p1"), Completion(nov.atDay(2), "f"), Completion(nov.atDay(2), "fm")),
    )

    @Test fun `012 AC26 - the editor is filled from the name, as a time or as words`() = runTest {
        val (vm, _) = opened(projects)
        vm.openMerge("p1", "p")
        runCurrent()
        assertEquals(GoalTarget.Time(60), (vm.mergeState.value as MergeUiState.Ready).fromName)
        assertEquals(GoalDraft(GoalKind.Time, hours = "1"), GoalDraft.of((vm.mergeState.value as MergeUiState.Ready).fromName))
        vm.openMerge("fm", "f")
        runCurrent()
        val fajr = vm.mergeState.value as MergeUiState.Ready
        assertEquals(GoalTarget.Words("in the mosque"), fajr.fromName)
        // October to December track both; November has a day ticked in both: one day after the join (R12, R36).
        assertEquals(listOf(oct, nov, dec), fajr.shared.map { it.month })
        assertEquals(1, fajr.shared[1].daysAfter)
        assertEquals(2, fajr.shared[1].daysBefore)
    }

    @Test fun `012 R36 - the page lists tracked habits first, not the one joining`() = runTest {
        val (vm, _) = opened(projects)
        vm.openMerge("p1")
        runCurrent()
        val state = vm.mergeState.value as MergeUiState.Ready
        assertNull(state.kept)
        assertFalse(state.candidates.any { it.habit.id == "p1" })
        assertEquals(listOf("w", "f", "fm", "p"), state.candidates.map { it.habit.id })
    }

    @Test fun `012 AC12 and R37 - after a join the notice offers Undo, which puts both habits back`() = runTest {
        val (vm, store) = opened(projects)
        assertNull(vm.merge(MergePlan("p1", "p", GoalChoice.New("h", GoalTarget.Time(60)))))
        runCurrent()
        val notice = vm.mergeNotice.value!!
        assertEquals("1 h", notice.goal)
        assertEquals(2, notice.checkmarks)
        assertNull(store.data.habit("p1"))
        assertTrue(vm.mergeState.value is MergeUiState.Gone || vm.mergeState.value is MergeUiState.Ready)
        vm.noticeShown()
        assertNull(vm.undoMerge(notice.merged))
        runCurrent()
        assertEquals(projects, store.data)
    }

    @Test fun `012 AC32 - renaming Project 1H to project offers the join with Project chosen, and Back changes nothing`() = runTest {
        val data = TrackerData(habits = listOf(Habit("p", "Project"), Habit("p1", "Project 1H")), links = mapOf(dec to listOf("p", "p1")))
        val renaming = data.habit("p1")!!
        assertEquals(data.habit("p"), joinOffer(data.habits, "project", renaming))
        assertNull(joinOffer(data.habits, "Project 1H", renaming))
        assertNull(joinOffer(data.habits, "Something else", renaming))
        val (vm, store) = opened(data)
        vm.openMerge("p1", "p")
        runCurrent()
        val state = vm.mergeState.value as MergeUiState.Ready
        assertEquals("p", state.kept!!.id)
        assertEquals(GoalTarget.Time(60), state.fromName)
        assertEquals(data, store.data) // nothing changes until the page's button
    }

    @Test fun `012 R36 - the summary's goals per month and the checkmarks after`() = runTest {
        val (vm, _) = opened(projects)
        vm.openMerge("p1", "p")
        runCurrent()
        val state = vm.mergeState.value as MergeUiState.Ready
        val after = state.goalsAfter("1 h", emptyMap())
        assertEquals(mapOf(oct to null, nov to "1 h", dec to "1 h"), after)
        assertEquals(2, state.checkmarksAfter(state.overlap))
        val name: (YearMonth) -> String = { "M${it.monthValue}" }
        assertEquals("M9 and M10, M12", monthsText(listOf(YearMonth.of(2026, 9), oct, dec), name))
        assertEquals("M9 to M11", monthsText(listOf(YearMonth.of(2026, 9), oct, nov), name))
    }

    // ---- Month (R23 to R25) ------------------------------------------------------------------------------

    @Test fun `012 AC19 - December's goals reach Month, November without goals has none`() = runTest {
        val repository = HabitRepository(MemoryStore(quran), backgroundScope)
        val vm = MonthViewModel(repository, MutableClock(dec15), clockPollMillis = 1_000)
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        assertEquals(mapOf("q" to "4 rubʿ"), (vm.uiState.value as MonthUiState.Ready).goals)
        vm.previousMonth()
        runCurrent()
        assertEquals(nov, (vm.uiState.value as MonthUiState.Ready).month)
        assertEquals(mapOf("q" to "2 rubʿ"), (vm.uiState.value as MonthUiState.Ready).goals)
    }

    @Test fun `012 AC20 - a goal wider than its column is not shown, one that fits is`() {
        // 58 dp column less 4 dp: "in the mosque" (about 70 dp at 11 sp) doesn't fit, "4 rubʿ" (about 32 dp) does.
        assertFalse(goalFits(goalWidth = 70f, columnWidth = 58f, margin = 4f))
        assertTrue(goalFits(goalWidth = 32f, columnWidth = 58f, margin = 4f))
        assertTrue(goalFits(goalWidth = 54f, columnWidth = 58f, margin = 4f))
    }

    // ---- the widget (R38) --------------------------------------------------------------------------------

    @Test fun `012 AC27 - a tile with a goal carries it, one without doesn't`() {
        val data = TrackerData(
            habits = listOf(Habit("q", "Quran", listOf(four)), Habit("d", "Drink water")),
            links = mapOf(dec to listOf("q", "d")),
            monthGoals = mapOf(dec to mapOf("q" to "g4")),
        )
        val tiles = (TodayWidgetModel.content(RepositoryState.Loaded(data), dec15) as TodayWidgetContent.Tiles).tiles
        assertEquals(listOf("4 rubʿ", null), tiles.map { it.goal })
        assertEquals(listOf("Quran", "Drink water"), tiles.map { it.name })
    }

    // ---- Insights: 12 months (R40 to R43) ----------------------------------------------------------------

    private fun months(from: Int, to: Int) = (from..to).map { YearMonth.of(2026, it) }

    /** A habit tracked in [goals]' months with those goals, ticked on the 1st of each, on December 15. */
    private fun year(name: String, goals: Map<YearMonth, Goal?>): YearProgress {
        val allGoals = goals.values.filterNotNull().distinct()
        val links = LinkedHashMap<YearMonth, List<String>>()
        val monthGoals = HashMap<YearMonth, Map<String, String>>()
        months(1, 12).forEach { m ->
            links[m] = if (m in goals) listOf("h") else emptyList()
            goals[m]?.let { monthGoals[m] = mapOf("h" to it.id) }
        }
        val data = TrackerData(
            habits = listOf(Habit("h", name, allGoals)),
            links = links,
            monthGoals = monthGoals,
            completions = goals.keys.map { Completion(it.atDay(1), "h") }.toSet(),
        )
        return Year.of(data, "h", dec15)
    }

    @Test fun `012 AC15 - Quran has one card with two lines, the gold dot on 4 rubʿ, since Nov, and March names 2 rubʿ`() {
        val y = year("Quran", months(3, 10).associateWith { two } + months(11, 12).associateWith { four })
        assertEquals(listOf("2 rubʿ", "4 rubʿ"), y.lines.map { it.goal?.written })
        assertEquals(listOf(months(3, 10), months(11, 12)), y.lines.map { it.months })
        assertEquals(1, y.lineOf(dec)!!.index) // the current month's dot is on 4 rubʿ's line
        assertEquals(four, y.goalNow)
        assertEquals(nov, y.goalSince)
        assertEquals(two, y.months.first { it.month == YearMonth.of(2026, 3) }.goal)
        assertTrue(YearGeometry.style(y.lines[0]) != YearGeometry.style(y.lines[1]))
    }

    @Test fun `012 AC16 - Fajr has a line with no goal and one in the mosque, July a dash`() {
        val mosque = Goal("m", GoalTarget.Words("in the mosque"))
        val y = year("Fajr", months(1, 6).associateWith { null } + months(8, 12).associateWith { mosque })
        assertEquals(listOf(null, "in the mosque"), y.lines.map { it.goal?.written })
        assertTrue(YearGeometry.dashes(y).contains(6)) // July
    }

    @Test fun `012 AC28 - Read's three goals, their markers, legend, hand-overs and labels`() {
        val p20 = Goal("a", GoalTarget.Words("20 pages"))
        val p30 = Goal("b", GoalTarget.Words("30 pages"))
        val hour = Goal("c", GoalTarget.Time(60))
        val goals = months(1, 4).associateWith { p20 } + months(5, 7).associateWith { p30 } + months(8, 9).associateWith { hour } +
            mapOf(oct to p30) + months(11, 12).associateWith { hour }
        val y = year("Read", goals)
        assertEquals(hour, y.goalNow)
        assertEquals(nov, y.goalSince) // "1 h since Nov"
        assertEquals(listOf(0, 1, 2), y.lines.map { YearGeometry.style(it) }) // emerald circle, blue square, plum diamond
        assertEquals(listOf("20 pages", "30 pages", "1 h"), y.lines.map { it.goal?.written })
        val legend = y.lines.map { line -> line.runs.map { it.start.monthValue to it.endInclusive.monthValue } }
        assertEquals(listOf(listOf(1 to 4), listOf(5 to 7, 10 to 10), listOf(8 to 9, 11 to 12)), legend)
        val values = y.months.map { it.percentage }
        val dashed = YearGeometry.segments(values, YearGeometry.lineIndexes(y)).filter { it.dashed }.map { it.from to it.to }
        assertEquals(listOf(3 to 4, 6 to 7, 8 to 9, 9 to 10), dashed) // Apr–May, Jul–Aug, Sep–Oct, Oct–Nov
        // Labels where a goal first appears: May and August; not October or November, where goals come back.
        assertEquals(listOf(4, 7), YearGeometry.labelled(y).map { it.second })
    }

    @Test fun `012 AC28a - no since when only untracked months break the run, since Aug after a month with no goal`() {
        val walk = Goal("w", GoalTarget.Time(30))
        val w = year("Walk", months(1, 6).associateWith { walk } + months(8, 12).associateWith { walk })
        assertEquals(walk, w.goalNow)
        assertNull(w.goalSince)
        val mosque = Goal("m", GoalTarget.Words("in the mosque"))
        val f = year("Fajr", months(1, 6).associateWith { null } + months(8, 12).associateWith { mosque })
        assertEquals(YearMonth.of(2026, 8), f.goalSince)
    }

    @Test fun `012 AC29 - 4 rubʿ labels November and nothing labels March`() {
        val y = year("Quran", months(3, 10).associateWith { two } + months(11, 12).associateWith { four })
        val labels = YearGeometry.labelled(y)
        assertEquals(listOf(10), labels.map { it.second })
        assertEquals("4 rubʿ", labels.single().first.goal!!.written)
        assertEquals(1, YearGeometry.style(labels.single().first)) // blue
    }

    @Test fun `012 R41a - a label too close to the one before is left out`() {
        assertEquals(listOf(true, false, true), YearGeometry.keepLabels(listOf(10f, 40f, 200f), listOf(50f, 50f, 50f), gap = 6f))
        // Right to left, labels go leftwards.
        assertEquals(listOf(true, true), YearGeometry.keepLabels(listOf(200f, 100f), listOf(50f, 50f), gap = 6f))
    }

    @Test fun `012 AC30 - a habit never with a goal has one line, no goal line, no legend`() {
        val y = year("Drink water", months(1, 12).associateWith { null })
        assertEquals(1, y.lines.size)
        assertNull(y.goalNow)
        assertNull(y.goalSince)
        assertTrue(YearGeometry.labelled(y).isEmpty())
    }

    @Test fun `012 R41 - five goals reuse goal 1's colour and marker`() {
        val g = (1..5).map { Goal("g$it", GoalTarget.Words("goal $it")) }
        val y = year("Many", months(1, 5).mapIndexed { i, m -> m to g[i] }.toMap())
        assertEquals(listOf(0, 1, 2, 3, 0), y.lines.map { YearGeometry.style(it) })
    }

    @Test fun `012 R43 - the readout names the month and its goal, without the days`() {
        val xml = java.io.File("src/main/res/values/strings.xml").readText()
        fun string(name: String) = Regex("<string name=\"$name\">([^<]*)</string>").find(xml)?.groupValues?.get(1)
        assertEquals("%1\$s · %2\$s", string("readout_goal"))
        assertEquals("%1\$s so far · %2\$s", string("readout_goal_now"))
        assertEquals("%1\$s so far", string("insights_month_now"))
        val chart = java.io.File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText()
        val readout = chart.substringAfter("private fun YearReadout").substringBefore("private fun MonthsForTalkBack")
        assertFalse(readout.contains("point.done") || readout.contains("point.finished"))
    }

    @Test fun `012 AC31 - a habit's page on This month names December's goal, its pill doesn't`() {
        val data = TrackerData(habits = listOf(Habit("q", "Quran", listOf(four))), links = mapOf(dec to listOf("q")), monthGoals = mapOf(dec to mapOf("q" to "g4")))
        val page = InsightsViewModel.habitChart(data, "q", dec15) as HabitChartUiState.Ready
        assertEquals("4 rubʿ", page.card!!.goal!!.written)
        assertEquals("Quran", page.habit.name)
    }
}
