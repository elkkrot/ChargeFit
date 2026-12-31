package app.talktofit.exerciseplayer.example

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import org.json.JSONObject

/** Body measurement fields people tape-measure monthly. Values in cm, weight kg, body fat %. */
val MeasureFields: List<Triple<String, String, String>> = listOf(
    Triple("weight", "Weight", "kg"),
    Triple("bodyFat", "Body fat", "%"),
    Triple("neck", "Neck", "cm"),
    Triple("shoulders", "Shoulders", "cm"),
    Triple("chest", "Chest", "cm"),
    Triple("waist", "Waist", "cm"),
    Triple("hips", "Hips", "cm"),
    Triple("bicepsL", "Biceps L", "cm"),
    Triple("bicepsR", "Biceps R", "cm"),
    Triple("forearmL", "Forearm L", "cm"),
    Triple("forearmR", "Forearm R", "cm"),
    Triple("thighL", "Thigh L", "cm"),
    Triple("thighR", "Thigh R", "cm"),
    Triple("calfL", "Calf L", "cm"),
    Triple("calfR", "Calf R", "cm"),
)

/** Monthly body measurements + manual steps, saved on the phone. */
class BodyStore(context: Context) {
    private val prefs = context.getSharedPreferences("body_measurements", Context.MODE_PRIVATE)

    fun load(): Map<String, Map<String, Double>> {
        val raw = prefs.getString("entries", null) ?: return emptyMap()
        return parse(raw)
    }

    fun parse(raw: String): Map<String, Map<String, Double>> = try {
        val json = JSONObject(raw)
        buildMap {
            for (date in json.keys()) {
                val o = json.getJSONObject(date)
                put(date, buildMap { for (k in o.keys()) put(k, o.optDouble(k)) })
            }
        }
    } catch (e: Exception) {
        emptyMap()
    }

    fun toJson(entries: Map<String, Map<String, Double>>): String {
        val json = JSONObject()
        for ((date, values) in entries.toSortedMap()) {
            val o = JSONObject()
            for ((k, v) in values) o.put(k, v)
            json.put(date, o)
        }
        return json.toString()
    }

    fun save(entries: Map<String, Map<String, Double>>) {
        prefs.edit().putString("entries", toJson(entries)).apply()
    }

    var manualSteps: Map<String, Long>
        get() {
            val raw = prefs.getString("manualSteps", null) ?: return emptyMap()
            return try {
                val json = JSONObject(raw)
                buildMap { for (d in json.keys()) put(d, json.optLong(d)) }
            } catch (e: Exception) {
                emptyMap()
            }
        }
        set(value) {
            val json = JSONObject()
            for ((d, v) in value) json.put(d, v)
            prefs.edit().putString("manualSteps", json.toString()).apply()
        }
}

@Composable
fun NumberField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Quiet, fontSize = 12.sp)
        BasicTextField(
            value, onChange, Modifier.fillMaxWidth(),
            textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            decorationBox = { field ->
                Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                    if (value.isEmpty()) Text("—", color = Quiet, fontSize = 15.sp)
                    field()
                }
            },
        )
    }
}

/** Steps today vs goal, last 7 days, and manual entry when no tracker syncs. */
@Composable
fun StepsCard(
    health: Map<String, HealthDay>,
    manualSteps: Map<String, Long>,
    goal: Int,
    onManualSteps: (Long) -> Unit,
) {
    val today = LocalDate.now()
    val synced = health[today.toString()]?.steps
    val manual = manualSteps[today.toString()]
    val steps = synced ?: manual ?: 0L
    var input by remember(manual) { mutableStateOf(manual?.toString() ?: "") }
    val last7 = (6 downTo 0).map { back ->
        val date = today.minusDays(back.toLong()).toString()
        (health[date]?.steps ?: manualSteps[date] ?: 0L).toDouble()
    }
    Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Steps", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                when {
                    synced != null -> "from Health Connect"
                    manual != null -> "manual entry"
                    else -> "no data today"
                },
                color = Quiet, fontSize = 12.sp,
            )
        }
        Text("%,d / %,d steps".format(steps, goal), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(PanelSoft)) {
            Box(
                Modifier.fillMaxWidth((steps.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f))
                    .height(12.dp).clip(CircleShape).background(BrandBrush)
            )
        }
        if (last7.any { it > 0 }) {
            Text("Last 7 days", color = Quiet, fontSize = 12.sp)
            BarChart(last7)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            NumberField("Enter today's steps manually", input, Modifier.weight(1f)) { input = it }
            Pill("Save", false, color = Good) { input.toLongOrNull()?.let(onManualSteps) }
        }
    }
}

