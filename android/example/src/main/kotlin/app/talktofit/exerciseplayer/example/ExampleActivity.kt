package app.talktofit.exerciseplayer.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color.TRANSPARENT
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.talktofit.exerciseplayer.Exercise
import app.talktofit.exerciseplayer.ExerciseLibrary
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExampleActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val bars = SystemBarStyle.dark(TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val library = ExerciseLibrary(assets)
        setContent { Example(library) }
    }
}

/** Muscle categories in body order, top to bottom. */
private val MuscleOrder = listOf(
    "Chest", "Lats", "Upper Back", "Traps",
    "Front Delts", "Side Delts", "Rear Delts",
    "Biceps", "Triceps", "Forearms",
    "Core", "Obliques", "Lower Back",
    "Glutes", "Quads", "Hamstrings",
    "Adductors", "Abductors", "Hip Flexors",
    "Calves", "Tibialis", "Neck",
)

private const val AllExercises = "All Exercises"
private const val Favourites = "★ Favourites"
private const val Recent = "Recently Viewed"

@Composable
private fun Example(library: ExerciseLibrary) {
    val context = LocalContext.current
    val workoutLog = remember { WorkoutLog(context) }
    val settings = remember { AppSettings(context) }
    var days by remember { mutableStateOf(workoutLog.load()) }
    var favourites by remember { mutableStateOf(settings.favourites) }
    var recent by remember { mutableStateOf(settings.recent) }
    var dark by remember { mutableStateOf(settings.dark) }
    var accent by remember { mutableStateOf(settings.accent) }
    var icon by remember { mutableStateOf(settings.icon) }
    var unitLb by remember { mutableStateOf(settings.unitLb) }
    var weekMonday by remember { mutableStateOf(settings.weekMonday) }
    var chargedNotify by remember { mutableStateOf(settings.chargedNotify) }
    var chargedThreshold by remember { mutableStateOf(settings.chargedThreshold) }
    var bedtimeMinute by remember { mutableStateOf(settings.bedtimeMinute) }
    var autoSyncHealth by remember { mutableStateOf(settings.autoSyncHealth) }
    var reminderHour by remember { mutableStateOf(settings.reminderHour) }
    val scope = rememberCoroutineScope()
    val bodyStore = remember { BodyStore(context) }
    var measurements by remember { mutableStateOf(bodyStore.load()) }
    var manualSteps by remember { mutableStateOf(bodyStore.manualSteps) }
    var profileName by remember { mutableStateOf(settings.profileName) }
    var age by remember { mutableStateOf(settings.age) }
    var sex by remember { mutableStateOf(settings.sex) }
    var heightCm by remember { mutableStateOf(settings.heightCm) }
    var stepsGoal by remember { mutableStateOf(settings.stepsGoal) }
    var measureDay by remember { mutableStateOf(settings.measureDay) }
    var autoBackup by remember { mutableStateOf(settings.autoBackup) }
    var autoBackupDays by remember { mutableStateOf(settings.autoBackupDays) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var photoVersion by remember { mutableStateOf(0) }
    val foodStore = remember { FoodStore(context) }
    var foodDays by remember { mutableStateOf(foodStore.load()) }
    var geminiKey by remember { mutableStateOf(settings.geminiKey) }
    var geminiModel by remember { mutableStateOf(settings.geminiModel) }
    var calorieGoalOverride by remember { mutableStateOf(settings.calorieGoalOverride) }
    var calorieAdjust by remember { mutableStateOf(settings.calorieAdjust) }
    var activityFactor by remember { mutableStateOf(settings.activityFactor) }

    fun backupJson(): String = fullBackupJson(days, measurements, settings, workoutLog, bodyStore, foodDays, foodStore)
    fun runAutoBackupIfDue() {
        if (!settings.autoBackup) return
        val last = settings.lastAutoBackup
        val due = last.isBlank() || runCatching {
            !LocalDate.parse(last).plusDays(settings.autoBackupDays.toLong()).isAfter(LocalDate.now())
        }.getOrDefault(true)
        if (!due) return
        scope.launch(Dispatchers.IO) {
            val message = writeLocalBackup(context, backupJson())
            if (message.startsWith("Backed up")) {
                settings.lastAutoBackup = LocalDate.now().toString()
                backupMessage = "Auto-$message"
            }
        }
    }
    fun applyBackup(parsed: ParsedBackup, source: String) {
        if (parsed.days.isEmpty() && parsed.measurements.isEmpty()) {
            backupMessage = "That backup did not contain ChargeFit data."
            return
        }
        days = days + parsed.days
        workoutLog.save(days)
        measurements = measurements + parsed.measurements
        bodyStore.save(measurements)
        if (parsed.age > 0) { age = parsed.age; settings.age = parsed.age }
        if (parsed.sex.isNotBlank()) { sex = parsed.sex; settings.sex = parsed.sex }
        if (parsed.heightCm > 0) { heightCm = parsed.heightCm; settings.heightCm = parsed.heightCm }
        if (parsed.stepsGoal > 0) { stepsGoal = parsed.stepsGoal; settings.stepsGoal = parsed.stepsGoal }
        if (parsed.foodDays.isNotEmpty()) {
            foodDays = foodDays + parsed.foodDays
            foodStore.save(foodDays)
        }
        backupMessage = "Restored ${parsed.days.size} workout days, " +
            "${parsed.measurements.size} measurement entries and " +
            "${parsed.foodDays.size} food days from $source."
    }
    val healthStore = remember { HealthStore(context) }
    var health by remember { mutableStateOf(healthStore.load()) }
    var healthMessage by remember { mutableStateOf<String?>(null) }

    fun doHealthSync() {
        scope.launch {
            try {
                val fresh = syncHealthConnect(context)
                val merged = health + fresh
                health = merged
                healthStore.save(merged)
                // Fill body weight on calendar days that do not have one yet.
                var updatedDays = days
                for ((date, h) in fresh) {
                    var existing = updatedDays[date]
                    val w = h.weightKg
                    if (w != null && existing?.bodyWeight == null) {
                        existing = (existing ?: DayEntry()).copy(bodyWeight = w)
                        updatedDays = updatedDays + (date to existing)
                    }
                    // A real workout session from Health Connect marks the day green,
                    // unless the user already marked it themselves.
                    if ((h.exerciseMinutes ?: 0) >= 10 && existing?.status == null) {
                        updatedDays = updatedDays +
                            (date to (existing ?: DayEntry()).copy(status = DayStatus.DONE))
                    }
                }
                if (updatedDays != days) {
                    days = updatedDays
                    workoutLog.save(updatedDays)
                }
                // Height fills the profile if empty; weight/body fat fill
                // measurements for that date only where nothing manual exists.
                val syncedHeight = fresh.values.mapNotNull { it.heightCm }.lastOrNull()
                if (syncedHeight != null && settings.heightCm <= 0) {
                    heightCm = syncedHeight
                    settings.heightCm = syncedHeight
                }
                var updatedMeasurements = measurements
                for ((date, h) in fresh) {
                    val existing = updatedMeasurements[date] ?: emptyMap()
                    var merged = existing
                    if (h.weightKg != null && "weight" !in existing) merged = merged + ("weight" to h.weightKg)
                    if (h.bodyFat != null && "bodyFat" !in existing) merged = merged + ("bodyFat" to h.bodyFat)
                    if (merged != existing) updatedMeasurements = updatedMeasurements + (date to merged)
                }
                if (updatedMeasurements != measurements) {
                    measurements = updatedMeasurements
                    bodyStore.save(updatedMeasurements)
                }
                healthMessage = if (fresh.isEmpty()) {
                    "Health Connect has no data yet. Make sure your watch/app writes to Health Connect, then sync again."
                } else {
                    "Synced ${fresh.size} days from Health Connect."
                }
            } catch (e: Exception) {
                healthMessage = "Sync failed: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }
    val healthPermissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(HealthPermissions)) doHealthSync()
        else healthMessage = "Health Connect permission not granted, so nothing was read."
    }
    fun requestHealthSync() {
        if (!healthConnectAvailable(context)) {
            healthMessage = "Health Connect is not available on this phone."
            return
        }
        scope.launch {
            val granted = grantedHealthPermissions(context)
            if (granted.containsAll(HealthPermissions)) doHealthSync()
            else healthPermissionLauncher.launch(HealthPermissions + "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND")
        }
    }
    remember(dark, accent) { setDarkTheme(dark); setAccent(accent, dark); dark }

    fun updateDay(date: LocalDate, change: (DayEntry) -> DayEntry) {
        val key = date.toString()
        val updated = days.toMutableMap()
        val entry = change(updated[key] ?: DayEntry())
        if (entry.isEmpty) updated.remove(key) else updated[key] = entry
        days = updated
        workoutLog.save(updated)
    }
    fun toggleFavourite(id: String) {
        favourites = if (id in favourites) favourites - id else favourites + id
        settings.favourites = favourites
    }

    LaunchedEffect(Unit) {
        scheduleChargeChecks(context, settings.chargedNotify)
        scheduleBedtime(context, settings.bedtimeMinute)
        scheduleMeasureReminder(context, settings.measureDay)
        runAutoBackupIfDue()
        if (settings.autoSyncHealth && healthConnectAvailable(context) &&
            grantedHealthPermissions(context).containsAll(HealthPermissions)
        ) {
            doHealthSync()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val text = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText() ?: ""
                    applyBackup(parseBackup(text, workoutLog, bodyStore, foodStore), "imported file")
                } catch (e: Exception) {
                    backupMessage = "Import failed: ${e.message ?: e.javaClass.simpleName}"
                }
            }
        }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                    if (bytes != null && bytes.isNotEmpty()) {
                        java.io.File(context.filesDir, "profile.jpg").writeBytes(bytes)
                        photoVersion++
                    }
                } catch (e: Exception) {
                    backupMessage = "Photo failed: ${e.message ?: e.javaClass.simpleName}"
                }
            }
        }
    }

    var foodPhotoCallback by remember { mutableStateOf<((android.net.Uri?) -> Unit)?>(null) }
    val foodPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        foodPhotoCallback?.invoke(uri)
        foodPhotoCallback = null
    }

    val exercises by produceState(emptyList<Exercise>()) {
        value = withContext(Dispatchers.IO) { library.exercises() }
    }
    var open by remember { mutableStateOf<Exercise?>(null) }
    var category by remember { mutableStateOf<String?>(null) }
    var includeSecondary by remember { mutableStateOf(false) }
    var equipment by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) } // 0 exercises, 1 calendar, 2 plans, 3 progress
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var pickFor by remember { mutableStateOf<LocalDate?>(null) }

    fun openExercise(item: Exercise) {
        open = item
        recent = (listOf(item.id) + recent.filter { it != item.id }).take(20)
        settings.recent = recent
    }

    val primaryCounts = remember(exercises) {
        exercises.groupingBy { it.muscles.firstOrNull()?.name ?: "Other" }.eachCount()
    }
    val categories = remember(primaryCounts) {
        MuscleOrder.filter { (primaryCounts[it] ?: 0) > 0 } +
            primaryCounts.keys.filter { it !in MuscleOrder }.sorted()
    }
    val inCategory = remember(exercises, category, includeSecondary, favourites, recent) {
        when {
            category == null -> emptyList()
            category == AllExercises -> exercises
            category == Favourites -> exercises.filter { it.id in favourites }
            category == Recent -> recent.mapNotNull { id -> exercises.firstOrNull { it.id == id } }
            includeSecondary -> exercises
                .filter { e -> e.muscles.any { it.name == category } }
                .sortedByDescending { e -> e.muscles.first { it.name == category }.share }
            else -> exercises.filter { it.muscles.firstOrNull()?.name == category }
        }
    }
    val shown = remember(exercises, inCategory, category, search, equipment) {
        val base = if (category == null) exercises else inCategory
        base.filter {
            it.name.contains(search.trim(), ignoreCase = true) &&
                (equipment == "All" || equipmentOf(it) == equipment)
        }
    }

    Box(Modifier.fillMaxSize().background(Page)) {
        val exercise = open
        val picking = pickFor
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = if (exercise == null) 86.dp else 0.dp)) {
            when {
                exercise != null -> {
                    BackHandler { open = null }
                    fun step(by: Int) {
                        val from = shown.ifEmpty { exercises }
                        val at = from.indexOf(exercise)
                        openExercise(from[((if (at < 0) 0 else at) + by).mod(from.size)])
                    }
                    val today = LocalDate.now()
                    val inToday = exercise.id in (days[today.toString()]?.exerciseIds ?: emptyList())
                    ExerciseScreen(
                        exercise, library,
                        onPrevious = { step(-1) }, onNext = { step(1) },
                        inToday = inToday,
                        dark = dark,
                        onToggleToday = {
                            updateDay(today) { entry ->
                                if (exercise.id in entry.exerciseIds) entry.without(exercise.id)
                                else entry.copy(status = DayStatus.DONE).withEntry(LogEntry(exercise.id))
                            }
                        },
                    )
                }
                picking != null -> {
                    BackHandler { pickFor = null }
                    ExercisePicker(
                        exercises = exercises,
                        date = picking,
                        addedIds = days[picking.toString()]?.exerciseIds ?: emptyList(),
                        favourites = favourites,
                        onToggleFavourite = ::toggleFavourite,
                        onToggle = { item ->
                            updateDay(picking) { entry ->
                                if (item.id in entry.exerciseIds) entry.without(item.id)
                                else entry.copy(status = DayStatus.DONE).withEntry(LogEntry(item.id))
                            }
                        },
                        onDone = { pickFor = null },
                    )
                }
                tab == 1 -> CalendarScreen(
                    exercises = exercises,
                    days = days,
                    month = month,
                    onMonth = { month = it },
                    selected = selectedDate,
                    onSelect = { selectedDate = it },
                    updateDay = ::updateDay,
                    onAddExercise = { pickFor = it },
                    health = health,
                    weekMonday = weekMonday,
                    unitLb = unitLb,
                    reminderHour = reminderHour,
                    onReminderHour = { hour ->
                        reminderHour = hour
                        settings.reminderHour = hour
                        scheduleReminder(context, hour)
                    },
                    exportJson = { workoutLog.toJson(days) },
                )
                tab == 2 -> PlansScreen(
                    exercises = exercises,
                    todayIds = days[LocalDate.now().toString()]?.exerciseIds ?: emptyList(),
                    onOpen = ::openExercise,
                    onTogglePlanToday = { plan, add ->
                        updateDay(LocalDate.now()) { entry ->
                            if (add) {
                                var updated = entry.copy(status = DayStatus.DONE)
                                for (id in plan.exerciseIds) {
                                    if (id !in updated.exerciseIds) updated = updated.withEntry(LogEntry(id))
                                }
                                updated
                            } else {
                                var updated = entry
                                for (id in plan.exerciseIds) updated = updated.without(id)
                                if (updated.entries.isEmpty()) updated.copy(status = null) else updated
                            }
                        }
                    },
                )
                tab == 3 -> FoodScreen(
                    foodDays = foodDays,
                    goalKcal = calorieGoal(
                        settings,
                        measurements.entries.maxByOrNull { it.key }?.value?.get("weight")
                            ?: health.values.mapNotNull { it.weightKg }.lastOrNull(),
                    ),
                    geminiKey = geminiKey,
                    geminiModel = geminiModel,
                    onChange = { date, day ->
                        foodDays = foodDays + (date to day)
                        foodStore.save(foodDays)
                    },
                    onPickPhoto = { callback ->
                        foodPhotoCallback = callback
                        foodPhotoLauncher.launch(arrayOf("image/*"))
                    },
                )
                tab == 4 -> ProgressScreen(
                    exercises = exercises, days = days, health = health,
                    healthMessage = healthMessage, onSyncHealth = ::requestHealthSync,
                    measurements = measurements,
                    onSaveMeasurements = { values ->
                        val today = LocalDate.now().toString()
                        measurements = measurements + (today to ((measurements[today] ?: emptyMap()) + values))
                        bodyStore.save(measurements)
                        values["weight"]?.let { w ->
                            updateDay(LocalDate.now()) { it.copy(bodyWeight = w) }
                        }
                        runAutoBackupIfDue()
                    },
                    manualSteps = manualSteps,
                    onManualSteps = { steps ->
                        manualSteps = manualSteps + (LocalDate.now().toString() to steps)
                        bodyStore.manualSteps = manualSteps
                    },
                    stepsGoal = stepsGoal, age = age, sex = sex, heightCm = heightCm,
                )
                tab == 5 -> SettingsScreen(
                    dark = dark,
                    onDark = { dark = it; settings.dark = it },
                    accent = accent,
                    onAccent = { accent = it; settings.accent = it },
                    icon = icon,
                    onIcon = { icon = it; settings.icon = it; applyAppIcon(context, it) },
                    unitLb = unitLb,
                    onUnitLb = { unitLb = it; settings.unitLb = it },
                    weekMonday = weekMonday,
                    onWeekMonday = { weekMonday = it; settings.weekMonday = it },
                    reminderHour = reminderHour,
                    onReminderHour = { hour ->
                        reminderHour = hour
                        settings.reminderHour = hour
                        scheduleReminder(context, hour)
                    },
                    chargedNotify = chargedNotify,
                    onChargedNotify = {
                        chargedNotify = it
                        settings.chargedNotify = it
                        scheduleChargeChecks(context, it)
                    },
                    chargedThreshold = chargedThreshold,
                    onChargedThreshold = { chargedThreshold = it; settings.chargedThreshold = it },
                    bedtimeMinute = bedtimeMinute,
                    onBedtimeMinute = {
                        bedtimeMinute = it
                        settings.bedtimeMinute = it
                        scheduleBedtime(context, it)
                    },
                    autoSyncHealth = autoSyncHealth,
                    onAutoSyncHealth = { autoSyncHealth = it; settings.autoSyncHealth = it },
                    onSyncHealth = ::requestHealthSync,
                    healthMessage = healthMessage,
                    exportJson = { backupJson() },
                    onImport = { importLauncher.launch(arrayOf("*/*")) },
                    profileName = profileName, age = age, sex = sex,
                    heightCm = heightCm, stepsGoal = stepsGoal,
                    onProfile = { name, newAge, newSex, newHeight, newGoal ->
                        profileName = name; settings.profileName = name
                        age = newAge; settings.age = newAge
                        sex = newSex; settings.sex = newSex
                        heightCm = newHeight; settings.heightCm = newHeight
                        stepsGoal = newGoal; settings.stepsGoal = newGoal
                    },
                    photoVersion = photoVersion,
                    onPickPhoto = { photoLauncher.launch(arrayOf("image/*")) },
                    measureDay = measureDay,
                    onMeasureDay = {
                        measureDay = it; settings.measureDay = it
                        scheduleMeasureReminder(context, it)
                    },
                    autoBackup = autoBackup,
                    onAutoBackup = { autoBackup = it; settings.autoBackup = it; runAutoBackupIfDue() },
                    autoBackupDays = autoBackupDays,
                    onAutoBackupDays = { autoBackupDays = it; settings.autoBackupDays = it },
                    onBackupNow = {
                        scope.launch(Dispatchers.IO) {
                            backupMessage = writeLocalBackup(context, backupJson())
                            if (backupMessage?.startsWith("Backed up") == true) {
                                settings.lastAutoBackup = LocalDate.now().toString()
                            }
                        }
                    },
                    onRestoreLocal = {
                        scope.launch(Dispatchers.IO) {
                            val raw = readLocalBackup(context)
                            if (raw == null) {
                                backupMessage = "No local backup found in Downloads/ChargeFit."
                            } else {
                                applyBackup(parseBackup(raw, workoutLog, bodyStore, foodStore), "local backup")
                            }
                        }
                    },
                    backupMessage = backupMessage,
                    geminiKey = geminiKey, geminiModel = geminiModel,
                    calorieGoalOverride = calorieGoalOverride,
                    calorieAdjust = calorieAdjust, activityFactor = activityFactor,
                    onFoodSettings = { key, model, goal, adjust, activity ->
                        geminiKey = key; settings.geminiKey = key
                        geminiModel = model; settings.geminiModel = model
                        calorieGoalOverride = goal; settings.calorieGoalOverride = goal
                        calorieAdjust = adjust; settings.calorieAdjust = adjust
                        activityFactor = activity; settings.activityFactor = activity
                    },
                    onClearLog = {
                        days = emptyMap()
                        workoutLog.save(emptyMap())
                    },
                )
                category == null && search.isBlank() && equipment == "All" -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(span = { GridItemSpan(2) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ProfileAvatar(context, photoVersion, 52)
                                        Column {
                                            ScreenTitle("ChargeFit")
                                            if (profileName.isNotBlank()) {
                                                Text(profileName, color = Quiet, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                    Pill(if (dark) "☀ Light" else "☾ Dark", false) {
                                        dark = !dark
                                        settings.dark = dark
                                    }
                                }
                                SearchField(search) { search = it }
                                EquipmentChips(equipment) { equipment = it }
                                Text("Train by muscle", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        item(span = { GridItemSpan(2) }) {
                            WideCategoryCard(AllExercises, "${exercises.size} exercises · every muscle") {
                                category = AllExercises; includeSecondary = false
                            }
                        }
                        if (favourites.isNotEmpty()) {
                            item {
                                MuscleCard(Favourites, favourites.size) { category = Favourites }
                            }
                        }
                        if (recent.isNotEmpty()) {
                            item {
                                MuscleCard(Recent, recent.size) { category = Recent }
                            }
                        }
                        items(categories, key = { it }) { muscle ->
                            MuscleCard(muscle, primaryCounts[muscle] ?: 0) {
                                category = muscle; includeSecondary = false
                            }
                        }
                    }
                }
                else -> {
                    BackHandler { category = null; search = ""; equipment = "All" }
                    Column {
                        Column(
                            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (category != null) {
                                    Pill("‹", false, label = "Back to muscles") {
                                        category = null; search = ""; equipment = "All"
                                    }
                                }
                                Text(
                                    category ?: "Search",
                                    Modifier.weight(1f),
                                    color = Ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            SearchField(search) { search = it }
                            EquipmentChips(equipment) { equipment = it }
                            if (category != null && category !in listOf(AllExercises, Favourites, Recent)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill("Primary muscle", !includeSecondary) { includeSecondary = false }
                                    Pill("Also works it", includeSecondary) { includeSecondary = true }
                                }
                            }
                            Text(
                                if (shown.size == 1) "1 exercise" else "${shown.size} exercises",
                                color = Quiet, fontSize = 13.sp,
                            )
                        }
                        LazyColumn(
                            Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(shown, key = { it.id }) { item ->
                                ExerciseRow(
                                    item,
                                    isFavourite = item.id in favourites,
                                    onToggleFavourite = { toggleFavourite(item.id) },
                                ) { openExercise(item) }
                            }
                        }
                    }
                }
            }
        }
        if (exercise == null) {
            BottomNav(tab, Modifier.align(Alignment.BottomCenter)) { tab = it }
        }
    }
}

@Composable
private fun BottomNav(tab: Int, modifier: Modifier = Modifier, onTab: (Int) -> Unit) {
    val labels = listOf("Exercises", "Calendar", "Plans", "Food", "Progress", "Settings")
    Row(
        modifier.safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp)
            .fillMaxWidth().card(Panel).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = tab == index
            val fill by animateColorAsState(if (active) Brand else Panel)
            Box(
                Modifier.weight(1f).clip(CircleShape).background(fill)
                    .clickable { onTab(index) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (active) Page else Quiet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EquipmentChips(selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (item in EquipmentFilters) {
            Pill(item, selected == item) { onSelect(item) }
        }
    }
}

@Composable
private fun MuscleCard(name: String, count: Int, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().card().pressable(onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            name, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text("$count exercises", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WideCategoryCard(name: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(BrandBrush).pressable(onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(name, color = Page, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = Page.copy(alpha = 0.75f), fontSize = 13.sp)
        }
        Text("›", color = Page, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ExerciseRow(
    item: Exercise,
    trailing: String? = null,
    isFavourite: Boolean = false,
    onToggleFavourite: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().card().pressable(onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.muscles.joinToString(" · ") { it.name },
                color = Quiet, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Text(trailing, color = Good, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        if (onToggleFavourite != null) {
            Text(
                if (isFavourite) "★" else "☆",
                color = if (isFavourite) Brand else Quiet,
                fontSize = 22.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleFavourite)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ExercisePicker(
    exercises: List<Exercise>,
    date: LocalDate,
    addedIds: List<String>,
    favourites: Set<String>,
    onToggleFavourite: (String) -> Unit,
    onToggle: (Exercise) -> Unit,
    onDone: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var equipment by remember { mutableStateOf("All") }
    val shown = remember(exercises, search, equipment) {
        exercises.filter {
            it.name.contains(search.trim(), ignoreCase = true) &&
                (equipment == "All" || equipmentOf(it) == equipment)
        }
    }
    Column {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pill("‹", false, label = "Back to calendar", onClick = onDone)
                Text(
                    "Add to ${date.format(DateTimeFormatter.ofPattern("d MMM"))}",
                    Modifier.weight(1f),
                    color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Pill("Done", true, onClick = onDone)
            }
            SearchField(search) { search = it }
            EquipmentChips(equipment) { equipment = it }
            Text(
                if (addedIds.size == 1) "1 exercise added — tap to add or remove"
                else "${addedIds.size} exercises added — tap to add or remove",
                color = Quiet, fontSize = 13.sp,
            )
        }
        LazyColumn(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(shown, key = { it.id }) { item ->
                ExerciseRow(
                    item,
                    trailing = if (item.id in addedIds) "✓ Added" else null,
                    isFavourite = item.id in favourites,
                    onToggleFavourite = { onToggleFavourite(item.id) },
                ) { onToggle(item) }
            }
        }
    }
}

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit) {
    BasicTextField(
        text, onChange, Modifier.fillMaxWidth(), textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
        decorationBox = { field ->
            Box(Modifier.card(PanelSoft).padding(horizontal = 18.dp, vertical = 14.dp)) {
                if (text.isEmpty()) Text("Search 680 exercises…", color = Quiet, fontSize = 15.sp)
                field()
            }
        },
    )
}
