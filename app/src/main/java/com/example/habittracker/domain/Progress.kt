package com.example.habittracker.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * How one habit grew over one month: the line of Insights' chart and the numbers of its card (010 R1, R7, R8).
 * Worked out from the checkmarks, never stored.
 */
data class MonthProgress(
    val month: YearMonth,
    /** The running total at the end of each day drawn: [totals]`[0]` is day 1. Up to today, or the whole of a past
     *  month (R10). Today's tick counts at once (R9). */
    val totals: List<Int>,
    /** The days of the month, among those drawn, that were ticked. */
    val ticked: Set<Int>,
    /** Today in this month, or null when the month is over: then there is no gold dot (R20). */
    val today: LocalDate?,
    /** Days ticked among the finished days, and the finished days (005 R6, R1.2). */
    val done: Int,
    val finished: Int,
) {
    /** The month's length: the x axis's end, the y axis's top and the ceiling (R8, R11). */
    val days: Int get() = month.lengthOfMonth()

    /** The last day drawn, so where a perfect month would be now (R14). */
    val lastDay: Int get() = totals.size

    /** The line's last value: the number by the gold dot, or at the end of a past month (R9, R20). */
    val total: Int get() = totals.lastOrNull() ?: 0

    /** Month's own percentage (R7, 005 R6), or null before the 3rd of the month (R17). */
    val percentage: Int? get() = Progress.percentage(done, finished)

    /** The date the percentage starts, when it hasn't yet (R17). */
    val percentageFrom: LocalDate get() = month.atDay(Progress.FIRST_PERCENTAGE_DAY)
}

object Progress {
    /** The percentage starts on the 3rd: before, one finished day or none can only say 0 % or 100 % (010 R17). */
    const val FIRST_PERCENTAGE_DAY = 3

    /**
     * The one percentage of the app, Month's and Insights' (010 R7, AC6): days ticked ÷ finished days, rounded to a
     * whole number (005 R6). Null with fewer than two finished days, so on the 1st and the 2nd (010 R17).
     */
    fun percentage(done: Int, finished: Int): Int? =
        if (finished < FIRST_PERCENTAGE_DAY - 1) null else (100.0 * done / finished).roundToInt()

    /** The days of [month] that are over on [today]: none for a month to come, every day for a past one (005 R6). */
    fun finishedDays(month: YearMonth, today: LocalDate): Int {
        val current = YearMonth.from(today)
        return when {
            month < current -> month.lengthOfMonth()
            month == current -> today.dayOfMonth - 1
            else -> 0
        }
    }

    /** [id]'s progress in [month] on [today] (010 R1). A habit added mid-month counts from the 1st (002, 005 R10). */
    fun of(data: TrackerData, id: String, month: YearMonth, today: LocalDate): MonthProgress {
        val current = YearMonth.from(today)
        val drawn = when {
            month < current -> month.lengthOfMonth()
            month == current -> today.dayOfMonth
            else -> 0
        }
        val ticked = data.completions
            .filter { it.habitId == id && YearMonth.from(it.date) == month && it.date.dayOfMonth <= drawn }
            .mapTo(HashSet()) { it.date.dayOfMonth }
        var total = 0
        val totals = (1..drawn).map { day -> if (day in ticked) ++total else total }
        val finished = finishedDays(month, today)
        return MonthProgress(
            month = month,
            totals = totals,
            ticked = ticked,
            today = today.takeIf { month == current },
            done = ticked.count { it <= finished },
            finished = finished,
        )
    }
}
