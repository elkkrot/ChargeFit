package app.talktofit.exerciseplayer.example

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import org.json.JSONObject

/**
 * Full local backup: workout log + body measurements + profile, one JSON file.
 * Manual backup shares it anywhere; auto-backup writes it to
 * Downloads/ChargeFit/chargefit-backup.json on the phone.
 */
fun fullBackupJson(
    days: Map<String, DayEntry>,
    measurements: Map<String, Map<String, Double>>,
    settings: AppSettings,
    workoutLog: WorkoutLog,
    bodyStore: BodyStore,
    foodDays: Map<String, FoodDay> = emptyMap(),
    foodStore: FoodStore? = null,
): String {
    val root = JSONObject()
    root.put("app", "ChargeFit")
    root.put("backupVersion", 2)
    root.put("days", JSONObject(workoutLog.toJson(days)))
    root.put("measurements", JSONObject(bodyStore.toJson(measurements)))
    if (foodStore != null) root.put("food", JSONObject(foodStore.toJson(foodDays)))
    root.put(
        "profile",
        JSONObject()
            .put("age", settings.age)
            .put("sex", settings.sex)
            .put("heightCm", settings.heightCm)
            .put("stepsGoal", settings.stepsGoal),
    )
    return root.toString(2)
}

data class ParsedBackup(
    val days: Map<String, DayEntry>,
    val measurements: Map<String, Map<String, Double>>,
    val age: Int = 0,
    val sex: String = "",
    val heightCm: Double = 0.0,
    val stepsGoal: Int = 0,
    val foodDays: Map<String, FoodDay> = emptyMap(),
)

/** Parse a full backup, or an old v1 workout-log-only backup. */
fun parseBackup(
    raw: String,
    workoutLog: WorkoutLog,
    bodyStore: BodyStore,
    foodStore: FoodStore? = null,
): ParsedBackup {
    return try {
        val root = JSONObject(raw)
        if (root.has("days")) {
            val profile = root.optJSONObject("profile")
            ParsedBackup(
                days = workoutLog.parseJson(root.getJSONObject("days").toString()),
                measurements = root.optJSONObject("measurements")
                    ?.let { bodyStore.parse(it.toString()) } ?: emptyMap(),
                age = profile?.optInt("age") ?: 0,
                sex = profile?.optString("sex") ?: "",
                heightCm = profile?.optDouble("heightCm", 0.0) ?: 0.0,
                stepsGoal = profile?.optInt("stepsGoal") ?: 0,
                foodDays = root.optJSONObject("food")
                    ?.let { foodStore?.parse(it.toString()) } ?: emptyMap(),
            )
        } else {
            ParsedBackup(days = workoutLog.parseJson(raw), measurements = emptyMap())
        }
    } catch (e: Exception) {
        ParsedBackup(emptyMap(), emptyMap())
    }
}

private const val BackupName = "chargefit-backup.json"
private const val BackupFolder = "Download/ChargeFit"

/** Write the backup into Downloads/ChargeFit on the phone. Returns a user message. */
fun writeLocalBackup(context: Context, json: String): String {
    return try {
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val existing = resolver.query(
                collection,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?",
                arrayOf(BackupName, "$BackupFolder/"),
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
            val uri = if (existing != null) {
                android.content.ContentUris.withAppendedId(collection, existing)
            } else {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, BackupName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, BackupFolder)
                }
                resolver.insert(collection, values)
                    ?: return "Local backup failed: could not create the file."
            }
            resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                ?: return "Local backup failed: could not write the file."
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "ChargeFit",
            )
            dir.mkdirs()
            File(dir, BackupName).writeText(json)
        }
        "Backed up to Downloads/ChargeFit/$BackupName"
    } catch (e: Exception) {
        "Local backup failed: ${e.message ?: e.javaClass.simpleName}"
    }
}

/** Read the local backup from Downloads/ChargeFit, if it exists. */
fun readLocalBackup(context: Context): String? {
    return try {
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val id = resolver.query(
                collection,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?",
                arrayOf(BackupName, "$BackupFolder/"),
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
                ?: return null
            val uri = android.content.ContentUris.withAppendedId(collection, id)
            resolver.openInputStream(uri)?.bufferedReader()?.readText()
        } else {
            @Suppress("DEPRECATION")
            val file = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "ChargeFit/$BackupName",
            )
            if (file.exists()) file.readText() else null
        }
    } catch (e: Exception) {
        null
    }
}
