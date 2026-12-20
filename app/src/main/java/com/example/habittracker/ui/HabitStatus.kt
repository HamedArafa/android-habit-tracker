package com.example.habittracker.ui

import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth

/** How a habit relates to one month, for its row's subtitle (003 R5, R9). The UI words it. */
sealed interface HabitStatus {
    /** Tracked in the month: ticked on [done] of its [days] days, up to today. */
    data class Tracking(val done: Int, val days: Int) : HabitStatus
    /** Not tracked in the month, with checkmarks kept for when it's added again (006 R8). */
    data class OffKept(val checkmarks: Int) : HabitStatus
    /** The latest month that tracks it or has its checkmarks (006 R5). */
    data class LastTracked(val month: YearMonth) : HabitStatus
    data object NeverTracked : HabitStatus
}

/** [month] is the current month, or a past one that is being edited (004 R6). */
internal fun TrackerData.statusOf(id: String, month: YearMonth, today: LocalDate): HabitStatus {
    val current = YearMonth.from(today)
    val checkmarks = checkmarks(id, month, until = today)
    return when {
        isLinked(month, id) ->
            HabitStatus.Tracking(checkmarks, if (month == current) today.dayOfMonth else month.lengthOfMonth())
        checkmarks > 0 -> HabitStatus.OffKept(checkmarks)
        // In any month: seen from a past one, that can be a later month, the current one included.
        else -> lastTrackedBefore(current.plusMonths(1), id)?.let { HabitStatus.LastTracked(it) }
            ?: HabitStatus.NeverTracked
    }
}

/** [lastMonth]: before the current month, the last that tracked the habit or has its checkmarks (011 R20). */
data class HabitRow(val habit: Habit, val status: HabitStatus, val lastMonth: YearMonth? = null)
