package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Goals
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Versioned JSON format. Version 4 (feature 012) adds goals:
 * ```
 * {"version":4,
 *  "habits":[{"id":"..","name":"..","goals":[{"id":"..","words":"2 rubʿ"},{"id":"..","minutes":90}]}],
 *  "links":{"2026-12":["habitId", ...]},
 *  "goals":{"2026-12":{"habitId":"goalId"}},
 *  "completions":{"2026-12-01":["habitId", ...]}}
 * ```
 * A habit's `goals` and the `goals` object are left out when empty. A month in `goals` is a month of `links`, and
 * names only habits it links and their own goals.
 *
 * Older files are migrated on load:
 *  - Version 3 (feature 006) is version 4 without goals: every habit starts without any (012 R20).
 *  - Version 2 has the same fields, but past months also showed habits because of their checkmarks, see
 *    [HabitRules.linkTickedColumns]. The version says whether that step was done (006 R12). Its habits can
 *    have `"archived":true`, which no longer means anything (006 R7).
 *  - Version 1 has a habit list per month, see [migrateV1].
 *
 * [decode] is strict: anything malformed or from a newer version throws, so the caller can quarantine
 * the file instead of silently dropping (and later overwriting) data it doesn't understand.
 */
object HabitJsonCodec {
    const val VERSION = 4

    fun encode(data: TrackerData): String {
        val habits = JSONArray(
            data.habits.map { habit ->
                JSONObject().put("id", habit.id).put("name", habit.name).apply {
                    if (habit.goals.isNotEmpty()) put("goals", JSONArray(habit.goals.map(::encodeGoal)))
                }
            },
        )
        val links = JSONObject()
        data.links.toSortedMap().forEach { (month, ids) -> links.put(month.toString(), JSONArray(ids)) }
        val root = JSONObject()
            .put("version", VERSION)
            .put("habits", habits)
            .put("links", links)
        if (data.monthGoals.isNotEmpty()) {
            val goals = JSONObject()
            data.monthGoals.toSortedMap().forEach { (month, byHabit) ->
                goals.put(month.toString(), JSONObject().apply { byHabit.toSortedMap().forEach { (h, g) -> put(h, g) } })
            }
            root.put("goals", goals)
        }
        return root.put("completions", encodeCompletions(data.completions)).toString()
    }

    private fun encodeGoal(goal: Goal): JSONObject = JSONObject().put("id", goal.id).apply {
        when (val target = goal.target) {
            is GoalTarget.Words -> put("words", target.text)
            is GoalTarget.Time -> put("minutes", target.minutes)
        }
    }

    private fun decodeGoal(json: JSONObject): Goal {
        val hasWords = json.has("words")
        require(hasWords != json.has("minutes")) { "A goal is words or minutes, never both" }
        val target = if (hasWords) GoalTarget.Words(json.getString("words")) else GoalTarget.Time(json.getInt("minutes"))
        require(Goals.problem(target) == null) { "Goal ${json.getString("id")} can't be a goal" }
        return Goal(json.getString("id"), target)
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
            4 -> decodeData(root, withGoals = true)
            else -> throw IllegalArgumentException("Unsupported data version $version")
        }
    }

    private fun decodeData(root: JSONObject, withGoals: Boolean = false): TrackerData {
        val habits = root.getJSONArray("habits").objects().map { json ->
            val goals = if (withGoals) json.optJSONArray("goals")?.objects()?.map(::decodeGoal).orEmpty() else emptyList()
            require(goals.map { it.id }.toSet().size == goals.size) { "Duplicate goal id" }
            Habit(json.getString("id"), json.getString("name"), goals)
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
        val byId = habits.associateBy { it.id }
        val goalsJson = if (withGoals) root.optJSONObject("goals") else null
        val monthGoals = goalsJson?.keys()?.asSequence()?.associate { key ->
            val month = YearMonth.parse(key)
            val linked = requireNotNull(links[month]) { "Goals of $key, which has no links" }
            val byHabit = goalsJson.getJSONObject(key)
            month to byHabit.keys().asSequence().associateWith { habitId ->
                val goalId = byHabit.getString(habitId)
                require(habitId in linked) { "Month $key has a goal for a habit it doesn't link" }
                require(byId.getValue(habitId).goal(goalId) != null) { "Month $key names an unknown goal" }
                goalId
            }
        }?.filterValues { it.isNotEmpty() }.orEmpty()
        return TrackerData(habits, links, decodeCompletions(root), monthGoals)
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
