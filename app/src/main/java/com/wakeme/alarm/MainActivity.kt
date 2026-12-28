package com.wakeme.alarm

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wakeme.alarm.alarm.AlarmScheduler
import com.wakeme.alarm.audio.AmbientSoundEngine
import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.model.AlarmItem
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.ui.screens.AlarmEditorSheet
import com.wakeme.alarm.ui.screens.AlarmsTab
import com.wakeme.alarm.ui.screens.LaunchScreen
import com.wakeme.alarm.ui.screens.MissionRunner
import com.wakeme.alarm.ui.screens.SleepStatsTab
import com.wakeme.alarm.ui.screens.TasksLabTab
import com.wakeme.alarm.ui.theme.WakeColors
import com.wakeme.alarm.ui.theme.WakeMeTheme

class MainActivity : ComponentActivity() {
    private val ambientEngine = AmbientSoundEngine()

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* diagnostics card reflects live status */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlarmStore.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            WakeMeTheme {
                val context = LocalContext.current
                var showLaunch by remember { mutableStateOf(true) }
                var activeTab by remember { mutableIntStateOf(0) }
                var alarms by remember { mutableStateOf(AlarmStore.loadAlarms()) }
                var stats by remember { mutableStateOf(AlarmStore.loadStats()) }
                var editingAlarm by remember { mutableStateOf<AlarmItem?>(null) }
                var practiceTask by remember { mutableStateOf<MissionConfig?>(null) }

                if (showLaunch) {
                    LaunchScreen(onEnter = { showLaunch = false })
                } else {
                    Scaffold(
                        containerColor = WakeColors.Bg,
                        bottomBar = {
                            NavigationBar(containerColor = WakeColors.Surface) {
                                NavigationBarItem(
                                    selected = activeTab == 0,
                                    onClick = { activeTab = 0 },
                                    icon = { Icon(Icons.Rounded.Alarm, "Alarms") },
                                    label = { Text("Alarms") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = WakeColors.SunriseDark,
                                        selectedTextColor = WakeColors.Sunrise,
                                        indicatorColor = WakeColors.Sunrise,
                                        unselectedIconColor = WakeColors.Muted,
                                        unselectedTextColor = WakeColors.Muted
                                    )
                                )
                                NavigationBarItem(
                                    selected = activeTab == 1,
                                    onClick = { activeTab = 1 },
                                    icon = { Icon(Icons.Rounded.FitnessCenter, "Tasks Lab") },
                                    label = { Text("Tasks Lab") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = WakeColors.SunriseDark,
                                        selectedTextColor = WakeColors.Sunrise,
                                        indicatorColor = WakeColors.Sunrise,
                                        unselectedIconColor = WakeColors.Muted,
                                        unselectedTextColor = WakeColors.Muted
                                    )
                                )
                                NavigationBarItem(
                                    selected = activeTab == 2,
                                    onClick = {
                                        stats = AlarmStore.loadStats()
                                        activeTab = 2
                                    },
                                    icon = { Icon(Icons.Rounded.NightsStay, "Sleep & Stats") },
                                    label = { Text("Sleep & Stats") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = WakeColors.MintDark,
                                        selectedTextColor = WakeColors.Mint,
                                        indicatorColor = WakeColors.Mint,
                                        unselectedIconColor = WakeColors.Muted,
                                        unselectedTextColor = WakeColors.Muted
                                    )
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (activeTab) {
                                0 -> AlarmsTab(
                                    alarms = alarms,
                                    onToggleAlarm = { alarm, enabled ->
                                        val updated = alarm.copy(enabled = enabled)
                                        alarms = AlarmStore.upsertAlarm(updated)
                                        if (enabled) {
                                            val ts = AlarmScheduler.scheduleAlarm(context, updated)
                                            if (ts != null) {
                                                Toast.makeText(context, "Alarm set — rings in ${AlarmStore.formatCountdown(ts, System.currentTimeMillis())}", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            AlarmScheduler.cancelAlarm(context, updated.id)
                                        }
                                    },
                                    onEditAlarm = { editingAlarm = it },
                                    onDeleteAlarm = { alarm ->
                                        AlarmScheduler.cancelAlarm(context, alarm.id)
                                        alarms = AlarmStore.deleteAlarm(alarm.id)
                                    },
                                    onCreateAlarm = { editingAlarm = AlarmItem() },
                                    onQuickNap = { mins ->
                                        val triggerMs = System.currentTimeMillis() + mins * 60_000L
                                        val nap = AlarmItem(
                                            label = "Quick Nap (${mins}m)",
                                            enabled = true,
                                            repeatDays = emptySet(),
                                            isQuickAlarm = true,
                                            missions = listOf(MissionConfig(com.wakeme.alarm.model.MissionType.MATH, com.wakeme.alarm.model.MissionDifficulty.EASY, targetCount = 1))
                                        )
                                        alarms = AlarmStore.upsertAlarm(nap)
                                        AlarmScheduler.scheduleAlarm(context, nap, overrideTriggerMs = triggerMs)
                                        Toast.makeText(context, "Nap alarm set for $mins min from now!", Toast.LENGTH_SHORT).show()
                                    },
                                    onTestAlarm10s = {
                                        val testAlarm = alarms.firstOrNull() ?: AlarmItem(label = "Test Alarm")
                                        val triggerMs = System.currentTimeMillis() + 10_000L
                                        AlarmScheduler.scheduleAlarm(context, testAlarm.copy(enabled = true), overrideTriggerMs = triggerMs)
                                        Toast.makeText(context, "Test alarm scheduled in 10 seconds!", Toast.LENGTH_SHORT).show()
                                    },
                                    onReplayLaunch = { showLaunch = true }
                                )
                                1 -> TasksLabTab(
                                    onPracticeTask = { practiceTask = it },
                                    onCreateAlarmWithTask = { cfg ->
                                        editingAlarm = AlarmItem(label = "${cfg.type.label} Wake", missions = listOf(cfg))
                                        activeTab = 0
                                    }
                                )
                                2 -> SleepStatsTab(ambientEngine = ambientEngine, stats = stats)
                            }
                        }
                    }

                    editingAlarm?.let { draft ->
                        AlarmEditorSheet(
                            initialAlarm = draft,
                            onDismiss = { editingAlarm = null },
                            onSave = { saved ->
                                alarms = AlarmStore.upsertAlarm(saved)
                                val ts = AlarmScheduler.scheduleAlarm(context, saved)
                                editingAlarm = null
                                if (ts != null) {
                                    Toast.makeText(context, "Saved! Rings in ${AlarmStore.formatCountdown(ts, System.currentTimeMillis())}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onPracticeTask = { practiceTask = it }
                        )
                    }

                    practiceTask?.let { cfg ->
                        AlertDialog(
                            onDismissRequest = { practiceTask = null },
                            containerColor = WakeColors.Bg,
                            title = { Text("Practice Task") },
                            text = {
                                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MissionRunner(
                                        config = cfg,
                                        isPractice = true,
                                        onCompleted = {
                                            Toast.makeText(context, "Task completed! You're ready for morning.", Toast.LENGTH_SHORT).show()
                                            practiceTask = null
                                        }
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { practiceTask = null }) { Text("Close") }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        ambientEngine.stop()
        super.onDestroy()
    }
}
