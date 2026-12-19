package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HabitJsonCodecTest {
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private fun roundTrip(data: TrackerData) = HabitJsonCodec.decode(HabitJsonCodec.encode(data), dec)

    @Test fun `empty data round-trips`() {
        assertEquals(TrackerData(), roundTrip(TrackerData()))
    }

    @Test fun `full data round-trips including unicode and quotes`() {
        val data = TrackerData(
            habits = listOf(Habit("a", "جماعة الفجر"), Habit("b", "say \"hi\" \\ \n"), Habit("c", "Old")),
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

    @Test fun `writes version 3`() {
        assert(HabitJsonCodec.encode(TrackerData()).contains("\"version\":3"))
    }

    // ---- migration from version 1 (002 edge case: Migration) ---------------------------------

    @Test fun `v1 month lists become habits and links named after the latest month`() {
        val v1 = """{"version":1,
            "plans":{"2026-11":[{"id":"q","name":"Quran"},{"id":"d","name":"DDIA"}],
                     "2026-12":[{"id":"q","name":"Hizb"}]},
            "completions":{"2026-11-03":["q","d"],"2026-12-01":["q"]}}"""
        val data = HabitJsonCodec.decode(v1, dec)
        assertEquals(listOf(Habit("q", "Hizb"), Habit("d", "DDIA")), data.habits)
        assertEquals(mapOf(nov to listOf("q", "d"), dec to listOf("q")), data.links)
        assertEquals(3, data.completions.size)
        // Names are global now: November shows the newest name, its checkmarks intact.
        assertEquals(listOf("Hizb", "DDIA"), data.habitsFor(nov).map { it.name })
    }

    @Test fun `v1 explicitly empty month stays empty`() {
        val data = HabitJsonCodec.decode("""{"version":1,"plans":{"2026-11":[{"id":"q","name":"Quran"}],"2026-12":[]},"completions":{}}""", dec)
        assertEquals(emptyList<Habit>(), data.habitsFor(dec))
        assertEquals(listOf("q"), data.linkedIds(nov))
    }

    @Test fun `v1 same name under two ids keeps both habits`() {
        // v1: "Run" removed in November and re-added in December got a new id.
        val v1 = """{"version":1,
            "plans":{"2026-10":[{"id":"r1","name":"Run"}],"2026-11":[],"2026-12":[{"id":"r2","name":"run"}]},
            "completions":{"2026-10-05":["r1"]}}"""
        val data = HabitJsonCodec.decode(v1, dec)
        assertEquals(listOf(Habit("r1", "Run"), Habit("r2", "run")), data.habits)
        assertEquals(listOf("Run"), data.habitsFor(YearMonth.of(2026, 10)).map { it.name })
    }

    @Test fun `a migrated file is saved back as version 3`() {
        val data = HabitJsonCodec.decode("""{"version":1,"plans":{"2026-12":[{"id":"q","name":"Quran"}]},"completions":{}}""", dec)
        assertEquals(data, HabitJsonCodec.decode(HabitJsonCodec.encode(data), dec))
    }

    // ---- migration from version 2 (006 R12) ---------------------------------------------------------

    @Test fun `006 AC12 - an archived habit of 005 is read as any other and stays in the month that showed it`() {
        // Yoga was archived. September shows it only because of its checkmarks.
        val v2 = """{"version":2,
            "habits":[{"id":"w","name":"Water"},{"id":"y","name":"Yoga","archived":true},{"id":"o","name":"Old","archived":true}],
            "links":{"2026-09":["w"],"2026-12":["w"]},
            "completions":{"2026-09-03":["y","w"],"2026-12-01":["w"]}}"""
        val data = HabitJsonCodec.decode(v2, dec)
        assertEquals(listOf(Habit("w", "Water"), Habit("y", "Yoga"), Habit("o", "Old")), data.habits)
        assertEquals(listOf("w", "y"), data.linkedIds(YearMonth.of(2026, 9)))
        assertEquals(listOf("w"), data.linkedIds(YearMonth.of(2026, 10)))
        assertEquals(listOf("w"), data.linkedIds(dec))
        assertEquals(3, data.completions.size)
        assertEquals(listOf("o"), data.habits.map { it.id }.filter(data::isArchived)) // no month tracks it
    }

    @Test fun `006 R12 - the migration isn't done again for version 3`() {
        fun file(version: Int) =
            """{"version":$version,"habits":[{"id":"y","name":"Yoga"}],"links":{"2026-11":[]},"completions":{"2026-11-03":["y"]}}"""
        assertEquals(listOf("y"), HabitJsonCodec.decode(file(2), dec).linkedIds(nov))
        assertEquals(emptyList<String>(), HabitJsonCodec.decode(file(3), dec).linkedIds(nov))
    }

    @Test fun `006 R12 - version 1 files also keep the columns of their past months`() {
        val v1 = """{"version":1,"plans":{"2026-10":[{"id":"q","name":"Quran"}],"2026-11":[]},"completions":{"2026-11-03":["q"]}}"""
        assertEquals(listOf("q"), HabitJsonCodec.decode(v1, dec).linkedIds(nov))
        assertEquals(emptyList<String>(), HabitJsonCodec.decode(v1, dec).linkedIds(dec))
    }

    // ---- strictness (001 R19) -----------------------------------------------------------------

    @Test fun `newer versions are rejected rather than half-read`() {
        assertThrows(IllegalArgumentException::class.java) {
            HabitJsonCodec.decode("""{"version":99,"habits":[],"links":{},"completions":{}}""", dec)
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
            """{"version":3,"habits":[],"links":{"2026-12":["ghost"]},"completions":{}}""",
            """{"version":3,"habits":[{"id":"a"}],"links":{},"completions":{}}""",
        )) {
            assertThrows("input: $bad", Exception::class.java) { HabitJsonCodec.decode(bad, dec) }
        }
    }
}
