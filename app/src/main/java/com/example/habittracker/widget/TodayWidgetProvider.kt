package com.example.habittracker.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.habittracker.HabitTrackerApp
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/** The Today widget (007): taps on tiles, the new day, and the widget being placed or resized. */
class TodayWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            TodayWidget.ACTION_TICK -> tick(context, intent)
            // After a restart or an update the midnight alarm is gone: redrawing sets it again.
            TodayWidget.ACTION_NEW_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                refreshLater(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshLater(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refreshLater(context)

    override fun onDisabled(context: Context) = TodayWidget.cancelNewDay(context)

    private fun tick(context: Context, intent: Intent) {
        val id = intent.getStringExtra(TodayWidget.EXTRA_HABIT) ?: return
        if (!intent.hasExtra(TodayWidget.EXTRA_DAY)) return
        val day = LocalDate.ofEpochDay(intent.getLongExtra(TodayWidget.EXTRA_DAY, 0))
        val done = intent.getBooleanExtra(TodayWidget.EXTRA_DONE, true)
        inBackground(context) { repository ->
            TodayWidgetModel.tick(repository, LocalDate.now(), day, id, done)
            // Android may stop the process soon after this receiver ends, so the tick must be on disk first (007 R7).
            withTimeoutOrNull(SAVE_TIMEOUT_MS) { repository.awaitSaved() }
        }
    }

    private fun refreshLater(context: Context) = inBackground(context) {}

    /** Runs [work] once the data has loaded, then redraws the widgets. All of it within a receiver's 10 seconds. */
    private fun inBackground(context: Context, work: suspend (HabitRepository) -> Unit) {
        val app = context.applicationContext as HabitTrackerApp
        val pending = goAsync()
        app.scope.launch {
            try {
                val repository = app.repository
                withTimeoutOrNull(LOAD_TIMEOUT_MS) { repository.state.first { it !is RepositoryState.Loading } }
                work(repository)
                TodayWidget.refresh(app, repository.state.value, LocalDate.now())
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 4_000L
        const val SAVE_TIMEOUT_MS = 4_000L
    }
}
