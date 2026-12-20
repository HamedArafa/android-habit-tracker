package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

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

    // ---- v1 upgrade keeps a backup (002 R19, AC16) --------------------------------------------

    /** A v1 file with Arabic text and odd spacing, so "byte-identical" means something. */
    private val v1Bytes = ("{\"version\":1,  \"plans\":{\"2026-11\":[{\"id\":\"q\",\"name\":\"حزب القران\"}]," +
        "\"2026-12\":[{\"id\":\"q\",\"name\":\"Quran\"}]},\n\"completions\":{\"2026-11-03\":[\"q\"]}}\n")
        .toByteArray(Charsets.UTF_8)

    private fun v1Store(): Pair<java.io.File, FileHabitStore> {
        val file = folder.root.resolve("habits.json")
        file.writeBytes(v1Bytes)
        return file to FileHabitStore(file)
    }

    @Test fun `002 AC16 - loading a v1 file creates a byte-identical habits v1 json`() = runTest {
        val (_, store) = v1Store()
        val loaded = store.load()
        assertEquals(listOf("Quran"), loaded.habitsFor(YearMonth.of(2026, 12)).map { it.name })
        assertEquals(folder.root.resolve("habits.v1.json"), store.v1Backup)
        assertArrayEquals(v1Bytes, store.v1Backup.readBytes())
        assertEquals(setOf("habits.json", "habits.v1.json"), folder.root.list()!!.toSet()) // no temp left
    }

    @Test fun `002 AC16 - after migrating the main file is the current version and the backup is v1`() = runTest {
        val (file, store) = v1Store()
        store.load()
        assertEquals(HabitJsonCodec.VERSION, HabitJsonCodec.version(file.readText()))
        assertEquals(1, HabitJsonCodec.version(store.v1Backup.readText()))
        assertArrayEquals(v1Bytes, store.v1Backup.readBytes())
    }

    @Test fun `later loads and saves don't change the backup`() = runTest {
        val (file, store) = v1Store()
        val data = store.load()
        store.save(data.copy(habits = data.habits.map { it.copy(name = "Renamed") }))
        assertEquals("Renamed", FileHabitStore(file).load().habits.single().name)
        store.save(TrackerData())
        store.load()
        assertArrayEquals(v1Bytes, store.v1Backup.readBytes())
    }

    @Test fun `a current file creates no backup`() = runTest {
        val file = folder.root.resolve("habits.json")
        FileHabitStore(file).save(data)
        FileHabitStore(file).load()
        assertEquals(listOf("habits.json"), folder.root.list()!!.toList())
    }

    @Test fun `an existing backup is never overwritten`() = runTest {
        val (_, store) = v1Store()
        store.v1Backup.writeText("an older backup")
        store.load()
        assertEquals("an older backup", store.v1Backup.readText())
    }

    @Test fun `a failed backup fails the load and leaves the v1 file untouched`() = runTest {
        val (file, store) = v1Store()
        folder.root.resolve("habits.v1.json.tmp").mkdir() // the temp file can't be created
        assertThrows(IOException::class.java) { kotlinx.coroutines.runBlocking { store.load() } }
        assertArrayEquals(v1Bytes, file.readBytes())
        assertFalse(store.v1Backup.exists())
    }

    @Test fun `file from a newer app version is quarantined not overwritten`() = runTest {
        val file = folder.root.resolve("habits.json")
        val future = """{"version":99,"habits":[],"links":{},"completions":{}}"""
        file.writeText(future)
        val store = FileHabitStore(file)
        assertEquals(TrackerData(), store.load())
        assertEquals(future, folder.root.listFiles()!!.single { it.name.contains("corrupt") }.readText())
    }

    // ---- the one-time step of 006 R12 ---------------------------------------------------------------

    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private fun clock(date: LocalDate) = Clock.fixed(date.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    /** Data from 005: October shows Yoga only because of its checkmark, and Read was removed from December. */
    private val v2 = """{"version":2,"habits":[{"id":"w","name":"Water"},{"id":"y","name":"Yoga","archived":true},{"id":"r","name":"Read"}],
        "links":{"2026-10":["w"],"2026-12":["w"]},"completions":{"2026-10-05":["y"],"2026-12-02":["r"]}}"""

    @Test fun `006 AC13 - October keeps its column, and a habit removed from it stays removed after a restart`() = runTest {
        val file = folder.root.resolve("habits.json")
        file.writeText(v2)
        val today = LocalDate.of(2026, 12, 15)
        val updated = FileHabitStore(file, clock(today)).load()
        assertEquals(listOf("w", "y"), updated.linkedIds(oct))
        assertEquals(listOf("w"), updated.linkedIds(nov))
        assertEquals(listOf("w"), updated.linkedIds(dec))

        val removed = (HabitRules.unlink(updated, today, oct, "y", editing = oct) as Outcome.Ok).data
        FileHabitStore(file, clock(today)).save(removed)
        val restarted = FileHabitStore(file, clock(today)).load()
        assertEquals(listOf("w"), restarted.linkedIds(oct))
        assertEquals(setOf("y"), restarted.completedOn(oct.atDay(5)))
    }

    @Test fun `006 R12 - the step is saved at once, so a later month doesn't do it again`() = runTest {
        val file = folder.root.resolve("habits.json")
        file.writeText(v2)
        FileHabitStore(file, clock(LocalDate.of(2026, 12, 15))).load() // nothing is changed in the app
        assertEquals(HabitJsonCodec.VERSION, HabitJsonCodec.version(file.readText()))
        val january = FileHabitStore(file, clock(LocalDate.of(2027, 1, 2))).load()
        assertEquals(listOf("w"), january.linkedIds(dec)) // Read was removed from December
        assertEquals(listOf("habits.json"), folder.root.list()!!.toList())
    }

    @Test fun `006 R12 - if the step can't be saved the data still loads and the old file stays`() = runTest {
        val file = folder.root.resolve("habits.json")
        file.writeText(v2)
        folder.root.resolve("habits.json.tmp").mkdir() // the temp file can't be created
        val loaded = FileHabitStore(file, clock(LocalDate.of(2026, 12, 15))).load()
        assertEquals(listOf("w", "y"), loaded.linkedIds(oct))
        assertEquals(v2, file.readText())
    }
}
