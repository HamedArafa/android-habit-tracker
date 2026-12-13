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
    private fun roundTrip(data: TrackerData) = HabitJsonCodec.decode(HabitJsonCodec.encode(data))

    @Test fun `empty data round-trips`() {
        assertEquals(TrackerData(), roundTrip(TrackerData()))
    }

    @Test fun `full data round-trips including unicode and quotes`() {
        val data = TrackerData(
            plans = mapOf(
                YearMonth.of(2026, 11) to listOf(Habit("a", "جماعة الفجر"), Habit("b", "say \"hi\" \\ \n")),
                YearMonth.of(2026, 12) to listOf(Habit("a", "project 1H")),
            ),
            completions = setOf(
                Completion(LocalDate.of(2026, 11, 30), "a"),
                Completion(LocalDate.of(2026, 12, 1), "a"),
                Completion(LocalDate.of(2026, 12, 1), "b"),
            ),
        )
        assertEquals(data, roundTrip(data))
    }

    @Test fun `an explicitly empty month stays empty and distinct from a missing one`() {
        val data = TrackerData(plans = mapOf(YearMonth.of(2026, 12) to emptyList()))
        assertEquals(data, roundTrip(data))
    }

    @Test fun `encoding is deterministic`() {
        val a = TrackerData(completions = setOf(Completion(LocalDate.of(2026, 1, 2), "x"), Completion(LocalDate.of(2026, 1, 1), "y")))
        val b = TrackerData(completions = setOf(Completion(LocalDate.of(2026, 1, 1), "y"), Completion(LocalDate.of(2026, 1, 2), "x")))
        assertEquals(HabitJsonCodec.encode(a), HabitJsonCodec.encode(b))
    }

    @Test fun `newer versions are rejected rather than half-read`() {
        assertThrows(IllegalArgumentException::class.java) {
            HabitJsonCodec.decode("""{"version":99,"plans":{},"completions":{}}""")
        }
    }

    @Test fun `malformed input is rejected`() {
        for (bad in listOf(
            "", "not json", "[]", "{}",
            """{"version":1,"plans":{"2026-13":[]},"completions":{}}""",
            """{"version":1,"plans":{},"completions":{"2026-02-30":["a"]}}""",
            """{"version":1,"plans":{"2026-12":[{"id":"a"}]},"completions":{}}""",
        )) {
            assertThrows("input: $bad", Exception::class.java) { HabitJsonCodec.decode(bad) }
        }
    }
}
