package app.talktofit.exerciseplayer.example

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class DayStatus { DONE, NOT_DONE, REST }

/** One set: reps done at a weight in kg. Weight 0 means bodyweight / not recorded. */
data class SetLog(val reps: Int = 0, val weight: Double = 0.0)

/** One exercise registered on a day, with its sets. */
data class LogEntry(val exerciseId: String, val sets: List<SetLog> = emptyList()) {
    val volume: Double get() = sets.sumOf { it.reps * it.weight }
    val topWeight: Double get() = sets.maxOfOrNull { it.weight } ?: 0.0
}

/** One calendar day: workout done / not done / rest, its exercises, a note and body weight. */
data class DayEntry(
    val status: DayStatus? = null,
    val entries: List<LogEntry> = emptyList(),
    val note: String = "",
    val bodyWeight: Double? = null,
) {
    val exerciseIds: List<String> get() = entries.map { it.exerciseId }
    fun entry(id: String): LogEntry? = entries.firstOrNull { it.exerciseId == id }
    fun withEntry(entry: LogEntry): DayEntry =
        copy(entries = if (entry(entry.exerciseId) == null) entries + entry
        else entries.map { if (it.exerciseId == entry.exerciseId) entry else it })
    fun without(id: String): DayEntry = copy(entries = entries.filter { it.exerciseId != id })
    val isEmpty: Boolean
        get() = status == null && entries.isEmpty() && note.isBlank() && bodyWeight == null
}

/** The workout log, saved on the phone as JSON in SharedPreferences. */
class WorkoutLog(context: Context) {
    private val prefs = context.getSharedPreferences("workout_log", Context.MODE_PRIVATE)

    fun load(): Map<String, DayEntry> {
        val raw = prefs.getString("days", null) ?: return emptyMap()
        return parseJson(raw)
    }

