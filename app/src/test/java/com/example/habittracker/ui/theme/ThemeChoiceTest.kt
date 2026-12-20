package com.example.habittracker.ui.theme

import com.example.habittracker.R
import com.example.habittracker.ui.themeHint
import com.example.habittracker.ui.themeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The theme chosen in Settings (009 R16). */
class ThemeChoiceTest {
    private class MemoryThemeStore(var value: String? = null) : ThemeStore {
        override fun read() = value
        override fun write(value: String) {
            this.value = value
        }
    }

    @Test fun `009 AC7 - a new install starts on System, which follows the phone`() {
        val setting = ThemeSetting(MemoryThemeStore())
        assertEquals(ThemeChoice.System, setting.choice.value)
        assertTrue(setting.choice.value.isDark(phoneIsDark = true))
        assertFalse(setting.choice.value.isDark(phoneIsDark = false))
    }

    @Test fun `009 AC7 - Dark applies at once, whatever the phone uses, and is kept after a restart`() {
        val store = MemoryThemeStore()
        val setting = ThemeSetting(store)
        setting.choose(ThemeChoice.Dark)
        assertEquals(ThemeChoice.Dark, setting.choice.value)
        assertTrue(setting.choice.value.isDark(phoneIsDark = false))
        assertEquals(ThemeChoice.Dark, ThemeSetting(store).choice.value)

        setting.choose(ThemeChoice.Light)
        assertFalse(ThemeSetting(store).choice.value.isDark(phoneIsDark = true))
    }

    @Test fun `009 R16 - something unknown in the preferences is System`() {
        assertEquals(ThemeChoice.System, ThemeSetting(MemoryThemeStore("Sepia")).choice.value)
    }

    @Test fun `009 R16 - each choice says what it means, and System says what the phone uses now`() {
        assertEquals(R.string.theme_system_hint_light, themeHint(ThemeChoice.System, phoneIsDark = false))
        assertEquals(R.string.theme_system_hint_dark, themeHint(ThemeChoice.System, phoneIsDark = true))
        assertEquals(R.string.theme_light_hint, themeHint(ThemeChoice.Light, phoneIsDark = true))
        assertEquals(R.string.theme_dark_hint, themeHint(ThemeChoice.Dark, phoneIsDark = false))
        assertEquals(listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark), ThemeChoice.entries.map(::themeLabel))
    }
}
