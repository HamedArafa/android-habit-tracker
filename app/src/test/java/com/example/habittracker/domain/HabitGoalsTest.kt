package com.example.habittracker.domain

import com.example.habittracker.data.HabitJsonCodec
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 012: goals, a goal per month, and joining two habits. The rules and the format; screens are tested in ui/. */
class HabitGoalsTest {
    private val today = LocalDate.of(2026, 12, 15)
    private val sep = YearMonth.of(2026, 9)
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)

    private fun ok(outcome: Outcome) = (outcome as Outcome.Ok).data
    private fun err(outcome: Outcome) = (outcome as Outcome.Failed).error
    private fun roundTrip(data: TrackerData) = HabitJsonCodec.decode(HabitJsonCodec.encode(data), dec)

    private val two = Goal("g2", GoalTarget.Words("2 rubʿ"))
    private val four = Goal("g4", GoalTarget.Words("4 rubʿ"))

    /** Quran tracked in November and December with "2 rubʿ" (AC5). */
    private val quranTwo = TrackerData(
        habits = listOf(Habit("q", "Quran", listOf(two))),
        links = mapOf(nov to listOf("q"), dec to listOf("q")),
        monthGoals = mapOf(nov to mapOf("q" to "g2"), dec to mapOf("q" to "g2")),
    )

    // ---- writing a goal (R2) ------------------------------------------------------------------------------

    @Test fun `012 AC1 - durations are written by the table and words trimmed`() {
        assertEquals("1 h 30 min", GoalTarget.Time(90).written)
        assertEquals("1 h", GoalTarget.Time(60).written)
        assertEquals("15 min", GoalTarget.Time(15).written)
        assertEquals("2 h", GoalTarget.Time(120).written)
        assertEquals("2 pages", GoalTarget.Words("  2 pages ").written)
        val data = ok(HabitRules.setGoal(quranTwo, today, dec, "q", GoalChoice.New("n", GoalTarget.Words("  2 pages "))))
        assertEquals("2 pages", (data.goalOf(dec, "q")!!.target as GoalTarget.Words).text)
    }

    @Test fun `012 AC2 - an empty or 31-character value and a time of 0 or over 24 h can't be saved`() {
        fun set(target: GoalTarget) = HabitRules.setGoal(quranTwo, today, dec, "q", GoalChoice.New("n", target))
        assertEquals(HabitError.GoalEmpty, err(set(GoalTarget.Words("   "))))
        assertEquals(HabitError.GoalTooLong, err(set(GoalTarget.Words("a".repeat(31)))))
        assertEquals(HabitError.GoalTime, err(set(GoalTarget.Time(0))))
        assertEquals(HabitError.GoalTime, err(set(GoalTarget.Time(24 * 60 + 1))))
        ok(set(GoalTarget.Words("a".repeat(30))))
        ok(set(GoalTarget.Time(24 * 60)))
        ok(set(GoalTarget.Time(1)))
        // A goal is one or the other: the format refuses both.
        val both = """{"version":4,"habits":[{"id":"q","name":"Q","goals":[{"id":"g","words":"x","minutes":5}]}],
            "links":{},"completions":{}}"""
        assertTrue(runCatching { HabitJsonCodec.decode(both, dec) }.isFailure)
    }

    @Test fun `012 AC3 - a habit can't have two goals written the same way, two habits can`() {
        assertEquals(
            HabitError.DuplicateGoal,
            err(HabitRules.setGoal(quranTwo, today, dec, "q", GoalChoice.New("n", GoalTarget.Words("2 RUBʿ")))),
        )
        val data = TrackerData(
            habits = listOf(Habit("r", "Reading", listOf(Goal("h", GoalTarget.Time(60)))), Habit("p", "Project")),
            links = mapOf(dec to listOf("r", "p")),
            monthGoals = mapOf(dec to mapOf("r" to "h")),
        )
        val after = ok(HabitRules.setGoal(data, today, dec, "p", GoalChoice.New("p1", GoalTarget.Time(60))))
        assertEquals("1 h", after.goalOf(dec, "p")!!.written)
        // Words written like a time are the same writing too.
        assertEquals(
            HabitError.DuplicateGoal,
            err(HabitRules.setGoal(after, today, dec, "p", GoalChoice.New("p2", GoalTarget.Words("1 h")))),
        )
    }

    @Test fun `012 AC4 - correcting a goal changes every month that uses it`() {
        val data = quranTwo.copy(habits = listOf(Habit("q", "Quran", listOf(Goal("g2", GoalTarget.Words("2 rub"))))))
        val after = ok(HabitRules.editGoal(data, "q", "g2", GoalTarget.Words("2 rubʿ")))
        assertEquals("2 rubʿ", after.goalOf(nov, "q")!!.written)
        assertEquals("2 rubʿ", after.goalOf(dec, "q")!!.written)
    }

    @Test fun `012 AC5 - changing December's goal leaves November's, and Quran stays one habit`() {
        val after = ok(HabitRules.setGoal(quranTwo, today, dec, "q", GoalChoice.New("g4", GoalTarget.Words("4 rubʿ"))))
        assertEquals("4 rubʿ", after.goalOf(dec, "q")!!.written)
        assertEquals("2 rubʿ", after.goalOf(nov, "q")!!.written)
        assertEquals(1, after.habits.size)
        assertEquals(listOf("q"), after.linkedIds(dec))
        assertEquals(roundTrip(after), after)
    }

    @Test fun `012 AC6 - January keeps December's goal`() {
        val after = ok(HabitRules.setGoal(quranTwo, today, dec, "q", GoalChoice.New("g4", GoalTarget.Words("4 rubʿ"))))
        assertEquals("4 rubʿ", after.goalOf(jan, "q")!!.written)
        assertEquals("4 rubʿ", after.goalOf(YearMonth.of(2027, 3), "q")!!.written)
    }

    @Test fun `012 R7 - changing a past month's goal needs it unlocked and doesn't leak into the next`() {
        val data = quranTwo.copy(
            habits = listOf(Habit("q", "Quran", listOf(two, four))),
            links = mapOf(oct to listOf("q")),
            monthGoals = mapOf(oct to mapOf("q" to "g2")),
        )
        assertEquals(HabitError.NotEditable, err(HabitRules.setGoal(data, today, nov, "q", GoalChoice.Existing("g4"))))
        val after = ok(HabitRules.setGoal(data, today, nov, "q", GoalChoice.Existing("g4"), editing = nov))
        assertEquals("2 rubʿ", after.goalOf(oct, "q")!!.written)
        assertEquals("4 rubʿ", after.goalOf(nov, "q")!!.written)
        assertEquals("2 rubʿ", after.goalOf(dec, "q")!!.written)
    }

    @Test fun `012 AC8 - changing the goal mid-month keeps every tick`() {
        val ticked = quranTwo.copy(completions = (1..10).map { Completion(dec.atDay(it), "q") }.toSet())
        val after = ok(HabitRules.setGoal(ticked, today, dec, "q", GoalChoice.New("g4", GoalTarget.Words("4 rubʿ"))))
        assertEquals(10, after.checkmarks("q", dec))
        assertEquals("4 rubʿ", after.goalOf(dec, "q")!!.written)
    }

    @Test fun `012 R7 - No goal clears this month's goal only, and the goal stays the habit's`() {
        val after = ok(HabitRules.setGoal(quranTwo, today, dec, "q", GoalChoice.None))
        assertNull(after.goalOf(dec, "q"))
        assertEquals("2 rubʿ", after.goalOf(nov, "q")!!.written)
        assertEquals(listOf(two), after.habit("q")!!.goals)
    }

    @Test fun `012 R7 - only a tracked habit has a goal`() {
        val data = quranTwo.copy(habits = quranTwo.habits + Habit("w", "Walk"))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setGoal(data, today, dec, "w", GoalChoice.None)))
    }

    @Test fun `012 AC9 - a habit created with a goal is tracked with it, without one it has none`() {
        val start = TrackerData(links = mapOf(dec to emptyList()))
        val withGoal = ok(HabitRules.createHabit(start, today, dec, "r", "Reading", goal = Goal("h", GoalTarget.Time(60))))
        assertEquals("1 h", withGoal.goalOf(dec, "r")!!.written)
        val without = ok(HabitRules.createHabit(start, today, dec, "r", "Reading"))
        assertNull(without.goalOf(dec, "r"))
        assertEquals(emptyList<Goal>(), without.habit("r")!!.goals)
        assertEquals(
            HabitError.GoalEmpty,
            err(HabitRules.createHabit(start, today, dec, "r", "Reading", goal = Goal("h", GoalTarget.Words(" ")))),
        )
    }

    @Test fun `012 R9 - tracking a habit again brings its last goal`() {
        val data = quranTwo.copy(links = mapOf(oct to listOf("q"), nov to emptyList()), monthGoals = mapOf(oct to mapOf("q" to "g2")))
        val after = ok(HabitRules.link(data, today, dec, "q"))
        assertEquals("2 rubʿ", after.goalOf(dec, "q")!!.written)
        assertNull(after.goalOf(nov, "q"))
    }

    @Test fun `012 - unlinking drops the month's goal and Undo brings it back`() {
        val unlinked = ok(HabitRules.unlink(quranTwo, today, dec, "q"))
        assertNull(unlinked.goalOf(dec, "q"))
        assertEquals("2 rubʿ", unlinked.goalOf(nov, "q")!!.written)
        val back = ok(HabitRules.undoUnlink(unlinked, today, dec, "q", 0, goalId = "g2"))
        assertEquals("2 rubʿ", back.goalOf(dec, "q")!!.written)
    }

    @Test fun `012 AC10 - a goal no month uses can be removed, one in use can't`() {
        val three = Goal("g3", GoalTarget.Words("3 rubʿ"))
        val data = TrackerData(
            habits = listOf(Habit("q", "Quran", listOf(two, three))),
            links = mapOf(oct to listOf("q"), nov to emptyList()),
            monthGoals = mapOf(oct to mapOf("q" to "g2")),
        )
        assertEquals(HabitError.GoalInUse, err(HabitRules.removeGoal(data, "q", "g2")))
        val after = ok(HabitRules.removeGoal(data, "q", "g3"))
        assertEquals(listOf(two), after.habit("q")!!.goals)
        val back = ok(HabitRules.undoRemoveGoal(after, RemovedGoal("q", three, 1)))
        assertEquals(listOf(two, three), back.habit("q")!!.goals)
        assertEquals(listOf(oct), data.monthsUsing("q", "g2", dec))
    }

    @Test fun `012 - deleting a never-ticked habit with a goal, and Undo, keep the goal`() {
        val deleted = HabitRules.locate(quranTwo, "q")!!
        val gone = ok(HabitRules.deleteHabit(quranTwo, "q"))
        assertEquals(emptyMap<YearMonth, Map<String, String>>(), gone.monthGoals)
        assertEquals(quranTwo, ok(HabitRules.undoDelete(gone, deleted)))
    }

    // ---- joining two habits (R11 to R13) ------------------------------------------------------------------

    /** R11's worked example: Project in Sep and Oct, 40 checkmarks; Project 1 hour in Nov and Dec, 30. */
    private val projects: TrackerData = run {
        val ticks = (1..20).flatMap { listOf(Completion(sep.atDay(it), "p"), Completion(oct.atDay(it), "p")) } +
            (1..15).flatMap { listOf(Completion(nov.atDay(it), "p1"), Completion(dec.atDay(it), "p1")) }
        TrackerData(
            habits = listOf(Habit("w", "Walk"), Habit("p", "Project"), Habit("p1", "Project 1 hour")),
            links = mapOf(sep to listOf("w", "p"), nov to listOf("w", "p1")),
            completions = ticks.toSet(),
        )
    }

    private val joinProjects = MergePlan("p1", "p", GoalChoice.New("h1", GoalTarget.Time(60)))

    @Test fun `012 AC11 - joining Project 1 hour into Project as 1 h keeps all 70 checkmarks`() {
        val after = ok(HabitRules.merge(projects, today, joinProjects))
        assertEquals(listOf(null, null, "1 h", "1 h"), listOf(sep, oct, nov, dec).map { after.goalOf(it, "p")?.written })
        assertTrue(listOf(sep, oct, nov, dec).all { after.isLinked(it, "p") })
        assertEquals(70, after.completions.count { it.habitId == "p" })
        assertEquals(projects.completions.map { it.date }.toSet(), after.completions.map { it.date }.toSet())
        assertNull(after.habit("p1"))
        assertNull(HabitRules.nameProblem(after.habits, "Project 1 hour"))
        ok(HabitRules.createHabit(after, today, dec, "new", "Project 1 hour"))
        assertEquals("1 h", after.goalOf(jan, "p")?.written)
        assertEquals(after, roundTrip(after))
    }

    @Test fun `012 AC12 - Undo of a join puts both habits back as they were`() {
        val after = ok(HabitRules.merge(projects, today, joinProjects))
        val merged = Merged(projects, after, projects.habit("p1")!!, projects.habit("p")!!)
        assertEquals(projects, ok(HabitRules.undoMerge(after, merged)))
    }

    @Test fun `012 AC13 - a month with both keeps every ticked day and the chosen goal`() {
        val data = TrackerData(
            habits = listOf(Habit("f", "Fajr"), Habit("fm", "Fajr in the mosque")),
            links = mapOf(nov to listOf("f", "fm")),
            completions = setOf(
                Completion(nov.atDay(1), "f"), Completion(nov.atDay(2), "f"),
                Completion(nov.atDay(2), "fm"), Completion(nov.atDay(3), "fm"),
            ),
        )
        assertEquals(listOf(nov, dec), HabitRules.sharedMonths(data, today, "fm", "f"))
        val plan = MergePlan("fm", "f", GoalChoice.New("m", GoalTarget.Words("in the mosque")), mapOf(dec to false))
        val after = ok(HabitRules.merge(data, today, plan))
        assertEquals("in the mosque", after.goalOf(nov, "f")!!.written)
        assertNull(after.goalOf(dec, "f")) // December kept Fajr's own goal: none
        assertEquals(setOf(1, 2, 3), after.completions.filter { it.habitId == "f" }.map { it.date.dayOfMonth }.toSet())
    }

    @Test fun `012 AC14 - the joined habit keeps the place of the habit kept`() {
        val data = TrackerData(
            habits = listOf(Habit("w", "Walk"), Habit("p", "Project"), Habit("r", "Read"), Habit("p1", "Project 1 hour")),
            links = mapOf(dec to listOf("w", "p", "r", "p1")),
        )
        val after = ok(HabitRules.merge(data, today, joinProjects))
        assertEquals(listOf("Walk", "Project", "Read"), after.habitsFor(dec).map { it.name })
        assertEquals(listOf("w", "p", "r"), after.habits.map { it.id })
    }

    @Test fun `012 - joining into an archived habit tracks it again where the other was`() {
        val data = TrackerData(
            habits = listOf(Habit("p", "Project"), Habit("p1", "Project 1 hour")),
            links = mapOf(oct to listOf("p1")),
        )
        val after = ok(HabitRules.merge(data, today, MergePlan("p1", "p", GoalChoice.None)))
        assertEquals(listOf("p"), after.linkedIds(dec))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.merge(data, today, MergePlan("p", "p", GoalChoice.None))))
    }

    @Test fun `012 - a join can use one of the kept habit's goals, and keeps a past month's own order`() {
        val data = TrackerData(
            habits = listOf(Habit("p", "Project", listOf(Goal("h", GoalTarget.Time(60)))), Habit("p1", "Project 1H"), Habit("x", "X")),
            links = mapOf(oct to listOf("x", "p1"), nov to listOf("p", "x"), dec to emptyList()),
            monthGoals = mapOf(nov to mapOf("p" to "h")),
        )
        val after = ok(HabitRules.merge(data, today, MergePlan("p1", "p", GoalChoice.Existing("h"))))
        assertEquals(listOf("x", "p"), after.linkedIds(oct))
        assertEquals(listOf("p", "x"), after.linkedIds(nov))
        assertEquals(emptyList<String>(), after.linkedIds(dec))
        assertEquals("1 h", after.goalOf(oct, "p")!!.written)
        assertEquals(1, after.habit("p")!!.goals.size)
    }

    // ---- reading a goal from a name (R36) -----------------------------------------------------------------

    @Test fun `012 AC26 - the goal is read from the joined habit's name`() {
        assertEquals(GoalTarget.Time(60), Goals.fromName("Project 1 hour", "Project"))
        assertEquals(GoalTarget.Words("in the mosque"), Goals.fromName("Fajr in the mosque", "Fajr"))
        assertEquals(GoalTarget.Time(60), Goals.fromName("Project 1H", "project"))
        assertEquals(GoalTarget.Time(90), Goals.fromName("Read 90 min", "Read"))
        assertEquals(GoalTarget.Time(90), Goals.fromName("Read 1h30", "Read"))
        assertEquals(GoalTarget.Time(150), Goals.fromName("Read 2 hours 30 minutes", "Read"))
        assertEquals(GoalTarget.Words("٤ أرباع"), Goals.fromName("قراءة القرآن ٤ أرباع", "قراءة القرآن"))
        assertNull(Goals.fromName("Reading", "Read"))
        assertNull(Goals.fromName("Walk", "Read"))
        assertNull(Goals.fromName("Read ", "Read"))
    }

    // ---- saving (R20) -------------------------------------------------------------------------------------

    @Test fun `012 AC17 - a file saved by v1_5 opens with everything and no goals`() {
        val v3 = """{"version":3,
            "habits":[{"id":"q","name":"Quran"},{"id":"w","name":"Walk"}],
            "links":{"2026-11":["q","w"],"2026-12":["w"]},
            "completions":{"2026-11-02":["q","w"],"2026-12-01":["w"]}}"""
        val data = HabitJsonCodec.decode(v3, dec)
        assertEquals(listOf(Habit("q", "Quran"), Habit("w", "Walk")), data.habits)
        assertEquals(mapOf(nov to listOf("q", "w"), dec to listOf("w")), data.links)
        assertEquals(3, data.completions.size)
        assertTrue(data.habits.all { it.goals.isEmpty() })
        assertEquals(emptyMap<YearMonth, Map<String, String>>(), data.monthGoals)
    }

    @Test fun `012 R20 - goals round-trip, and a file naming an unknown goal is refused`() {
        val data = quranTwo.copy(
            habits = listOf(Habit("q", "قراءة القرآن", listOf(two, Goal("t", GoalTarget.Time(90))))),
            monthGoals = mapOf(nov to mapOf("q" to "t"), dec to mapOf("q" to "g2")),
        )
        assertEquals(data, roundTrip(data))
        val bad = """{"version":4,"habits":[{"id":"q","name":"Q"}],"links":{"2026-12":["q"]},
            "goals":{"2026-12":{"q":"nope"}},"completions":{}}"""
        assertTrue(runCatching { HabitJsonCodec.decode(bad, dec) }.isFailure)
        val unlinked = """{"version":4,"habits":[{"id":"q","name":"Q","goals":[{"id":"g","words":"x"}]}],
            "links":{"2026-12":[]},"goals":{"2026-12":{"q":"g"}},"completions":{}}"""
        assertTrue(runCatching { HabitJsonCodec.decode(unlinked, dec) }.isFailure)
    }
}
