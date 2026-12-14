package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Versioned JSON format. Version 2 (feature 002):
 * ```
 * {"version":2,
 *  "habits":[{"id":"..","name":".."}, {"id":"..","name":"..","archived":true}],
 *  "links":{"2026-12":["habitId", ...]},
 *  "completions":{"2026-12-01":["habitId", ...]}}
 * ```
 * Version 1 files (a habit list per month) are migrated on load, see [migrateV1].
 *
 * [decode] is strict: anything malformed or from a newer version throws, so the caller can quarantine
 * the file instead of silently dropping (and later overwriting) data it doesn't understand.
 */
object HabitJsonCodec {
    const val VERSION = 2

    fun encode(data: TrackerData): String {
        val habits = JSONArray(
            data.habits.map { habit ->
                JSONObject().put("id", habit.id).put("name", habit.name).apply {
                    if (habit.archived) put("archived", true)
                }
            },
        )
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

    fun decode(text: String): TrackerData {
        val root = JSONObject(text)
        return when (val version = root.getInt("version")) {
            1 -> migrateV1(decodeV1Plans(root.getJSONObject("plans")), decodeCompletions(root))
            2 -> decodeV2(root)
            else -> throw IllegalArgumentException("Unsupported data version $version")
        }
    }

    private fun decodeV2(root: JSONObject): TrackerData {
        val habits = root.getJSONArray("habits").objects().map {
            Habit(it.getString("id"), it.getString("name"), it.optBoolean("archived", false))
        }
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
     * v1 stored a copy of the habit list in each month. Each distinct id becomes one library habit,
     * named after the most recent month that has it, and each month's list becomes its links.
     *
     * v1 names were unique per month only: removing a habit and re-adding the name made a new id. Two
     * ids with the same name (ignoring case) can't both be in the library (002 R6), so the one tracked
     * most recently stays and the others become archived habits, which past months still show.
     */
    internal fun migrateV1(plans: Map<YearMonth, List<Habit>>, completions: Set<Completion>): TrackerData {
        val ordered = plans.toSortedMap()
        val latestName = LinkedHashMap<String, String>()
        val lastSeen = HashMap<String, YearMonth>()
        ordered.forEach { (month, habits) ->
            habits.forEach {
                latestName[it.id] = it.name
                lastSeen[it.id] = month
            }
        }
        val keep = latestName.keys
            .groupBy { latestName.getValue(it).trim().lowercase() }
            .values
            .mapTo(HashSet()) { sameName -> sameName.maxBy { lastSeen.getValue(it) } }
        val habits = latestName.map { (id, name) -> Habit(id, name, archived = id !in keep) }
        return TrackerData(
            habits = habits,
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
