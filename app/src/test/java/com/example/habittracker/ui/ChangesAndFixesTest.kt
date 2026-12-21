package com.example.habittracker.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.unit.dp
import com.example.habittracker.data.HabitJsonCodec
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.Ranking
import com.example.habittracker.domain.Renamed
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.domain.Year
import com.example.habittracker.widget.TodayWidgetContent
import com.example.habittracker.widget.TodayWidgetModel
import java.io.File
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

/** 014: no join, Rename in one month, the drag fix, the goal editor, "6 months", and the year chart's hairline. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChangesAndFixesTest {
    private val dec15 = LocalDate.of(2026, 12, 15)
    private fun month(m: Int) = YearMonth.of(2026, m)
    private val mar = month(3)
    private val aug = month(8)
    private val sep = month(9)
    private val oct = month(10)
    private val nov = month(11)
    private val dec = month(12)
    private val english = Ranking.names(Locale.ENGLISH)

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun ok(outcome: Outcome) = (outcome as Outcome.Ok).data
    private fun err(outcome: Outcome) = (outcome as Outcome.Failed).error
    private fun ticks(id: String, month: YearMonth, count: Int) = (1..count).map { Completion(month.atDay(it), id) }

    private val strings = File("src/main/res/values/strings.xml").readText()
    private fun string(name: String): String =
        checkNotNull(Regex("""<string name="$name">(.*?)</string>""").find(strings)) { "no string $name" }.groupValues[1]

    private val hour = Goal("g1", GoalTarget.Time(60))

    /**
     * AC4's start: "Project 1H" in September (with "1 h"), November and December, Walk in every month; no "Project".
     * Ticked 10 days in September, 5 in November, 3 in December.
     */
    private val projects = TrackerData(
        habits = listOf(Habit("w", "Walk"), Habit("p1", "Project 1H", listOf(hour))),
        links = mapOf(sep to listOf("w", "p1"), oct to listOf("w"), nov to listOf("w", "p1")),
        monthGoals = mapOf(sep to mapOf("p1" to "g1")),
        completions = (ticks("p1", sep, 10) + ticks("p1", nov, 5) + ticks("p1", dec, 3) + ticks("w", sep, 2)).toSet(),
    )

    private class Opened(val vm: MonthHabitsViewModel, val store: MemoryStore, val shown: MutableStateFlow<YearMonth?>, val unlocked: MutableStateFlow<Boolean>)

    private fun TestScope.opened(data: TrackerData, shownMonth: YearMonth? = null): Opened {
        val store = MemoryStore(data)
        val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
        val shown = MutableStateFlow(shownMonth)
        val unlocked = MutableStateFlow(shownMonth != null)
        val vm = MonthHabitsViewModel(HabitRepository(store, backgroundScope), shown, unlocked, MutableClock(dec15), { ids.next() }, clockPollMillis = 1_000)
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        return Opened(vm, store, shown, unlocked)
    }

    private fun Opened.ready() = vm.uiState.value as MonthHabitsUiState.Ready
    private fun TrackerData.names(month: YearMonth) = habitsFor(month).map { it.name }
    private fun TrackerData.idOf(name: String) = habits.single { it.name == name }.id

    // ---- no join (R1) ---------------------------------------------------------------------------------------

    @Test fun `014 AC1 - a tracked habit's menu has no Make it a goal of`() = runTest {
        val o = opened(projects)
        assertEquals(listOf(RowAction.Goal, RowAction.Rename, RowAction.Move), o.ready().actions("p1"))
        assertFalse(strings.contains("Make it a goal"))
        assertFalse(File("src/main/java/com/example/habittracker/ui/MergeScreen.kt").exists())
        assertFalse(File("src/main/res/drawable/ic_merge.xml").exists())
    }

    @Test fun `014 AC2 - renaming to a name the month has is refused, with no join`() {
        val data = TrackerData(habits = listOf(Habit("p", "Project"), Habit("p1", "Project 1H")), links = mapOf(dec to listOf("p", "p1")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameInMonth(data, dec15, dec, "p1", "project", "n", "g")))
        // The sheet checks the month's habits: it names the one taken, and says it as R21 does; Save is off.
        val taken = HabitRules.nameProblem(data.habitsFor(dec), "project", renaming = data.habit("p1"))?.existing
        assertEquals("p", taken?.id)
        assertEquals("“Project” is already in December.", string("error_in_month").format(taken!!.name, "December"))
        assertFalse(strings.contains("rename_join"))
    }

    @Test fun `014 AC3 - a file with habits joined by 012 opens with every checkmark and goal`() {
        // As 012's join wrote it: Project with "1 h" from November, its 20 + 15 checkmarks.
        val sepTicks = (1..20).joinToString(",") { "\"2026-09-%02d\":[\"p\"]".format(it) }
        val novTicks = (1..15).joinToString(",") { "\"2026-11-%02d\":[\"p\"]".format(it) }
        val v4 = """{"version":4,
            "habits":[{"id":"w","name":"Walk"},{"id":"p","name":"Project","goals":[{"id":"h1","minutes":60}]}],
            "links":{"2026-09":["w","p"],"2026-11":["w","p"]},
            "goals":{"2026-11":{"p":"h1"}},
            "completions":{$sepTicks,$novTicks}}"""
        val data = HabitJsonCodec.decode(v4, dec)
        assertEquals(35, data.completions.count { it.habitId == "p" })
        assertEquals(listOf(null, null, "1 h", "1 h"), listOf(sep, oct, nov, dec).map { data.goalOf(it, "p")?.written })
        assertEquals(listOf(Goal("h1", GoalTarget.Time(60))), data.habit("p")!!.goals)
        // And it renames month by month like any other (edge cases).
        val renamed = ok(HabitRules.renameInMonth(data, dec15, dec, "p", "Project 1 hour", "n", "g"))
        assertEquals(listOf("Walk", "Project 1 hour"), renamed.names(dec))
        assertEquals(listOf("Walk", "Project"), renamed.names(nov))
    }

    // ---- Rename in one month (R2 to R7) ---------------------------------------------------------------------

    /** AC4: September's "Project 1H" renamed "Project" on September habits. */
    private fun TestScope.renamedInSeptember(): Triple<Opened, Renamed, String> {
        val o = opened(projects, shownMonth = sep)
        val result = o.vm.renameInMonth("p1", "Project") as RenameResult.Done
        runCurrent()
        return Triple(o, checkNotNull(result.renamed), o.store.data.idOf("Project"))
    }

    @Test fun `014 AC4 - renaming in September changes September only, with its checkmarks and goal, in place`() = runTest {
        val (o, _, project) = renamedInSeptember()
        val data = o.store.data
        assertEquals(listOf("Walk", "Project"), data.names(sep))
        assertEquals(10, data.checkmarks(project, sep))
        assertEquals("1 h", data.goalOf(sep, project)?.written)
        assertEquals(listOf("Walk"), data.names(oct))
        assertEquals(listOf("Walk", "Project 1H"), data.names(nov))
        assertEquals(listOf("Walk", "Project 1H"), data.names(dec))
        assertEquals(5, data.checkmarks("p1", nov))
        assertEquals(3, data.checkmarks("p1", dec))
        assertEquals(0, data.checkmarks("p1", sep))
        assertEquals(listOf("Walk", "Project 1H", "Project"), data.habits.map { it.name }) // Habits lists both
        assertEquals(listOf("Walk", "Project"), o.ready().linked.map { it.habit.name })
    }

    @Test fun `014 AC5 - once November and December are renamed too, Project 1H leaves Habits`() = runTest {
        val (o, _, project) = renamedInSeptember()
        o.shown.value = nov; runCurrent()
        assertTrue(o.vm.renameInMonth("p1", "Project") is RenameResult.Done); runCurrent()
        assertEquals(listOf("Walk", "Project 1H"), o.store.data.names(dec)) // December kept its own
        o.shown.value = null; o.unlocked.value = false; runCurrent()
        assertTrue(o.vm.renameInMonth("p1", "Project") is RenameResult.Done); runCurrent()
        val data = o.store.data
        assertNull(data.habit("p1"))
        assertEquals(18, data.completions.count { it.habitId == project })
        assertTrue(listOf(sep, nov, dec).all { data.isLinked(it, project) })
    }

    @Test fun `014 AC6 - a habit not in the month takes it, keeping its months and its name as written`() {
        val data = projects.copy(
            habits = projects.habits + Habit("p", "Project"),
            links = projects.links + (oct to listOf("w", "p")),
            completions = projects.completions + ticks("p", oct, 7),
        )
        val after = ok(HabitRules.renameInMonth(data, dec15, sep, "p1", "project", "n", "g", editing = sep))
        assertEquals(listOf("Walk", "Project"), after.names(sep))
        assertEquals(listOf("Walk", "Project"), after.names(oct))
        assertEquals(10, after.checkmarks("p", sep))
        assertEquals(7, after.checkmarks("p", oct))
        assertNull(after.habit("n"))
        // Its goal joins Project's goals (edge cases); Project 1H keeps its list.
        assertEquals(listOf("1 h"), after.habit("p")!!.goals.map { it.written })
        assertEquals("1 h", after.goalOf(sep, "p")?.written)
        assertEquals(listOf(hour), after.habit("p1")!!.goals)
    }

    @Test fun `014 AC7 - Undo puts September back as Project 1H, and Project leaves Habits`() = runTest {
        val (o, renamed, project) = renamedInSeptember()
        assertNull(o.vm.undoRename(renamed)); runCurrent()
        val data = o.store.data
        assertEquals(listOf("Walk", "Project 1H"), data.names(sep))
        assertEquals(10, data.checkmarks("p1", sep))
        assertEquals("1 h", data.goalOf(sep, "p1")?.written)
        assertNull(data.habit(project))
        assertEquals(projects, data)
    }

    @Test fun `014 AC8 - a habit left with no month and no checkmarks goes, one with checkmarks stays archived`() {
        val read = TrackerData(
            habits = listOf(Habit("r", "Read")),
            links = mapOf(sep to listOf("r"), oct to emptyList()),
            completions = ticks("r", sep, 4).toSet(),
        )
        val gone = ok(HabitRules.renameInMonth(read, dec15, sep, "r", "Reading", "n", "g", editing = sep))
        assertNull(gone.habit("r"))
        assertEquals(4, gone.checkmarks("n", sep))
        val august = read.copy(links = mapOf(aug to emptyList(), sep to listOf("r"), oct to emptyList()), completions = read.completions + ticks("r", aug, 3))
        val kept = ok(HabitRules.renameInMonth(august, dec15, sep, "r", "Reading", "n", "g", editing = sep))
        assertNotNull(kept.habit("r"))
        assertTrue(kept.isArchived("r"))
        assertEquals(3, kept.checkmarks("r", aug))
    }

    @Test fun `014 AC9 - a Not tracked habit has no Rename, and the sheet says only December changes`() = runTest {
        val data = TrackerData(
            habits = listOf(Habit("d", "Drink water"), Habit("m", "Meditate"), Habit("y", "Yoga")),
            links = mapOf(oct to listOf("m"), dec to listOf("d")),
            completions = ticks("m", oct, 2).toSet(),
        )
        val o = opened(data)
        assertTrue(RowAction.Rename in o.ready().actions("d"))
        assertEquals(listOf(RowAction.Delete), o.ready().actions("y"))
        assertEquals("ticked, not tracked: no ⋯ at all (R19)", emptyList<RowAction>(), o.ready().actions("m"))
        assertEquals("Only December changes. Other months keep “Drink water”.", string("rename_month_hint").format("December", "Drink water"))
        assertEquals("Renamed in December", string("renamed_in").format("December"))
        assertEquals(RenameResult.Refused(HabitError.UnknownHabit), o.vm.renameInMonth("y", "Stretch"))
    }

    @Test fun `014 AC10 - Insights and the widget count September for Project, November and December for Project 1H`() = runTest {
        val (o, _, project) = renamedInSeptember()
        val data = o.store.data
        val year = InsightsViewModel.insights(data, dec15, InsightsView.Year, english).year.associate { it.habit.name to it.year }
        assertEquals(listOf(sep), year.getValue("Project").months.filter { it.tracked }.map { it.month })
        assertEquals(listOf(nov, dec), year.getValue("Project 1H").months.filter { it.tracked }.map { it.month })
        assertEquals(10, year.getValue("Project").lastTracked?.done)
        fun tiles(day: LocalDate) = (TodayWidgetModel.content(RepositoryState.Loaded(data), day) as TodayWidgetContent.Tiles).tiles.map { it.name }
        assertEquals(listOf("Walk", "Project"), tiles(sep.atDay(15)))
        assertEquals(listOf("Walk", "Project 1H"), tiles(dec15))
        assertEquals(project, data.linkedIds(sep).last())
    }

    @Test fun `014 R4 - the habit's own name, in any case, changes nothing, and a locked month can't be renamed`() {
        assertEquals(projects, ok(HabitRules.renameInMonth(projects, dec15, dec, "p1", "PROJECT 1h ", "n", "g")))
        assertEquals(HabitError.NotEditable, err(HabitRules.renameInMonth(projects, dec15, sep, "p1", "Project", "n", "g")))
        assertEquals(HabitError.BlankName, err(HabitRules.renameInMonth(projects, dec15, dec, "p1", "  ", "n", "g")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameInMonth(projects, dec15, oct, "p1", "Project", "n", "g", editing = oct)))
    }

    @Test fun `014 edge - a goal written the same way on the habit taking the month is used, not added`() {
        val data = projects.copy(habits = projects.habits + Habit("p", "Project", listOf(Goal("h", GoalTarget.Time(60)))))
        val after = ok(HabitRules.renameInMonth(data, dec15, sep, "p1", "Project", "n", "g", editing = sep))
        assertEquals(listOf("h"), after.habit("p")!!.goals.map { it.id })
        assertEquals("h", after.monthGoalIds(sep)["p"])
    }

    @Test fun `014 edge - a past month renamed doesn't change the next month that took its habits`() {
        val data = TrackerData(habits = listOf(Habit("r", "Read")), links = mapOf(oct to listOf("r")), completions = ticks("r", oct, 2).toSet())
        val after = ok(HabitRules.renameInMonth(data, dec15, oct, "r", "Reading", "n", "g", editing = oct))
        assertEquals(listOf("Reading"), after.names(oct))
        assertEquals(listOf("Read"), after.names(nov))
        assertEquals(listOf("Read"), after.names(dec))
        assertEquals(after, HabitJsonCodec.decode(HabitJsonCodec.encode(after), dec)) // no change to the file's format
    }

    @Test fun `014 edge - a rename in December starts January with the new name, and renaming back undoes it`() {
        val data = TrackerData(habits = listOf(Habit("r", "Read")), links = mapOf(nov to listOf("r")))
        val after = ok(HabitRules.renameInMonth(data, dec15, dec, "r", "Reading", "n", "g"))
        assertEquals(listOf("Reading"), after.names(YearMonth.of(2027, 1)))
        assertEquals(listOf("Read"), after.names(nov))
        val back = ok(HabitRules.renameInMonth(after, dec15, dec, "n", "Read", "x", "g"))
        assertEquals(listOf("Read"), back.names(dec))
        assertNull("Reading has no month and no checkmarks left", back.habit("n"))
    }

    // ---- dragging (R8) --------------------------------------------------------------------------------------

    @Test fun `014 AC11 - a row held still for 3 s stays lifted, follows the finger, and drops on release`() {
        // 3 s of frames with the finger still, then moved below the third row, then let go.
        val steps = ArrayDeque(List(180) { DragStep(Offset.Zero, up = false) } + List(3) { DragStep(Offset(0f, 64f), up = false) } + DragStep(Offset.Zero, up = true))
        val events = mutableListOf<String>()
        followUntilUp(next = { steps.removeFirstOrNull() }, onDrag = { events += "drag ${it.y}" }, onEnd = { events += "drop" }, onCancel = { events += "cancel" })
        assertEquals(List(3) { "drag 64.0" } + "drop", events)
        // Only a gesture that is cancelled drops it otherwise.
        val cancelled = mutableListOf<String>()
        followUntilUp(next = { null }, onDrag = {}, onEnd = { cancelled += "drop" }, onCancel = { cancelled += "cancel" })
        assertEquals(listOf("cancel"), cancelled)
        // Both the handle and the long press use it, and lifting a row keeps it in place, so the gesture isn't ended
        // by the row being made anew; a new state while held doesn't drop it either.
        val screen = File("src/main/java/com/example/habittracker/ui/MonthHabitsScreen.kt").readText()
        val common = File("src/main/java/com/example/habittracker/ui/Common.kt").readText()
        assertTrue(screen.contains("followUntilUp(") && common.contains("followUntilUp("))
        assertFalse(screen.contains("if (!lifted) return CardItem"))
        assertFalse(screen.contains("remember(state.linked) { mutableStateOf<RowDrag?>(null) }"))
    }

    @Test fun `014 AC11 - a long-pressed row follows the finger, even once its events are consumed`() {
        // Found on the emulator: the long press read the move after consuming the event, which made it zero.
        val change = PointerInputChange(
            id = PointerId(0), uptimeMillis = 3_016, position = Offset(300f, 500f), pressed = true, pressure = 1f,
            previousUptimeMillis = 3_000, previousPosition = Offset(300f, 436f), previousPressed = true,
            isInitiallyConsumed = false,
        )
        change.consume()
        assertEquals(DragStep(Offset(0f, 64f), up = false), dragStep(change))
        val up = PointerInputChange(PointerId(0), 3_032, Offset(300f, 500f), false, 1f, 3_016, Offset(300f, 500f), true, false)
        assertTrue(dragStep(up).up)
    }

    // ---- the goal editor (R9 to R11) ------------------------------------------------------------------------

    @Test fun `014 AC12 - nothing typed is not red and Set goal is off, 1 h saves, 25 h says the range`() {
        val time = GoalDraft(GoalKind.Time)
        assertNull(time.error(null))
        assertFalse(time.canSave(null))
        assertNull(GoalDraft(GoalKind.Time, hours = "0", minutes = "0").error(null))
        assertNull(GoalDraft().error(null)) // an empty value isn't red either
        assertFalse(GoalDraft().canSave(null))
        assertTrue(GoalDraft(GoalKind.Time, hours = "1").canSave(null))
        val tooLong = GoalDraft(GoalKind.Time, hours = "25")
        assertEquals(HabitError.GoalTime, tooLong.error(null))
        assertEquals(TimeField.Hours, tooLong.fieldOutOfRange)
        assertEquals(TimeField.Minutes, GoalDraft(GoalKind.Time, hours = "24", minutes = "30").fieldOutOfRange)
        assertNull(GoalDraft(GoalKind.Time, hours = "24").fieldOutOfRange)
        assertEquals("Between 1 minute and 24 hours", string("goal_error_time"))
        assertEquals("From 1 minute to 24 hours.", string("goal_time_range"))
    }

    @Test fun `014 AC13 - the editor reads Value and Time`() {
        assertEquals("Value", string("goal_words"))
        assertEquals("Time", string("goal_time"))
        assertEquals("Write a value", string("goal_error_empty"))
        assertEquals("A few words: how much, how or when", string("goal_words_helper"))
    }

    @Test fun `014 AC14 - the whole-month line is short, with a goal and with none`() {
        assertTrue(showsWholeMonthLine(12, "g2", chosenGoalId = "g4", choosingNew = false))
        assertEquals("4 rubʿ counts for all of December, days already ticked too.", string("goal_whole_month").format("December", "4 rubʿ"))
        assertEquals("December will have no goal, days already ticked too.", string("goal_whole_month_none").format("December"))
    }

    // ---- 6 months (R12 to R14, R17, R18) --------------------------------------------------------------------

    private val read = Habit("r", "Read")
    private val meditate = Habit("m", "Meditate")
    private val run = Habit("x", "Run")

    /** Read tracked from July with 10 ticks a month; Meditate in October only; Run last tracked in March. */
    private val spans = TrackerData(
        habits = listOf(read, meditate, run),
        links = mapOf(mar to listOf("x"), month(4) to emptyList(), month(7) to listOf("r"), oct to listOf("r", "m"), nov to listOf("r")),
        completions = (listOf(month(7), aug, sep, oct, nov, dec).flatMap { ticks("r", it, 10) } + ticks("m", oct, 20) + ticks("x", mar, 5)).toSet(),
    )

    private fun TestScope.insights(data: TrackerData): InsightsViewModel {
        val vm = InsightsViewModel(HabitRepository(MemoryStore(data), backgroundScope), MutableClock(dec15), clockPollMillis = 1_000)
        vm.uiState.launchIn(backgroundScope)
        vm.habitState.launchIn(backgroundScope)
        runCurrent()
        return vm
    }

    @Test fun `014 AC15 - 6 months shows July to December, the same figure as 12 months, not a habit of March, and stays chosen`() = runTest {
        val half = InsightsViewModel.insights(spans, dec15, InsightsView.HalfYear, english)
        val year = InsightsViewModel.insights(spans, dec15, InsightsView.Year, english)
        assertEquals(listOf("Read", "Meditate"), half.year.map { it.habit.name })
        assertEquals(listOf("Read", "Meditate", "Run"), year.year.map { it.habit.name })
        val july = (7..12).map { month(it) }
        half.year.forEach { assertEquals(july, it.year.months.map { p -> p.month }) }
        assertEquals(year.year.take(2).map { it.year.figure }, half.year.map { it.year.figure })
        val vm = insights(spans)
        vm.choose(InsightsView.HalfYear); runCurrent()
        vm.open("r"); runCurrent()
        assertEquals(InsightsView.HalfYear, (vm.uiState.value as InsightsUiState.Ready).view)
        assertEquals(InsightsView.HalfYear, vm.view.value)
        assertEquals("Not tracked in the last 6 months", string("insights_half_year_none"))
        assertEquals("6 months", string("insights_view_half_year"))
        assertEquals("Your last 6 months. Each point shows how much of that month you ticked.", string("insights_half_year_intro"))
    }

    @Test fun `014 AC16 - 2 rubʿ until October and 4 rubʿ from November make two lines on 6 months, as on 12`() {
        val two = Goal("g2", GoalTarget.Words("2 rubʿ"))
        val four = Goal("g4", GoalTarget.Words("4 rubʿ"))
        val data = TrackerData(
            habits = listOf(Habit("q", "Quran", listOf(two, four))),
            links = mapOf(month(1) to listOf("q"), nov to listOf("q")),
            monthGoals = mapOf(month(1) to mapOf("q" to "g2"), nov to mapOf("q" to "g4")),
            completions = (1..12).flatMap { ticks("q", month(it), 8) }.toSet(),
        )
        val half = Year.of(data, "q", dec15, count = 6)
        assertEquals(listOf("2 rubʿ", "4 rubʿ"), half.lines.map { it.goal?.written })
        assertEquals(listOf("4 rubʿ"), YearGeometry.labelled(half).map { it.first.goal?.written })
        val full = Year.of(data, "q", dec15)
        assertEquals(full.lines.map { it.goal }, half.lines.map { it.goal })
        assertEquals(full.goalSince, half.goalSince)
        assertEquals(listOf("Jul", "Aug", "Sep", "Oct", "Nov", "Dec"), half.months.map { YearGeometry.label(it.month, 6, Locale.ENGLISH) })
        assertEquals("D", YearGeometry.label(dec, 12, Locale.ENGLISH))
    }

    @Test fun `014 AC17 - the hairline runs from 100 percent to the baseline in moss, over the area and under the line`() {
        val year = File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText()
        val hairline = year.indexOf("reading?.let { i -> drawLine(colors.onSurfaceVariant, Offset(x(i), top), Offset(x(i), bottom), line) }")
        assertTrue(hairline > 0)
        assertTrue("over the area", year.indexOf("}, area)") in 0 until hairline)
        assertTrue("under the lines", hairline < year.indexOf("// Then the emerald line"))
        assertTrue("under the dots", hairline < year.indexOf("// A dot on each past month"))
        val month = File("src/main/java/com/example/habittracker/ui/InsightsChart.kt").readText()
        val monthHairline = month.indexOf("reading?.let { day -> drawLine(colors.onSurfaceVariant, Offset(x(day), 0f), Offset(x(day), h), line) }")
        assertTrue(monthHairline > month.indexOf("drawPath(area, chart.chartArea)"))
        assertTrue(monthHairline < month.indexOf("drawPath(path, chart.chartLine"))
        assertFalse(year.contains("onSurface.copy(alpha = 0.5f)") || month.contains("onSurface.copy(alpha = 0.5f)"))
    }

    @Test fun `014 AC18 - the readout's bottom is at least 8 dp above the largest marker at 100 percent`() {
        val atNormal = 24.dp // 16 sp line + 4 dp above and below, at 100 % font
        val atLarge = 40.dp // at 200 %
        assertEquals(40.dp, YearGeometry.band(atNormal, labels = 0.dp))
        assertEquals(56.dp, YearGeometry.band(atLarge, labels = 0.dp))
        for (pill in listOf(atNormal, atLarge)) {
            val band = YearGeometry.band(pill, labels = 16.dp)
            val clear = band - (ReadoutTop + pill) - LargestMarker
            assertTrue("$clear", clear >= 8.dp)
        }
    }

    @Test fun `014 AC20 - Read's page on 6 months shows July to December on the tall chart`() {
        val page = InsightsViewModel.habitChart(spans.copy(links = spans.links + (dec to listOf("r"))), "r", dec15, InsightsView.HalfYear) as HabitChartUiState.Ready
        assertEquals(InsightsView.entries, page.views)
        assertEquals(InsightsView.HalfYear, page.view)
        assertEquals((7..12).map { month(it) }, page.year!!.year.months.map { it.month })
        assertEquals(160.dp, HabitPageYearPlotHeight)
        val screen = File("src/main/java/com/example/habittracker/ui/InsightsScreen.kt").readText()
        assertTrue(screen.contains("YearCardView(year.habit.name, year.year, HabitPageYearPlotHeight)"))
    }

    @Test fun `014 AC21 - a habit not in December opens on 6 months, with no This month, and Insights keeps This month`() = runTest {
        val vm = insights(spans)
        assertEquals(InsightsView.Month, vm.view.value)
        vm.open("m"); runCurrent()
        val page = vm.habitState.value as HabitChartUiState.Ready
        assertEquals(listOf(InsightsView.HalfYear, InsightsView.Year), page.views)
        assertEquals(InsightsView.HalfYear, page.view)
        assertNotNull(page.year)
        assertEquals(InsightsView.Month, vm.view.value)
        assertEquals(InsightsView.Month, (vm.uiState.value as InsightsUiState.Ready).view)
        // An archived habit, with checkmarks but no month: the same.
        val withArchived = spans.copy(habits = spans.habits + Habit("a", "Archived"), completions = spans.completions + ticks("a", oct, 3))
        val archived = InsightsViewModel.habitChart(withArchived, "a", dec15) as HabitChartUiState.Ready
        assertEquals(listOf(InsightsView.HalfYear, InsightsView.Year), archived.views)
        assertEquals(InsightsView.HalfYear, archived.view)
        // A habit never tracked still has no switch (010 R21).
        val never = InsightsViewModel.habitChart(spans.copy(habits = spans.habits + Habit("n", "New")), "n", dec15) as HabitChartUiState.Ready
        assertFalse(never.showsSwitch)
    }

    @Test fun `014 R25 - the labels wrap, without the check, only when one doesn't fit`() {
        assertTrue(labelsFit(listOf(60f, 50f, 60f), room = 60f))
        assertFalse(labelsFit(listOf(60f, 50f, 61f), room = 60f))
        // The switch reads its rule from the source: wrap only when a label can't fit even alone, the check when it fits
        // beside it. Found on a 360 dp phone at 100 %, where "This month" fit alone but not beside the check.
        val screen = java.io.File("src/main/java/com/example/habittracker/ui/InsightsScreen.kt").readText()
        assertTrue(screen.contains("val wraps = !labelsFit(labels, segment - padding)"))
        assertTrue(screen.contains("val showCheck = labelsFit(labels, segment - padding - check)"))
        assertTrue(screen.contains("if (selected && showCheck)"))
    }

    @Test fun `014 edge - a bar title shrinks until it fits, measured again at each size`() {
        // Like Android 14 at 200 %: big text grows less than small text, so the width isn't linear in the scale.
        val width = { s: Float -> 400f * Math.pow(s.toDouble(), 0.6).toFloat() }
        val scale = titleScale(room = 300f) { width(it) }
        assertTrue(width(scale) <= 300f)
        assertTrue(scale < 300f / 400f) // a single linear step (0.75) would not have been enough
        assertEquals(1f, titleScale(room = 300f) { 200f }, 0f)
        assertEquals(0.5f, titleScale(room = 10f) { 400f }, 0f) // past the floor, it ends in "…"
    }

    @Test fun `014 edge - in January 6 months spans August to January`() {
        val jan = LocalDate.of(2027, 1, 10)
        assertEquals((8..12).map { month(it) } + YearMonth.of(2027, 1), Year.months(jan, 6))
    }
}
