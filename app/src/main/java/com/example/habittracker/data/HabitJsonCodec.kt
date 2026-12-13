package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Versioned JSON format:
 * ```
 * {"version":1,
 *  "plans":{"2026-12":[{"id":"..","name":".."}]},
 *  "completions":{"2026-12-01":["habitId", ...]}}
 * ```
 * [decode] is strict: anything malformed or from a newer version throws, so the caller can quarantine
 * the file instead of silently dropping (and later overwriting) data it doesn't understand.
 */
object HabitJsonCodec {
    const val VERSION = 1

    fun encode(data: TrackerData): String {
        val plans = JSONObject()
        data.plans.toSortedMap().forEach { (month, habits) ->
            plans.put(
                month.toString(),
                JSONArray(habits.map { JSONObject().put("id", it.id).put("name", it.name) }),
            )
        }
        val completions = JSONObject()
        data.completions
            .groupBy({ it.date }, { it.habitId })
            .toSortedMap()
            .forEach { (date, ids) -> completions.put(date.toString(), JSONArray(ids.sorted())) }
        return JSONObject()
            .put("version", VERSION)
            .put("plans", plans)
            .put("completions", completions)
            .toString()
    }

    fun decode(text: String): TrackerData {
        val root = JSONObject(text)
        val version = root.getInt("version")
        require(version in 1..VERSION) { "Unsupported data version $version" }

        val plansJson = root.getJSONObject("plans")
        val plans = plansJson.keys().asSequence().associate { key ->
            val habits = plansJson.getJSONArray(key).let { array ->
                (0 until array.length()).map {
                    val habit = array.getJSONObject(it)
                    Habit(habit.getString("id"), habit.getString("name"))
                }
            }
            YearMonth.parse(key) to habits
        }

        val completionsJson = root.getJSONObject("completions")
        val completions = completionsJson.keys().asSequence().flatMap { key ->
            val date = LocalDate.parse(key)
            val ids = completionsJson.getJSONArray(key)
            (0 until ids.length()).map { Completion(date, ids.getString(it)) }
        }.toSet()

        return TrackerData(plans, completions)
    }
}
