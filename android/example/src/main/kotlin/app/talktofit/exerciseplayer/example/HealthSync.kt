package app.talktofit.exerciseplayer.example

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.json.JSONObject

/** One day of health data read from Health Connect (any app or watch that writes there). */
data class HealthDay(
    val date: String,
    val sleepMinutes: Long? = null,
    val restingHr: Long? = null,
    val hrvMs: Double? = null,
    val steps: Long? = null,
    val spo2: Double? = null,
    val respiratoryRate: Double? = null,
    val weightKg: Double? = null,
    val exerciseMinutes: Long? = null,
    val avgHr: Long? = null,
    val maxHr: Long? = null,
    val latestHr: Long? = null,
    val vo2Max: Double? = null,
    val calories: Double? = null,
    val wakeMinute: Int? = null,
    val heightCm: Double? = null,
    val bodyFat: Double? = null,
) {
    val sleepText: String?
        get() = sleepMinutes?.let { "${it / 60}h ${it % 60}m" }
}

val HealthPermissions: Set<String> = setOf(
    HealthPermission.getReadPermission(SleepSessionRecord::class),
    HealthPermission.getReadPermission(RestingHeartRateRecord::class),
    HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(OxygenSaturationRecord::class),
    HealthPermission.getReadPermission(RespiratoryRateRecord::class),
    HealthPermission.getReadPermission(WeightRecord::class),
    HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    HealthPermission.getReadPermission(HeartRateRecord::class),
    HealthPermission.getReadPermission(Vo2MaxRecord::class),
    HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
    HealthPermission.getReadPermission(HeightRecord::class),
    HealthPermission.getReadPermission(BodyFatRecord::class),
)

fun healthConnectAvailable(context: Context): Boolean =
    HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

suspend fun grantedHealthPermissions(context: Context): Set<String> =
    if (!healthConnectAvailable(context)) emptySet()
    else HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()

