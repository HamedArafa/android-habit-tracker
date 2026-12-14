package com.example.habittracker.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.LocalDate

/**
 * Re-reads the clock periodically so a screen left open past midnight (or across a timezone /
 * manual clock change) rolls over by itself (001 R13). Only runs while a screen collects it.
 */
fun todayFlow(clock: Clock, pollMillis: Long): Flow<LocalDate> = flow {
    while (true) {
        emit(LocalDate.now(clock))
        delay(pollMillis)
    }
}.distinctUntilChanged()
