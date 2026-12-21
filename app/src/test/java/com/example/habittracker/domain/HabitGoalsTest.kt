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
