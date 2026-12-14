package com.example.habittracker.ui

import com.example.habittracker.data.HabitStore
import com.example.habittracker.domain.TrackerData
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** A clock the test moves by hand. */
internal class MutableClock(date: LocalDate, hour: Int = 12) : Clock() {
    private var now: Instant = date.atTime(hour, 0).toInstant(ZoneOffset.UTC)
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = now
    fun set(date: LocalDate, hour: Int = 12) {
        now = date.atTime(hour, 0).toInstant(ZoneOffset.UTC)
    }
}

internal class MemoryStore(var data: TrackerData) : HabitStore {
    override suspend fun load() = data
    override suspend fun save(data: TrackerData) { this.data = data }
}
