package app.talktofit.exerciseplayer.example

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talktofit.exerciseplayer.Exercise
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(
    exercises: List<Exercise>,
    days: Map<String, DayEntry>,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    updateDay: (LocalDate, (DayEntry) -> DayEntry) -> Unit,
    onAddExercise: (LocalDate) -> Unit,
    health: Map<String, HealthDay> = emptyMap(),
    weekMonday: Boolean = false,
    unitLb: Boolean = false,
    reminderHour: Int,
    onReminderHour: (Int) -> Unit,
    exportJson: () -> String,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val entry = days[selected.toString()] ?: DayEntry()
    var editingId by remember(selected) { mutableStateOf<String?>(null) }
    val monthWorkouts = remember(days, month) {
        days.count { (date, e) -> e.status == DayStatus.DONE && date.startsWith(month.toString()) }
    }
    val monthRest = remember(days, month) {
        days.count { (date, e) -> e.status == DayStatus.REST && date.startsWith(month.toString()) }
    }
    val first = month.atDay(1)
    val blanks = if (weekMonday) first.dayOfWeek.value - 1 else first.dayOfWeek.value % 7
    val cells: List<LocalDate?> = List(blanks) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }

    LazyColumn(
        Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScreenTitle("Calendar", "Green done · red not done · blue rest. Tap a day to see and register exercises.")
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill("‹", false, label = "Previous month") { onMonth(month.minusMonths(1)) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                            color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                        )
                        Text("$monthWorkouts workouts · $monthRest rest days", color = Quiet, fontSize = 12.sp)
                    }
                    Pill("›", false, label = "Next month") { onMonth(month.plusMonths(1)) }
                }
                Row(Modifier.fillMaxWidth()) {
                    for (day in if (weekMonday) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")) {
                        Text(day, Modifier.weight(1f), color = Quiet, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        items(cells.chunked(7)) { week ->
            Row(Modifier.fillMaxWidth()) {
                for (date in week) {
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.5.dp)) {
                        if (date != null) {
                            val status = days[date.toString()]?.status
                            val target = when (status) {
                                DayStatus.DONE -> Good
                                DayStatus.NOT_DONE -> Accent
                                DayStatus.REST -> RestBlue
                                null -> Panel
                            }
                            val fill by animateColorAsState(target)
                            Box(
                                Modifier.fillMaxSize().clip(Rounded).background(fill)
                                    .then(
                                        when {
                                            date == today -> Modifier.border(2.dp, Brand, Rounded)
                                            date == selected -> Modifier.border(2.dp, Quiet, Rounded)
                                            else -> Modifier
                                        }
                                    )
                                    .clickable { onSelect(date) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${date.dayOfMonth}",
                                    color = if (status == null) Ink else Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = if (date == today || status != null) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Box(Modifier.weight(1f).aspectRatio(1f)) }
            }
        }
        item {
            Column(
                Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")),
                    color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                )
                health[selected.toString()]?.let { h ->
                    val parts = listOfNotNull(
                        h.sleepText?.let { "Sleep $it" },
                        h.restingHr?.let { "RHR $it" },
                        h.hrvMs?.let { "HRV ${it.toInt()} ms" },
                        h.steps?.let { "%,d steps".format(it) },
                        h.spo2?.let { "SpO2 ${trimNum(it)}%" },
                        h.latestHr?.let { "Pulse $it bpm" },
                        h.weightKg?.let { "${displayWeight(it, unitLb)} ${if (unitLb) "lb" else "kg"}" },
                    )
                    if (parts.isNotEmpty()) {
                        Text(
                            parts.joinToString("  ·  "),
                            Modifier.fillMaxWidth().card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp),
                            color = Ink, fontSize = 13.sp,
                        )
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("Workout done", entry.status == DayStatus.DONE, color = Good) {
                        updateDay(selected) { it.copy(status = DayStatus.DONE) }
                    }
                    Pill("Rest day", entry.status == DayStatus.REST, color = RestBlue) {
                        updateDay(selected) { it.copy(status = DayStatus.REST) }
                    }
                    Pill("Not done", entry.status == DayStatus.NOT_DONE, color = Accent) {
                        updateDay(selected) { it.copy(status = DayStatus.NOT_DONE) }
                    }
                    if (entry.status != null) {
                        Pill("Clear", false) { updateDay(selected) { it.copy(status = null) } }
                    }
                }
                when {
                    entry.status == DayStatus.NOT_DONE ->
                        Text("Marked as not done.", color = Quiet, fontSize = 14.sp)
                    entry.status == DayStatus.REST && entry.entries.isEmpty() ->
                        Text("Rest day. Recovery is training too.", color = Quiet, fontSize = 14.sp)
                    entry.entries.isEmpty() ->
                        Text("No exercises registered for this day yet.", color = Quiet, fontSize = 14.sp)
                    else -> Text(
                        if (entry.entries.size == 1) "1 exercise · tap it to log sets"
                        else "${entry.entries.size} exercises · tap one to log sets",
                        color = Quiet, fontSize = 13.sp,
                    )
                }
            }
        }
        items(entry.entries, key = { it.exerciseId }) { logEntry ->
            val exercise = byId[logEntry.exerciseId]
            Column(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f).pressable {
                            editingId = if (editingId == logEntry.exerciseId) null else logEntry.exerciseId
                        }
                    ) {
                        Text(exercise?.name ?: logEntry.exerciseId, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                logEntry.sets.isEmpty() -> exercise?.muscles?.joinToString(" · ") { it.name } ?: ""
                                else -> logEntry.sets.joinToString("   ") { set ->
                                    if (set.weight > 0) "${set.reps} × ${displayWeight(set.weight, unitLb)} ${if (unitLb) "lb" else "kg"}" else "${set.reps} reps"
                                }
                            },
                            color = Quiet, fontSize = 12.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "✕", color = Accent, fontSize = 16.sp,
                        modifier = Modifier.clip(Rounded)
                            .clickable { updateDay(selected) { it.without(logEntry.exerciseId) } }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (editingId == logEntry.exerciseId) {
                    SetsEditor(
                        unitLb = unitLb,
                        sets = logEntry.sets,
                        onChange = { sets ->
                            updateDay(selected) { it.withEntry(logEntry.copy(sets = sets)) }
                        },
                    )
                }
            }
        }
        item {
            Column(
                Modifier.padding(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Pill("+ Add exercise", false, Modifier.fillMaxWidth()) { onAddExercise(selected) }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Body weight (${if (unitLb) "lb" else "kg"})", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Optional, for this day", color = Quiet, fontSize = 12.sp)
                    }
                    NumberField(
                        value = entry.bodyWeight?.let { displayWeight(it, unitLb) } ?: "",
                        placeholder = if (unitLb) "lb" else "kg",
                        modifier = Modifier.width(96.dp),
                    ) { text ->
                        updateDay(selected) { it.copy(bodyWeight = text.toDoubleOrNull()?.let { v -> if (unitLb) v / 2.20462 else v }) }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Note", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    BasicTextField(
                        entry.note,
                        { text -> updateDay(selected) { it.copy(note = text) } },
                        Modifier.fillMaxWidth(),
                        textStyle = Body,
                        cursorBrush = SolidColor(Brand),
                        decorationBox = { field ->
                            Box(Modifier.card(PanelSoft).padding(horizontal = 16.dp, vertical = 13.dp)) {
                                if (entry.note.isEmpty()) {
                                    Text("How did it feel? Any pain, PR, energy…", color = Quiet, fontSize = 14.sp)
                                }
                                field()
                            }
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Daily reminder", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Nudges you if today is not marked yet.",
                        color = Quiet, fontSize = 12.sp,
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Pill("Off", reminderHour < 0) { onReminderHour(-1) }
                        for (hour in listOf(6, 7, 17, 18, 19, 20)) {
                            val label = when {
                                hour < 12 -> "$hour AM"
                                hour == 12 -> "12 PM"
                                else -> "${hour - 12} PM"
                            }
                            Pill(label, reminderHour == hour) { onReminderHour(hour) }
                        }
                    }
                }

                Pill("Export / backup log", false, Modifier.fillMaxWidth()) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "ChargeFit workout log backup")
                        putExtra(Intent.EXTRA_TEXT, exportJson())
                    }
                    context.startActivity(Intent.createChooser(send, "Export workout log"))
                }
            }
        }
    }
}

