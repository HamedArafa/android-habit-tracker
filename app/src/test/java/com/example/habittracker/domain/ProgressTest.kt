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

    @Test fun `010 AC1 011 R10 - each day up to yesterday is the number of days ticked so far, and nothing is drawn from today on`() {
        val p = Progress.of(data(dec, listOf(1, 3, 5)), "read", dec, dec.atDay(28))
        assertEquals(listOf(1, 1, 2, 2, 3), p.totals.take(5))
        assertEquals(List(22) { 3 }, p.totals.drop(5))
        assertEquals("days 1 to 27, none of 28 to 31", 27, p.totals.size)
        assertEquals(31, p.days)
    }

    @Test fun `010 AC2 011 R10 - 11 percent of 27 finished days, and ticking today moves neither the line nor the percentage`() {
        val before = Progress.of(data(dec, listOf(1, 3, 5)), "read", dec, dec.atDay(28))
        assertEquals(11, before.percentage)
        assertEquals(3 to 27, before.done to before.finished)
        assertEquals(3, before.total)
        val after = Progress.of(data(dec, listOf(1, 3, 5, 28)), "read", dec, dec.atDay(28))
        assertEquals(before, after.copy(ticked = before.ticked))
        assertEquals(3, after.total)
        assertEquals(11, after.percentage)
        assertEquals("the tick counts tomorrow", 4, Progress.of(data(dec, listOf(1, 3, 5, 28)), "read", dec, dec.atDay(29)).total)
    }

    @Test fun `010 R2 AC4 - a perfect month climbs one step a day and touches the ceiling on its last day`() {
        val p = Progress.of(data(dec, 1..19), "read", dec, dec.atDay(19))
        assertEquals((1..18).toList(), p.totals)
        assertEquals(100, p.percentage)
        val last = Progress.of(data(dec, 1..31), "read", dec.minusMonths(0), LocalDate.of(2027, 1, 1))
        assertEquals("on the ceiling once the month is over", last.days, last.total)
    }

    @Test fun `010 R2 - a missed day is flat`() {
        assertEquals(listOf(1, 2, 2, 2, 3), Progress.of(data(dec, listOf(1, 2, 5)), "read", dec, dec.atDay(6)).totals)
    }

    @Test fun `010 AC5 - a 28-day February ends at 28, a 31-day month at 31`() {
        assertEquals(28, Progress.of(data(feb, 1..28), "read", feb, LocalDate.of(2027, 3, 4)).days)
        assertEquals(28, Progress.of(data(feb, 1..28), "read", feb, LocalDate.of(2027, 3, 4)).total)
        assertEquals(31, Progress.of(data(dec, emptyList()), "read", dec, dec.atDay(4)).days)
    }

    @Test fun `010 AC8 011 R10 - no percentage on the 1st and the 2nd, nothing drawn on the 1st, the 1st's tick on the 2nd`() {
        val first = Progress.of(data(dec, listOf(1)), "read", dec, dec.atDay(1))
        assertNull(first.percentage)
        assertEquals("no finished day: no line, no dot, no label", emptyList<Int>(), first.totals)
        val second = Progress.of(data(dec, listOf(1)), "read", dec, dec.atDay(2))
        assertNull(second.percentage)
        assertEquals(listOf(1), second.totals)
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
        assertEquals(List(14) { 0 } + listOf(1, 2), p.totals)
        assertEquals(13, p.percentage) // 2 of 16
    }

    @Test fun `010 - ticks after today, from a clock moved back, are not drawn or counted`() {
        val p = Progress.of(data(dec, listOf(1, 3, 20)), "read", dec, dec.atDay(5))
        assertEquals(listOf(1, 1, 2, 2), p.totals)
        assertEquals(setOf(1, 3), p.ticked)
    }

    @Test fun `010 R17 - the one percentage starts with two finished days`() {
        assertNull(Progress.percentage(0, 0))
        assertNull(Progress.percentage(1, 1))
        assertEquals(50, Progress.percentage(1, 2))
        assertEquals(67, Progress.percentage(12, 18))
    }

    @Test fun `011 AC9 - a month not tracked has no point, a month tracked and never ticked is 0`() {
        val jun = YearMonth.of(2026, 6)
        val data = TrackerData(
            habits = listOf(read),
            links = mapOf(jun to listOf("read"), YearMonth.of(2026, 7) to emptyList(), YearMonth.of(2026, 8) to listOf("read")),
            completions = (1..10).map { Completion(jun.atDay(it), "read") }.toSet(),
        )
        val year = Year.of(data, "read", dec.atDay(19))
        val byMonth = year.months.associateBy { it.month.monthValue }
        assertEquals(false, byMonth.getValue(7).tracked)
        assertNull("July: a gap, not 0", byMonth.getValue(7).percentage)
        assertEquals(false, byMonth.getValue(7).beforeData)
        assertEquals(0, byMonth.getValue(8).percentage)
        assertEquals(33, byMonth.getValue(6).percentage)
        assertEquals("before June, the app had no data", listOf(true, true, true, true, true), year.months.take(5).map { it.beforeData })
    }

    @Test fun `011 R11 - the last 12 months end with the current one`() {
        assertEquals((1..12).map { YearMonth.of(2026, it) }, Year.months(dec.atDay(19)))
        assertEquals(YearMonth.of(2026, 4), Year.months(LocalDate.of(2027, 3, 5)).first())
    }

    @Test fun `011 R13 R15 - the current month leaves out today, and has no percentage on the 2nd`() {
        val p = Year.of(data(dec, 1..2), "read", dec.atDay(2)).current
        assertEquals(1 to 1, p.done to p.finished)
        assertNull(p.percentage)
        val q = Year.of(data(dec, 1..19), "read", dec.atDay(19)).current
        assertEquals(18 to 18, q.done to q.finished)
        assertEquals(100, q.percentage)
    }

    @Test fun `011 R8 - no month after any month, no percentage after any percentage`() {
        val items = listOf("a" to Rank(null, null), "b" to Rank(dec, null), "c" to Rank(dec, 0), "d" to Rank(YearMonth.of(2026, 11), 100))
        assertEquals(listOf("c", "b", "d", "a"), Ranking.sorted(items, { it.first }, { it.second }).map { it.first })
    }
}
