package app.talktofit.exerciseplayer.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talktofit.exerciseplayer.Exercise

/** Equipment guessed from the exercise name, for the filter chips. */
fun equipmentOf(exercise: Exercise): String {
    val name = exercise.name.lowercase()
    return when {
        "dumbbell" in name -> "Dumbbell"
        "barbell" in name || "ez bar" in name -> "Barbell"
        "kettlebell" in name -> "Kettlebell"
        "cable" in name -> "Cable"
        "machine" in name || "smith" in name -> "Machine"
        "band" in name -> "Band"
        listOf(
            "bodyweight", "push up", "push-up", "pull up", "pull-up", "plank", "crunch",
            "sit-up", "sit up", "burpee", "mountain climber", "glute bridge", "wall sit",
            "forward lunge", "bodyweight squat", "dip", "leg raise", "jumping",
        ).any { it in name } -> "Bodyweight"
        else -> "Other"
    }
}

val EquipmentFilters = listOf(
    "All", "Bodyweight", "Dumbbell", "Barbell", "Cable", "Machine", "Kettlebell", "Band", "Other",
)

data class Plan(val name: String, val focus: String, val exerciseIds: List<String>)

val Plans = listOf(
    Plan(
        "Push", "Chest · Shoulders · Triceps",
        listOf(
            "barbell-bench-press", "barbell-incline-bench-press", "dumbbell-chest-fly",
            "barbell-overhead-press", "dumbbell-lateral-raise",
            "cable-rope-overhead-tricep-extension", "reverse-grip-tricep-pushdown",
        ),
    ),
    Plan(
        "Pull", "Back · Biceps · Rear delts",
        listOf(
            "barbell-deadlift", "pull-ups", "lat-pulldown", "machine-seated-cable-row",
            "cable-rope-face-pulls", "barbell-curl", "dumbbell-hammer-curl",
        ),
    ),
    Plan(
        "Legs", "Quads · Hamstrings · Glutes · Calves",
        listOf(
            "barbell-squat", "machine-leg-press", "barbell-romanian-deadlift",
            "lying-leg-curl", "machine-leg-extension", "barbell-hip-thrust",
            "standing-calf-raise-machine",
        ),
    ),
    Plan(
        "Upper Body", "Chest · Back · Shoulders · Arms",
        listOf(
            "barbell-bench-press", "lat-pulldown", "machine-seated-cable-row",
            "dumbbell-seated-overhead-press", "dumbbell-lateral-raise",
            "dumbbell-curl", "cable-rope-overhead-tricep-extension",
        ),
    ),
    Plan(
        "Lower Body", "Legs · Glutes · Core",
        listOf(
            "barbell-squat", "barbell-romanian-deadlift", "dumbbell-alternating-forward-lunge",
            "seated-leg-curl", "barbell-hip-thrust", "standing-calf-raise-machine", "crunches",
        ),
    ),
    Plan(
        "Full Body", "Everything, one session",
        listOf(
            "barbell-squat", "barbell-bench-press", "barbell-deadlift", "pull-ups",
            "barbell-overhead-press", "dumbbell-curl", "front-plank-on-elbows",
        ),
    ),
    Plan(
        "Home / Bodyweight", "No equipment needed",
        listOf(
            "push-up", "bodyweight-squat", "forward-lunge", "diamond-push-ups",
            "glute-bridge", "front-plank-on-elbows", "crunches", "bicycle-crunches",
        ),
    ),
)

@Composable
fun PlansScreen(
    exercises: List<Exercise>,
    todayIds: List<String>,
    onOpen: (Exercise) -> Unit,
    onTogglePlanToday: (Plan, Boolean) -> Unit,
) {
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    var openPlan by remember { mutableStateOf<Plan?>(null) }
    val plan = openPlan

    LazyColumn(
        Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                if (plan == null) {
                    ScreenTitle("Plans", "Tap a plan, see the exercises, add it to today in one tap.")
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Pill("‹", false, label = "Back to plans") { openPlan = null }
                        Column {
                            Text(plan.name, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                            Text(plan.focus, color = Quiet, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        if (plan == null) {
            items(Plans, key = { it.name }) { item ->
                val inToday = item.exerciseIds.all { it in todayIds }
                Column(
                    Modifier.fillMaxWidth().card().pressable { openPlan = item }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.name, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${item.exerciseIds.size} exercises" + if (inToday) " · ✓ today" else "",
                            color = if (inToday) Good else Brand,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(item.focus, color = Quiet, fontSize = 13.sp)
                }
            }
        } else {
            items(plan.exerciseIds, key = { it }) { id ->
                val exercise = byId[id]
                if (exercise != null) {
                    ExerciseRow(exercise) { onOpen(exercise) }
                }
            }
            item {
                Column(
                    Modifier.padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val inTodayCount = plan.exerciseIds.count { it in todayIds }
                    val allInToday = inTodayCount == plan.exerciseIds.size
                    Pill(
                        when {
                            allInToday -> "✓ Added to today — tap to remove"
                            inTodayCount > 0 -> "+ Add remaining ${plan.exerciseIds.size - inTodayCount} to today"
                            else -> "+ Add plan to today"
                        },
                        allInToday,
                        Modifier.fillMaxWidth(),
                        color = Good,
                    ) {
                        onTogglePlanToday(plan, !allInToday)
                    }
                    Text(
                        "Select adds every exercise to today's calendar day and marks it green. " +
                            "Tap again to deselect and remove them from today. " +
                            "Then open Calendar to log sets, reps and weight.",
                        color = Quiet, fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
