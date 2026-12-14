package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HabitJsonCodecTest {
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private fun roundTrip(data: TrackerData) = HabitJsonCodec.decode(HabitJsonCodec.encode(data))

    @Test fun `empty data round-trips`() {
        assertEquals(TrackerData(), roundTrip(TrackerData()))
    }

    @Test fun `full data round-trips including unicode quotes and archived habits`() {
        val data = TrackerData(
            habits = listOf(Habit("a", "جماعة الفجر"), Habit("b", "say \"hi\" \\ \n"), Habit("c", "Old", archived = true)),
            links = mapOf(nov to listOf("a", "b", "c"), dec to listOf("b", "a")),
            completions = setOf(
                Completion(LocalDate.of(2026, 11, 30), "a"),
                Completion(LocalDate.of(2026, 11, 30), "c"),
                Completion(LocalDate.of(2026, 12, 1), "b"),
            ),
        )
        assertEquals(data, roundTrip(data))
    }

    @Test fun `an explicitly empty month stays empty and distinct from a missing one`() {
        val data = TrackerData(habits = listOf(Habit("a", "Read")), links = mapOf(nov to listOf("a"), dec to emptyList()))
        assertEquals(data, roundTrip(data))
    }

    @Test fun `encoding is deterministic`() {
        val a = TrackerData(completions = setOf(Completion(LocalDate.of(2026, 1, 2), "x"), Completion(LocalDate.of(2026, 1, 1), "y")))
        val b = TrackerData(completions = setOf(Completion(LocalDate.of(2026, 1, 1), "y"), Completion(LocalDate.of(2026, 1, 2), "x")))
        assertEquals(HabitJsonCodec.encode(a), HabitJsonCodec.encode(b))
    }

    @Test fun `writes version 2`() {
        assert(HabitJsonCodec.encode(TrackerData()).contains("\"version\":2"))
    }

    // ---- migration from version 1 (002 edge case: Migration) ---------------------------------

    @Test fun `v1 month lists become a library and links named after the latest month`() {
        val v1 = """{"version":1,
            "plans":{"2026-11":[{"id":"q","name":"Quran"},{"id":"d","name":"DDIA"}],
                     "2026-12":[{"id":"q","name":"Hizb"}]},
            "completions":{"2026-11-03":["q","d"],"2026-12-01":["q"]}}"""
        val data = HabitJsonCodec.decode(v1)
        assertEquals(listOf(Habit("q", "Hizb"), Habit("d", "DDIA")), data.habits)
        assertEquals(mapOf(nov to listOf("q", "d"), dec to listOf("q")), data.links)
        assertEquals(3, data.completions.size)
        // Names are global now: November shows the newest name, its checkmarks intact.
        assertEquals(listOf("Hizb", "DDIA"), data.habitsFor(nov).map { it.name })
    }

    @Test fun `v1 explicitly empty month stays empty`() {
        val data = HabitJsonCodec.decode("""{"version":1,"plans":{"2026-11":[{"id":"q","name":"Quran"}],"2026-12":[]},"completions":{}}""")
        assertEquals(emptyList<Habit>(), data.habitsFor(dec))
        assertEquals(listOf("q"), data.linkedIds(nov))
    }

    @Test fun `v1 same name under two ids keeps the most recent in the library and the other as history`() {
        // v1: "Run" removed in November and re-added in December got a new id.
        val v1 = """{"version":1,
            "plans":{"2026-10":[{"id":"r1","name":"Run"}],"2026-11":[],"2026-12":[{"id":"r2","name":"run"}]},
            "completions":{"2026-10-05":["r1"]}}"""
        val data = HabitJsonCodec.decode(v1)
        assertEquals(listOf(Habit("r2", "run")), data.library)
        assertEquals(Habit("r1", "Run", archived = true), data.habit("r1"))
        assertEquals(listOf("Run"), data.habitsFor(YearMonth.of(2026, 10)).map { it.name })
    }

    @Test fun `a migrated file is saved back as version 2`() {
        val data = HabitJsonCodec.decode("""{"version":1,"plans":{"2026-12":[{"id":"q","name":"Quran"}]},"completions":{}}""")
        assertEquals(data, HabitJsonCodec.decode(HabitJsonCodec.encode(data)))
    }

    // ---- strictness (001 R19) -----------------------------------------------------------------

    @Test fun `newer versions are rejected rather than half-read`() {
        assertThrows(IllegalArgumentException::class.java) {
            HabitJsonCodec.decode("""{"version":99,"habits":[],"links":{},"completions":{}}""")
        }
    }

    @Test fun `malformed input is rejected`() {
        for (bad in listOf(
            "", "not json", "[]", "{}",
            """{"version":1,"plans":{"2026-13":[]},"completions":{}}""",
            """{"version":1,"plans":{"2026-12":[{"id":"a"}]},"completions":{}}""",
            """{"version":2,"habits":[],"links":{},"completions":{"2026-02-30":["a"]}}""",
            """{"version":2,"habits":[{"id":"a"}],"links":{},"completions":{}}""",
            """{"version":2,"habits":[{"id":"a","name":"A"},{"id":"a","name":"B"}],"links":{},"completions":{}}""",
            """{"version":2,"habits":[],"links":{"2026-12":["ghost"]},"completions":{}}""",
            """{"version":2,"habits":[{"id":"a","name":"A"}],"links":{"2026-12":["a","a"]},"completions":{}}""",
            """{"version":2,"habits":[],"completions":{}}""",
        )) {
            assertThrows("input: $bad", Exception::class.java) { HabitJsonCodec.decode(bad) }
        }
    }
}
