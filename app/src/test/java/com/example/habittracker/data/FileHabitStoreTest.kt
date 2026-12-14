package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.YearMonth

class FileHabitStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val data = TrackerData(
        habits = listOf(Habit("a", "Quran")),
        links = mapOf(YearMonth.of(2026, 12) to listOf("a")),
        completions = setOf(Completion(LocalDate.of(2026, 12, 1), "a")),
    )

    @Test fun `missing file loads as empty`() = runTest {
        assertEquals(TrackerData(), FileHabitStore(folder.root.resolve("habits.json")).load())
    }

    @Test fun `saved data survives a new store instance`() = runTest {
        val file = folder.root.resolve("habits.json")
        FileHabitStore(file).save(data)
        assertEquals(data, FileHabitStore(file).load())
    }

    @Test fun `saving twice overwrites and leaves no temp file`() = runTest {
        val file = folder.root.resolve("habits.json")
        val store = FileHabitStore(file)
        store.save(data)
        store.save(TrackerData())
        assertEquals(TrackerData(), store.load())
        assertEquals(listOf("habits.json"), folder.root.list()!!.toList())
    }

    @Test fun `corrupt file is moved aside not deleted and load returns empty`() = runTest {
        val file = folder.root.resolve("habits.json")
        file.writeText("{ this is not json")
        assertEquals(TrackerData(), FileHabitStore(file).load())
        assertFalse(file.exists())
        val kept = folder.root.listFiles()!!.single()
        assertTrue(kept.name.startsWith("habits.json.corrupt-"))
        assertEquals("{ this is not json", kept.readText())
    }

    @Test fun `file from a newer app version is quarantined not overwritten`() = runTest {
        val file = folder.root.resolve("habits.json")
        val future = """{"version":99,"habits":[],"links":{},"completions":{}}"""
        file.writeText(future)
        val store = FileHabitStore(file)
        assertEquals(TrackerData(), store.load())
        assertEquals(future, folder.root.listFiles()!!.single { it.name.contains("corrupt") }.readText())
    }
}
