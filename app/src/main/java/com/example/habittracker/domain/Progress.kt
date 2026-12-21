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
    /** The running total at the end of each day drawn: [totals]`[0]` is day 1. Up to yesterday, or the whole of a
     *  past month (010 R10). Today is left out, so ticking it changes nothing until midnight (011, TL's change). */
    val totals: List<Int>,
    /** The days of the month, among those drawn, that were ticked. */
    val ticked: Set<Int>,
    /** Today in this month, or null when the month is over: then there is no gold dot (R20). The dot sits on
     *  yesterday, the last day drawn; on the 1st nothing is drawn yet. */
    val today: LocalDate?,
    /** Days ticked among the finished days, and the finished days (005 R6, R1.2). */
    val done: Int,
    val finished: Int,
) {
    /** The month's length: the x axis's end, the y axis's top and the ceiling (R8, R11). */
    val days: Int get() = month.lengthOfMonth()

    /** The last day drawn: the finished days, the " / 18" by the gold dot (011 R10). */
    val lastDay: Int get() = totals.size

    /** The line's last value: the days ticked before today, by the gold dot, or at the end of a past month (011 R10). */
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
        // Up to yesterday: today doesn't count until it's over (011, the TL's change to 010 R9).
        val drawn = finishedDays(month, today)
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

/**
 * One month of a habit's year (011 R14, R15): whether the month tracked it, and its ticks among the month's finished
 * days. A past month counts every day; the current one leaves out today, as Month does (005 R6).
 */
data class MonthPoint(
    val month: YearMonth,
    /** The month links the habit (006 R9). A month that doesn't has no point: a dash, not 0 % (R15). */
    val tracked: Boolean,
    /** The month is before the app's first data: blank, with no dash (R15). */
    val beforeData: Boolean,
    /** Ticks among the finished days, only counted in a month that tracked the habit. */
    val done: Int,
    val finished: Int,
    /** The month's goal for the habit, only in a month that tracked it (012 R5, R17). */
    val goal: Goal? = null,
) {
    /** The point's height; null when not tracked, or for the current month on its 1st and 2nd (R15, 010 R17). */
    val percentage: Int? get() = if (tracked) Progress.percentage(done, finished) else null
}

/** A habit over the last 12 months, or 6 (014 R12), the current one last (011 R11, R13). */
data class YearProgress(val months: List<MonthPoint>) {
    val current: MonthPoint get() = months.last()
    private val tracked: List<MonthPoint> get() = months.filter { it.tracked }

    val trackedMonths: Int get() = tracked.size

    /** month(habit) of R8: the last of these months that tracked it, or null if none did. */
    val lastTracked: MonthPoint? get() = tracked.lastOrNull()

    /**
     * The month whose figure the card shows beside the name (013 R1): this month when it tracks the habit, so far and
     * without today, else the last month that did, all its days. The cards are sorted by the same (R8). Its
     * percentage is null on the 1st and 2nd of this month (013 R3), and there is no 12 months' total any more.
     */
    val figure: MonthPoint? get() = lastTracked

    /** The figure's percentage, the label of its point on the chart. */
    val percentage: Int? get() = figure?.percentage

    /**
     * One line per goal on the chart (012 R17, R41), numbered by when it first appears in a tracked month; the
     * months with no goal are a line too ([GoalLine.goal] null). A habit with one goal, or none, has one line.
     */
    val lines: List<GoalLine> by lazy {
        tracked.groupBy { it.goal?.id }.values.map { points -> GoalLine(0, points.first().goal, points.map { it.month }) }
            .sortedBy { it.months.first() }.mapIndexed { index, line -> line.copy(index = index) }
    }

    /** The line [month] is on, or null when it wasn't tracked. */
    fun lineOf(month: YearMonth): GoalLine? = lines.firstOrNull { month in it.months }

    /** This month's goal, when it tracks the habit with one (012 R40). */
    val goalNow: Goal? get() = current.takeIf { it.tracked }?.goal

    /**
     * The first month of the run at this month's goal, when the run ends inside the 12 months at a tracked month with
     * another goal or none (012 R40, U3). Months not tracked don't end it. Null: show the goal alone, or nothing.
     */
    val goalSince: YearMonth? get() {
        val goal = goalNow ?: return null
        var start = current.month
        for (point in months.dropLast(1).asReversed()) {
            if (!point.tracked) continue
            if (point.goal?.id != goal.id) return start
            start = point.month
        }
        return null
    }
}

/**
 * A goal's line over the 12 months (012 R41): [index] from 0 in order of first appearance, [goal] null for the
 * months with no goal (labelled with the habit's name), [months] the tracked months at it, oldest first.
 */
data class GoalLine(val index: Int, val goal: Goal?, val months: List<YearMonth>) {
    /** Runs of months that follow each other, for the legend: "May–Jul, Oct" (012 R42). */
    val runs: List<ClosedRange<YearMonth>> get() = months.fold(mutableListOf<ClosedRange<YearMonth>>()) { runs, month ->
        val last = runs.lastOrNull()
        if (last != null && last.endInclusive.plusMonths(1) == month) runs[runs.size - 1] = last.start..month else runs += month..month
        runs
    }
}

/** What R8 sorts by: month(habit), percentage(habit), then the name. */
data class Rank(val month: YearMonth?, val percentage: Int?)

object Year {
    /** The months the year view shows: the last [count], ending with [today]'s (011 R11; 6 on "6 months", 014 R12). */
    fun months(today: LocalDate, count: Int = 12): List<YearMonth> {
        val current = YearMonth.from(today)
        return (count - 1 downTo 0).map { current.minusMonths(it.toLong()) }
    }

    /**
     * [id]'s last [count] months on [today] (R11 to R15; 6 months is the same over half the span, 014 R12). Work it out
     * once per state: it reads every checkmark of [id].
     */
    fun of(data: TrackerData, id: String, today: LocalDate, first: YearMonth? = firstMonth(data), count: Int = 12): YearProgress {
        val ticks: Map<YearMonth, Set<Int>> = data.completions.filter { it.habitId == id }
            .groupBy({ YearMonth.from(it.date) }, { it.date.dayOfMonth }).mapValues { it.value.toSet() }
        return YearProgress(months(today, count).map { month ->
            val tracked = data.isLinked(month, id)
            val finished = Progress.finishedDays(month, today)
            MonthPoint(
                month = month,
                tracked = tracked,
                beforeData = first == null || month < first,
                done = if (tracked) ticks[month].orEmpty().count { it <= finished } else 0,
                finished = finished,
                goal = if (tracked) data.goalOf(month, id) else null,
            )
        })
    }

    /** The month of the app's first data: its first month with habits or with a checkmark (R15). */
    fun firstMonth(data: TrackerData): YearMonth? =
        (data.links.keys + data.completions.map { YearMonth.from(it.date) }).minOrNull()
}

object Ranking {
    /** Names as the phone's language sorts them: case and accents ignored, Arabic by its alphabet (011 R8.3). */
    fun names(locale: java.util.Locale = java.util.Locale.getDefault()): Comparator<String> {
        val collator = java.text.Collator.getInstance(locale).apply { strength = java.text.Collator.PRIMARY }
        return Comparator { a, b -> collator.compare(a, b) }
    }

    /**
     * R8's order, each rule deciding a tie of the one before: (1) the last month tracked, most recent first; (2) the
     * percentage in that month, highest first, none after any; (3) the name.
     */
    fun <T> sorted(items: List<T>, name: (T) -> String, rank: (T) -> Rank, names: Comparator<String> = names()): List<T> {
        val ranks = items.associateWith(rank)
        return items.sortedWith(
            compareByDescending<T> { ranks.getValue(it).month }
                .thenByDescending { ranks.getValue(it).percentage ?: -1 }
                .thenBy(names, name),
        )
    }
}
