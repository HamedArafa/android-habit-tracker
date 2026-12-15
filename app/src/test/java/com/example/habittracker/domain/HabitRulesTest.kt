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

    /**
     * Removes [id] from December, then archives it: the only way to archive a habit in use (003 S5). Only
     * a ticked habit can be archived (004 R9), so one without checkmarks gets one in September first.
     */
    private fun archive(data: TrackerData, id: String): TrackerData {
        val used = if (data.isUsed(id)) data else data.copy(completions = data.completions + Completion(sep.atDay(1), id))
        return ok(HabitRules.archiveHabit(ok(HabitRules.unlink(used, today, dec, id)), today, id))
    }

    private fun roundTrip(data: TrackerData) = HabitJsonCodec.decode(HabitJsonCodec.encode(data))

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

    // ---- setCompleted (001 R4–R5, 004 R4, R7) ------------------------------------------------------------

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

    @Test fun `004 AC8 - the last three days can be ticked and unticked and no others`() {
        val dec15 = dec.atDay(15)
        for (day in 13..15) {
            val ticked = ok(HabitRules.setCompleted(withHabits, dec15, dec.atDay(day), "quran", true))
            assertEquals(setOf(Completion(dec.atDay(day), "quran")), ticked.completions)
            assertEquals(withHabits, ok(HabitRules.setCompleted(ticked, dec15, dec.atDay(day), "quran", false)))
        }
        for (date in listOf(dec.atDay(12), dec.atDay(16), nov.atDay(15))) {
            assertEquals(HabitError.NotEditable, err(HabitRules.setCompleted(withHabits, dec15, date, "quran", true)))
        }
    }

    @Test fun `004 AC9 - on the 1st the last days of the month before can be ticked, also across a year`() {
        val data = TrackerData(habits = listOf(quran, ddia), links = mapOf(nov to listOf("quran"), dec to listOf("ddia")))
        for (day in 29..30) {
            assertEquals(setOf("quran"), ok(HabitRules.setCompleted(data, dec.atDay(1), nov.atDay(day), "quran", true)).completedOn(nov.atDay(day)))
        }
        assertEquals(HabitError.NotEditable, err(HabitRules.setCompleted(data, dec.atDay(1), nov.atDay(28), "quran", true)))
        // November doesn't show DDIA, although December does.
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(data, dec.atDay(1), nov.atDay(30), "ddia", true)))
        for (day in 30..31) assertTrue(HabitRules.setCompleted(data, jan.atDay(1), dec.atDay(day), "ddia", true) is Outcome.Ok)
        assertEquals(HabitError.NotEditable, err(HabitRules.setCompleted(data, jan.atDay(1), dec.atDay(29), "ddia", true)))
    }

    @Test fun `004 AC10 - editing opens every day up to today of that month only`() {
        val data = TrackerData(habits = listOf(quran), links = mapOf(YearMonth.of(2026, 10) to listOf("quran")))
        val dec15 = dec.atDay(15)
        fun tick(date: LocalDate, editing: YearMonth) = HabitRules.setCompleted(data, dec15, date, "quran", true, editing)
        for (day in 1..30) assertTrue(tick(nov.atDay(day), nov) is Outcome.Ok)
        for (date in listOf(dec.atDay(5), LocalDate.of(2026, 10, 5), dec.atDay(16))) {
            assertEquals(HabitError.NotEditable, err(tick(date, nov)))
        }
        for (day in 1..15) assertTrue(tick(dec.atDay(day), dec) is Outcome.Ok)
        assertEquals(HabitError.NotEditable, err(tick(dec.atDay(16), dec)))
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

    // ---- creating (003 R3, R4) ----------------------------------------------------------------

    @Test fun `003 AC3 - creating adds to the library only and leaves every month alone`() {
        val after = ok(HabitRules.createHabit(withHabits, "y", "Yoga"))
        assertEquals(listOf(quran, ddia, Habit("y", "Yoga")), after.library)
        assertEquals(withHabits.links, after.links)
        assertEquals(listOf(quran, ddia), after.habitsFor(dec))
    }

    @Test fun `003 AC4 - linking a new habit makes it the last column`() {
        val created = ok(HabitRules.createHabit(withHabits, "y", "Yoga"))
        assertEquals(listOf("quran", "ddia", "y"), ok(HabitRules.link(created, today, dec, "y")).linkedIds(dec))
    }

    @Test fun `linking appends to an inherited month and leaves the earlier month alone`() {
        val data = TrackerData(habits = listOf(quran, read), links = mapOf(nov to listOf("quran")))
        val after = ok(HabitRules.link(data, today, dec, "read"))
        assertEquals(listOf("quran", "read"), after.links[dec])
        assertEquals(listOf("quran"), after.links[nov])
    }

    @Test fun `creating trims the name`() {
        assertEquals("Run", ok(HabitRules.createHabit(TrackerData(), "n", "  Run \n")).library.single().name)
    }

    @Test fun `002 AC3 - blank names are rejected`() {
        for (name in listOf("", "   ", "\t\n")) {
            assertEquals(HabitError.BlankName, err(HabitRules.createHabit(withHabits, "n", name)))
        }
    }

    @Test fun `002 AC3 - over 40 characters is rejected but 40 is fine`() {
        assertEquals(HabitError.NameTooLong, err(HabitRules.createHabit(withHabits, "n", "x".repeat(41))))
        assertTrue(HabitRules.createHabit(withHabits, "n", "x".repeat(40)) is Outcome.Ok)
    }

    @Test fun `002 AC3 - duplicates are rejected across the whole library in any case after trimming`() {
        // DDIA is unlinked: still in the library, so still a duplicate.
        val data = ok(HabitRules.unlink(withHabits, today, dec, "ddia"))
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(data, "n", " quran ")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(data, "n", "ddia")))
        assertEquals(ddia, HabitRules.nameProblem(data.habits, "  DdIa ")?.existing)
    }

    @Test fun `arabic names work`() {
        val after = ok(HabitRules.createHabit(TrackerData(), "n", "حزب القران"))
        assertEquals("حزب القران", after.library.single().name)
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

    @Test fun `002 AC7 - a habit linked on the 13th starts with unchecked earlier days, the last three editable`() {
        val walk = Habit("walk", "Walk")
        val data = TrackerData(habits = listOf(walk))
        val linked = ok(HabitRules.link(data, today, dec, "walk"))
        assertEquals(0, linked.checkmarks("walk", dec))
        assertEquals(HabitError.NotEditable, err(HabitRules.setCompleted(linked, today, dec.atDay(10), "walk", true)))
        assertEquals(setOf("walk"), ok(HabitRules.setCompleted(linked, today, today, "walk", true)).completedOn(today))
    }

    @Test fun `002 AC11 004 AC13 - changing the habits of a month that isn't being edited is rejected by the rules`() {
        val oct = YearMonth.of(2026, 10)
        // January hasn't started, so it is refused even as the month being edited.
        for ((month, editing) in listOf(nov to null, jan to null, jan to jan, nov to oct, nov to dec)) {
            assertEquals(HabitError.NotEditable, err(HabitRules.link(withHabits, today, month, "quran", editing)))
            assertEquals(HabitError.NotEditable, err(HabitRules.unlink(withHabits, today, month, "quran", editing)))
            assertEquals(HabitError.NotEditable, err(HabitRules.undoUnlink(withHabits, today, month, "quran", 0, editing)))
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
        assertEquals(listOf("quran", "read", "ddia"), ok(HabitRules.undoUnlink(off, today, dec, "read", position = 1)).linkedIds(dec))
        assertEquals(listOf("quran", "ddia", "read"), ok(HabitRules.link(off, today, dec, "read")).linkedIds(dec))
    }

    @Test fun `only library habits can be linked`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(withHabits, today, dec, "ghost")))
        val archived = archive(withHabits, "quran")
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

    @Test fun `003 AC19 - an archived name can't be used by create or rename`() {
        val data = TrackerData(habits = listOf(read, Habit("y", "Yoga", archived = true)))
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(data, "n", "read")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(data, "n", "yoga ")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameHabit(data, "read", "yoga")))
        assertEquals("y", HabitRules.nameProblem(data.habits, "yoga ")?.existing?.id) // what Restore is offered for
    }

    @Test fun `a habit keeps its own name in any case even if an older archived one shares it`() {
        val data = TrackerData(habits = listOf(Habit("old", "Read", archived = true), Habit("new", "read")))
        assertEquals("Read", ok(HabitRules.renameHabit(data, "new", "Read")).habit("new")?.name)
        // A typed name that matches both reports the library habit.
        assertEquals("new", HabitRules.nameProblem(data.habits, "READ")?.existing?.id)
    }

    @Test fun `renaming onto another habit is rejected`() {
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameHabit(withHabits, "quran", "ddia")))
    }

    @Test fun `renaming unknown archived or to blank is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(withHabits, "x", "A")))
        val archived = archive(withHabits, "quran")
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(archived, "quran", "A")))
        assertEquals(HabitError.BlankName, err(HabitRules.renameHabit(withHabits, "quran", " ")))
    }

    // ---- archiving and restoring (003 R14-R18) -------------------------------------------------

    private val sep = YearMonth.of(2026, 9)
    private val walk = Habit("walk", "Walk")
    private val stretch = Habit("stretch", "Stretch")

    /** Walk tracked in September and November (not October), not in December; DDIA in all. */
    private val walkInThePast = TrackerData(
        habits = listOf(walk, ddia),
        links = mapOf(sep to listOf("walk", "ddia"), YearMonth.of(2026, 10) to listOf("ddia"), nov to listOf("ddia", "walk"), dec to listOf("ddia")),
        completions = setOf(Completion(sep.atDay(3), "walk"), Completion(nov.atDay(20), "walk"), Completion(nov.atDay(20), "ddia")),
    )

    @Test fun `003 AC9 - a habit in the current month can't be archived whatever its past`() {
        // S1 without and with checkmarks, S2 also tracked in November, and linked only by inheritance.
        val ticked = ok(HabitRules.setCompleted(withHabits, today, today, "quran", true))
        val alsoNovember = ticked.copy(links = ticked.links + (nov to listOf("quran")))
        val inherited = TrackerData(habits = listOf(quran), links = mapOf(nov to listOf("quran")))
        for (data in listOf(withHabits, ticked, alsoNovember, inherited)) {
            assertEquals(HabitError.InUse, err(HabitRules.archiveHabit(data, today, "quran")))
        }
    }

    @Test fun `003 AC10 - archiving a habit used only in past months changes no month`() {
        val after = ok(HabitRules.archiveHabit(walkInThePast, today, "walk"))
        assertEquals(listOf(ddia), after.library)
        for (month in listOf(sep, YearMonth.of(2026, 10), nov, dec, jan)) {
            assertEquals(walkInThePast.columnsFor(month, dec).map { it.id }, after.columnsFor(month, dec).map { it.id })
        }
        assertEquals(walkInThePast.links, after.links)
        assertEquals(walkInThePast.completions, after.completions)
        assertEquals(walkInThePast, ok(HabitRules.restoreHabit(after, "walk"))) // Undo
    }

    // Replaces 003 AC11: a habit that was never ticked is deleted now, not archived.
    @Test fun `004 AC5 AC6 - a habit that was never ticked is deleted, and undo puts it back in its place`() {
        val data = TrackerData(habits = listOf(stretch, quran), links = mapOf(dec to listOf("quran")))
        assertEquals(HabitError.NeverTicked, err(HabitRules.archiveHabit(data, today, "stretch")))
        val deleted = HabitRules.locate(data, "stretch")!!
        val after = roundTrip(ok(HabitRules.deleteHabit(data, "stretch")))
        assertEquals(listOf(quran), after.habits)
        assertEquals(data, ok(HabitRules.undoDelete(after, deleted)))
        // The name is free again. Once it is taken, undo is refused instead of making a duplicate.
        val taken = ok(HabitRules.createHabit(after, "new", "Stretch"))
        assertEquals(HabitError.DuplicateName, err(HabitRules.undoDelete(taken, deleted)))
    }

    @Test fun `004 AC19 - deleting removes its empty columns from past months and undo restores them`() {
        val oct = YearMonth.of(2026, 10)
        val data = TrackerData(
            habits = listOf(quran, walk, ddia),
            links = mapOf(oct to listOf("walk", "quran"), nov to listOf("quran", "walk", "ddia"), dec to listOf("quran")),
            completions = setOf(Completion(nov.atDay(3), "quran")),
        )
        val deleted = HabitRules.locate(data, "walk")!!
        val after = ok(HabitRules.deleteHabit(data, "walk"))
        assertEquals(listOf(quran), after.columnsFor(oct, dec))
        assertEquals(listOf(quran, ddia), after.columnsFor(nov, dec))
        assertEquals(data.completions, after.completions)
        assertEquals(data, ok(HabitRules.undoDelete(after, deleted)))
    }

    @Test fun `004 AC6 - a habit with one checkmark in any month is archived and can't be deleted`() {
        for (month in listOf(sep, nov, dec)) {
            val data = TrackerData(habits = listOf(read), completions = setOf(Completion(month.atDay(2), "read")))
            assertEquals(HabitError.HasCheckmarks, err(HabitRules.deleteHabit(data, "read")))
            assertTrue(HabitRules.archiveHabit(data, today, "read") is Outcome.Ok)
            // Unticked again, it is unused from then on.
            val unticked = data.copy(completions = emptySet())
            assertTrue(HabitRules.deleteHabit(unticked, "read") is Outcome.Ok)
        }
    }

    // Replaces 004 AC7: being tracked in the current month no longer protects an unticked habit.
    @Test fun `005 AC18 - an unticked habit tracked in two months is deleted from both and undo restores it`() {
        val data = TrackerData(
            habits = listOf(quran, walk, ddia),
            links = mapOf(nov to listOf("walk", "quran"), dec to listOf("quran", "walk", "ddia")),
            completions = setOf(Completion(dec.atDay(3), "quran")),
        )
        val deleted = HabitRules.locate(data, "walk")!!
        val after = roundTrip(ok(HabitRules.deleteHabit(data, "walk")))
        assertEquals(listOf(quran, ddia), after.habits)
        assertEquals(listOf(quran), after.columnsFor(nov, dec))
        assertEquals(listOf(quran, ddia), after.columnsFor(dec, dec))
        assertEquals(data, roundTrip(ok(HabitRules.undoDelete(after, deleted))))
    }

    @Test fun `005 AC18 - deleting also works in a month that carries its habits over`() {
        val inherited = TrackerData(habits = listOf(quran, walk), links = mapOf(nov to listOf("walk", "quran")))
        val deleted = HabitRules.locate(inherited, "walk")!!
        val after = ok(HabitRules.deleteHabit(inherited, "walk"))
        assertEquals(listOf(quran), after.habitsFor(dec))
        assertEquals(listOf(walk, quran), ok(HabitRules.undoDelete(after, deleted)).habitsFor(dec))
    }

    @Test fun `005 AC19 - one checkmark in any month means archive, after it is no longer tracked`() {
        for (month in listOf(sep, nov, dec)) {
            val tick = Completion(month.atDay(2), "walk")
            val data = TrackerData(habits = listOf(walk), links = mapOf(dec to listOf("walk")), completions = setOf(tick))
            assertEquals(HabitError.HasCheckmarks, err(HabitRules.deleteHabit(data, "walk")))
            assertEquals(HabitError.InUse, err(HabitRules.archiveHabit(data, today, "walk")))
            val stopped = ok(HabitRules.unlink(data, today, dec, "walk"))
            assertTrue(HabitRules.archiveHabit(stopped, today, "walk") is Outcome.Ok)
            assertEquals(emptyList<Habit>(), ok(HabitRules.deleteHabit(data.copy(completions = emptySet()), "walk")).habits)
        }
    }

    @Test fun `a habit archived in v1_1 without checkmarks is restored before it can be deleted`() {
        val data = TrackerData(habits = listOf(stretch.copy(archived = true)))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.deleteHabit(data, "stretch")))
        val restored = ok(HabitRules.restoreHabit(data, "stretch"))
        assertEquals(emptyList<Habit>(), ok(HabitRules.deleteHabit(restored, "stretch")).habits)
    }

    @Test fun `003 AC12 - this month's checkmarks come back after removing archiving restoring and adding`() {
        val archived = archive(readTenTicks, "read")
        assertEquals(10, archived.checkmarks("read", dec))
        val restored = ok(HabitRules.restoreHabit(archived, "read"))
        assertEquals(emptyList<Habit>(), restored.habitsFor(dec))
        val added = ok(HabitRules.link(restored, today, dec, "read"))
        assertEquals(listOf(read), added.habitsFor(dec))
        assertEquals(readTenTicks.completions, added.completions)
    }

    @Test fun `003 AC16 - a carried over habit must leave the new month first and the old month keeps it`() {
        val jan2 = jan.atDay(2)
        assertEquals(HabitError.InUse, err(HabitRules.archiveHabit(readTenTicks, jan2, "read")))
        val removed = ok(HabitRules.unlink(readTenTicks, jan2, jan, "read"))
        val after = ok(HabitRules.archiveHabit(removed, jan2, "read"))
        assertEquals(listOf("Read"), after.columnsFor(dec, jan).map { it.name })
        assertEquals(10, after.checkmarks("read", dec))
        assertEquals(emptyList<Habit>(), after.habitsFor(jan.plusMonths(1)))
    }

    @Test fun `003 AC17 - an archived habit is out of reach and restoring later changes no month`() {
        val march = LocalDate.of(2027, 3, 5)
        val archived = ok(HabitRules.archiveHabit(walkInThePast, today, "walk"))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(archived, today, dec, "walk")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(archived, today, today, "walk", true)))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(archived, "walk", "Run")))
        val restored = ok(HabitRules.restoreHabit(archived, "walk"))
        assertEquals(walkInThePast, restored)
        assertEquals(listOf(ddia), restored.habitsFor(YearMonth.from(march)))
        assertEquals(walkInThePast.columnsFor(nov, YearMonth.from(march)), restored.columnsFor(nov, YearMonth.from(march)))
    }

    @Test fun `003 AC18 - an archived name can only be restored with its history`() {
        val archived = archive(readTenTicks, "read")
        assertEquals(HabitError.DuplicateName, err(HabitRules.createHabit(archived, "n", "READ ")))
        val restored = ok(HabitRules.restoreHabit(archived, "read"))
        assertEquals(listOf(read), restored.habits)
        assertEquals(10, restored.checkmarks("read", dec))
    }

    @Test fun `003 AC20 - archive save load restore save load keeps every checkmark and month`() {
        val archived = roundTrip(ok(HabitRules.archiveHabit(walkInThePast, today, "walk")))
        assertEquals(listOf(sep.atDay(3), nov.atDay(20)), archived.history("walk", sep, dec))
        assertEquals(listOf(nov.atDay(20)), archived.history("walk", nov, nov))
        assertEquals(walkInThePast.completions, archived.completions)
        assertEquals(walkInThePast.links, archived.links)
        assertEquals(walkInThePast, roundTrip(ok(HabitRules.restoreHabit(archived, "walk"))))
    }

    @Test fun `003 AC25 - restoring onto a taken name needs a free name first`() {
        val data = TrackerData(habits = listOf(Habit("old", "Read", archived = true), Habit("new", "read"), Habit("y", "Yoga", archived = true)))
        assertEquals(HabitError.DuplicateName, err(HabitRules.restoreHabit(data, "old")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.restoreHabit(data, "old", "READ")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.restoreHabit(data, "old", "yoga")))
        assertEquals(HabitError.BlankName, err(HabitRules.restoreHabit(data, "old", " ")))
        val after = ok(HabitRules.restoreHabit(data, "old", " Read more "))
        assertEquals(listOf(Habit("old", "Read more"), Habit("new", "read")), after.library)
    }

    @Test fun `archiving or restoring an unknown habit or twice is rejected`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.archiveHabit(withHabits, today, "x")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.archiveHabit(archive(withHabits, "quran"), today, "quran")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.restoreHabit(withHabits, "quran")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.restoreHabit(withHabits, "x")))
    }

    // ---- past months never hide history (003 R19) ---------------------------------------------

    @Test fun `003 AC22 - a removed habit with checkmarks shows once the month has ended`() {
        val full = TrackerData(
            habits = listOf(read, stretch, quran),
            links = mapOf(dec to listOf("read", "stretch", "quran")),
            completions = readTenTicks.completions,
        )
        val removed = ok(HabitRules.unlink(ok(HabitRules.unlink(full, today, dec, "read")), today, dec, "stretch"))
        val archived = ok(HabitRules.archiveHabit(removed, today, "read"))
        val archivedLater = ok(HabitRules.archiveHabit(removed, jan.atDay(5), "read"))
        val restored = ok(HabitRules.restoreHabit(archived, "read"))
        for (data in listOf(removed, archived, archivedLater, restored)) {
            assertEquals(listOf("Quran"), data.columnsFor(dec, dec).map { it.name })
            assertEquals(listOf("Quran", "Read"), data.columnsFor(dec, jan).map { it.name })
            assertEquals(listOf("Quran"), data.columnsFor(jan, jan).map { it.name })
        }
    }

    @Test fun `003 AC23 AC24 - a month emptied by removing still shows and counts as tracked`() {
        val removed = ok(HabitRules.unlink(readTenTicks, today, dec, "read"))
        assertEquals(listOf(read), removed.columnsFor(dec, jan))
        assertEquals(dec, removed.lastTrackedBefore(jan, "read"))
    }

    // ---- editing a past month's habits (004 R6, R11 to R13) ----------------------------------------

    private val water = Habit("water", "Water")

    @Test fun `004 AC11 - changing November leaves December and January as they were`() {
        // December has no list of its own yet: it carries November's over.
        val data = TrackerData(
            habits = listOf(water, read, walk),
            links = mapOf(nov to listOf("water", "read")),
            completions = setOf(Completion(nov.atDay(4), "water"), Completion(dec.atDay(4), "read")),
        )
        val added = ok(HabitRules.link(data, today, nov, "walk", editing = nov))
        val after = ok(HabitRules.unlink(added, today, nov, "read", editing = nov))
        assertEquals(listOf(water, walk), after.columnsFor(nov, dec))
        for (month in listOf(dec, jan)) assertEquals(listOf(water, read), after.habitsFor(month))
        assertEquals(data.completions, after.completions)
        assertEquals(after, roundTrip(after))
    }

    @Test fun `004 AC12 - filling in a month before the first one doesn't reach the months after it`() {
        val july = YearMonth.of(2026, 7)
        val data = TrackerData(habits = listOf(water, read), links = mapOf(sep to listOf("read")))
        val after = ok(HabitRules.link(data, today, july, "water", editing = july))
        assertEquals(listOf(water), after.habitsFor(july))
        assertEquals(emptyList<Habit>(), after.habitsFor(july.plusMonths(1)))
        assertEquals(listOf(read), after.habitsFor(sep))
    }

    @Test fun `004 AC18 - removing a carried over habit from December leaves November alone`() {
        val data = TrackerData(
            habits = listOf(water, read),
            links = mapOf(nov to listOf("water", "read")),
            completions = setOf(Completion(nov.atDay(4), "read")),
        )
        val after = ok(HabitRules.unlink(data, dec.atDay(1), dec, "read"))
        assertEquals(listOf(water), after.habitsFor(dec))
        assertEquals(listOf(water, read), after.columnsFor(nov, dec))
        assertEquals(data.completions, after.completions)
    }

    @Test fun `004 AC15 - a ticked habit can't be removed from a past month until it is unticked`() {
        val ticks = listOf(3, 4, 5).map { nov.atDay(it) }
        val data = TrackerData(
            habits = listOf(water, read, walk),
            links = mapOf(nov to listOf("water", "read", "walk")),
            completions = ticks.map { Completion(it, "read") }.toSet(),
        )
        assertEquals(HabitError.HasCheckmarks, err(HabitRules.unlink(data, today, nov, "read", editing = nov)))
        val unticked = ticks.fold(data) { d, date -> ok(HabitRules.setCompleted(d, today, date, "read", false, editing = nov)) }
        val removed = ok(HabitRules.unlink(unticked, today, nov, "read", editing = nov))
        assertEquals(listOf(water, walk), removed.columnsFor(nov, dec))
        val undone = ok(HabitRules.undoUnlink(removed, today, nov, "read", position = 1, editing = nov))
        assertEquals(listOf(water, read, walk), undone.columnsFor(nov, dec))
    }

    @Test fun `004 AC16 - unticking the last checkmark keeps the column in its place, archived or not`() {
        for (archived in listOf(false, true)) {
            val shown = read.copy(archived = archived)
            // Read and Walk show in November only because of their checkmarks; December inherits November.
            val data = TrackerData(
                habits = listOf(shown, walk, water),
                links = mapOf(nov to listOf("water")),
                completions = setOf(Completion(nov.atDay(4), "read"), Completion(nov.atDay(5), "walk")),
            )
            val columns = listOf(water, shown, walk)
            assertEquals(columns, data.columnsFor(nov, dec))
            val unticked = ok(HabitRules.setCompleted(data, today, nov.atDay(4), "read", false, editing = nov))
            assertEquals(columns, unticked.columnsFor(nov, dec))
            assertEquals(listOf(water), unticked.habitsFor(dec)) // it doesn't come back in December
            val ticked = ok(HabitRules.setCompleted(unticked, today, nov.atDay(9), "read", true, editing = nov))
            assertEquals(columns, ticked.columnsFor(nov, dec))
            assertEquals(archived, ticked.habit("read")?.archived)
        }
    }

    @Test fun `004 R13 - an archived habit can leave a past month and come back with undo, but not be added`() {
        val old = read.copy(archived = true)
        val data = TrackerData(habits = listOf(old, water), links = mapOf(nov to listOf("read", "water"), dec to listOf("water")))
        val removed = ok(HabitRules.unlink(data, today, nov, "read", editing = nov))
        assertEquals(listOf(water), removed.columnsFor(nov, dec))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(removed, today, nov, "read", editing = nov)))
        assertEquals(data, ok(HabitRules.undoUnlink(removed, today, nov, "read", position = 0, editing = nov)))
    }

    @Test fun `adding to a past month puts the habit after the columns that show by their checkmarks`() {
        val data = TrackerData(
            habits = listOf(read, water, walk),
            links = mapOf(nov to listOf("water"), dec to emptyList()),
            completions = setOf(Completion(nov.atDay(4), "read")),
        )
        val after = ok(HabitRules.link(data, today, nov, "walk", editing = nov))
        assertEquals(listOf(water, read, walk), after.columnsFor(nov, dec))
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
