package com.example.habittracker.domain

import com.example.habittracker.data.HabitJsonCodec
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitRulesTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val jan = YearMonth.of(2027, 1)
    private val quran = Habit("quran", "Quran")
    private val ddia = Habit("ddia", "DDIA")
    private val read = Habit("read", "Read")
    private val water = Habit("water", "Water")

    private fun ok(outcome: Outcome) = (outcome as Outcome.Ok).data
    private fun err(outcome: Outcome) = (outcome as Outcome.Failed).error

    private fun roundTrip(data: TrackerData) = HabitJsonCodec.decode(HabitJsonCodec.encode(data), dec)

    private fun create(data: TrackerData, id: String, name: String, month: YearMonth = dec, editing: YearMonth? = null) =
        HabitRules.createHabit(data, today, month, id, name, editing)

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
        assertEquals(listOf(quran, ddia), step2.habits) // they still exist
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

    // ---- creating (003 R3, 006 R1) -------------------------------------------------------------

    @Test fun `006 AC1 - a habit created while editing November is its last column and no other month changes`() {
        val oct = YearMonth.of(2026, 10)
        // December carries November over, which must not give it the new habit.
        val data = TrackerData(habits = listOf(quran, ddia), links = mapOf(oct to listOf("ddia"), nov to listOf("quran", "ddia")))
        val after = roundTrip(ok(create(data, "r", " Read ", month = nov, editing = nov)))
        assertEquals(listOf("quran", "ddia", "r"), after.linkedIds(nov))
        assertEquals("Read", after.habit("r")?.name)
        assertEquals(listOf("ddia"), after.linkedIds(oct))
        for (month in listOf(dec, jan)) assertEquals(listOf("quran", "ddia"), after.linkedIds(month))
    }

    @Test fun `006 AC2 - a habit created in the current month is its last column and can be ticked today`() {
        val after = ok(create(withHabits, "r", "Read"))
        assertEquals(listOf("quran", "ddia", "r"), after.linkedIds(dec))
        assertEquals(setOf("r"), ok(HabitRules.setCompleted(after, today, today, "r", true)).completedOn(today))
        assertEquals(emptyList<String>(), after.linkedIds(nov))
    }

    @Test fun `006 AC3 - creating in a past month that isn't being edited makes no habit`() {
        for ((month, editing) in listOf(nov to null, nov to dec, jan to null, jan to jan)) {
            assertEquals(HabitError.NotEditable, err(create(withHabits, "r", "Read", month, editing)))
        }
    }

    @Test fun `linking appends to an inherited month and leaves the earlier month alone`() {
        val data = TrackerData(habits = listOf(quran, read), links = mapOf(nov to listOf("quran")))
        val after = ok(HabitRules.link(data, today, dec, "read"))
        assertEquals(listOf("quran", "read"), after.links[dec])
        assertEquals(listOf("quran"), after.links[nov])
    }

    @Test fun `creating trims the name`() {
        assertEquals("Run", ok(create(TrackerData(), "n", "  Run \n")).habits.single().name)
    }

    @Test fun `002 AC3 - blank names are rejected`() {
        for (name in listOf("", "   ", "\t\n")) {
            assertEquals(HabitError.BlankName, err(create(withHabits, "n", name)))
        }
    }

    @Test fun `002 AC3 - over 40 characters is rejected but 40 is fine`() {
        assertEquals(HabitError.NameTooLong, err(create(withHabits, "n", "x".repeat(41))))
        assertTrue(create(withHabits, "n", "x".repeat(40)) is Outcome.Ok)
    }

    @Test fun `002 AC3 - duplicates are rejected across all habits in any case after trimming`() {
        // DDIA is unlinked: it still exists, so it is still a duplicate.
        val data = ok(HabitRules.unlink(withHabits, today, dec, "ddia"))
        assertEquals(HabitError.DuplicateName, err(create(data, "n", " quran ")))
        assertEquals(HabitError.DuplicateName, err(create(data, "n", "ddia")))
        assertEquals(ddia, HabitRules.nameProblem(data.habits, "  DdIa ")?.existing)
    }

    @Test fun `arabic names work`() {
        val after = ok(create(TrackerData(), "n", "حزب القران"))
        assertEquals("حزب القران", after.habits.single().name)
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

    @Test fun `an unknown habit can't be linked or unlinked`() {
        assertEquals(HabitError.UnknownHabit, err(HabitRules.link(withHabits, today, dec, "ghost")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.unlink(withHabits, today, dec, "ghost")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.undoUnlink(withHabits, today, dec, "ghost", 0)))
    }

    @Test fun `unlinking the last habit leaves an explicitly empty month`() {
        val data = TrackerData(habits = listOf(quran), links = mapOf(nov to listOf("quran")))
        val after = ok(HabitRules.unlink(data, today, dec, "quran"))
        assertEquals(emptyList<String>(), after.links[dec])
        assertEquals(listOf(quran), after.habitsFor(nov))
    }

    // ---- renaming (002 R10) ------------------------------------------------------------------

    @Test fun `002 AC10 - renameHabit, for older data, changes the name in every month and keeps the checkmarks`() {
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

    @Test fun `006 R2 - with older data both habits of one name can be renamed`() {
        val data = TrackerData(habits = listOf(Habit("old", "Read"), Habit("new", "read")), links = mapOf(dec to listOf("new")))
        assertEquals("Read", ok(HabitRules.renameHabit(data, "new", "Read")).habit("new")?.name) // its own name, in any case
        assertEquals("Read more", ok(HabitRules.renameHabit(data, "old", "Read more")).habit("old")?.name)
        // A typed name that matches both reports the first one, so the caller's order decides.
        assertEquals("old", HabitRules.nameProblem(data.habits, "READ")?.existing?.id)
        assertEquals("new", HabitRules.nameProblem(data.habits.reversed(), "READ")?.existing?.id)
    }

    @Test fun `renaming onto another habit is rejected`() {
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameHabit(withHabits, "quran", "ddia")))
    }

    @Test fun `006 AC4 - a habit that no month tracks can be renamed, an unknown one or a blank name can't`() {
        val untracked = withHabits.copy(links = mapOf(dec to listOf("ddia")))
        assertEquals("Hizb", ok(HabitRules.renameHabit(untracked, "quran", "Hizb")).habit("quran")?.name)
        assertEquals(HabitError.DuplicateName, err(HabitRules.renameHabit(withHabits, "ddia", "quran ")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.renameHabit(withHabits, "x", "A")))
        assertEquals(HabitError.BlankName, err(HabitRules.renameHabit(withHabits, "quran", " ")))
    }

    // ---- deleting (004 R9, 006 R11) -------------------------------------------------------------

    private val sep = YearMonth.of(2026, 9)
    private val walk = Habit("walk", "Walk")
    private val stretch = Habit("stretch", "Stretch")

    @Test fun `004 AC5 - a habit that was never ticked is deleted, and undo puts it back in its place`() {
        val data = TrackerData(habits = listOf(stretch, quran), links = mapOf(dec to listOf("quran")))
        val deleted = HabitRules.locate(data, "stretch")!!
        val after = roundTrip(ok(HabitRules.deleteHabit(data, "stretch")))
        assertEquals(listOf(quran), after.habits)
        assertEquals(data, ok(HabitRules.undoDelete(after, deleted)))
        // The name is free again. Once it is taken, undo is refused instead of making a duplicate.
        val taken = ok(create(after, "new", "Stretch"))
        assertEquals(HabitError.DuplicateName, err(HabitRules.undoDelete(taken, deleted)))
    }

    @Test fun `undo also puts back a habit whose name another one already had`() {
        val data = TrackerData(habits = listOf(Habit("old", "Read"), read), links = mapOf(dec to listOf("old", "read")))
        val deleted = HabitRules.locate(data, "old")!!
        assertEquals(data, ok(HabitRules.undoDelete(ok(HabitRules.deleteHabit(data, "old")), deleted)))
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
        assertEquals(listOf(quran), after.habitsFor(oct))
        assertEquals(listOf(quran, ddia), after.habitsFor(nov))
        assertEquals(data.completions, after.completions)
        assertEquals(data, ok(HabitRules.undoDelete(after, deleted)))
    }

    @Test fun `006 AC10 - a habit with one checkmark in any month can't be deleted, tracked or not`() {
        for (month in listOf(sep, nov, dec)) for (links in listOf(emptyMap(), mapOf(dec to listOf("read")))) {
            val data = TrackerData(habits = listOf(read), links = links, completions = setOf(Completion(month.atDay(2), "read")))
            assertEquals(HabitError.HasCheckmarks, err(HabitRules.deleteHabit(data, "read")))
            // Unticked again, it is unused from then on.
            assertTrue(HabitRules.deleteHabit(data.copy(completions = emptySet()), "read") is Outcome.Ok)
        }
    }

    // Replaces 004 AC7: being tracked in the current month no longer protects an unticked habit.
    @Test fun `006 AC10 - an unticked habit tracked in two months is deleted from both and undo restores it`() {
        val data = TrackerData(
            habits = listOf(quran, walk, ddia),
            links = mapOf(nov to listOf("walk", "quran"), dec to listOf("quran", "walk", "ddia")),
            completions = setOf(Completion(dec.atDay(3), "quran")),
        )
        val deleted = HabitRules.locate(data, "walk")!!
        val after = roundTrip(ok(HabitRules.deleteHabit(data, "walk")))
        assertEquals(listOf(quran, ddia), after.habits)
        assertEquals(listOf(quran), after.habitsFor(nov))
        assertEquals(listOf(quran, ddia), after.habitsFor(dec))
        assertEquals(data, roundTrip(ok(HabitRules.undoDelete(after, deleted))))
    }

    @Test fun `005 AC18 - deleting also works in a month that carries its habits over`() {
        val inherited = TrackerData(habits = listOf(quran, walk), links = mapOf(nov to listOf("walk", "quran")))
        val deleted = HabitRules.locate(inherited, "walk")!!
        val after = ok(HabitRules.deleteHabit(inherited, "walk"))
        assertEquals(listOf(quran), after.habitsFor(dec))
        assertEquals(listOf(walk, quran), ok(HabitRules.undoDelete(after, deleted)).habitsFor(dec))
    }

    @Test fun `006 R11 - a habit that no month tracks can be deleted if it was never ticked`() {
        val data = TrackerData(habits = listOf(stretch), links = mapOf(dec to emptyList()))
        assertTrue(data.isArchived("stretch"))
        assertEquals(emptyList<Habit>(), ok(HabitRules.deleteHabit(data, "stretch")).habits)
    }

    // ---- removing from a month, and Archived (006 R3, R7 to R9) --------------------------------------

    @Test fun `006 AC5 - a ticked habit leaves the month and comes back with its checkmarks`() {
        val removed = roundTrip(ok(HabitRules.unlink(readTenTicks, today, dec, "read")))
        assertEquals(emptyList<Habit>(), removed.habitsFor(dec))
        assertEquals(10, removed.checkmarks("read", dec))
        assertEquals(readTenTicks, ok(HabitRules.link(removed, today, dec, "read")))
    }

    @Test fun `006 AC6 - a ticked habit leaves a past month being edited and undo puts its column back`() {
        val data = TrackerData(
            habits = listOf(water, read, walk),
            links = mapOf(nov to listOf("water", "read", "walk")), // December carries it over
            completions = (3..5).map { Completion(nov.atDay(it), "read") }.toSet() + Completion(dec.atDay(2), "read"),
        )
        val removed = ok(HabitRules.unlink(data, today, nov, "read", editing = nov))
        assertEquals(listOf(water, walk), removed.habitsFor(nov))
        assertEquals(listOf(water, read, walk), removed.habitsFor(dec))
        assertEquals(data.completions, removed.completions)
        val undone = ok(HabitRules.undoUnlink(removed, today, nov, "read", position = 1, editing = nov))
        assertEquals(listOf(water, read, walk), undone.habitsFor(nov))
        assertEquals(3, undone.checkmarks("read", nov))
    }

    @Test fun `006 AC7 - a habit removed from a month stays out of it once the month has ended`() {
        val data = readTenTicks.copy(habits = listOf(read, quran), links = mapOf(dec to listOf("read", "quran")))
        val removed = roundTrip(ok(HabitRules.unlink(data, today, dec, "read")))
        // The next start of the app is in January, and reads the file then.
        val later = HabitJsonCodec.decode(HabitJsonCodec.encode(removed), jan)
        assertEquals(listOf(quran), later.habitsFor(dec))
        assertEquals(listOf(quran), later.habitsFor(jan))
        assertEquals(10, later.checkmarks("read", dec))
        assertEquals(dec, later.lastTrackedBefore(jan, "read"))
    }

    @Test fun `006 AC21 - a habit is archived while no month tracks it, with and without checkmarks`() {
        for (data in listOf(readTenTicks, readTenTicks.copy(completions = emptySet()))) {
            assertFalse(data.isArchived("read"))
            val removed = roundTrip(ok(HabitRules.unlink(data, today, dec, "read")))
            assertTrue(removed.isArchived("read"))
            assertFalse(ok(HabitRules.link(removed, today, dec, "read")).isArchived("read"))
            assertFalse(ok(HabitRules.undoUnlink(removed, today, dec, "read", 0)).isArchived("read"))
        }
    }

    @Test fun `006 AC22 - a habit is archived only when past months don't track it either`() {
        val data = readTenTicks.copy(links = mapOf(nov to listOf("read"))) // December carries it over
        val notInDecember = ok(HabitRules.unlink(data, today, dec, "read"))
        assertFalse(notInDecember.isArchived("read"))
        assertTrue(ok(HabitRules.unlink(notInDecember, today, nov, "read", editing = nov)).isArchived("read"))
    }

    @Test fun `with older data a name that the month already tracks needs a new one first`() {
        val data = TrackerData(habits = listOf(Habit("old", "Read"), Habit("new", "read")), links = mapOf(nov to listOf("old"), dec to listOf("new")))
        assertEquals(HabitError.DuplicateName, err(HabitRules.link(data, today, dec, "old")))
        val renamed = ok(HabitRules.renameHabit(data, "old", "Read more"))
        assertEquals(listOf("new", "old"), ok(HabitRules.link(renamed, today, dec, "old")).linkedIds(dec))
        // In a month that doesn't track the other one it can be used as it is.
        assertTrue(HabitRules.link(data.copy(links = mapOf(dec to emptyList())), today, dec, "old") is Outcome.Ok)
    }

    // ---- past months of older data keep their columns (006 R12) ---------------------------------------

    @Test fun `006 AC13 - columns that only showed by their checkmarks become links of that month, in the old order`() {
        val oct = YearMonth.of(2026, 10)
        val data = TrackerData(
            habits = listOf(walk, read, quran),
            links = mapOf(oct to listOf("quran")), // carried over to November and December
            completions = setOf(Completion(oct.atDay(3), "read"), Completion(oct.atDay(9), "walk"), Completion(oct.atDay(9), "quran")),
        )
        val after = HabitRules.linkTickedColumns(data, dec)
        assertEquals(listOf("quran", "walk", "read"), after.linkedIds(oct)) // its own first, then in creation order
        assertEquals(listOf("quran"), after.linkedIds(nov))
        assertEquals(listOf("quran"), after.linkedIds(dec))
        assertEquals(data.habits to data.completions, after.habits to after.completions)
    }

    @Test fun `006 R12 - two months in a row each get only their own ticked habits`() {
        val data = TrackerData(
            habits = listOf(quran, read, walk),
            links = mapOf(sep to listOf("quran"), dec to listOf("walk")),
            completions = setOf(Completion(YearMonth.of(2026, 10).atDay(3), "read"), Completion(nov.atDay(3), "walk")),
        )
        val after = HabitRules.linkTickedColumns(data, dec)
        assertEquals(listOf("quran"), after.linkedIds(sep))
        assertEquals(listOf("quran", "read"), after.linkedIds(YearMonth.of(2026, 10)))
        assertEquals(listOf("quran", "walk"), after.linkedIds(nov))
        assertEquals(listOf("walk"), after.linkedIds(dec))
    }

    @Test fun `006 R12 - a habit removed from the month that hasn't ended stays removed`() {
        val data = readTenTicks.copy(links = mapOf(dec to emptyList()))
        assertEquals(data, HabitRules.linkTickedColumns(data, dec))
        assertEquals(listOf("read"), HabitRules.linkTickedColumns(data, jan).linkedIds(dec))
    }

    // ---- editing a past month's habits (004 R6, R11 to R13) ----------------------------------------

    @Test fun `004 AC11 - changing November leaves December and January as they were`() {
        // December has no list of its own yet: it carries November's over.
        val data = TrackerData(
            habits = listOf(water, read, walk),
            links = mapOf(nov to listOf("water", "read")),
            completions = setOf(Completion(nov.atDay(4), "water"), Completion(dec.atDay(4), "read")),
        )
        val added = ok(HabitRules.link(data, today, nov, "walk", editing = nov))
        val after = ok(HabitRules.unlink(added, today, nov, "read", editing = nov))
        assertEquals(listOf(water, walk), after.habitsFor(nov))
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
        assertEquals(listOf(water, read), after.habitsFor(nov))
        assertEquals(data.completions, after.completions)
    }

    @Test fun `004 AC16 - unticking the last checkmark of a past month keeps the column in its place`() {
        val data = TrackerData(
            habits = listOf(read, walk, water),
            links = mapOf(nov to listOf("water", "read", "walk")),
            completions = setOf(Completion(nov.atDay(4), "read")),
        )
        val unticked = ok(HabitRules.setCompleted(data, today, nov.atDay(4), "read", false, editing = nov))
        assertEquals(data.links, unticked.links)
        assertEquals(emptySet<Completion>(), unticked.completions)
        assertTrue(HabitRules.deleteHabit(unticked, "read") is Outcome.Ok)
    }

    @Test fun `006 R9 - a kept checkmark doesn't make a habit tickable in a month that doesn't track it`() {
        val data = TrackerData(habits = listOf(read), links = mapOf(nov to emptyList()), completions = setOf(Completion(nov.atDay(4), "read")))
        assertEquals(HabitError.UnknownHabit, err(HabitRules.setCompleted(data, today, nov.atDay(5), "read", true, editing = nov)))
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