/** Profile summary + monthly tape measurements with history and change vs last time. */
@Composable
fun BodyCard(
    measurements: Map<String, Map<String, Double>>,
    age: Int,
    sex: String,
    heightCm: Double,
    onSave: (Map<String, Double>) -> Unit,
) {
    val sorted = measurements.entries.sortedBy { it.key }
    val latest = sorted.lastOrNull()
    val previous = sorted.dropLast(1).lastOrNull()
    var inputs by remember(latest?.key) {
        mutableStateOf(MeasureFields.associate { (key, _, _) ->
            key to (latest?.value?.get(key)?.let { trimNum(it) } ?: "")
        })
    }
    var chartField by remember { mutableStateOf("waist") }
    val weight = latest?.value?.get("weight")
    val bmi = if (weight != null && heightCm > 0) weight / ((heightCm / 100) * (heightCm / 100)) else null

    Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Body measurements", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            listOfNotNull(
                if (age > 0) "Age $age" else null,
                sex.ifBlank { null },
                if (heightCm > 0) "Height ${trimNum(heightCm)} cm" else null,
                weight?.let { "Weight ${trimNum(it)} kg" },
                bmi?.let { "BMI ${"%.1f".format(it)}" },
            ).joinToString(" · ").ifBlank { "Add age, sex and height in Settings → Profile." },
            color = Quiet, fontSize = 13.sp,
        )
        if (latest != null) {
            Text("Last measured ${latest.key} — change vs previous in brackets.", color = Quiet, fontSize = 12.sp)
            for ((key, label, unit) in MeasureFields) {
                val v = latest.value[key] ?: continue
                val prev = previous?.value?.get(key)
                val change = prev?.let { v - it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = Ink, fontSize = 14.sp)
                    Text(
                        "${trimNum(v)} $unit" + (change?.let {
                            "  (${if (it >= 0) "+" else ""}${trimNum(it)})"
                        } ?: ""),
                        color = if (change == null || change == 0.0) Quiet else Brand,
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Text("Measure this month (cm, weight kg)", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        MeasureFields.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((key, label, unit) in pair) {
                    NumberField("$label ($unit)", inputs[key] ?: "", Modifier.weight(1f)) {
                        inputs = inputs + (key to it)
                    }
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
        Pill("Save measurements for today", true, color = Good) {
            val values = inputs.mapNotNull { (k, v) -> v.toDoubleOrNull()?.let { k to it } }.toMap()
            if (values.isNotEmpty()) onSave(values)
        }
        val chartValues = sorted.mapNotNull { it.value[chartField] }
        if (sorted.size > 1) {
            Text("History", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((key, label, _) in MeasureFields) {
                    if (sorted.any { it.value.containsKey(key) }) {
                        Pill(label, chartField == key) { chartField = key }
                    }
                }
            }
            if (chartValues.size > 1) BarChart(chartValues)
            for ((date, values) in sorted.takeLast(6).reversed()) {
                Text(
                    "$date · " + MeasureFields.mapNotNull { (k, label, unit) ->
                        values[k]?.let { "$label ${trimNum(it)}$unit" }
                    }.joinToString(" · "),
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }
    }
}
