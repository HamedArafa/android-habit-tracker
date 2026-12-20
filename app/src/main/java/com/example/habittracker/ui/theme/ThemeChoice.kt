package com.example.habittracker.ui.theme

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The theme chosen in Settings (009 R16). [System] follows the phone, and is what a new install starts with. */
enum class ThemeChoice {
    System, Light, Dark;

    fun isDark(phoneIsDark: Boolean): Boolean = when (this) {
        System -> phoneIsDark
        Light -> false
        Dark -> true
    }

    companion object {
        /** An unknown or missing value, as on a new install, is [System]. */
        fun from(name: String?): ThemeChoice = entries.firstOrNull { it.name == name } ?: System
    }
}

/** Where the theme choice is kept. Apart from the habits' data, which it has nothing to do with. */
interface ThemeStore {
    fun read(): String?
    fun write(value: String)
}

/** A small preference file, read at once so the first frame already has the right theme (009, Notes). */
class PreferencesThemeStore(context: Context) : ThemeStore {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    override fun read(): String? = preferences.getString(KEY, null)
    override fun write(value: String) = preferences.edit { putString(KEY, value) }

    private companion object {
        const val KEY = "theme"
    }
}

/** The theme choice for the whole app: it applies at once, and is kept after the app is closed (009 R16). */
class ThemeSetting(private val store: ThemeStore) {
    private val _choice = MutableStateFlow(ThemeChoice.from(store.read()))
    val choice: StateFlow<ThemeChoice> = _choice.asStateFlow()

    fun choose(choice: ThemeChoice) {
        _choice.value = choice
        store.write(choice.name)
    }
}
