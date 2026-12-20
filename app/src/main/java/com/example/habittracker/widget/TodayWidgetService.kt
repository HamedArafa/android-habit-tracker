package com.example.habittracker.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.habittracker.HabitTrackerApp
import com.example.habittracker.R
import com.example.habittracker.data.RepositoryState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/** The tiles of the Today widget, read from the same data as the app (007 R1, R6). */
class TodayWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = TilesFactory(applicationContext)
}

private class TilesFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {
    private var day: LocalDate = LocalDate.now()
    private var tiles: List<TodayTile> = emptyList()

    override fun onCreate() = Unit

    /** Called on a background thread, where waiting is allowed. */
    override fun onDataSetChanged() {
        val repository = (context as HabitTrackerApp).repository
        runBlocking { withTimeoutOrNull(4_000) { repository.state.first { it !is RepositoryState.Loading } } }
        val today = LocalDate.now()
        day = today
        tiles = (TodayWidgetModel.content(repository.state.value, today) as? TodayWidgetContent.Tiles)?.tiles.orEmpty()
    }

    override fun getCount(): Int = tiles.size

    override fun getViewAt(position: Int): RemoteViews? {
        val tile = tiles.getOrNull(position) ?: return null
        // A tile with a goal has the name on one line and the goal under it (012 R38).
        val layout = when {
            tile.goal != null && tile.done -> R.layout.widget_tile_done_goal
            tile.goal != null -> R.layout.widget_tile_open_goal
            tile.done -> R.layout.widget_tile_done
            else -> R.layout.widget_tile_open
        }
        return RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.tile_name, tile.name)
            tile.goal?.let { setTextViewText(R.id.tile_goal, it) }
            // TalkBack reads the state with the words of the banner (007 R13), the goal after the name (012 R38).
            val heard = tile.goal?.let { context.getString(R.string.name_goal_a11y, tile.name, it) } ?: tile.name
            setContentDescription(R.id.tile, context.getString(if (tile.done) R.string.widget_tile_done else R.string.widget_tile_open, heard))
            setOnClickFillInIntent(
                R.id.tile,
                Intent()
                    .putExtra(TodayWidget.EXTRA_HABIT, tile.id)
                    // The day on screen, so a tap just before midnight counts for it (007, edge cases).
                    .putExtra(TodayWidget.EXTRA_DAY, day.toEpochDay())
                    .putExtra(TodayWidget.EXTRA_DONE, !tile.done),
            )
        }
    }

    override fun getLoadingView(): RemoteViews? = null

    /** Ticked and not ticked, each with and without a goal (012 R38). */
    override fun getViewTypeCount(): Int = 4

    override fun getItemId(position: Int): Long = tiles.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    override fun onDestroy() = Unit
}