    /** Parse an exported backup (same format as the saved log). */
    fun parseJson(raw: String): Map<String, DayEntry> {
        return try {
            val json = JSONObject(raw)
            buildMap {
                for (date in json.keys()) {
                    val day = json.getJSONObject(date)
                    val entries = mutableListOf<LogEntry>()
                    val saved = day.optJSONArray("entries")
                    if (saved != null) {
                        for (i in 0 until saved.length()) {
                            val e = saved.getJSONObject(i)
                            val setsJson = e.optJSONArray("sets") ?: JSONArray()
                            val sets = List(setsJson.length()) { s ->
                                val set = setsJson.getJSONObject(s)
                                SetLog(set.optInt("reps"), set.optDouble("weight", 0.0))
                            }
                            entries += LogEntry(e.getString("id"), sets)
                        }
                    } else {
                        // Version 1.1 saved plain exercise ids.
                        val ids = day.optJSONArray("exercises") ?: JSONArray()
                        for (i in 0 until ids.length()) entries += LogEntry(ids.getString(i))
                    }
                    put(
                        date,
                        DayEntry(
                            status = when (day.optString("status")) {
                                "done" -> DayStatus.DONE
                                "not_done" -> DayStatus.NOT_DONE
                                "rest" -> DayStatus.REST
                                else -> null
                            },
                            entries = entries,
                            note = day.optString("note"),
                            bodyWeight = if (day.has("bodyWeight")) day.optDouble("bodyWeight") else null,
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun save(days: Map<String, DayEntry>) {
        prefs.edit().putString("days", toJson(days)).apply()
    }

    fun toJson(days: Map<String, DayEntry>): String {
        val json = JSONObject()
        for ((date, entry) in days.toSortedMap()) {
            if (entry.isEmpty) continue
            val entriesJson = JSONArray()
            for (e in entry.entries) {
                val setsJson = JSONArray()
                for (set in e.sets) {
                    setsJson.put(JSONObject().put("reps", set.reps).put("weight", set.weight))
                }
                entriesJson.put(JSONObject().put("id", e.exerciseId).put("sets", setsJson))
            }
            val day = JSONObject()
                .put(
                    "status",
                    when (entry.status) {
                        DayStatus.DONE -> "done"
                        DayStatus.NOT_DONE -> "not_done"
                        DayStatus.REST -> "rest"
                        null -> ""
                    },
                )
                .put("entries", entriesJson)
                .put("exercises", JSONArray(entry.exerciseIds))
                .put("note", entry.note)
            entry.bodyWeight?.let { day.put("bodyWeight", it) }
            json.put(date, day)
        }
        return json.toString(2)
    }
}

/** Favourites, recently viewed, dark mode and the daily reminder hour (-1 = off). */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var favourites: Set<String>
        get() = prefs.getStringSet("favourites", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("favourites", value).apply()

    var recent: List<String>
        get() = (prefs.getString("recent", "") ?: "").split(",").filter { it.isNotBlank() }
        set(value) = prefs.edit().putString("recent", value.joinToString(",")).apply()

    var dark: Boolean
        get() = prefs.getBoolean("dark", true)
        set(value) = prefs.edit().putBoolean("dark", value).apply()

    var reminderHour: Int
        get() = prefs.getInt("reminderHour", -1)
        set(value) = prefs.edit().putInt("reminderHour", value).apply()

    var accent: String
        get() = prefs.getString("accent", "Lime") ?: "Lime"
        set(value) = prefs.edit().putString("accent", value).apply()

    var icon: String
        get() = prefs.getString("icon", "Lime") ?: "Lime"
        set(value) = prefs.edit().putString("icon", value).apply()

    var unitLb: Boolean
        get() = prefs.getBoolean("unitLb", false)
        set(value) = prefs.edit().putBoolean("unitLb", value).apply()

    var weekMonday: Boolean
        get() = prefs.getBoolean("weekMonday", false)
        set(value) = prefs.edit().putBoolean("weekMonday", value).apply()

    var chargedNotify: Boolean
        get() = prefs.getBoolean("chargedNotify", true)
        set(value) = prefs.edit().putBoolean("chargedNotify", value).apply()

    var chargedThreshold: Int
        get() = prefs.getInt("chargedThreshold", 80)
        set(value) = prefs.edit().putInt("chargedThreshold", value).apply()

    /** Bedtime reminder minute of day, -1 = off. */
    var bedtimeMinute: Int
        get() = prefs.getInt("bedtimeMinute", -1)
        set(value) = prefs.edit().putInt("bedtimeMinute", value).apply()

    var autoSyncHealth: Boolean
        get() = prefs.getBoolean("autoSyncHealth", true)
        set(value) = prefs.edit().putBoolean("autoSyncHealth", value).apply()

    var profileName: String
        get() = prefs.getString("profileName", "") ?: ""
        set(value) = prefs.edit().putString("profileName", value).apply()

    var age: Int
        get() = prefs.getInt("age", 0)
        set(value) = prefs.edit().putInt("age", value).apply()

    var sex: String
        get() = prefs.getString("sex", "") ?: ""
        set(value) = prefs.edit().putString("sex", value).apply()

    var heightCm: Double
        get() = prefs.getFloat("heightCm", 0f).toDouble()
        set(value) = prefs.edit().putFloat("heightCm", value.toFloat()).apply()

    var stepsGoal: Int
        get() = prefs.getInt("stepsGoal", 8000)
        set(value) = prefs.edit().putInt("stepsGoal", value).apply()

    /** Monthly measurement reminder day of month, 0 = off. */
    var measureDay: Int
        get() = prefs.getInt("measureDay", 0)
        set(value) = prefs.edit().putInt("measureDay", value).apply()

    var autoBackup: Boolean
        get() = prefs.getBoolean("autoBackup", true)
        set(value) = prefs.edit().putBoolean("autoBackup", value).apply()

    /** Auto-backup every this many days. */
    var autoBackupDays: Int
        get() = prefs.getInt("autoBackupDays", 1)
        set(value) = prefs.edit().putInt("autoBackupDays", value).apply()

    var geminiKey: String
        get() = prefs.getString("geminiKey", "") ?: ""
        set(value) = prefs.edit().putString("geminiKey", value).apply()

    var geminiModel: String
        get() = prefs.getString("geminiModel", "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
        set(value) = prefs.edit().putString("geminiModel", value).apply()

    /** 0 = compute from profile. */
    var calorieGoalOverride: Int
        get() = prefs.getInt("calorieGoalOverride", 0)
        set(value) = prefs.edit().putInt("calorieGoalOverride", value).apply()

    /** -500 lose, 0 maintain, +300 gain. */
    var calorieAdjust: Int
        get() = prefs.getInt("calorieAdjust", 0)
        set(value) = prefs.edit().putInt("calorieAdjust", value).apply()

    var activityFactor: Double
        get() = prefs.getFloat("activityFactor", 1.55f).toDouble()
        set(value) = prefs.edit().putFloat("activityFactor", value.toFloat()).apply()

    var lastAutoBackup: String
        get() = prefs.getString("lastAutoBackup", "") ?: ""
        set(value) = prefs.edit().putString("lastAutoBackup", value).apply()
}
