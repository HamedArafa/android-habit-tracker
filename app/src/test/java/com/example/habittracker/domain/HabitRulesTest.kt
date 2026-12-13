package com.example.habittracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HabitRulesTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val quran = Habit("quran", "Quran")
    private val ddia = Habit("ddia", "DDIA")

    private fun ok(outcome: Outcome) = (outcome as Outcome.Ok).data
    private fun err(outcome: Outcome) = (outcome as Outcome.Failed).error

    private val withHabits = TrackerData(plans = mapOf(dec to listOf(quran, ddia)))

    // ---- inheritance -------------------------------------------------------------------------

    @Test fun `month without a plan inherits the latest earlier plan`() {
        val data = TrackerData(plans = mapOf(nov to listOf(quran)))
        assertEquals(listOf(quran), data.habitsFor(dec))
        assertEquals(listOf(quran), data.habitsFor(YearMonth.of(2027, 3)))
    }

    @Test fun `months before the first plan have no habits`() {
        assertEquals(emptyList<Habit>(), withHabits.habitsFor(nov))
    }

    @Test fun `inherits across a year boundary`() {
        val data = TrackerData(plans = mapOf(dec to listOf(quran)))
        assertEquals(listOf(quran), data.habitsFor(YearMonth.of(2027, 1)))
    }

    @Test fun `inheritance picks the nearest earlier plan not an older one`() {
        val data = TrackerData(plans = mapOf(YearMonth.of(2026, 9) to listOf(quran), nov to listOf(ddia)))
        assertEquals(listOf(ddia), data.habitsFor(dec))
    }

    @Test fun `new month starts with unchecked boxes`() {
        val data = withHabits.copy(completions = setOf(Completion(LocalDate.of(2026, 12, 7), "quran")))
        val january = YearMonth.of(2027, 1)
        assertEquals(listOf(quran, ddia), data.habitsFor(january))
        assertEquals(emptySet<String>(), data.completedOn(january.atDay(1)))
    }

    // ---- setCompleted ------------------------------------------------------------------------

    @Test fun `can check and uncheck today`() {
        val checked = ok(HabitRules.setCompleted(withHabits, today, today, "quran", true))
        assertEquals(setOf("quran"), checked.completedOn(today))
        val unchecked = ok(HabitRules.setCompleted(checked, today, today, "quran", false))
        assertEquals(emptySet<String>(), unchecked.completedOn(today))
    }

    @Test fun `checking is idempotent`() {
        val once = ok(HabitRules.setCompleted(withHabits, today, today, "quran", true))
        val twice = ok(HabitRules.setCompleted(once, today, today, "quran", true))
        assertEquals(once, twice)
        assertEquals(withHabits, ok(HabitRules.setCompleted(withHabits, today, today, "quran", false)))
    }

    @Test fun `past and future days are rejected`() {
        for (date in listOf(today.minusDays(1), today.plusDays(1), LocalDate.of(2026, 11, 30))) {
            assertEquals(HabitError.NotToday, err(HabitRules.setCompleted(withHabits, today, date, "quran", true)))
        }
    }

    @Test fun `unknown habit is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(withHabits, today, today, "nope", true)))
    }

    @Test fun `ticks of other days and habits are untouched`() {
        val base = withHabits.copy(completions = setOf(Completion(today.minusDays(1), "quran"), Completion(today, "ddia")))
        val after = ok(HabitRules.setCompleted(base, today, today, "quran", true))
        assertEquals(base.completions + Completion(today, "quran"), after.completions)
    }

    // ---- addHabit ----------------------------------------------------------------------------

    @Test fun `adding materialises this months plan from the inherited one`() {
        val data = TrackerData(plans = mapOf(nov to listOf(quran)))
        val after = ok(HabitRules.addHabit(data, today, "new", "Run"))
        assertEquals(listOf(quran, Habit("new", "Run")), after.plans[dec])
        assertEquals(listOf(quran), after.plans[nov]) // history untouched
    }

    @Test fun `adding trims the name`() {
        assertEquals("Run", ok(HabitRules.addHabit(TrackerData(), today, "n", "  Run \n")).habitsFor(dec).single().name)
    }

    @Test fun `blank names are rejected`() {
        for (name in listOf("", "   ", "\t\n")) {
            assertEquals(HabitError.BlankName, err(HabitRules.addHabit(withHabits, today, "n", name)))
        }
    }

    @Test fun `too long names are rejected but the limit itself is fine`() {
        assertEquals(HabitError.NameTooLong, err(HabitRules.addHabit(withHabits, today, "n", "x".repeat(41))))
        assertTrue(HabitRules.addHabit(withHabits, today, "n", "x".repeat(40)) is Outcome.Ok)
    }

    @Test fun `duplicate names are rejected case-insensitively after trimming`() {
        assertEquals(HabitError.DuplicateName, err(HabitRules.addHabit(withHabits, today, "n", " quran ")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.addHabit(withHabits, today, "n", "ddia")))
    }

    @Test fun `arabic names work`() {
        val after = ok(HabitRules.addHabit(TrackerData(), today, "n", "حزب القران"))
        assertEquals("حزب القران", after.habitsFor(dec).single().name)
    }

    // ---- renameHabit -------------------------------------------------------------------------

    @Test fun `rename keeps the id and therefore the ticks`() {
        val data = withHabits.copy(completions = setOf(Completion(today, "quran")))
        val after = ok(HabitRules.renameHabit(data, today, "quran", "Hizb"))
        assertEquals(listOf(Habit("quran", "Hizb"), ddia), after.habitsFor(dec))
        assertEquals(setOf("quran"), after.completedOn(today))
    }

    @Test fun `renaming does not rewrite a past month`() {
        val data = TrackerData(plans = mapOf(nov to listOf(quran), dec to listOf(quran)))
        val after = ok(HabitRules.renameHabit(data, today, "quran", "Hizb"))
        assertEquals("Quran", after.habitsFor(nov).single().name)
        assertEquals("Hizb", after.habitsFor(dec).single().name)
    }

    @Test fun `renaming an inherited habit materialises the plan and leaves the earlier one alone`() {
        val data = TrackerData(plans = mapOf(nov to listOf(quran)))
        val after = ok(HabitRules.renameHabit(data, today, "quran", "Hizb"))
        assertEquals("Quran", after.habitsFor(nov).single().name)
        assertEquals("Hizb", after.habitsFor(dec).single().name)
    }

    @Test fun `renaming to its own name in different case is allowed`() {
        assertTrue(HabitRules.renameHabit(withHabits, today, "quran", "QURAN") is Outcome.Ok)
    }

    @Test fun `renaming onto another habit is rejected`() {
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameHabit(withHabits, today, "quran", "ddia")))
    }

    @Test fun `renaming unknown or to blank is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(withHabits, today, "x", "A")))
        assertEquals(HabitError.BlankName, err(HabitRules.renameHabit(withHabits, today, "quran", " ")))
    }

    // ---- removeHabit -------------------------------------------------------------------------

    @Test fun `removing deletes this months ticks but keeps earlier months`() {
        val oldTick = Completion(LocalDate.of(2026, 11, 20), "quran")
        val data = TrackerData(
            plans = mapOf(nov to listOf(quran), dec to listOf(quran, ddia)),
            completions = setOf(oldTick, Completion(today, "quran"), Completion(today, "ddia")),
        )
        val after = ok(HabitRules.removeHabit(data, today, "quran"))
        assertEquals(listOf(ddia), after.habitsFor(dec))
        assertEquals(setOf(oldTick, Completion(today, "ddia")), after.completions)
        assertEquals(listOf(quran), after.habitsFor(nov))
    }

    @Test fun `removing the last habit leaves an explicitly empty month not an inherited one`() {
        val data = TrackerData(plans = mapOf(nov to listOf(quran)))
        val after = ok(HabitRules.removeHabit(data, today, "quran"))
        assertEquals(emptyList<Habit>(), after.habitsFor(dec))
        assertEquals(listOf(quran), after.habitsFor(nov))
    }

    @Test fun `removing unknown is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.removeHabit(withHabits, today, "x")))
    }

    @Test fun `a habit removed then re-added is fresh without old ticks`() {
        val data = withHabits.copy(completions = setOf(Completion(today, "quran")))
        val removed = ok(HabitRules.removeHabit(data, today, "quran"))
        val readded = ok(HabitRules.addHabit(removed, today, "quran2", "Quran"))
        assertEquals(emptySet<String>(), readded.completedOn(today))
    }
}
