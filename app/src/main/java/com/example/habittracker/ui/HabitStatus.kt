package com.example.habittracker.ui

import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth

/** How a habit relates to the current month, for its row's subtitle (003 R5, R9). The UI words it. */
sealed interface HabitStatus {
    /** Linked this month: ticked on [done] of the [daysSoFar] days up to today. */
    data class Tracking(val done: Int, val daysSoFar: Int) : HabitStatus
    /** Removed from this month, with checkmarks kept for when it's added again. */
    data class OffKept(val checkmarks: Int) : HabitStatus
    data class LastTracked(val month: YearMonth) : HabitStatus
    data object NeverTracked : HabitStatus
}

internal fun TrackerData.statusOf(id: String, today: LocalDate): HabitStatus {
    val month = YearMonth.from(today)
    val checkmarks = checkmarks(id, month, until = today)
    return when {
        isLinked(month, id) -> HabitStatus.Tracking(checkmarks, today.dayOfMonth)
        checkmarks > 0 -> HabitStatus.OffKept(checkmarks)
        else -> lastTrackedBefore(month, id)?.let { HabitStatus.LastTracked(it) } ?: HabitStatus.NeverTracked
    }
}

data class HabitRow(val habit: Habit, val status: HabitStatus) {
    /** In the current month, so it can't be archived (003 R14). */
    val inUse: Boolean get() = status is HabitStatus.Tracking
}
