package app.talktofit.exerciseplayer.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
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
) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Settings", "Make the app yours.") }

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
            SettingsCard("Health · Whoop via NOOP") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Sync now", false, color = Good) { onSyncHealth() }
                    Pill("Auto-sync on open: ${if (autoSyncHealth) "On" else "Off"}", autoSyncHealth) {
                        onAutoSyncHealth(!autoSyncHealth)
                    }
                }
                if (healthMessage != null) Text(healthMessage, color = Quiet, fontSize = 12.sp)
                Text(
                    "Path: Whoop → NOOP (Share back to Health Connect on) → Health Connect → here. " +
                        "Scores are computed in this app from the raw numbers.",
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
                    Pill("Export backup", false) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "ChargeFit workout log backup")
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
                Text("ChargeFit v1.3.1", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "680 exercises in 3D, fully offline. Built from the open-source " +
                        "talktofit-3d-exercises project (MIT). Health scores are approximations, " +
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