/** Read the last 30 days from Health Connect and fold them into per-day summaries. */
suspend fun syncHealthConnect(context: Context): Map<String, HealthDay> {
    val client = HealthConnectClient.getOrCreate(context)
    val end = Instant.now()
    val start = end.minus(30, ChronoUnit.DAYS)
    val range = TimeRangeFilter.between(start, end)
    val zone = ZoneId.systemDefault()
    fun dateOf(instant: Instant): String = instant.atZone(zone).toLocalDate().toString()

    val byDate = mutableMapOf<String, HealthDay>()
    fun update(date: String, change: (HealthDay) -> HealthDay) {
        byDate[date] = change(byDate[date] ?: HealthDay(date))
    }

    for (record in client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records) {
        val minutes = Duration.between(record.startTime, record.endTime).toMinutes()
        // Sleep belongs to the morning you wake up.
        val wake = record.endTime.atZone(zone)
        update(dateOf(record.endTime)) {
            it.copy(sleepMinutes = (it.sleepMinutes ?: 0) + minutes, wakeMinute = wake.hour * 60 + wake.minute)
        }
    }
    for (record in client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(restingHr = record.beatsPerMinute) }
    }
    for (record in client.readRecords(ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(hrvMs = record.heartRateVariabilityMillis) }
    }
    for (record in client.readRecords(ReadRecordsRequest(StepsRecord::class, range)).records) {
        update(dateOf(record.startTime)) { it.copy(steps = (it.steps ?: 0) + record.count) }
    }
    for (record in client.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(spo2 = record.percentage.value) }
    }
    for (record in client.readRecords(ReadRecordsRequest(RespiratoryRateRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(respiratoryRate = record.rate) }
    }
    for (record in client.readRecords(ReadRecordsRequest(WeightRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(weightKg = record.weight.inKilograms) }
    }
    for (record in client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range)).records) {
        val minutes = Duration.between(record.startTime, record.endTime).toMinutes()
        update(dateOf(record.startTime)) { it.copy(exerciseMinutes = (it.exerciseMinutes ?: 0) + minutes) }
    }
    for (record in client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range)).records) {
        val bpms = record.samples.map { it.beatsPerMinute }
        if (bpms.isEmpty()) continue
        update(dateOf(record.startTime)) {
            val totalCount = (it.avgHr?.let { _ -> 1 } ?: 0)
            it.copy(
                avgHr = if (it.avgHr == null) bpms.average().toLong()
                        else (it.avgHr + bpms.average().toLong()) / 2,
                maxHr = maxOf(it.maxHr ?: 0, bpms.max()),
                latestHr = bpms.last(),
            )
        }
    }
    for (record in client.readRecords(ReadRecordsRequest(Vo2MaxRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(vo2Max = record.vo2MillilitersPerMinuteKilogram) }
    }
    for (record in client.readRecords(ReadRecordsRequest(TotalCaloriesBurnedRecord::class, range)).records) {
        update(dateOf(record.startTime)) {
            it.copy(calories = (it.calories ?: 0.0) + record.energy.inKilocalories)
        }
    }
    for (record in client.readRecords(ReadRecordsRequest(HeightRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(heightCm = record.height.inMeters * 100) }
    }
    for (record in client.readRecords(ReadRecordsRequest(BodyFatRecord::class, range)).records) {
        update(dateOf(record.time)) { it.copy(bodyFat = record.percentage.value) }
    }
    return byDate
}

/** The last synced health snapshot, kept on the phone. */
class HealthStore(context: Context) {
    private val prefs = context.getSharedPreferences("health_sync", Context.MODE_PRIVATE)

    fun load(): Map<String, HealthDay> {
        val raw = prefs.getString("days", null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            buildMap {
                for (date in json.keys()) {
                    val d = json.getJSONObject(date)
                    fun longOrNull(key: String) = if (d.has(key)) d.optLong(key) else null
                    fun doubleOrNull(key: String) = if (d.has(key)) d.optDouble(key) else null
                    put(
                        date,
                        HealthDay(
                            date = date,
                            sleepMinutes = longOrNull("sleepMinutes"),
                            restingHr = longOrNull("restingHr"),
                            hrvMs = doubleOrNull("hrvMs"),
                            steps = longOrNull("steps"),
                            spo2 = doubleOrNull("spo2"),
                            respiratoryRate = doubleOrNull("respiratoryRate"),
                            weightKg = doubleOrNull("weightKg"),
                            exerciseMinutes = longOrNull("exerciseMinutes"),
                            avgHr = longOrNull("avgHr"),
                            maxHr = longOrNull("maxHr"),
                            latestHr = longOrNull("latestHr"),
                            vo2Max = doubleOrNull("vo2Max"),
                            calories = doubleOrNull("calories"),
                            wakeMinute = if (d.has("wakeMinute")) d.optInt("wakeMinute") else null,
                            heightCm = doubleOrNull("heightCm"),
                            bodyFat = doubleOrNull("bodyFat"),
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun save(days: Map<String, HealthDay>) {
        val json = JSONObject()
        for ((date, d) in days) {
            val o = JSONObject()
            d.sleepMinutes?.let { o.put("sleepMinutes", it) }
            d.restingHr?.let { o.put("restingHr", it) }
            d.hrvMs?.let { o.put("hrvMs", it) }
            d.steps?.let { o.put("steps", it) }
            d.spo2?.let { o.put("spo2", it) }
            d.respiratoryRate?.let { o.put("respiratoryRate", it) }
            d.weightKg?.let { o.put("weightKg", it) }
            d.exerciseMinutes?.let { o.put("exerciseMinutes", it) }
            d.avgHr?.let { o.put("avgHr", it) }
            d.maxHr?.let { o.put("maxHr", it) }
            d.latestHr?.let { o.put("latestHr", it) }
            d.vo2Max?.let { o.put("vo2Max", it) }
            d.calories?.let { o.put("calories", it) }
            d.wakeMinute?.let { o.put("wakeMinute", it) }
            d.heightCm?.let { o.put("heightCm", it) }
            d.bodyFat?.let { o.put("bodyFat", it) }
            json.put(date, o)
        }
        prefs.edit()
            .putString("days", json.toString())
            .putString("syncedAt", LocalDate.now().toString())
            .apply()
    }

    val lastSynced: String? get() = prefs.getString("syncedAt", null)
}
