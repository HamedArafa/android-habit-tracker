package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Versioned JSON format. Version 3 (feature 006):
 * ```
 * {"version":3,
 *  "habits":[{"id":"..","name":".."}],
 *  "links":{"2026-12":["habitId", ...]},
 *  "completions":{"2026-12-01":["habitId", ...]}}
 * ```
 * Older files are migrated on load:
 *  - Version 2 has the same fields, but past months also showed habits because of their checkmarks, see
 *    [HabitRules.linkTickedColumns]. The version says whether that step was done (006 R12). Its habits can
 *    have `"archived":true`, which no longer means anything (006 R7).
 *  - Version 1 has a habit list per month, see [migrateV1].
 *
 * [decode] is strict: anything malformed or from a newer version throws, so the caller can quarantine
 * the file instead of silently dropping (and later overwriting) data it doesn't understand.
 */
object HabitJsonCodec {
    const val VERSION = 3

    fun encode(data: TrackerData): String {
        val habits = JSONArray(data.habits.map { JSONObject().put("id", it.id).put("name", it.name) })
        val links = JSONObject()
        data.links.toSortedMap().forEach { (month, ids) -> links.put(month.toString(), JSONArray(ids)) }
        return JSONObject()
            .put("version", VERSION)
            .put("habits", habits)
            .put("links", links)
            .put("completions", encodeCompletions(data.completions))
            .toString()
    }

    /** The format version [text] was written in. Throws if it isn't a JSON object with a version. */
    fun version(text: String): Int = JSONObject(text).getInt("version")

    /** [current] is the month that hasn't ended yet, which migrating version 1 and 2 depends on. */
    fun decode(text: String, current: YearMonth): TrackerData {
        val root = JSONObject(text)
        return when (val version = root.getInt("version")) {
            1 -> HabitRules.linkTickedColumns(
                migrateV1(decodeV1Plans(root.getJSONObject("plans")), decodeCompletions(root)),
                current,
            )
            2 -> HabitRules.linkTickedColumns(decodeData(root), current)
            3 -> decodeData(root)
            else -> throw IllegalArgumentException("Unsupported data version $version")
        }
    }

    private fun decodeData(root: JSONObject): TrackerData {
        val habits = root.getJSONArray("habits").objects().map { Habit(it.getString("id"), it.getString("name")) }
        val ids = habits.map { it.id }.toSet()
        require(ids.size == habits.size) { "Duplicate habit id" }

        val linksJson = root.getJSONObject("links")
        val links = linksJson.keys().asSequence().associate { key ->
            val linked = linksJson.getJSONArray(key).strings()
            require(linked.all { it in ids }) { "Month $key links an unknown habit" }
            require(linked.toSet().size == linked.size) { "Month $key links a habit twice" }
            YearMonth.parse(key) to linked
        }
        return TrackerData(habits, links, decodeCompletions(root))
    }

    /**
     * v1 stored a copy of the habit list in each month. Each distinct id becomes one habit, named after the
     * most recent month that has it, and each month's list becomes its links.
     *
     * v1 names were unique per month only: removing a habit and re-adding the name made a new id. Both are
     * kept, with the same name, and either can be renamed (006, edge cases).
     */
    internal fun migrateV1(plans: Map<YearMonth, List<Habit>>, completions: Set<Completion>): TrackerData {
        val ordered = plans.toSortedMap()
        val latestName = LinkedHashMap<String, String>()
        ordered.values.flatten().forEach { latestName[it.id] = it.name }
        return TrackerData(
            habits = latestName.map { (id, name) -> Habit(id, name) },
            links = ordered.mapValues { (_, list) -> list.map { it.id } },
            completions = completions,
        )
    }

    private fun decodeV1Plans(plansJson: JSONObject): Map<YearMonth, List<Habit>> =
        plansJson.keys().asSequence().associate { key ->
            YearMonth.parse(key) to plansJson.getJSONArray(key).objects().map {
                Habit(it.getString("id"), it.getString("name"))
            }
        }

    private fun encodeCompletions(completions: Set<Completion>): JSONObject {
        val json = JSONObject()
        completions
            .groupBy({ it.date }, { it.habitId })
            .toSortedMap()
            .forEach { (date, ids) -> json.put(date.toString(), JSONArray(ids.sorted())) }
        return json
    }

    private fun decodeCompletions(root: JSONObject): Set<Completion> {
        val json = root.getJSONObject("completions")
        return json.keys().asSequence().flatMap { key ->
            val date = LocalDate.parse(key)
            json.getJSONArray(key).strings().map { Completion(date, it) }
        }.toSet()
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}
