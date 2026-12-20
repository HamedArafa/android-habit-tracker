package com.example.habittracker.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.net.toUri
import com.example.habittracker.MainActivity
import com.example.habittracker.R
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.ui.Screen
import com.example.habittracker.ui.todayFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Draws the Today widgets (007) and keeps them in step with the app. */
object TodayWidget {
    const val ACTION_TICK = "com.example.habittracker.widget.TICK"
    const val ACTION_NEW_DAY = "com.example.habittracker.widget.NEW_DAY"
    const val EXTRA_HABIT = "habit"
    const val EXTRA_DAY = "day"
    const val EXTRA_DONE = "done"

    /** The width and height that a launcher reports when it reports nothing: the first size, 4 × 2 (007 R10). */
    private const val DEFAULT_WIDTH_DP = 250
    private const val DEFAULT_HEIGHT_DP = 110

    private val dayFormat = DateTimeFormatter.ofPattern("EEE d")
    private val layouts = mapOf(
        2 to R.layout.widget_today_2,
        3 to R.layout.widget_today_3,
        4 to R.layout.widget_today_4,
        5 to R.layout.widget_today_5,
    )

    /**
     * Redraws the widgets whenever the data or the day changes, while the app's process runs (007 R6, R3). When
     * it doesn't run, a change can only come from the widget itself, or from the new day's alarm.
     */
    fun follow(context: Context, repository: HabitRepository, scope: CoroutineScope) {
        scope.launch {
            combine(repository.state, todayFlow(Clock.systemDefaultZone(), 30_000)) { state, today -> state to today }
                .distinctUntilChanged()
                .collect { (state, today) -> refresh(context, state, today) }
        }
    }

    fun refresh(context: Context, state: RepositoryState, today: LocalDate) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val content = TodayWidgetModel.content(state, today)
        for (id in ids) manager.updateAppWidget(id, views(context, manager, id, content))
        // The tiles are read again by TodayWidgetService. Deprecated with setRemoteAdapter, see there.
        @Suppress("DEPRECATION")
        manager.notifyAppWidgetViewDataChanged(ids, R.id.tiles)
        scheduleNewDay(context, today)
    }

    private fun views(context: Context, manager: AppWidgetManager, id: Int, content: TodayWidgetContent): RemoteViews {
        val options = manager.getAppWidgetOptions(id)
        // In portrait, which is how a home screen is mostly used, the widget is its narrowest and tallest.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
        return when (content) {
            is TodayWidgetContent.Empty -> emptyViews(context, content, height)
            is TodayWidgetContent.Loading -> tileViews(context, id, content.day, width)
            is TodayWidgetContent.Tiles -> tileViews(context, id, content.day, width)
        }
    }

    private fun tileViews(context: Context, id: Int, day: LocalDate, width: Int): RemoteViews {
        val dayText = day.format(dayFormat)
        val title = if (TodayWidgetModel.hasShortTitle(width)) dayText else context.getString(R.string.today_title, dayText)
        return RemoteViews(context.packageName, layouts.getValue(TodayWidgetModel.tilesPerRow(width))).apply {
            setTextViewText(R.id.title_row, title)
            setContentDescription(R.id.title_row, context.getString(R.string.widget_title_description, title, context.getString(R.string.app_name)))
            setOnClickPendingIntent(R.id.title_row, openApp(context, Screen.Month))
            // One adapter per widget, or two widgets of different sizes would share one.
            val adapter = Intent(context, TodayWidgetService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .setData("habittracker://today-widget/$id".toUri())
            @Suppress("DEPRECATION") // RemoteCollectionItems needs Android 12; this works on every version.
            setRemoteAdapter(R.id.tiles, adapter)
            setPendingIntentTemplate(R.id.tiles, tickTemplate(context))
        }
    }

    private fun emptyViews(context: Context, content: TodayWidgetContent.Empty, height: Int): RemoteViews {
        val (text, screen) = when (content.reason) {
            EmptyReason.NoHabits -> context.getString(R.string.create_first_habit) to Screen.Month
            EmptyReason.NoneTracked ->
                context.getString(R.string.track_habits_for, content.month.format(DateTimeFormatter.ofPattern("MMMM"))) to Screen.MonthHabits
            EmptyReason.LoadFailed -> context.getString(R.string.widget_load_failed, context.getString(R.string.app_name)) to Screen.Month
        }
        return RemoteViews(context.packageName, R.layout.widget_empty).apply {
            setTextViewText(R.id.empty_text, text)
            setViewVisibility(R.id.empty_emblem, if (TodayWidgetModel.showsEmblem(height)) android.view.View.VISIBLE else android.view.View.GONE)
            setContentDescription(android.R.id.background, text)
            setOnClickPendingIntent(android.R.id.background, openApp(context, screen))
        }
    }

    /** Opens the app afresh, on the current month, at [screen] (007 R8, R9). */
    private fun openApp(context: Context, screen: Screen): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SCREEN, screen.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(context, screen.ordinal, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Each tile fills in its habit, its day and what the tap makes of it (007 R4). */
    private fun tickTemplate(context: Context): PendingIntent {
        val intent = Intent(context, TodayWidgetProvider::class.java).setAction(ACTION_TICK)
        // Mutable, so that each tile can fill in its own extras.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
    }

    /**
     * Wakes the widgets at midnight, also when the app isn't running (007 R3). A plain alarm could wait for hours
     * while the phone sleeps (Doze), and the widget showed yesterday until the app was opened, so this one may wake
     * the phone, once a night, for a moment. It needs no permission: Android may still move it by a few minutes.
     * A restart or an update of the app clears it; the widget sets it again then (TodayWidgetProvider).
     */
    private fun scheduleNewDay(context: Context, today: LocalDate) {
        val midnight = TodayWidgetModel.nextDayStarts(today, ZoneId.systemDefault())
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnight, newDayIntent(context))
    }

    fun cancelNewDay(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(newDayIntent(context))

    private fun newDayIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        1,
        Intent(context, TodayWidgetProvider::class.java).setAction(ACTION_NEW_DAY),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
