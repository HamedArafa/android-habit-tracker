package com.example.habittracker

import android.app.Application
import com.example.habittracker.data.FileHabitStore
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/**
 * Owns the repository for the whole process. Its scope is an application scope (not the
 * ViewModel's), so a save started right before the user leaves the screen still completes.
 */
class HabitTrackerApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: HabitRepository by lazy {
        HabitRepository(store = FileHabitStore(File(filesDir, "habits.json")), scope = scope)
    }

    override fun onCreate() {
        super.onCreate()
        // A change in the app shows on the home screen at once (007 R6).
        TodayWidget.follow(this, repository, scope)
    }
}