@Composable
private fun SetsEditor(sets: List<SetLog>, unitLb: Boolean = false, onChange: (List<SetLog>) -> Unit) {
    Column(
        Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Set", Modifier.width(44.dp), color = Quiet, fontSize = 12.sp)
            Text("Reps", Modifier.weight(1f), color = Quiet, fontSize = 12.sp)
            Text("Weight (${if (unitLb) "lb" else "kg"})", Modifier.weight(1f), color = Quiet, fontSize = 12.sp)
            Box(Modifier.width(32.dp))
        }
        sets.forEachIndexed { index, set ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", Modifier.width(44.dp), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                NumberField(
                    value = if (set.reps == 0) "" else "${set.reps}",
                    placeholder = "reps",
                    modifier = Modifier.weight(1f),
                    integer = true,
                ) { text ->
                    onChange(sets.mapIndexed { i, s -> if (i == index) s.copy(reps = text.toIntOrNull() ?: 0) else s })
                }
                NumberField(
                    value = if (set.weight == 0.0) "" else displayWeight(set.weight, unitLb),
                    placeholder = if (unitLb) "lb" else "kg",
                    modifier = Modifier.weight(1f),
                ) { text ->
                    onChange(sets.mapIndexed { i, s -> if (i == index) s.copy(weight = text.toDoubleOrNull()?.let { v -> if (unitLb) v / 2.20462 else v } ?: 0.0) else s })
                }
                Text(
                    "✕", color = Accent, fontSize = 15.sp,
                    modifier = Modifier.width(32.dp).clip(Rounded)
                        .clickable { onChange(sets.filterIndexed { i, _ -> i != index }) }
                        .padding(vertical = 6.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Pill("+ Add set", false) {
            onChange(sets + (sets.lastOrNull() ?: SetLog(reps = 10)))
        }
    }
}

@Composable
fun NumberField(
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    integer: Boolean = false,
    onChange: (String) -> Unit,
) {
    BasicTextField(
        value,
        { text ->
            val clean = text.filter { it.isDigit() || (!integer && it == '.') }
            if (clean.count { it == '.' } <= 1 && clean.length <= 7) onChange(clean)
        },
        modifier,
        textStyle = Body,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal,
        ),
        cursorBrush = SolidColor(Brand),
        decorationBox = { field ->
            Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                if (value.isEmpty()) Text(placeholder, color = Quiet, fontSize = 14.sp)
                field()
            }
        },
    )
}

fun trimNum(value: Double): String =
    if (value == value.toLong().toDouble()) "${value.toLong()}" else "$value"


/** Weight stored in kg, shown in the chosen unit. */
fun displayWeight(kg: Double, unitLb: Boolean): String =
    trimNum(if (unitLb) Math.round(kg * 2.20462 * 10) / 10.0 else kg)
