package com.wakeme.alarm.ui.screens

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeme.alarm.alarm.AlarmScheduler
import com.wakeme.alarm.audio.AmbientSoundEngine
import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.model.AlarmItem
import com.wakeme.alarm.model.AmbientSound
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.model.MissionDifficulty
import com.wakeme.alarm.model.MissionType
import com.wakeme.alarm.model.TaskTargetMode
import com.wakeme.alarm.model.WakeStats
import com.wakeme.alarm.ui.theme.WakeColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmsTab(
    alarms: List<AlarmItem>,
    onToggleAlarm: (AlarmItem, Boolean) -> Unit,
    onEditAlarm: (AlarmItem) -> Unit,
    onDeleteAlarm: (AlarmItem) -> Unit,
    onCreateAlarm: () -> Unit,
    onQuickNap: (Int) -> Unit,
    onTestAlarm10s: () -> Unit,
    onReplayLaunch: () -> Unit
) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val nextInfo = remember(alarms, nowMs) {
        alarms.filter { it.enabled }
            .map { it to AlarmStore.computeNextTriggerMillis(it, nowMs) }
            .minByOrNull { it.second }
    }

    val exactOk = remember(nowMs) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: true
        } else true
    }
    val batteryUnrestricted = remember(nowMs) {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("WakeMe", style = MaterialTheme.typography.headlineMedium, color = WakeColors.Sunrise)
                    Text("Zero ads · Offline · Exact OS alarms", style = MaterialTheme.typography.labelMedium, color = WakeColors.Muted)
                }
                Row {
                    IconButton(onClick = onReplayLaunch) {
                        Icon(Icons.Rounded.Replay, "Replay Launch", tint = WakeColors.Muted)
                    }
                    Button(
                        onClick = onCreateAlarm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Sunrise)
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = WakeColors.SunriseDark)
                        Spacer(Modifier.width(4.dp))
                        Text("New", color = WakeColors.SunriseDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Next Alarm Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = WakeColors.Surface,
                border = BorderStroke(1.dp, if (nextInfo != null) WakeColors.Sunrise.copy(0.45f) else WakeColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (nextInfo != null) {
                        val (a, ts) = nextInfo
                        val (t, ap) = AlarmStore.formatTime12h(a.hour, a.minute)
                        Text("NEXT ALARM IN ${AlarmStore.formatCountdown(ts, nowMs).uppercase(Locale.US)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WakeColors.Mint)
                        Text("$t $ap · ${a.label}", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            a.missions.joinToString(" → ") { it.summary() }.ifBlank { "Simple dismiss" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = WakeColors.Sunrise
                        )
                    } else {
                        Text("NO ACTIVE ALARMS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WakeColors.Muted)
                        Text("Toggle an alarm or tap Quick Nap below", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 20, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = false,
                                onClick = { onQuickNap(mins) },
                                label = { Text("+${mins}m Nap", fontSize = 10.sp) }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = onTestAlarm10s,
                            label = { Text("Test Ring (10s)", fontSize = 10.sp, color = WakeColors.Mint) },
                            colors = FilterChipDefaults.filterChipColors(containerColor = WakeColors.Mint.copy(0.14f))
                        )
                    }
                }
            }
        }

        // Reliability Diagnostics Card
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WakeColors.SurfaceAlt,
                border = BorderStroke(1.dp, if (exactOk && batteryUnrestricted) WakeColors.Mint.copy(0.4f) else WakeColors.Gold.copy(0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            if (exactOk && batteryUnrestricted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            null,
                            tint = if (exactOk && batteryUnrestricted) WakeColors.Mint else WakeColors.Gold
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                if (exactOk && batteryUnrestricted) "Alarm Reliability: Ready" else "Check Battery / Exact Alarm",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "Exact: ${if (exactOk) "OK" else "Needed"} · Battery: ${if (batteryUnrestricted) "Unrestricted" else "Optimized"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WakeColors.Muted
                            )
                        }
                    }
                    if (!batteryUnrestricted) {
                        OutlinedButton(onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }.onFailure {
                                Toast.makeText(context, "Open Settings → Apps → WakeMe → Battery", Toast.LENGTH_LONG).show()
                            }
                        }) {
                            Text("Fix", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        items(alarms, key = { it.id }) { alarm ->
            val (t, ap) = AlarmStore.formatTime12h(alarm.hour, alarm.minute)
            val countdown = if (alarm.enabled) {
                "Rings in ${AlarmStore.formatCountdown(AlarmStore.computeNextTriggerMillis(alarm, nowMs), nowMs)}"
            } else "Off"
            val daysText = formatDays(alarm.repeatDays)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WakeColors.Surface,
                border = BorderStroke(1.dp, if (alarm.enabled) WakeColors.Sunrise.copy(0.45f) else WakeColors.Border),
                modifier = Modifier.fillMaxWidth().clickable { onEditAlarm(alarm) }
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(t, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = if (alarm.enabled) WakeColors.Text else WakeColors.Muted)
                                Spacer(Modifier.width(4.dp))
                                Text(ap, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WakeColors.Sunrise, modifier = Modifier.padding(bottom = 5.dp))
                            }
                            Text("${alarm.label} · $daysText · $countdown", style = MaterialTheme.typography.labelMedium, color = if (alarm.enabled) WakeColors.Mint else WakeColors.Muted)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onDeleteAlarm(alarm) }) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = WakeColors.Muted)
                            }
                            Switch(checked = alarm.enabled, onCheckedChange = { onToggleAlarm(alarm, it) })
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (alarm.missions.isEmpty()) {
                            TaskChip("Simple Dismiss", WakeColors.Muted)
                        } else {
                            alarm.missions.forEach { m ->
                                TaskChip(m.summary(), if (m.targetMode == TaskTargetMode.TIME) WakeColors.Mint else WakeColors.Sunrise)
                            }
                        }
                        if (alarm.wakeUpCheckMinutes > 0) {
                            TaskChip("Check +${alarm.wakeUpCheckMinutes}m", WakeColors.Sky)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun TasksLabTab(
    onPracticeTask: (MissionConfig) -> Unit,
    onCreateAlarmWithTask: (MissionConfig) -> Unit
) {
    val configs = remember {
        mutableStateOf(
            MissionType.entries.associateWith { t ->
                MissionConfig(
                    type = t,
                    difficulty = MissionDifficulty.NORMAL,
                    targetMode = TaskTargetMode.AMOUNT,
                    targetCount = t.defaultCount,
                    durationSeconds = t.defaultSeconds
                )
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Wake-Up Tasks Lab", style = MaterialTheme.typography.headlineMedium, color = WakeColors.Sunrise)
            Text(
                "WakeMe's specialty: customize ANY task by Amount OR Time — all 8 unlocked free forever.",
                style = MaterialTheme.typography.bodyMedium,
                color = WakeColors.Muted
            )
        }
        items(MissionType.entries, key = { it.name }) { type ->
            val cfg = configs.value[type] ?: MissionConfig(type)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WakeColors.Surface,
                border = BorderStroke(1.dp, WakeColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(type.label, style = MaterialTheme.typography.titleLarge, color = WakeColors.Sunrise)
                            Text(type.shortDesc, style = MaterialTheme.typography.labelMedium, color = WakeColors.Muted)
                        }
                        TaskChip(cfg.summary(), if (cfg.targetMode == TaskTargetMode.TIME) WakeColors.Mint else WakeColors.Sunrise)
                    }

                    if (type != MissionType.PHOTO) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TaskTargetMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = cfg.targetMode == mode,
                                    onClick = {
                                        configs.value = configs.value + (type to cfg.copy(targetMode = mode))
                                    },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        if (cfg.targetMode == TaskTargetMode.AMOUNT) {
                            Slider(
                                value = cfg.targetCount.toFloat(),
                                onValueChange = { v ->
                                    configs.value = configs.value + (type to cfg.copy(targetCount = v.toInt().coerceIn(type.minCount, type.maxCount)))
                                },
                                valueRange = type.minCount.toFloat()..type.maxCount.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = WakeColors.Sunrise, activeTrackColor = WakeColors.Sunrise)
                            )
                        } else {
                            Slider(
                                value = cfg.durationSeconds.toFloat(),
                                onValueChange = { v ->
                                    configs.value = configs.value + (type to cfg.copy(durationSeconds = v.toInt().coerceIn(10, 300)))
                                },
                                valueRange = 10f..300f,
                                colors = SliderDefaults.colors(thumbColor = WakeColors.Mint, activeTrackColor = WakeColors.Mint)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onPracticeTask(cfg) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Practice")
                        }
                        Button(
                            onClick = { onCreateAlarmWithTask(cfg) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Sunrise)
                        ) {
                            Icon(Icons.Rounded.Alarm, null, tint = WakeColors.SunriseDark, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Use in Alarm", color = WakeColors.SunriseDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun SleepStatsTab(
    ambientEngine: AmbientSoundEngine,
    stats: WakeStats
) {
    var activeSound by remember { mutableStateOf<AmbientSound?>(null) }
    var volume by remember { mutableFloatStateOf(0.55f) }
    var timerMin by remember { mutableIntStateOf(30) }
    var remainingSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeSound, remainingSec) {
        if (activeSound == null || remainingSec <= 0) return@LaunchedEffect
        delay(1000L)
        remainingSec--
        if (remainingSec <= 0) {
            ambientEngine.stop()
            activeSound = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Sleep Sounds & Stats", style = MaterialTheme.typography.headlineMedium, color = WakeColors.Mint)
            Text("100% procedural offline audio — zero streaming data, zero battery drain.", style = MaterialTheme.typography.bodyMedium, color = WakeColors.Muted)
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WakeColors.Surface,
                border = BorderStroke(1.dp, WakeColors.Mint.copy(0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NightsStay, null, tint = WakeColors.Mint)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                activeSound?.let { "${it.label}${if (remainingSec > 0) " · ${remainingSec / 60}m ${remainingSec % 60}s" else ""}" } ?: "Ambient Mixer",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        if (activeSound != null) {
                            IconButton(onClick = {
                                ambientEngine.stop()
                                activeSound = null
                                remainingSec = 0
                            }) {
                                Icon(Icons.Rounded.Stop, "Stop Sound", tint = WakeColors.Coral)
                            }
                        }
                    }

                    AmbientSound.entries.forEach { sound ->
                        val isOn = activeSound == sound
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOn) WakeColors.Mint.copy(0.2f) else WakeColors.SurfaceAlt,
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (isOn) {
                                    ambientEngine.stop()
                                    activeSound = null
                                    remainingSec = 0
                                } else {
                                    ambientEngine.setVolume(volume)
                                    ambientEngine.start(sound)
                                    activeSound = sound
                                    remainingSec = timerMin * 60
                                }
                            }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(sound.label, style = MaterialTheme.typography.titleMedium, color = if (isOn) WakeColors.Mint else WakeColors.Text)
                                    Text(sound.subtitle, style = MaterialTheme.typography.labelMedium, color = WakeColors.Muted)
                                }
                                Text(if (isOn) "Playing" else "Play", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isOn) WakeColors.Mint else WakeColors.Sunrise)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume", fontSize = 12.sp)
                        Text("${(volume * 100).toInt()}%", fontSize = 12.sp, color = WakeColors.Mint)
                    }
                    Slider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            ambientEngine.setVolume(it)
                        },
                        colors = SliderDefaults.colors(thumbColor = WakeColors.Mint, activeTrackColor = WakeColors.Mint)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-off:", fontSize = 11.sp, color = WakeColors.Muted)
                        listOf(0, 15, 30, 60).forEach { m ->
                            FilterChip(
                                selected = timerMin == m,
                                onClick = {
                                    timerMin = m
                                    if (activeSound != null) remainingSec = m * 60
                                },
                                label = { Text(if (m == 0) "Off" else "${m}m", fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Streak", "${stats.currentStreak}d", WakeColors.Sunrise, Modifier.weight(1f))
                StatCard("Total Wakes", "${stats.totalDismissed}", WakeColors.Mint, Modifier.weight(1f))
                StatCard("Avg Dismiss", "${stats.avgDismissSec}s", WakeColors.Sky, Modifier.weight(1f))
            }
        }

        if (stats.history.isNotEmpty()) {
            item { Text("Recent Wake History", style = MaterialTheme.typography.titleLarge) }
            items(stats.history.take(15)) { log ->
                Surface(shape = RoundedCornerShape(12.dp), color = WakeColors.Surface, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.alarmLabel, style = MaterialTheme.typography.titleMedium)
                            Text(log.missionSummary, style = MaterialTheme.typography.labelMedium, color = WakeColors.Sunrise)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${log.elapsedSec}s", fontWeight = FontWeight.Bold, color = WakeColors.Mint)
                            Text(SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(log.dismissedAtMs)), fontSize = 10.sp, color = WakeColors.Muted)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatCard(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = WakeColors.Surface, border = BorderStroke(1.dp, WakeColors.Border), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, fontSize = 11.sp, color = WakeColors.Muted)
        }
    }
}

@Composable
private fun TaskChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(shape = RoundedCornerShape(7.dp), color = color.copy(0.16f)) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

private fun formatDays(days: Set<Int>): String = when {
    days.isEmpty() -> "Once"
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    else -> days.sorted().joinToString(" ") {
        when (it) {
            1 -> "Mon"
            2 -> "Tue"
            3 -> "Wed"
            4 -> "Thu"
            5 -> "Fri"
            6 -> "Sat"
            else -> "Sun"
        }
    }
}
