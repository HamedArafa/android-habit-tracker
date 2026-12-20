package com.example.habittracker.widget

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/** One habit of the Today widget (007 R1, R2). */
data class TodayTile(val id: String, val name: String, val done: Boolean, val goal: String? = null)

/** What the Today widget shows. Worked out from the data alone, so it can be tested without a phone. */
sealed interface TodayWidgetContent {
    /** The data hasn't been read yet: only the title shows. */
    data class Loading(val day: LocalDate) : TodayWidgetContent

    /** The habits that the current month tracks, in its column order (007 R1). */
    data class Tiles(val day: LocalDate, val tiles: List<TodayTile>) : TodayWidgetContent

    /** Nothing to tick: the whole widget opens the app where that is fixed (007 R8). */
    data class Empty(val reason: EmptyReason, val month: YearMonth) : TodayWidgetContent
}

enum class EmptyReason {
    /** "Create your first habit": opens Month. */
    NoHabits,

    /** "Track habits for December": opens December habits. */
    NoneTracked,

    /** "Open وقل اعملوا to see your habits": opens Month, with its error and Retry. */
    LoadFailed,
}

object TodayWidgetModel {
    /** Where a tile is about this wide, and at least two are in a row (007 R10). */
    private const val TILE_DP = 100
    private const val GAP_DP = 8
    private const val SIDES_DP = 24
    const val MAX_TILES_PER_ROW = 5

    /** Below this width, about two cells, the title is only the day: "Sat 19" (007 R10). */
    private const val SHORT_TITLE_BELOW_DP = 200

    /** Below this height the emblem of the empty states is left out, so the line has the room (007 R8). */
    private const val EMBLEM_FROM_HEIGHT_DP = 140

    fun content(state: RepositoryState, today: LocalDate): TodayWidgetContent {
        val month = YearMonth.from(today)
        val data = when (state) {
            RepositoryState.Loading -> return TodayWidgetContent.Loading(today)
            RepositoryState.LoadFailed -> return TodayWidgetContent.Empty(EmptyReason.LoadFailed, month)
            is RepositoryState.Loaded -> state.data
        }
        val habits = data.habitsFor(month)
        return when {
            data.habits.isEmpty() -> TodayWidgetContent.Empty(EmptyReason.NoHabits, month)
            habits.isEmpty() -> TodayWidgetContent.Empty(EmptyReason.NoneTracked, month)
            else -> {
                val done = data.completedOn(today)
                TodayWidgetContent.Tiles(today, habits.map { TodayTile(it.id, it.name, it.id in done, data.goalOf(month, it.id)?.written) })
            }
        }
    }

    /**
     * Tiles in a row for a widget [widthDp] wide: 2 at two and three cells, 3 at four, 4 at five (007 R10). The
     * size of a cell depends on the phone, so it goes by width: as many tiles of about [TILE_DP] as fit.
     */
    fun tilesPerRow(widthDp: Int): Int =
        ((widthDp - SIDES_DP + GAP_DP) / (TILE_DP + GAP_DP).toFloat()).roundToInt().coerceIn(2, MAX_TILES_PER_ROW)

    /** When the day after [today] starts on the phone's clock, in milliseconds: the widget's alarm (007 R3). */
    fun nextDayStarts(today: LocalDate, zone: ZoneId): Long =
        today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun hasShortTitle(widthDp: Int): Boolean = widthDp < SHORT_TITLE_BELOW_DP

    fun showsEmblem(heightDp: Int): Boolean = heightDp >= EMBLEM_FROM_HEIGHT_DP

    /**
     * A tap on a tile: ticks [id] on [day], the day the widget showed, or unticks it (007 R4). It goes through
     * the same rules as the grid, so it is refused for a habit that the month no longer tracks, and for a day
     * that can't be changed any more (007 R5, 004 R4).
     */
    fun tick(repository: HabitRepository, today: LocalDate, day: LocalDate, id: String, done: Boolean): HabitError? =
        repository.apply { HabitRules.setCompleted(it, today, day, id, done) }
}
