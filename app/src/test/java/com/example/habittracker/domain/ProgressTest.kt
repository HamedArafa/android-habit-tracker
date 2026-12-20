package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** How a habit grows over a month: the PM's rules (010 R1, R2, R7, R11, R17). */
class ProgressTest {
    private val dec = YearMonth.of(2026, 12)
    private val feb = YearMonth.of(2027, 2)
    private val read = Habit("read", "Read")

    private fun data(month: YearMonth, days: Iterable<Int>) = TrackerData(
        habits = listOf(read),
        links = mapOf(month to listOf("read")),
        completions = days.map { Completion(month.atDay(it), "read") }.toSet(),
    )

    @Test fun `010 AC1 - each day up to today is the number of days ticked so far, and nothing is drawn after today`() {
        val p = Progress.of(data(dec, listOf(1, 3, 5)), "read", dec, dec.atDay(28))
        assertEquals(listOf(1, 1, 2, 2, 3), p.totals.take(5))
        assertEquals(List(23) { 3 }, p.totals.drop(5))
        assertEquals("days 1 to 28, none of 29 to 31", 28, p.totals.size)
        assertEquals(31, p.days)
    }

    @Test fun `010 AC2 - 11 percent of 27 finished days, and ticking today moves the line but not the percentage`() {
        val before = Progress.of(data(dec, listOf(1, 3, 5)), "read", dec, dec.atDay(28))
        assertEquals(11, before.percentage)
        assertEquals(3 to 27, before.done to before.finished)
        assertEquals(3, before.total)
        val after = Progress.of(data(dec, listOf(1, 3, 5, 28)), "read", dec, dec.atDay(28))
        assertEquals(4, after.total)
        assertEquals(11, after.percentage)
    }

    @Test fun `010 R2 AC4 - a perfect month climbs one step a day and touches the ceiling on its last day`() {
        val p = Progress.of(data(dec, 1..19), "read", dec, dec.atDay(19))
        assertEquals((1..19).toList(), p.totals)
        assertEquals(100, p.percentage)
        val last = Progress.of(data(dec, 1..31), "read", dec, dec.atDay(31))
        assertEquals("on the ceiling", last.days, last.total)
    }

    @Test fun `010 R2 - a missed day is flat`() {
        assertEquals(listOf(1, 2, 2, 2, 3), Progress.of(data(dec, listOf(1, 2, 5)), "read", dec, dec.atDay(5)).totals)
    }

    @Test fun `010 AC5 - a 28-day February ends at 28, a 31-day month at 31`() {
        assertEquals(28, Progress.of(data(feb, 1..28), "read", feb, LocalDate.of(2027, 3, 4)).days)
        assertEquals(28, Progress.of(data(feb, 1..28), "read", feb, LocalDate.of(2027, 3, 4)).total)
        assertEquals(31, Progress.of(data(dec, emptyList()), "read", dec, dec.atDay(4)).days)
    }

    @Test fun `010 AC8 - no percentage on the 1st and the 2nd, while the line already shows their ticks`() {
        val first = Progress.of(data(dec, listOf(1)), "read", dec, dec.atDay(1))
        assertNull(first.percentage)
        assertEquals(listOf(1), first.totals)
        val second = Progress.of(data(dec, listOf(1)), "read", dec, dec.atDay(2))
        assertNull(second.percentage)
        assertEquals(listOf(1, 1), second.totals)
        assertEquals(dec.atDay(3), second.percentageFrom)
        val third = Progress.of(data(dec, listOf(1)), "read", dec, dec.atDay(3))
        assertEquals(50, third.percentage)
        assertEquals(1 to 2, third.done to third.finished)
    }

    @Test fun `010 R20 - a past month is drawn whole, counts all its days, and has no today`() {
        val nov = YearMonth.of(2026, 11)
        val p = Progress.of(data(nov, (1..30).filter { it % 5 != 0 }), "read", nov, dec.atDay(19))
        assertEquals(30, p.totals.size)
        assertEquals(24, p.total)
        assertEquals(80, p.percentage)
        assertNull(p.today)
    }

    @Test fun `010 edge - a habit added mid-month counts all finished days, as Month's percentage does`() {
        val p = Progress.of(data(dec, listOf(15, 16)), "read", dec, dec.atDay(17))
        assertEquals(List(14) { 0 } + listOf(1, 2, 2), p.totals)
        assertEquals(13, p.percentage) // 2 of 16
    }

    @Test fun `010 - ticks after today, from a clock moved back, are not drawn or counted`() {
        val p = Progress.of(data(dec, listOf(1, 3, 20)), "read", dec, dec.atDay(4))
        assertEquals(listOf(1, 1, 2, 2), p.totals)
        assertEquals(setOf(1, 3), p.ticked)
    }

    @Test fun `010 R17 - the one percentage starts with two finished days`() {
        assertNull(Progress.percentage(0, 0))
        assertNull(Progress.percentage(1, 1))
        assertEquals(50, Progress.percentage(1, 2))
        assertEquals(67, Progress.percentage(12, 18))
    }
}
