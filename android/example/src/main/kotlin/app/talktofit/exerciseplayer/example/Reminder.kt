package app.talktofit.exerciseplayer.example

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.util.Calendar
import org.json.JSONObject

/** Daily reminder: if today is not marked yet, nudge to mark the workout. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("workout_log", Context.MODE_PRIVATE)
        val raw = prefs.getString("days", null)
        val todayStatus = try {
            if (raw == null) "" else JSONObject(raw).optJSONObject(LocalDate.now().toString())
                ?.optString("status") ?: ""
        } catch (e: Exception) {
            ""
        }
        if (todayStatus.isNotBlank()) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("workout_reminder", "Workout reminder", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, ExampleActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, "workout_reminder")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Workout today?")
            .setContentText("Today is not marked yet. Done, rest, or not done?")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(1, notification)
    }
}

/** Schedule (or cancel, when hour is -1) the daily reminder. */
fun scheduleReminder(context: Context, hour: Int) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val pending = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    if (hour < 0) {
        alarms.cancel(pending)
        return
    }
    val at = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
    }
    alarms.setInexactRepeating(
        AlarmManager.RTC_WAKEUP, at.timeInMillis, AlarmManager.INTERVAL_DAY, pending,
    )
}

private fun notify(context: Context, id: Int, title: String, text: String) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel("workout_reminder", "Workout reminder", NotificationManager.IMPORTANCE_DEFAULT)
    )
    val open = PendingIntent.getActivity(
        context, id,
        Intent(context, ExampleActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    manager.notify(
        id,
        Notification.Builder(context, "workout_reminder")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build(),
    )
}

private fun todayMarked(context: Context): Boolean {
    val raw = context.getSharedPreferences("workout_log", Context.MODE_PRIVATE).getString("days", null)
    return try {
        raw != null && (JSONObject(raw).optJSONObject(LocalDate.now().toString())
            ?.optString("status") ?: "").isNotBlank()
    } catch (e: Exception) {
        false
    }
}

/**
 * Checks Health Connect in the background a few times a day. When the body's
 * charge reaches the user's level and today is unmarked, notify once that day.
 */
class ChargeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = AppSettings(context)
        if (!settings.chargedNotify || todayMarked(context)) return
        val prefs = context.getSharedPreferences("health_sync", Context.MODE_PRIVATE)
        if (prefs.getString("chargedNotifiedDate", null) == LocalDate.now().toString()) return
        val pending = goAsync()
        Thread {
            try {
                val health = kotlinx.coroutines.runBlocking { syncHealthConnect(context) }
                val store = HealthStore(context)
                val merged = store.load() + health
                store.save(merged)
                val today = merged[LocalDate.now().toString()] ?: merged.values.maxByOrNull { it.date }
                val charge = today?.let { scoresFor(it, merged.values).charge }
                if (charge != null && charge >= settings.chargedThreshold && !todayMarked(context)) {
                    prefs.edit().putString("chargedNotifiedDate", LocalDate.now().toString()).apply()
                    notify(
                        context, 2,
                        "Body charged $charge — time for gym",
                        "${chargeLabel(charge)} Suggested: ${suggestedPlan(charge)}",
                    )
                }
            } catch (e: Exception) {
                // No permission or no data yet: stay quiet.
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/** Daily charge checks at 7 AM, 1 PM and 5 PM (or cancel when disabled). */
fun scheduleChargeChecks(context: Context, enabled: Boolean) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    for ((index, hour) in listOf(7, 13, 17).withIndex()) {
        val pending = PendingIntent.getBroadcast(
            context, 10 + index,
            Intent(context, ChargeReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!enabled) {
            alarms.cancel(pending)
        } else {
            val at = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            alarms.setInexactRepeating(
                AlarmManager.RTC_WAKEUP, at.timeInMillis, AlarmManager.INTERVAL_DAY, pending,
            )
        }
    }
}

class BedtimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val health = HealthStore(context).load()
        val debt = sleepDebtHours(health.values)
        val bedtime = suggestedBedtime(health.values)
        val text = when {
            debt != null && debt >= 1 -> "Sleep debt is ${"%.1f".format(debt)}h this week. " +
                (bedtime?.let { "Aim to sleep by $it." } ?: "Sleep early tonight.")
            bedtime != null -> "Aim to sleep by $bedtime to wake charged."
            else -> "Wind down now to wake charged tomorrow."
        }
        notify(context, 3, "Bedtime soon", text)
    }
}

/** Schedule (or cancel, when minute is -1) the nightly bedtime reminder. */
fun scheduleBedtime(context: Context, minuteOfDay: Int) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val pending = PendingIntent.getBroadcast(
        context, 20,
        Intent(context, BedtimeReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    if (minuteOfDay < 0) {
        alarms.cancel(pending)
        return
    }
    val at = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        set(Calendar.MINUTE, minuteOfDay % 60)
        set(Calendar.SECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
    }
    alarms.setInexactRepeating(
        AlarmManager.RTC_WAKEUP, at.timeInMillis, AlarmManager.INTERVAL_DAY, pending,
    )
}

/** Monthly nudge to tape-measure the body. */
class MeasureReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        notify(
            context, 4, "Measurement day",
            "Tape-measure waist, biceps, chest and the rest, then save them in Progress.",
        )
        scheduleMeasureReminder(context, AppSettings(context).measureDay)
    }
}

/** Schedule (or cancel, when day is 0) the monthly measurement reminder at 9 AM. */
fun scheduleMeasureReminder(context: Context, dayOfMonth: Int) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val pending = PendingIntent.getBroadcast(
        context, 30,
        Intent(context, MeasureReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    if (dayOfMonth <= 0) {
        alarms.cancel(pending)
        return
    }
    val now = java.time.LocalDateTime.now()
    var next = now.withDayOfMonth(minOf(dayOfMonth, now.toLocalDate().lengthOfMonth()))
        .withHour(9).withMinute(0).withSecond(0).withNano(0)
    if (!next.isAfter(now)) {
        val following = now.plusMonths(1)
        next = following.withDayOfMonth(minOf(dayOfMonth, following.toLocalDate().lengthOfMonth()))
            .withHour(9).withMinute(0).withSecond(0).withNano(0)
    }
    val at = next.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
}
