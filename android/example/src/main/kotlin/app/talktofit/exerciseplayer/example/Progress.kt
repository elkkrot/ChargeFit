package app.talktofit.exerciseplayer.example

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talktofit.exerciseplayer.Exercise
import java.time.LocalDate

private fun fmtWeight(w: Double): String =
    if (w == w.toLong().toDouble()) "${w.toLong()} kg" else "$w kg"

@Composable
fun ProgressScreen(
    exercises: List<Exercise>,
    days: Map<String, DayEntry>,
    health: Map<String, HealthDay> = emptyMap(),
    healthMessage: String? = null,
    onSyncHealth: () -> Unit = {},
    measurements: Map<String, Map<String, Double>> = emptyMap(),
    onSaveMeasurements: (Map<String, Double>) -> Unit = {},
    manualSteps: Map<String, Long> = emptyMap(),
    onManualSteps: (Long) -> Unit = {},
    stepsGoal: Int = 8000,
    age: Int = 0,
    sex: String = "",
    heightCm: Double = 0.0,
) {
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val today = LocalDate.now()

    val totalWorkouts = days.values.count { it.status == DayStatus.DONE }
    val streak = remember(days) {
        var count = 0
        var day = if (days[today.toString()]?.status == DayStatus.DONE) today else today.minusDays(1)
        while (days[day.toString()]?.status == DayStatus.DONE) {
            count++; day = day.minusDays(1)
        }
        count
    }
    fun volumeBetween(from: LocalDate, to: LocalDate): Double =
        days.entries.filter { (date, _) ->
            val d = runCatching { LocalDate.parse(date) }.getOrNull()
            d != null && !d.isBefore(from) && !d.isAfter(to)
        }.sumOf { (_, e) -> e.entries.sumOf { it.volume } }
    val volumeWeek = volumeBetween(today.minusDays(6), today)
    val volumePrev = volumeBetween(today.minusDays(13), today.minusDays(7))

    // Personal records: heaviest weight ever logged per exercise.
    val prs = remember(days) {
        val best = mutableMapOf<String, Double>()
        for ((_, day) in days) for (entry in day.entries) {
            val top = entry.topWeight
            if (top > (best[entry.exerciseId] ?: 0.0)) best[entry.exerciseId] = top
        }
        best.entries.sortedByDescending { it.value }
    }
    var chartId by remember(prs) { mutableStateOf(prs.firstOrNull()?.key) }
    val chartPoints = remember(days, chartId) {
        days.entries.mapNotNull { (date, day) ->
            val entry = chartId?.let { day.entry(it) } ?: return@mapNotNull null
            if (entry.topWeight <= 0) null else date to entry.topWeight
        }.sortedBy { it.first }
    }
    // Muscle heatmap: primary-muscle exercise count, last 7 days.
    val muscleCounts = remember(days, exercises) {
        val counts = mutableMapOf<String, Int>()
        for ((date, day) in days) {
            val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: continue
            if (d.isBefore(today.minusDays(6)) || d.isAfter(today)) continue
            for (entry in day.entries) {
                val muscle = byId[entry.exerciseId]?.muscles?.firstOrNull()?.name ?: continue
                counts[muscle] = (counts[muscle] ?: 0) + 1
            }
        }
        counts.entries.sortedByDescending { it.value }
    }
    val bodyWeights = remember(days) {
        days.entries.mapNotNull { (date, day) -> day.bodyWeight?.let { date to it } }
            .sortedBy { it.first }
    }

    LazyColumn(
        Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                ScreenTitle("Progress", "Your training, at a glance.")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("$totalWorkouts", "workouts", Modifier.weight(1f))
                StatCard("$streak", "day streak", Modifier.weight(1f))
                StatCard(
                    if (volumeWeek >= 1000) "${(volumeWeek / 1000).toInt()}t" else "${volumeWeek.toInt()}",
                    "kg volume · 7d",
                    Modifier.weight(1f),
                )
            }
        }

        item {
            Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Health Connect", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Pulse, charge, rest and energy from Health Connect.", color = Quiet, fontSize = 12.sp)
                    }
                    Pill("Sync", false, color = Good) { onSyncHealth() }
                }
                if (healthMessage != null) Text(healthMessage, color = Quiet, fontSize = 12.sp)
                val latest = health.values.maxByOrNull { it.date }
                if (latest == null) {
                    Text(
                        "No health data yet. Connect Health Connect: tap Sync and allow " +
                            "reading. Any watch or app that writes to Health Connect works — " +
                            "steps, sleep, pulse, weight, height and more.",
                        color = Quiet, fontSize = 13.sp,
                    )
                } else {
                    val scores = scoresFor(latest, health.values)
                    Text("Latest · ${latest.date}", color = Quiet, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(scores.charge?.toString() ?: "—", "charge", Modifier.weight(1f))
                        StatCard(scores.rest?.toString() ?: "—", "rest", Modifier.weight(1f))
                        StatCard(scores.effort?.toString() ?: "—", "effort", Modifier.weight(1f))
                    }
                    scores.charge?.let { charge ->
                        Text(
                            "${chargeLabel(charge)} Suggested: ${suggestedPlan(charge)}",
                            Modifier.fillMaxWidth().card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp),
                            color = Ink, fontSize = 13.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(latest.latestHr?.let { "$it bpm" } ?: latest.avgHr?.let { "$it bpm" } ?: "—", "pulse", Modifier.weight(1f))
                        StatCard(latest.restingHr?.let { "$it" } ?: "—", "resting HR", Modifier.weight(1f))
                        StatCard(latest.hrvMs?.let { "${it.toInt()} ms" } ?: "—", "HRV", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(latest.sleepText ?: "—", "sleep", Modifier.weight(1f))
                        StatCard(latest.steps?.let { "%,d".format(it) } ?: "—", "steps", Modifier.weight(1f))
                        StatCard(latest.spo2?.let { "${trimNum(it)}%" } ?: "—", "SpO2", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(latest.weightKg?.let { "${trimNum(it)} kg" } ?: "—", "weight", Modifier.weight(1f))
                        StatCard(latest.vo2Max?.let { trimNum(it) } ?: "—", "VO2 max", Modifier.weight(1f))
                        StatCard(latest.calories?.let { "%,d".format(it.toInt()) } ?: "—", "calories", Modifier.weight(1f))
                    }
                    sleepDebtHours(health.values)?.let { debt ->
                        Text(
                            "Sleep debt this week: ${"%.1f".format(debt)}h" +
                                (suggestedBedtime(health.values)?.let { " · sleep by $it tonight" } ?: ""),
                            color = Quiet, fontSize = 13.sp,
                        )
                    }
                    recoveryWarning(latest, health.values)?.let {
                        Text(it, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    deloadWarning(health.values, days)?.let {
                        Text(it, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    val sleepDays = health.values.filter { it.sleepMinutes != null }
                        .sortedBy { it.date }.takeLast(14)
                    if (sleepDays.size > 1) {
                        Text("Sleep · last ${sleepDays.size} nights", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        BarChart(sleepDays.map { (it.sleepMinutes ?: 0) / 60.0 })
                    }
                    val week = health.values.sortedBy { it.date }.takeLast(7)
                    val avgCharge = week.mapNotNull { scoresFor(it, health.values).charge }
                        .takeIf { it.isNotEmpty() }?.average()
                    if (avgCharge != null) {
                        Text(
                            "Weekly report: average charge ${avgCharge.toInt()}, " +
                                "${week.count { days[it.date]?.status == DayStatus.DONE }} workouts, " +
                                "average sleep ${"%.1f".format(week.mapNotNull { it.sleepMinutes }.average() / 60)}h.",
                            color = Quiet, fontSize = 13.sp,
                        )
                    }
                }
            }
        }
        item { StepsCard(health, manualSteps, stepsGoal, onManualSteps) }
        item { BodyCard(measurements, age, sex, heightCm, onSaveMeasurements) }
        item {
            Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Volume trend", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Last 7 days ${volumeWeek.toInt()} kg · previous 7 days ${volumePrev.toInt()} kg" +
                        when {
                            volumePrev <= 0 && volumeWeek > 0 -> " — first week logged, keep going."
                            volumeWeek > volumePrev -> " — up, progressive overload working."
                            volumeWeek < volumePrev -> " — down a bit, check recovery."
                            else -> ""
                        },
                    color = Quiet, fontSize = 13.sp,
                )
                if (volumeWeek <= 0) {
                    Text(
                        "Log sets with reps and weight on the Calendar to unlock volume, PRs and charts.",
                        color = Quiet, fontSize = 13.sp,
                    )
                }
            }
        }
        if (prs.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Top weight over time", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((id, _) in prs.take(10)) {
                            Pill(byId[id]?.name ?: id, chartId == id) { chartId = id }
                        }
                    }
                    if (chartPoints.isNotEmpty()) {
                        BarChart(chartPoints.map { it.second })
                        Text(
                            "${byId[chartId]?.name ?: ""} · best ${fmtWeight(chartPoints.maxOf { it.second })}" +
                                " · ${chartPoints.size} sessions",
                            color = Quiet, fontSize = 12.sp,
                        )
                    }
                }
            }
            item {
                Text("Personal records", Modifier.padding(top = 6.dp), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            items(prs.take(15), key = { it.key }) { (id, weight) ->
                Row(
                    Modifier.fillMaxWidth().card().padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(byId[id]?.name ?: id, Modifier.weight(1f), color = Ink, fontSize = 15.sp)
                    Text(fmtWeight(weight), color = Brand, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (muscleCounts.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Muscles trained · last 7 days", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    val max = muscleCounts.maxOf { it.value }.toFloat()
                    for ((muscle, count) in muscleCounts) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(muscle, Modifier.weight(0.32f), color = Ink, fontSize = 13.sp)
                            Box(
                                Modifier.weight(0.58f).height(10.dp).clip(CircleShape).background(PanelSoft)
                            ) {
                                Box(
                                    Modifier.fillMaxWidth(count / max).height(10.dp)
                                        .clip(CircleShape).background(BrandBrush)
                                )
                            }
                            Text("$count", Modifier.weight(0.10f), color = Quiet, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (bodyWeights.isNotEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().card().padding(18.dp).padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Body weight", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    BarChart(bodyWeights.map { it.second })
                    Text(
                        "Latest ${fmtWeight(bodyWeights.last().second)} · ${bodyWeights.size} entries",
                        color = Quiet, fontSize = 12.sp,
                    )
                }
            }
        }
        item { Box(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.card().padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = Quiet, fontSize = 11.sp)
    }
}

@Composable
fun BarChart(values: List<Double>) {
    val brand = Brand
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        if (values.isEmpty()) return@Canvas
        val max = values.max().toFloat().coerceAtLeast(1f)
        val min = values.min().toFloat()
        val floor = if (max - min < max * 0.2f) min * 0.9f else 0f
        val slot = size.width / values.size
        val barWidth = (slot * 0.55f).coerceAtMost(36f)
        values.forEachIndexed { i, v ->
            val h = ((v.toFloat() - floor) / (max - floor).coerceAtLeast(1f)) * size.height
            drawRoundRect(
                color = brand,
                topLeft = Offset(i * slot + (slot - barWidth) / 2, size.height - h),
                size = Size(barWidth, h.coerceAtLeast(4f)),
                cornerRadius = CornerRadius(6f, 6f),
            )
        }
    }
}
