package com.wakeme.alarm.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeme.alarm.WakeMeApp
import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.model.AlarmItem
import com.wakeme.alarm.model.AlarmTonePreset
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.model.MissionDifficulty
import com.wakeme.alarm.model.MissionType
import com.wakeme.alarm.model.TaskTargetMode
import com.wakeme.alarm.ui.theme.WakeColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorSheet(
    initialAlarm: AlarmItem,
    onDismiss: () -> Unit,
    onSave: (AlarmItem) -> Unit,
    onPracticeTask: (MissionConfig) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var alarm by remember(initialAlarm) { mutableStateOf(initialAlarm) }
    var editingPhotoIdx by remember { mutableStateOf<Int?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        alarm = alarm.copy(tonePreset = AlarmTonePreset.CUSTOM_AUDIO, customAudioUri = uri.toString())
        Toast.makeText(context, "Custom alarm audio selected", Toast.LENGTH_SHORT).show()
    }

    val photoCapture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        val idx = editingPhotoIdx ?: return@rememberLauncherForActivityResult
        if (bmp == null) return@rememberLauncherForActivityResult
        runCatching {
            val file = AlarmStore.safePhotoFile(WakeMeApp.instance.photosDir, alarm.id)
            file.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            val updated = alarm.missions.mapIndexed { i, m ->
                if (i == idx) m.copy(referencePhotoPath = file.absolutePath) else m
            }
            alarm = alarm.copy(missions = updated)
            Toast.makeText(context, "Reference photo saved!", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, "Could not save photo: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
        editingPhotoIdx = null
    }

    val (dispTime, amPm) = AlarmStore.formatTime12h(alarm.hour, alarm.minute)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WakeColors.Surface,
        contentColor = WakeColors.Text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Configure Alarm & Tasks", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
            }

            // Time picker control
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WakeColors.SurfaceAlt,
                border = BorderStroke(1.dp, WakeColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$dispTime $amPm", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = WakeColors.Sunrise)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepperPill("Hr", alarm.hour, onDec = {
                            alarm = alarm.copy(hour = (alarm.hour + 23) % 24)
                        }, onInc = {
                            alarm = alarm.copy(hour = (alarm.hour + 1) % 24)
                        })
                        StepperPill("Min", alarm.minute, onDec = {
                            alarm = alarm.copy(minute = (alarm.minute + 59) % 60)
                        }, onInc = {
                            alarm = alarm.copy(minute = (alarm.minute + 1) % 60)
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5 to 30, 6 to 0, 6 to 30, 7 to 0, 7 to 30, 8 to 0).forEach { (h, m) ->
                            val (lbl, ap) = AlarmStore.formatTime12h(h, m)
                            FilterChip(
                                selected = alarm.hour == h && alarm.minute == m,
                                onClick = { alarm = alarm.copy(hour = h, minute = m) },
                                label = { Text("$lbl $ap", fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = alarm.label,
                onValueChange = { alarm = alarm.copy(label = it.take(48)) },
                label = { Text("Alarm Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Repeat days
            Text("Repeat Days", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S").forEach { (day, lbl) ->
                    val on = alarm.repeatDays.contains(day)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (on) WakeColors.Sunrise else WakeColors.SurfaceAlt,
                        modifier = Modifier.size(38.dp).clickable {
                            val next = if (on) alarm.repeatDays - day else alarm.repeatDays + day
                            alarm = alarm.copy(repeatDays = next)
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(lbl, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) WakeColors.SunriseDark else WakeColors.Muted)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = alarm.repeatDays == setOf(1, 2, 3, 4, 5), onClick = { alarm = alarm.copy(repeatDays = setOf(1, 2, 3, 4, 5)) }, label = { Text("Weekdays", fontSize = 10.sp) })
                FilterChip(selected = alarm.repeatDays == setOf(6, 7), onClick = { alarm = alarm.copy(repeatDays = setOf(6, 7)) }, label = { Text("Weekends", fontSize = 10.sp) })
                FilterChip(selected = alarm.repeatDays.size == 7, onClick = { alarm = alarm.copy(repeatDays = setOf(1, 2, 3, 4, 5, 6, 7)) }, label = { Text("Daily", fontSize = 10.sp) })
                FilterChip(selected = alarm.repeatDays.isEmpty(), onClick = { alarm = alarm.copy(repeatDays = emptySet()) }, label = { Text("Once", fontSize = 10.sp) })
            }

            // Stacked Wake-Up Tasks Builder (WakeMe's signature specialty!)
            Text("Wake-Up Tasks (${alarm.missions.size}/5 · All Free!)", style = MaterialTheme.typography.titleLarge, color = WakeColors.Sunrise)
            Text(
                "Customize amount OR time for every task. Stack multiple tasks in order.",
                style = MaterialTheme.typography.labelMedium,
                color = WakeColors.Muted
            )

            // One-tap combo presets
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = false, onClick = {
                    alarm = alarm.copy(missions = listOf(MissionConfig(MissionType.MATH, MissionDifficulty.EASY, TaskTargetMode.AMOUNT, 2, 30)))
                }, label = { Text("Gentle Wake", fontSize = 10.sp) })
                FilterChip(selected = false, onClick = {
                    alarm = alarm.copy(missions = listOf(
                        MissionConfig(MissionType.MATH, MissionDifficulty.HARD, TaskTargetMode.AMOUNT, 5, 60),
                        MissionConfig(MissionType.STEPS, MissionDifficulty.NORMAL, TaskTargetMode.AMOUNT, 40, 60),
                        MissionConfig(MissionType.TYPING, MissionDifficulty.NORMAL, TaskTargetMode.AMOUNT, 2, 45)
                    ))
                }, label = { Text("Heavy Sleeper", fontSize = 10.sp) })
                FilterChip(selected = false, onClick = {
                    alarm = alarm.copy(missions = listOf(
                        MissionConfig(MissionType.SQUATS, MissionDifficulty.NORMAL, TaskTargetMode.TIME, 12, 45),
                        MissionConfig(MissionType.SHAKE, MissionDifficulty.NORMAL, TaskTargetMode.TIME, 25, 30)
                    ))
                }, label = { Text("Athlete (Timed)", fontSize = 10.sp) })
                FilterChip(selected = false, onClick = {
                    alarm = alarm.copy(missions = listOf(
                        MissionConfig(MissionType.MEMORY, MissionDifficulty.NORMAL, TaskTargetMode.AMOUNT, 3, 45),
                        MissionConfig(MissionType.STROOP, MissionDifficulty.NORMAL, TaskTargetMode.TIME, 6, 45)
                    ))
                }, label = { Text("Brain Boost", fontSize = 10.sp) })
            }

            alarm.missions.forEachIndexed { idx, task ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WakeColors.SurfaceAlt,
                    border = BorderStroke(1.dp, WakeColors.Sunrise.copy(0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Task ${idx + 1}: ${task.summary()}", style = MaterialTheme.typography.titleMedium, color = WakeColors.Sunrise)
                            Row {
                                IconButton(onClick = { onPracticeTask(task) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.PlayArrow, "Practice", tint = WakeColors.Mint)
                                }
                                IconButton(onClick = {
                                    alarm = alarm.copy(missions = alarm.missions.filterIndexed { i, _ -> i != idx })
                                }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Delete, "Remove Task", tint = WakeColors.Coral)
                                }
                            }
                        }

                        // Task type selector
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MissionType.entries.forEach { t ->
                                FilterChip(
                                    selected = task.type == t,
                                    onClick = {
                                        val updated = alarm.missions.mapIndexed { i, m ->
                                            if (i == idx) m.copy(type = t, targetCount = t.defaultCount, durationSeconds = t.defaultSeconds) else m
                                        }
                                        alarm = alarm.copy(missions = updated)
                                    },
                                    label = { Text(t.label, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WakeColors.Sunrise.copy(0.24f),
                                        selectedLabelColor = WakeColors.Sunrise
                                    )
                                )
                            }
                        }

                        if (task.type != MissionType.PHOTO) {
                            // Amount vs Time toggle
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TaskTargetMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = task.targetMode == mode,
                                        onClick = {
                                            val updated = alarm.missions.mapIndexed { i, m ->
                                                if (i == idx) m.copy(targetMode = mode) else m
                                            }
                                            alarm = alarm.copy(missions = updated)
                                        },
                                        label = { Text(mode.label, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = WakeColors.Mint.copy(0.22f),
                                            selectedLabelColor = WakeColors.Mint
                                        )
                                    )
                                }
                            }

                            if (task.targetMode == TaskTargetMode.AMOUNT) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Amount: ${task.targetCount} ${task.type.unitLabel}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = {
                                            val updated = alarm.missions.mapIndexed { i, m ->
                                                if (i == idx) m.copy(targetCount = (m.targetCount - 1).coerceAtLeast(task.type.minCount)) else m
                                            }
                                            alarm = alarm.copy(missions = updated)
                                        }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Remove, "Decrease") }
                                        IconButton(onClick = {
                                            val updated = alarm.missions.mapIndexed { i, m ->
                                                if (i == idx) m.copy(targetCount = (m.targetCount + 1).coerceAtMost(task.type.maxCount)) else m
                                            }
                                            alarm = alarm.copy(missions = updated)
                                        }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Add, "Increase") }
                                    }
                                }
                                Slider(
                                    value = task.targetCount.toFloat(),
                                    onValueChange = { v ->
                                        val updated = alarm.missions.mapIndexed { i, m ->
                                            if (i == idx) m.copy(targetCount = v.toInt().coerceIn(task.type.minCount, task.type.maxCount)) else m
                                        }
                                        alarm = alarm.copy(missions = updated)
                                    },
                                    valueRange = task.type.minCount.toFloat()..task.type.maxCount.toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = WakeColors.Sunrise, activeTrackColor = WakeColors.Sunrise)
                                )
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Duration: ${task.durationSeconds} seconds", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = WakeColors.Mint)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = {
                                            val updated = alarm.missions.mapIndexed { i, m ->
                                                if (i == idx) m.copy(durationSeconds = (m.durationSeconds - 5).coerceAtLeast(10)) else m
                                            }
                                            alarm = alarm.copy(missions = updated)
                                        }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Remove, "Decrease time") }
                                        IconButton(onClick = {
                                            val updated = alarm.missions.mapIndexed { i, m ->
                                                if (i == idx) m.copy(durationSeconds = (m.durationSeconds + 5).coerceAtMost(300)) else m
                                            }
                                            alarm = alarm.copy(missions = updated)
                                        }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Add, "Increase time") }
                                    }
                                }
                                Slider(
                                    value = task.durationSeconds.toFloat(),
                                    onValueChange = { v ->
                                        val updated = alarm.missions.mapIndexed { i, m ->
                                            if (i == idx) m.copy(durationSeconds = v.toInt().coerceIn(10, 300)) else m
                                        }
                                        alarm = alarm.copy(missions = updated)
                                    },
                                    valueRange = 10f..300f,
                                    colors = SliderDefaults.colors(thumbColor = WakeColors.Mint, activeTrackColor = WakeColors.Mint)
                                )
                            }
                        }

                        // Difficulty for tasks that scale
                        if (task.type == MissionType.MATH || task.type == MissionType.MEMORY || task.type == MissionType.SHAKE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MissionDifficulty.entries.forEach { d ->
                                    FilterChip(
                                        selected = task.difficulty == d,
                                        onClick = {
                                            val updated = alarm.missions.mapIndexed { i, m ->
                                                if (i == idx) m.copy(difficulty = d) else m
                                            }
                                            alarm = alarm.copy(missions = updated)
                                        },
                                        label = { Text(d.label, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }

                        if (task.type == MissionType.TYPING) {
                            OutlinedTextField(
                                value = task.customPhrase,
                                onValueChange = { txt ->
                                    val updated = alarm.missions.mapIndexed { i, m ->
                                        if (i == idx) m.copy(customPhrase = txt.take(140)) else m
                                    }
                                    alarm = alarm.copy(missions = updated)
                                },
                                label = { Text("Custom Phrase (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (task.type == MissionType.PHOTO) {
                            OutlinedButton(onClick = {
                                editingPhotoIdx = idx
                                photoCapture.launch(null)
                            }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.CameraAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (task.referencePhotoPath != null) "Retake Reference Photo" else "Register Reference Photo")
                            }
                        }
                    }
                }
            }

            if (alarm.missions.size < 5) {
                OutlinedButton(
                    onClick = {
                        val nextType = when (alarm.missions.size) {
                            0 -> MissionType.MATH
                            1 -> MissionType.STEPS
                            2 -> MissionType.TYPING
                            else -> MissionType.MEMORY
                        }
                        alarm = alarm.copy(missions = alarm.missions + MissionConfig(nextType))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Stack Another Wake-Up Task")
                }
            }

            // Sound & Reliability Controls
            Text("Sound & Fade-In", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AlarmTonePreset.entries.forEach { tone ->
                    FilterChip(
                        selected = alarm.tonePreset == tone,
                        onClick = {
                            if (tone == AlarmTonePreset.CUSTOM_AUDIO) audioPicker.launch(arrayOf("audio/*"))
                            else alarm = alarm.copy(tonePreset = tone)
                        },
                        label = { Text(tone.label, fontSize = 10.sp) }
                    )
                }
            }
            if (alarm.tonePreset == AlarmTonePreset.CUSTOM_AUDIO && alarm.customAudioUri != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AudioFile, null, tint = WakeColors.Mint, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Local audio attached", fontSize = 11.sp, color = WakeColors.Mint)
                }
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Volume", fontSize = 12.sp)
                    Text("${alarm.volumePct}%", fontSize = 12.sp, color = WakeColors.Sunrise)
                }
                Slider(
                    value = alarm.volumePct.toFloat(),
                    onValueChange = { alarm = alarm.copy(volumePct = it.toInt()) },
                    valueRange = 20f..100f
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Fade-in:", fontSize = 12.sp, color = WakeColors.Muted)
                listOf(0, 15, 30, 60).forEach { sec ->
                    FilterChip(
                        selected = alarm.fadeInSeconds == sec,
                        onClick = { alarm = alarm.copy(fadeInSeconds = sec) },
                        label = { Text(if (sec == 0) "Off" else "${sec}s", fontSize = 10.sp) }
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Strict Alarm Volume", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Prevents accidental silent ringing", fontSize = 11.sp, color = WakeColors.Muted)
                }
                Switch(checked = alarm.strictVolume, onCheckedChange = { alarm = alarm.copy(strictVolume = it) })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Vibrate", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Switch(checked = alarm.vibrate, onCheckedChange = { alarm = alarm.copy(vibrate = it) })
            }

            Text("Snooze & Wake-Up Check", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Max:", fontSize = 11.sp, color = WakeColors.Muted, modifier = Modifier.align(Alignment.CenterVertically))
                listOf(0, 1, 2, 3, 5).forEach { n ->
                    FilterChip(
                        selected = alarm.maxSnoozes == n,
                        onClick = { alarm = alarm.copy(maxSnoozes = n) },
                        label = { Text(if (n == 0) "No Snooze" else "${n}×", fontSize = 10.sp) }
                    )
                }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Wake Check:", fontSize = 11.sp, color = WakeColors.Muted, modifier = Modifier.align(Alignment.CenterVertically))
                listOf(0, 5, 10, 15).forEach { m ->
                    FilterChip(
                        selected = alarm.wakeUpCheckMinutes == m,
                        onClick = { alarm = alarm.copy(wakeUpCheckMinutes = m) },
                        label = { Text(if (m == 0) "Off" else "+${m}m", fontSize = 10.sp) }
                    )
                }
            }

            Button(
                onClick = { onSave(alarm.copy(enabled = true)) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Sunrise)
            ) {
                Text("Save & Arm Alarm", color = WakeColors.SunriseDark, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun StepperPill(label: String, value: Int, onDec: () -> Unit, onInc: () -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), color = WakeColors.Surface) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onDec, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Remove, "Decrease $label") }
            Text("$label ${String.format(Locale.US, "%02d", value)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onInc, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Add, "Increase $label") }
        }
    }
}
