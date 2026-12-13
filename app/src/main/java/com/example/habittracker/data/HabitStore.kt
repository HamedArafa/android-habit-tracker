package com.example.habittracker.data

import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

interface HabitStore {
    /** Returns empty data if nothing was ever saved. Throws [IOException] if the data exists but can't be read. */
    suspend fun load(): TrackerData

    suspend fun save(data: TrackerData)
}

/**
 * Stores everything in one JSON file.
 *
 *  - Writes go to a temp file, are fsynced, then atomically renamed over the real file, so a crash
 *    or power loss mid-save leaves either the old or the new file, never a torn one.
 *  - A file that exists but can't be parsed is *moved aside* (not deleted) and the app starts empty,
 *    rather than crash-looping or silently overwriting recoverable data.
 */
class FileHabitStore(private val file: File) : HabitStore {

    override suspend fun load(): TrackerData = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext TrackerData()
        val text = file.readText() // IOException propagates: unreadable != corrupt, don't discard it
        try {
            HabitJsonCodec.decode(text)
        } catch (e: Exception) {
            quarantine()
            TrackerData()
        }
    }

    override suspend fun save(data: TrackerData): Unit = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(HabitJsonCodec.encode(data).toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        Files.move(
            tmp.toPath(),
            file.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private fun quarantine() {
        val target = File(file.parentFile, "${file.name}.corrupt-${System.currentTimeMillis()}")
        Files.move(file.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}
