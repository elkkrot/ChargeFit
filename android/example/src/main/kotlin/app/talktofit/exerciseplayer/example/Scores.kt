package app.talktofit.exerciseplayer.example

import kotlin.math.roundToInt

/**
 * Our own Charge / Rest / Effort scores, computed from the raw numbers NOOP
 * writes to Health Connect. NOOP's own scores are not shared, so these are
 * honest approximations against your own baselines, not medical readings.
 */
data class DayScores(val charge: Int?, val rest: Int?, val effort: Int?)

private fun median(values: List<Double>): Double? =
    values.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }

private fun clampScore(value: Double): Int = value.roundToInt().coerceIn(0, 100)

fun scoresFor(day: HealthDay, history: Collection<HealthDay>): DayScores {
    val past = history.filter { it.date < day.date }.sortedBy { it.date }.takeLast(14)

    val rest = day.sleepMinutes?.let { minutes ->
        // 8h = 100, each missing hour costs about 18 points.
        clampScore(100.0 - (480 - minutes).coerceAtLeast(0) * 0.3)
    }

    val parts = mutableListOf<Pair<Double, Double>>() // score, weight
    rest?.let { parts += it.toDouble() to 0.45 }
    val hrvBase = median(past.mapNotNull { it.hrvMs })
    if (day.hrvMs != null && hrvBase != null && hrvBase > 0) {
        parts += clampScore(50 + (day.hrvMs / hrvBase - 1) * 150).toDouble() to 0.35
    }
    val rhrBase = median(past.mapNotNull { it.restingHr?.toDouble() })
    if (day.restingHr != null && rhrBase != null && rhrBase > 0) {
        parts += clampScore(50 + (rhrBase / day.restingHr - 1) * 300).toDouble() to 0.20
    }
    val charge = if (parts.isEmpty()) null
    else clampScore(parts.sumOf { it.first * it.second } / parts.sumOf { it.second })

    val effortParts = mutableListOf<Double>()
    day.exerciseMinutes?.let { effortParts += clampScore(it / 90.0 * 100).toDouble() }
    day.steps?.let { effortParts += clampScore(it / 12000.0 * 100).toDouble() }
    day.calories?.let { effortParts += clampScore((it - 1600).coerceAtLeast(0.0) / 1200.0 * 100).toDouble() }
    val effort = if (effortParts.isEmpty()) null else clampScore(effortParts.average())

    return DayScores(charge, rest, effort)
}

fun chargeLabel(charge: Int): String = when {
    charge >= 80 -> "Body charged — good day to train hard."
    charge >= 60 -> "Decent charge — train, keep it controlled."
    charge >= 40 -> "Low charge — light session or mobility."
    else -> "Very low charge — rest is the workout today."
}

fun suggestedPlan(charge: Int): String = when {
    charge >= 80 -> "Push, Pull or Legs — full effort."
    charge >= 60 -> "Upper or Lower Body at moderate weight."
    charge >= 40 -> "Home / Bodyweight, easy pace."
    else -> "Rest day. Walk, stretch, sleep early."
}

/** Hours of sleep behind an 8h target over the last 7 recorded nights. */
fun sleepDebtHours(history: Collection<HealthDay>): Double? {
    val nights = history.filter { it.sleepMinutes != null }.sortedBy { it.date }.takeLast(7)
    if (nights.isEmpty()) return null
    return nights.sumOf { (480 - (it.sleepMinutes ?: 480)).coerceAtLeast(0) } / 60.0
}

/** Suggested bedtime tonight: usual wake time minus 8h, earlier if in debt. */
fun suggestedBedtime(history: Collection<HealthDay>): String? {
    val wakes = history.mapNotNull { it.wakeMinute }.takeLast(7)
    if (wakes.isEmpty()) return null
    val wake = wakes.average().toInt()
    val debt = sleepDebtHours(history) ?: 0.0
    val extra = minOf(debt * 30, 60.0).toInt() // repay up to an extra hour
    var bed = wake - 480 - extra
    if (bed < 0) bed += 24 * 60
    val hour24 = bed / 60
    val minute = bed % 60
    val suffix = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return "$hour12:${minute.toString().padStart(2, '0')} $suffix"
}

/** Resting HR up + HRV down together can precede illness or overtraining. */
fun recoveryWarning(day: HealthDay, history: Collection<HealthDay>): String? {
    val past = history.filter { it.date < day.date }.sortedBy { it.date }.takeLast(14)
    val rhrBase = median(past.mapNotNull { it.restingHr?.toDouble() }) ?: return null
    val hrvBase = median(past.mapNotNull { it.hrvMs }) ?: return null
    val rhrUp = day.restingHr != null && day.restingHr >= rhrBase + 5
    val hrvDown = day.hrvMs != null && day.hrvMs <= hrvBase * 0.8
    return if (rhrUp && hrvDown) {
        "Resting HR is up and HRV is down vs your baseline — possible illness or " +
            "overtraining. Consider a rest day."
    } else null
}

/** Low charge several days running while still training hard. */
fun deloadWarning(history: Collection<HealthDay>, days: Map<String, DayEntry>): String? {
    val recent = history.sortedBy { it.date }.takeLast(4)
    if (recent.size < 3) return null
    val charges = recent.mapNotNull { scoresFor(it, history).charge }
    if (charges.size < 3 || charges.takeLast(3).any { it >= 55 }) return null
    val trainedHard = recent.count { days[it.date]?.status == DayStatus.DONE }
    return if (trainedHard >= 2) {
        "Charge has been low 3+ days while you keep training — a light deload week would help."
    } else null
}
