package com.example.habittracker.domain

import com.example.habittracker.data.HabitJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HabitRulesTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val jan = YearMonth.of(2027, 1)
    private val quran = Habit("quran", "Quran")
    private val ddia = Habit("ddia", "DDIA")
    private val read = Habit("read", "Read")
    private val meditate = Habit("med", "Meditate")

    private fun ok(outcome: Outcome) = (outcome as Outcome.Ok).data
    private fun err(outcome: Outcome) = (outcome as Outcome.Failed).error

    private val withHabits = TrackerData(habits = listOf(quran, ddia), links = mapOf(dec to listOf("quran", "ddia")))

    /** Read with a checkmark on each of December 1st–10th. */
    private val readTenTicks = TrackerData(
        habits = listOf(read),
        links = mapOf(dec to listOf("read")),
        completions = (1..10).map { Completion(dec.atDay(it), "read") }.toSet(),
    )

    // ---- inheritance (001 R1–R3, 002 R9) -----------------------------------------------------

    @Test fun `month without links inherits the latest earlier month`() {
        val data = TrackerData(habits = listOf(quran), links = mapOf(nov to listOf("quran")))
        assertEquals(listOf(quran), data.habitsFor(dec))
        assertEquals(listOf(quran), data.habitsFor(YearMonth.of(2027, 3)))
    }

    @Test fun `months before the first links have no habits`() {
        assertEquals(emptyList<Habit>(), withHabits.habitsFor(nov))
    }

    @Test fun `inherits across a year boundary`() {
        assertEquals(listOf(quran, ddia), withHabits.habitsFor(jan))
    }

    @Test fun `inheritance picks the nearest earlier month not an older one`() {
        val data = TrackerData(habits = listOf(quran, ddia), links = mapOf(YearMonth.of(2026, 9) to listOf("quran"), nov to listOf("ddia")))
        assertEquals(listOf(ddia), data.habitsFor(dec))
    }

    @Test fun `002 AC8 - a new month carries over the links with no checkmarks and the old month is unchanged`() {
        val data = TrackerData(
            habits = listOf(Habit("water", "Water"), read),
            links = mapOf(dec to listOf("water", "read")),
            completions = setOf(Completion(today, "water"), Completion(today, "read")),
        )
        assertEquals(listOf("Water", "Read"), data.habitsFor(jan).map { it.name })
        assertEquals(emptySet<String>(), data.completedOn(jan.atDay(1)))
        assertEquals(setOf("water", "read"), data.completedOn(today))
    }

    @Test fun `002 AC9 - a month where every habit was unlinked leaves the next month empty`() {
        val step1 = ok(HabitRules.unlink(withHabits, today, dec, "quran"))
        val step2 = ok(HabitRules.unlink(step1, today, dec, "ddia"))
        assertEquals(emptyList<Habit>(), step2.habitsFor(dec))
        assertEquals(emptyList<Habit>(), step2.habitsFor(jan))
        assertEquals(listOf(quran, ddia), step2.library) // still in the library
    }

    // ---- setCompleted (001 R4–R5) ------------------------------------------------------------

    @Test fun `can check and uncheck today`() {
        val checked = ok(HabitRules.setCompleted(withHabits, today, today, "quran", true))
        assertEquals(setOf("quran"), checked.completedOn(today))
        val unchecked = ok(HabitRules.setCompleted(checked, today, today, "quran", false))
        assertEquals(emptySet<String>(), unchecked.completedOn(today))
    }

    @Test fun `checking is idempotent`() {
        val once = ok(HabitRules.setCompleted(withHabits, today, today, "quran", true))
        assertEquals(once, ok(HabitRules.setCompleted(once, today, today, "quran", true)))
        assertEquals(withHabits, ok(HabitRules.setCompleted(withHabits, today, today, "quran", false)))
    }

    @Test fun `past and future days are rejected`() {
        for (date in listOf(today.minusDays(1), today.plusDays(1), LocalDate.of(2026, 11, 30))) {
            assertEquals(HabitError.NotToday, err(HabitRules.setCompleted(withHabits, today, date, "quran", true)))
        }
    }

    @Test fun `a habit not linked this month cannot be ticked`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(withHabits, today, today, "nope", true)))
        val unlinked = ok(HabitRules.unlink(withHabits, today, dec, "quran"))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(unlinked, today, today, "quran", true)))
    }

    @Test fun `ticks of other days and habits are untouched`() {
        val base = withHabits.copy(completions = setOf(Completion(today.minusDays(1), "quran"), Completion(today, "ddia")))
        val after = ok(HabitRules.setCompleted(base, today, today, "quran", true))
        assertEquals(base.completions + Completion(today, "quran"), after.completions)
    }

    // ---- creating (002 R2, R6, R12) ----------------------------------------------------------

    @Test fun `002 AC1 - creating with track on adds to the library and links to this month`() {
        val after = ok(HabitRules.createHabit(TrackerData(), today, "r", "Read", link = true))
        assertEquals(listOf(Habit("r", "Read")), after.library)
        assertEquals(listOf("Read"), after.habitsFor(dec).map { it.name })
    }

    @Test fun `002 AC2 - creating with track off adds to the library only`() {
        val after = ok(HabitRules.createHabit(TrackerData(), today, "r", "Read", link = false))
        assertEquals(listOf(Habit("r", "Read")), after.library)
        assertEquals(emptyList<Habit>(), after.habitsFor(dec))
    }

    @Test fun `creating appends to an inherited month and leaves the earlier month alone`() {
        val data = TrackerData(habits = listOf(quran), links = mapOf(nov to listOf("quran")))
        val after = ok(HabitRules.createHabit(data, today, "new", "Run", link = true))
        assertEquals(listOf("quran", "new"), after.links[dec])
        assertEquals(listOf("quran"), after.links[nov])
    }

    @Test fun `creating trims the name`() {
        assertEquals("Run", ok(HabitRules.createHabit(TrackerData(), today, "n", "  Run \n", link = true)).library.single().name)
    }

    @Test fun `002 AC3 - blank names are rejected`() {
        for (name in listOf("", "   ", "\t\n")) {
            assertEquals(HabitError.BlankName, err(HabitRules.createHabit(withHabits, today, "n", name, link = true)))
        }
    }

    @Test fun `002 AC3 - over 40 characters is rejected but 40 is fine`() {
        assertEquals(HabitError.NameTooLong, err(HabitRules.createHabit(withHabits, today, "n", "x".repeat(41), link = true)))
        assertTrue(HabitRules.createHabit(withHabits, today, "n", "x".repeat(40), link = true) is Outcome.Ok)
    }

    @Test fun `002 AC3 - duplicates are rejected across the whole library in any case after trimming`() {
        // DDIA is unlinked: still in the library, so still a duplicate.
        val data = ok(HabitRules.unlink(withHabits, today, dec, "ddia"))
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(data, today, "n", " quran ", link = true)))
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(data, today, "n", "ddia", link = false)))
        assertEquals(ddia, HabitRules.nameProblem(data, "  DdIa ", ignoreId = null)?.existing)
    }

    @Test fun `arabic names work`() {
        val after = ok(HabitRules.createHabit(TrackerData(), today, "n", "حزب القران", link = true))
        assertEquals("حزب القران", after.habitsFor(dec).single().name)
    }

    // ---- quick start chips (002 R13, AC4) ----------------------------------------------------

    @Test fun `quick start creates and links a new habit`() {
        val after = ok(HabitRules.quickStart(TrackerData(), today, "w", "Drink water"))
        assertEquals(listOf(Habit("w", "Drink water")), after.habitsFor(dec))
    }

    @Test fun `002 AC4 - an existing habit is linked instead of creating a duplicate`() {
        val data = TrackerData(habits = listOf(meditate))
        // The sheet's offered action links the existing habit...
        assertEquals(meditate, HabitRules.nameProblem(data, "meditate ", ignoreId = null)?.existing)
        val linked = ok(HabitRules.link(data, today, dec, "med"))
        assertEquals(listOf(meditate), linked.habitsFor(dec))
        assertEquals(listOf(meditate), linked.library)
        // ...and so does a starter chip with the same name.
        val chip = ok(HabitRules.quickStart(data, today, "new-id", "MEDITATE"))
        assertEquals(listOf(meditate), chip.library)
        assertEquals(listOf(meditate), chip.habitsFor(dec))
    }

    // ---- linking and unlinking (002 R4, R5, R7, R11) -----------------------------------------

    @Test fun `002 AC5 - unlinking and linking again in the same month brings the checkmarks back`() {
        val unlinked = ok(HabitRules.unlink(readTenTicks, today, dec, "read"))
        assertEquals(emptyList<Habit>(), unlinked.habitsFor(dec))
        assertEquals(10, unlinked.checkmarks("read", dec)) // kept, just hidden
        val relinked = ok(HabitRules.link(unlinked, today, dec, "read"))
        assertEquals(listOf(read), relinked.habitsFor(dec))
        assertEquals(readTenTicks.completions, relinked.completions)
    }

    @Test fun `002 AC7 - a habit linked on the 13th starts with unchecked earlier days and only today editable`() {
        val walk = Habit("walk", "Walk")
        val data = TrackerData(habits = listOf(walk))
        val linked = ok(HabitRules.link(data, today, dec, "walk"))
        assertEquals(0, linked.checkmarks("walk", dec))
        assertEquals(HabitError.NotToday, err(HabitRules.setCompleted(linked, today, dec.atDay(12), "walk", true)))
        assertEquals(setOf("walk"), ok(HabitRules.setCompleted(linked, today, today, "walk", true)).completedOn(today))
    }

    @Test fun `002 AC11 - linking or unlinking a past or future month is rejected by the rules`() {
        for (month in listOf(nov, jan)) {
            assertEquals(HabitError.NotCurrentMonth, err(HabitRules.link(withHabits, today, month, "quran")))
            assertEquals(HabitError.NotCurrentMonth, err(HabitRules.unlink(withHabits, today, month, "quran")))
        }
    }

    @Test fun `unlinking edits only the current month even when it was inherited`() {
        val data = TrackerData(habits = listOf(quran, ddia), links = mapOf(nov to listOf("quran", "ddia")))
        val after = ok(HabitRules.unlink(data, today, dec, "quran"))
        assertEquals(listOf(ddia), after.habitsFor(dec))
        assertEquals(listOf(quran, ddia), after.habitsFor(nov))
    }

    @Test fun `linking twice or unlinking an unlinked habit changes nothing`() {
        assertEquals(withHabits, ok(HabitRules.link(withHabits, today, dec, "quran")))
        val unlinked = ok(HabitRules.unlink(withHabits, today, dec, "quran"))
        assertEquals(unlinked, ok(HabitRules.unlink(unlinked, today, dec, "quran")))
    }

    @Test fun `002 AC6 - undo links the habit back into its old column`() {
        val three = withHabits.copy(habits = withHabits.habits + read, links = mapOf(dec to listOf("quran", "read", "ddia")))
        val off = ok(HabitRules.unlink(three, today, dec, "read"))
        assertEquals(listOf("quran", "read", "ddia"), ok(HabitRules.link(off, today, dec, "read", position = 1)).linkedIds(dec))
        assertEquals(listOf("quran", "ddia", "read"), ok(HabitRules.link(off, today, dec, "read")).linkedIds(dec))
    }

    @Test fun `only library habits can be linked`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(withHabits, today, dec, "ghost")))
        val archived = ok(HabitRules.deleteHabit(withHabits, today, "quran"))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(archived, today, dec, "quran")))
    }

    @Test fun `unlinking the last habit leaves an explicitly empty month`() {
        val data = TrackerData(habits = listOf(quran), links = mapOf(nov to listOf("quran")))
        val after = ok(HabitRules.unlink(data, today, dec, "quran"))
        assertEquals(emptyList<String>(), after.links[dec])
        assertEquals(listOf(quran), after.habitsFor(nov))
    }

    // ---- renaming (002 R10) ------------------------------------------------------------------

    @Test fun `002 AC10 - renaming changes the name in past months too and keeps their checkmarks`() {
        val oldTick = Completion(LocalDate.of(2026, 11, 5), "read")
        val data = TrackerData(habits = listOf(read), links = mapOf(nov to listOf("read"), dec to listOf("read")), completions = setOf(oldTick))
        val after = ok(HabitRules.renameHabit(data, "read", "Read 20 pages"))
        assertEquals(listOf("Read 20 pages"), after.habitsFor(nov).map { it.name })
        assertEquals(listOf("Read 20 pages"), after.habitsFor(dec).map { it.name })
        assertEquals(setOf(oldTick), after.completions)
    }

    @Test fun `renaming to its own name in different case is allowed`() {
        assertEquals("QURAN", ok(HabitRules.renameHabit(withHabits, "quran", "QURAN")).habit("quran")?.name)
    }

    @Test fun `renaming onto another habit is rejected`() {
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameHabit(withHabits, "quran", "ddia")))
    }

    @Test fun `renaming unknown archived or to blank is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(withHabits, "x", "A")))
        val archived = ok(HabitRules.deleteHabit(withHabits, today, "quran"))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(archived, "quran", "A")))
        assertEquals(HabitError.BlankName, err(HabitRules.renameHabit(withHabits, "quran", " ")))
    }

    // ---- deleting archives (002 R3) -----------------------------------------------------------

    /** Quran tracked in November and December, ticked on Nov 20 and today; DDIA ticked today. */
    private val beforeDelete = TrackerData(
        habits = listOf(quran, ddia),
        links = mapOf(nov to listOf("quran"), dec to listOf("quran", "ddia")),
        completions = setOf(Completion(LocalDate.of(2026, 11, 20), "quran"), Completion(today, "quran"), Completion(today, "ddia")),
    )

    /** Everything an archived habit must satisfy (002 R3): nothing removed, and out of reach. */
    private fun assertArchived(before: TrackerData, after: TrackerData, id: String) {
        assertEquals("no checkmark is removed", before.completions, after.completions)
        assertEquals(true, after.habit(id)?.archived)
        assertTrue(after.library.none { it.id == id })
        assertTrue(!after.isLinked(dec, id) && !after.isLinked(jan, id))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(after, today, dec, id)))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(after, today, today, id, true)))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(after, today, today, id, false)))
        assertEquals("past months unchanged", before.habitsFor(nov), after.habitsFor(nov).map { it.copy(archived = false) })
        assertEquals(after, HabitJsonCodec.decode(HabitJsonCodec.encode(after)))
    }

    @Test fun `002 AC12 - deleting a linked habit archives it and removes no checkmarks`() {
        val after = ok(HabitRules.deleteHabit(beforeDelete, today, "quran"))
        assertArchived(beforeDelete, after, "quran")
        assertEquals(listOf(ddia), after.library)
        assertEquals(listOf(ddia), after.habitsFor(dec))
        assertEquals(2, after.checkmarks("quran", nov) + after.checkmarks("quran", dec)) // still stored
        assertEquals(listOf("Quran"), after.habitsFor(nov).map { it.name })
        assertEquals(listOf(ddia), after.habitsFor(jan)) // and it doesn't come back next month
    }

    @Test fun `002 AC15 - deleting a switched-off habit keeps its checkmarks this month`() {
        val off = ok(HabitRules.unlink(readTenTicks, today, dec, "read"))
        val after = ok(HabitRules.deleteHabit(off, today, "read"))
        assertArchived(off, after, "read")
        assertEquals(10, after.checkmarks("read", dec))
        assertEquals(off.links, after.links)
    }

    @Test fun `an archived name doesn't block a new habit, which starts empty`() {
        val after = ok(HabitRules.deleteHabit(beforeDelete, today, "quran"))
        val again = ok(HabitRules.createHabit(after, today, "q2", "QURAN", link = true))
        assertEquals(listOf("DDIA", "QURAN"), again.habitsFor(dec).map { it.name })
        assertEquals(0, again.checkmarks("q2", dec))
        assertEquals(1, again.checkmarks("quran", dec)) // the archived one's checkmark is still there
    }

    @Test fun `deleting an unlinked habit keeps the month's links as they were`() {
        val data = ok(HabitRules.createHabit(withHabits, today, "x", "Extra", link = false))
        val after = ok(HabitRules.deleteHabit(data, today, "x"))
        assertEquals(withHabits.links, after.links)
        assertEquals(withHabits.library, after.library)
    }

    @Test fun `deleting unknown or twice is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.deleteHabit(withHabits, today, "x")))
        val once = ok(HabitRules.deleteHabit(withHabits, today, "quran"))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.deleteHabit(once, today, "quran")))
    }

    // ---- row subtitles helpers ---------------------------------------------------------------

    @Test fun `last tracked month looks through inherited months`() {
        val data = TrackerData(habits = listOf(quran, ddia), links = mapOf(YearMonth.of(2026, 9) to listOf("quran"), nov to listOf("ddia")))
        assertEquals(YearMonth.of(2026, 10), data.lastTrackedBefore(dec, "quran")) // October inherited September
        assertEquals(nov, data.lastTrackedBefore(dec, "ddia"))
        assertNull(data.lastTrackedBefore(dec, "ghost"))
        assertNull(TrackerData().lastTrackedBefore(dec, "quran"))
    }
}
