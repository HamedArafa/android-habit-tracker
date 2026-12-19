package com.example.habittracker.data

import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Clock
import java.time.YearMonth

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
 *  - Upgrading from the v1 format keeps the original file, byte for byte, as `habits.v1.json`
 *    (002 R19), so the upgrade can be undone. The copy is made before [load] returns, i.e. before
 *    anything can save over the v1 file, and it is never overwritten.
 *  - Data from an older format is saved in the new one at once, not with the next change. The upgrade
 *    depends on the month it happens in, so doing it again in a later month would bring back habits that
 *    were removed from a month (006 R12).
 */
class FileHabitStore(private val file: File, private val clock: Clock = Clock.systemDefaultZone()) : HabitStore {

    /** The untouched copy of a v1 file, next to [file]: `habits.json` -> `habits.v1.json`. */
    val v1Backup: File = File(file.parentFile, "${file.nameWithoutExtension}.v1.${file.extension}")

    override suspend fun load(): TrackerData = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext TrackerData()
        val bytes = file.readBytes() // IOException propagates: unreadable != corrupt, don't discard it
        val text = bytes.toString(Charsets.UTF_8)
        val (data, version) = try {
            HabitJsonCodec.decode(text, YearMonth.now(clock)) to HabitJsonCodec.version(text)
        } catch (e: Exception) {
            quarantine()
            return@withContext TrackerData()
        }
        // Outside the try: a failed backup must fail the load (the repository then never saves),
        // not quarantine the file.
        if (version == 1) backUpV1(bytes)
        if (version < HabitJsonCodec.VERSION) {
            try {
                save(data)
            } catch (e: IOException) {
                // The old file is intact and [data] is complete: the next change saves it, or says it can't.
            }
        }
        data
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

    /** Writes [bytes] to [v1Backup] unless it exists: temp file, fsync, atomic rename that never replaces. */
    private fun backUpV1(bytes: ByteArray) {
        if (v1Backup.exists()) return
        val tmp = File(v1Backup.parentFile, v1Backup.name + ".tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            Files.move(tmp.toPath(), v1Backup.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: FileAlreadyExistsException) {
            tmp.delete() // someone made it meanwhile; keep theirs
        } catch (e: Exception) {
            tmp.delete()
            throw IOException("Couldn't back up the v1 data file; not upgrading it", e)
        }
    }

    private fun quarantine() {
        val target = File(file.parentFile, "${file.name}.corrupt-${System.currentTimeMillis()}")
        Files.move(file.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}
