package com.example.habittracker.domain

/**
 * Writing, checking and reading goals (012 R2, R3, R36). Pure, like the rules.
 *
 * Durations are written in English ("1 h 30 min") here, so every screen, the widget and TalkBack write them the
 * same way (012 R21); they move to resources with the rest of the texts when the app is translated.
 */
object Goals {
    const val MAX_WORDS = 30
    const val MAX_MINUTES = 24 * 60

    /** 012 R2's table: "15 min", "1 h", "1 h 30 min". */
    fun writeMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    /** Why [target] can't be a goal, or null (012 R2, R32). */
    fun problem(target: GoalTarget): HabitError? = when (target) {
        is GoalTarget.Words -> when {
            target.text.isBlank() -> HabitError.GoalEmpty
            target.text.trim().length > MAX_WORDS -> HabitError.GoalTooLong
            else -> null
        }
        is GoalTarget.Time -> if (target.minutes in 1..MAX_MINUTES) null else HabitError.GoalTime
    }

    /** The goal of [habit] written like [target], other than [except]: two can't be (012 R3). Case is ignored. */
    fun sameWriting(habit: Habit, target: GoalTarget, except: String? = null): Goal? =
        habit.goals.firstOrNull { it.id != except && it.written.equals(target.written, ignoreCase = true) }

    /** [target] trimmed, as it is saved. */
    fun clean(target: GoalTarget): GoalTarget = when (target) {
        is GoalTarget.Words -> GoalTarget.Words(target.text.trim())
        is GoalTarget.Time -> target
    }

    private val hoursAndMinutes =
        Regex("""^(\d{1,2})\s*(?:h|hr|hrs|hour|hours)\s*(?:(\d{1,2})\s*(?:m|min|mins|minute|minutes)?)?$""", RegexOption.IGNORE_CASE)
    private val minutesOnly = Regex("""^(\d{1,4})\s*(?:m|min|mins|minute|minutes)$""", RegexOption.IGNORE_CASE)

    /** "1 hour", "1H", "90 min", "1h30", "1 h 30 min", in any case, as minutes; null if it isn't a time (012 R36). */
    fun parseTime(text: String): Int? {
        val clean = text.trim()
        val minutes = hoursAndMinutes.matchEntire(clean)?.let { match ->
            val m = match.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
            if (m > 59) null else match.groupValues[1].toInt() * 60 + m
        } ?: minutesOnly.matchEntire(clean)?.groupValues?.get(1)?.toInt()
        return minutes?.takeIf { it in 1..MAX_MINUTES }
    }

    /**
     * The goal a habit named [name] becomes when it joins [keptName] (012 R36): what follows the kept name, read as
     * a time when it is one ("Project 1 hour" into "Project": 1 h), else as words ("Fajr in the mosque": "in the
     * mosque"). Null when the name doesn't start with the kept one followed by more, or nothing is left.
     */
    fun fromName(name: String, keptName: String): GoalTarget? {
        val clean = name.trim()
        val kept = keptName.trim()
        if (kept.isEmpty() || !clean.startsWith(kept, ignoreCase = true)) return null
        val rest = clean.substring(kept.length)
        if (rest.isEmpty() || !rest.first().isWhitespace() && !rest.first().isDigit()) return null
        val words = rest.trim().takeIf { it.isNotEmpty() } ?: return null
        return parseTime(words)?.let { GoalTarget.Time(it) } ?: GoalTarget.Words(words.take(MAX_WORDS).trim())
    }
}
