package app.talktofit.exerciseplayer.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val IconChoices = listOf("Lime", "Red", "Blue", "Gold", "Mono")

/** Switch the launcher icon by enabling one activity-alias and disabling the rest. */
fun applyAppIcon(context: Context, choice: String) {
    val pm = context.packageManager
    for (name in IconChoices) {
        val component = ComponentName(context, "app.talktofit.exerciseplayer.example.Icon$name")
        pm.setComponentEnabledSetting(
            component,
            if (name == choice) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

@Composable
fun SettingsScreen(
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    accent: String,
    onAccent: (String) -> Unit,
    icon: String,
    onIcon: (String) -> Unit,
    unitLb: Boolean,
    onUnitLb: (Boolean) -> Unit,
    weekMonday: Boolean,
    onWeekMonday: (Boolean) -> Unit,
    reminderHour: Int,
    onReminderHour: (Int) -> Unit,
    chargedNotify: Boolean,
    onChargedNotify: (Boolean) -> Unit,
    chargedThreshold: Int,
    onChargedThreshold: (Int) -> Unit,
    bedtimeMinute: Int,
    onBedtimeMinute: (Int) -> Unit,
    autoSyncHealth: Boolean,
    onAutoSyncHealth: (Boolean) -> Unit,
    onSyncHealth: () -> Unit,
    healthMessage: String?,
    exportJson: () -> String,
    onImport: () -> Unit,
    onClearLog: () -> Unit,
    profileName: String = "",
    age: Int = 0,
    sex: String = "",
    heightCm: Double = 0.0,
    stepsGoal: Int = 8000,
    onProfile: (String, Int, String, Double, Int) -> Unit = { _, _, _, _, _ -> },
    photoVersion: Int = 0,
    onPickPhoto: () -> Unit = {},
    measureDay: Int = 0,
    onMeasureDay: (Int) -> Unit = {},
    autoBackup: Boolean = true,
    onAutoBackup: (Boolean) -> Unit = {},
    autoBackupDays: Int = 1,
    onAutoBackupDays: (Int) -> Unit = {},
    onBackupNow: () -> Unit = {},
    onRestoreLocal: () -> Unit = {},
    backupMessage: String? = null,
    geminiKey: String = "",
    geminiModel: String = "gemini-3.5-flash-lite",
    calorieGoalOverride: Int = 0,
    calorieAdjust: Int = 0,
    activityFactor: Double = 1.55,
    onFoodSettings: (String, String, Int, Int, Double) -> Unit = { _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Settings", "Make the app yours.") }

        item {
            SettingsCard("Profile") {
                var nameInput by remember(profileName) { mutableStateOf(profileName) }
                var ageInput by remember(age) { mutableStateOf(if (age > 0) "$age" else "") }
                var heightInput by remember(heightCm) {
                    mutableStateOf(if (heightCm > 0) trimNum(heightCm) else "")
                }
                var goalInput by remember(stepsGoal) { mutableStateOf("$stepsGoal") }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatar(context, photoVersion, 72)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            profileName.ifBlank { "Your profile" },
                            color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        )
                        Pill("Change photo", false) { onPickPhoto() }
                    }
                }
                Text("Name", color = Quiet, fontSize = 12.sp)
                BasicTextField(
                    nameInput, { nameInput = it }, Modifier.fillMaxWidth(),
                    textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
                    decorationBox = { field ->
                        Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                            if (nameInput.isEmpty()) Text("Your name", color = Quiet, fontSize = 15.sp)
                            field()
                        }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("Age", ageInput, Modifier.weight(1f)) { ageInput = it }
                    NumberField("Height (cm)", heightInput, Modifier.weight(1f)) { heightInput = it }
                }
                Text("Sex", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in listOf("Male", "Female", "Other")) {
                        Pill(option, sex == option) {
                            onProfile(nameInput, ageInput.toIntOrNull() ?: 0, option,
                                heightInput.toDoubleOrNull() ?: 0.0, goalInput.toIntOrNull() ?: 8000)
                        }
                    }
                }
                NumberField("Daily steps goal", goalInput) { goalInput = it }
                Pill("Save profile", true, color = Good) {
                    onProfile(nameInput, ageInput.toIntOrNull() ?: 0, sex,
                        heightInput.toDoubleOrNull() ?: 0.0, goalInput.toIntOrNull() ?: 8000)
                }
                Text(
                    "Height and weight can also sync from Health Connect; manual values win.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }

        item {
            SettingsCard("Appearance") {
                Text("Theme", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("☾ Dark", dark) { onDark(true) }
                    Pill("☀ Light", !dark) { onDark(false) }
                }
                Text("Accent colour", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for ((name, pair) in Accents) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .background(if (dark) pair.first else pair.second)
                                    .pressable { onAccent(name) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (accent == name) {
                                    Text("✓", color = Page, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            Text(name, color = Quiet, fontSize = 11.sp)
                        }
                    }
                }
                Text("App icon", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (choice in IconChoices) {
                        Pill(choice, icon == choice) { onIcon(choice) }
                    }
                }
                Text(
                    "Icon changes on your home screen in a few seconds.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }

        item {
            SettingsCard("Units & calendar") {
                Text("Weight unit", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("kg", !unitLb) { onUnitLb(false) }
                    Pill("lb", unitLb) { onUnitLb(true) }
                }
                Text("Week starts on", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Sunday", !weekMonday) { onWeekMonday(false) }
                    Pill("Monday", weekMonday) { onWeekMonday(true) }
                }
            }
        }

        item {
            SettingsCard("Notifications") {
                Text("Body charged — notify me to train", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("On", chargedNotify) { onChargedNotify(true) }
                    Pill("Off", !chargedNotify) { onChargedNotify(false) }
                }
                if (chargedNotify) {
                    Text("When charge reaches", color = Quiet, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (level in listOf(70, 80, 90)) {
                            Pill("$level", chargedThreshold == level) { onChargedThreshold(level) }
                        }
                    }
                    Text(
                        "Checked at 7 AM, 1 PM and 5 PM. Once a day, only if today is unmarked. " +
                            "Needs the Health Connect background permission.",
                        color = Quiet, fontSize = 12.sp,
                    )
                }
                Text("Daily workout reminder", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("Off", reminderHour < 0) { onReminderHour(-1) }
                    for (hour in listOf(6, 7, 17, 18, 19, 20)) {
                        val label = if (hour < 12) "$hour AM" else "${hour - 12} PM"
                        Pill(label, reminderHour == hour) { onReminderHour(hour) }
                    }
                }
                Text("Monthly measurement reminder", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Off", measureDay == 0) { onMeasureDay(0) }
                    for (day in listOf(1, 15, 28)) {
                        Pill("${day}th", measureDay == day) { onMeasureDay(day) }
                    }
                }
                Text("Reminds at 9 AM to tape-measure your body.", color = Quiet, fontSize = 12.sp)
                Text("Bedtime reminder", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("Off", bedtimeMinute < 0) { onBedtimeMinute(-1) }
                    for ((label, minute) in listOf("10 PM" to 22 * 60, "10:30 PM" to 22 * 60 + 30, "11 PM" to 23 * 60)) {
                        Pill(label, bedtimeMinute == minute) { onBedtimeMinute(minute) }
                    }
                }
            }
        }

        item {
            SettingsCard("Health Connect") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Connect / Sync now", false, color = Good) { onSyncHealth() }
                    Pill("Auto-sync on open: ${if (autoSyncHealth) "On" else "Off"}", autoSyncHealth) {
                        onAutoSyncHealth(!autoSyncHealth)
                    }
                }
                if (healthMessage != null) Text(healthMessage, color = Quiet, fontSize = 12.sp)
                Text(
                    "Connect Health Connect to sync steps, sleep, pulse, weight, height, " +
                        "body fat and workouts from any watch or app that writes there. " +
                        "Scores are computed in this app from the raw numbers.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }

        item {
            SettingsCard("Food AI · calorie goal") {
                var keyInput by remember(geminiKey) { mutableStateOf(geminiKey) }
                var modelInput by remember(geminiModel) { mutableStateOf(geminiModel) }
                var goalInput by remember(calorieGoalOverride) {
                    mutableStateOf(if (calorieGoalOverride > 0) "$calorieGoalOverride" else "")
                }
                Text(
                    "AI food estimates use your own free Gemini key " +
                        "(aistudio.google.com/apikey). It stays on this phone and " +
                        "requests go directly to Google.",
                    color = Quiet, fontSize = 12.sp,
                )
                Text("Gemini API key", color = Quiet, fontSize = 12.sp)
                BasicTextField(
                    keyInput, { keyInput = it }, Modifier.fillMaxWidth(),
                    textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
                    decorationBox = { field ->
                        Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                            if (keyInput.isEmpty()) Text("Paste API key", color = Quiet, fontSize = 15.sp)
                            field()
                        }
                    },
                )
                NumberField("Model", modelInput) { modelInput = it }
                Text("Goal", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Lose −500", calorieAdjust == -500) {
                        onFoodSettings(keyInput, modelInput, goalInput.toIntOrNull() ?: 0, -500, activityFactor)
                    }
                    Pill("Maintain", calorieAdjust == 0) {
                        onFoodSettings(keyInput, modelInput, goalInput.toIntOrNull() ?: 0, 0, activityFactor)
                    }
                    Pill("Gain +300", calorieAdjust == 300) {
                        onFoodSettings(keyInput, modelInput, goalInput.toIntOrNull() ?: 0, 300, activityFactor)
                    }
                }
                Text("Activity", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Light", activityFactor == 1.375) {
                        onFoodSettings(keyInput, modelInput, goalInput.toIntOrNull() ?: 0, calorieAdjust, 1.375)
                    }
                    Pill("Active", activityFactor == 1.55) {
                        onFoodSettings(keyInput, modelInput, goalInput.toIntOrNull() ?: 0, calorieAdjust, 1.55)
                    }
                    Pill("Athlete", activityFactor == 1.725) {
                        onFoodSettings(keyInput, modelInput, goalInput.toIntOrNull() ?: 0, calorieAdjust, 1.725)
                    }
                }
                NumberField("Calorie goal override (blank = auto from profile)", goalInput) { goalInput = it }
                Pill("Save food settings", true, color = Good) {
                    onFoodSettings(keyInput.trim(), modelInput.trim(),
                        goalInput.toIntOrNull() ?: 0, calorieAdjust, activityFactor)
                }
            }
        }

        item {
            SettingsCard("Backup") {
                Text("Auto-backup locally", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("On", autoBackup) { onAutoBackup(true) }
                    Pill("Off", !autoBackup) { onAutoBackup(false) }
                }
                if (autoBackup) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Daily", autoBackupDays == 1) { onAutoBackupDays(1) }
                        Pill("Weekly", autoBackupDays == 7) { onAutoBackupDays(7) }
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("Backup now (Downloads)", false, color = Good) { onBackupNow() }
                    Pill("Restore local backup", false) { onRestoreLocal() }
                }
                if (backupMessage != null) Text(backupMessage, color = Quiet, fontSize = 12.sp)
                Text(
                    "Local backup file: Downloads/ChargeFit/chargefit-backup.json — " +
                        "workout log, body measurements and profile. It stays on this phone " +
                        "even if you uninstall the app.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }

        item {
            SettingsCard("Your data") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("Manual export / share", false) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "ChargeFit backup")
                            putExtra(Intent.EXTRA_TEXT, exportJson())
                        }
                        context.startActivity(Intent.createChooser(send, "Export workout log"))
                    }
                    Pill("Import backup", false) { onImport() }
                    Pill(if (confirmClear) "Tap again to clear all" else "Clear workout log", confirmClear, color = Accent) {
                        if (confirmClear) {
                            onClearLog()
                            confirmClear = false
                        } else confirmClear = true
                    }
                }
                Text(
                    "Everything stays on this phone. Export before uninstalling.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }

        item {
            SettingsCard("About") {
                Text("ChargeFit v1.6", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "680 exercises in 3D, fully offline. Built from the open-source " +
                        "talktofit-3d-exercises project (MIT); food diary inspired by Fud AI (MIT). " +
                        "Health and nutrition numbers are approximations, " +
                        "not medical readings.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().card().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

/** Profile photo from internal storage, or initials placeholder. */
@Composable
fun ProfileAvatar(context: Context, version: Int, sizeDp: Int) {
    val bitmap = remember(version) {
        val file = File(context.filesDir, "profile.jpg")
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(), "Profile photo",
            Modifier.size(sizeDp.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            Modifier.size(sizeDp.dp).clip(CircleShape).background(BrandBrush),
            contentAlignment = Alignment.Center,
        ) {
            Text("⚡", color = Page, fontSize = (sizeDp / 2).sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
