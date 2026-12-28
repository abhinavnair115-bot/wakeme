package com.wakeme.alarm.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeme.alarm.mission.MathProblemGenerator
import com.wakeme.alarm.mission.MemorySequenceGenerator
import com.wakeme.alarm.mission.PhotoSimilarity
import com.wakeme.alarm.mission.StroopChallengeGenerator
import com.wakeme.alarm.mission.TypingPhraseBank
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.model.MissionType
import com.wakeme.alarm.model.TaskTargetMode
import com.wakeme.alarm.ui.theme.WakeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Interactive runner for ALL 8 WakeMe wake-up tasks, supporting both:
 *  - By Amount (e.g., solve 5 math problems, walk 30 steps, type 3 phrases, 15 squats)
 *  - By Time   (e.g., walk / shake / solve math / type for 45 seconds!)
 */
@Composable
fun MissionRunner(
    config: MissionConfig,
    isPractice: Boolean = false,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isTimeMode = config.targetMode == TaskTargetMode.TIME && config.type != MissionType.PHOTO

    var completedCount by remember(config) { mutableIntStateOf(0) }
    var remainingSec by remember(config) { mutableIntStateOf(config.durationSeconds.coerceAtLeast(10)) }
    var lastMotionAtMs by remember(config) { mutableLongStateOf(System.currentTimeMillis()) }
    var feedback by remember(config) { mutableStateOf("") }
    var done by remember(config) { mutableStateOf(false) }

    val isMotionTask = config.type == MissionType.SHAKE || config.type == MissionType.STEPS || config.type == MissionType.SQUATS

    fun markDone() {
        if (!done) {
            done = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onCompleted()
        }
    }

    // Countdown timer for TIME-based tasks (motion tasks require active movement within last 4s!)
    LaunchedEffect(config, isTimeMode, done) {
        if (!isTimeMode || done) return@LaunchedEffect
        while (remainingSec > 0 && !done) {
            delay(1000L)
            val moving = !isMotionTask || (System.currentTimeMillis() - lastMotionAtMs) <= 4_500L
            if (moving) {
                remainingSec--
                if (isMotionTask) feedback = "Great pace! Keep going..."
            } else {
                feedback = "Keep moving to count down!"
            }
        }
        if (remainingSec <= 0 && !done) markDone()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WakeColors.Surface,
        border = BorderStroke(1.dp, WakeColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${config.type.label}${if (isPractice) " (Practice)" else ""}",
                    style = MaterialTheme.typography.titleLarge,
                    color = WakeColors.Sunrise
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isTimeMode) WakeColors.Mint.copy(0.2f) else WakeColors.Sunrise.copy(0.2f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTimeMode) {
                            Icon(Icons.Rounded.Timer, null, tint = WakeColors.Mint, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            if (isTimeMode) "${remainingSec}s left" else "$completedCount / ${config.targetCount}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isTimeMode) WakeColors.Mint else WakeColors.Sunrise
                        )
                    }
                }
            }

            val prog = if (isTimeMode) {
                1f - (remainingSec.toFloat() / config.durationSeconds.coerceAtLeast(1))
            } else {
                completedCount.toFloat() / config.targetCount.coerceAtLeast(1)
            }
            LinearProgressIndicator(
                progress = { prog.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
                color = if (isTimeMode) WakeColors.Mint else WakeColors.Sunrise,
                trackColor = WakeColors.SurfaceAlt
            )

            when (config.type) {
                MissionType.MATH -> {
                    var problem by remember(config) { mutableStateOf(MathProblemGenerator.generate(config.difficulty)) }
                    var input by remember(config) { mutableStateOf("") }

                    Text(
                        "${problem.expression} = ?",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WakeColors.Text
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 8) input = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        singleLine = true,
                        placeholder = { Text("Enter answer") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (input.toIntOrNull() == problem.answer) {
                                completedCount++
                                input = ""
                                feedback = "Correct!"
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!isTimeMode && completedCount >= config.targetCount) markDone()
                                else problem = MathProblemGenerator.generate(config.difficulty)
                            } else {
                                feedback = "Not quite — try again!"
                                input = ""
                            }
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (input.toIntOrNull() == problem.answer) {
                                completedCount++
                                input = ""
                                feedback = "Correct!"
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!isTimeMode && completedCount >= config.targetCount) markDone()
                                else problem = MathProblemGenerator.generate(config.difficulty)
                            } else {
                                feedback = "Not quite — try again!"
                                input = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Sunrise)
                    ) {
                        Text("Check Answer", color = WakeColors.SunriseDark, fontWeight = FontWeight.Bold)
                    }
                }

                MissionType.TYPING -> {
                    var targetPhrase by remember(config) { mutableStateOf(TypingPhraseBank.pick(config.customPhrase)) }
                    var typed by remember(config) { mutableStateOf("") }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WakeColors.SurfaceAlt,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            targetPhrase,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WakeColors.Gold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { next ->
                            // Block copy-paste shortcuts (>3 chars inserted at once)
                            val delta = next.length - typed.length
                            if (delta > 3) {
                                feedback = "Typing only — paste disabled!"
                            } else {
                                typed = next
                            }
                        },
                        placeholder = { Text("Type the phrase above...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (TypingPhraseBank.matches(targetPhrase, typed)) {
                                completedCount++
                                typed = ""
                                feedback = "Matched!"
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!isTimeMode && completedCount >= config.targetCount) markDone()
                                else targetPhrase = TypingPhraseBank.pick(config.customPhrase)
                            } else {
                                feedback = "Phrase doesn't match yet — check spelling."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Mint)
                    ) {
                        Text("Submit Phrase", color = WakeColors.MintDark, fontWeight = FontWeight.Bold)
                    }
                }

                MissionType.MEMORY -> {
                    val scope = rememberCoroutineScope()
                    val gridSize = remember(config.difficulty) { MemorySequenceGenerator.gridSizeFor(config.difficulty) }
                    val seqLen = remember(config.difficulty) { MemorySequenceGenerator.sequenceLengthFor(config.difficulty) }
                    var sequence by remember(config) { mutableStateOf(MemorySequenceGenerator.generate(gridSize, seqLen)) }
                    var litCell by remember(config) { mutableIntStateOf(-1) }
                    var showingSeq by remember(config) { mutableStateOf(true) }
                    val userTaps = remember(config) { mutableStateListOf<Int>() }
                    var roundKey by remember(config) { mutableIntStateOf(0) }

                    LaunchedEffect(roundKey, sequence) {
                        showingSeq = true
                        userTaps.clear()
                        delay(350L)
                        for (idx in sequence) {
                            litCell = idx
                            delay(480L)
                            litCell = -1
                            delay(190L)
                        }
                        showingSeq = false
                        feedback = "Tap the ${sequence.size} tiles in order!"
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (r in 0 until gridSize) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (c in 0 until gridSize) {
                                    val idx = r * gridSize + c
                                    val isLit = litCell == idx
                                    Box(
                                        modifier = Modifier
                                            .size(if (gridSize == 3) 68.dp else 54.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isLit) WakeColors.Sunrise else WakeColors.SurfaceAlt)
                                            .clickable(enabled = !showingSeq && !done) {
                                                val pos = userTaps.size
                                                if (idx == sequence.getOrNull(pos)) {
                                                    userTaps.add(idx)
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    scope.launch {
                                                        litCell = idx; delay(130L); if (litCell == idx) litCell = -1
                                                    }
                                                    if (userTaps.size == sequence.size) {
                                                        completedCount++
                                                        feedback = "Round cleared!"
                                                        if (!isTimeMode && completedCount >= config.targetCount) markDone()
                                                        else {
                                                            sequence = MemorySequenceGenerator.generate(gridSize, seqLen)
                                                            roundKey++
                                                        }
                                                    }
                                                } else {
                                                    feedback = "Oops! Watch the pattern again."
                                                    roundKey++
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = { roundKey++ }, enabled = !showingSeq) {
                        Text("Replay Pattern")
                    }
                }

                MissionType.STROOP -> {
                    var item by remember(config) { mutableStateOf(StroopChallengeGenerator.generate()) }
                    val colors = listOf(WakeColors.Coral, WakeColors.Sky, WakeColors.Mint, WakeColors.Sunrise)

                    Text("Tap the INK COLOR of this word:", fontSize = 12.sp, color = WakeColors.Muted)
                    Text(
                        item.wordLabel,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors[item.inkColorIndex]
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.optionLabels.forEachIndexed { idx, label ->
                            Button(
                                onClick = {
                                    if (idx == item.inkColorIndex) {
                                        completedCount++
                                        feedback = "Sharp eyes!"
                                        if (!isTimeMode && completedCount >= config.targetCount) markDone()
                                        else item = StroopChallengeGenerator.generate()
                                    } else {
                                        feedback = "Match the ink color, not the word!"
                                        item = StroopChallengeGenerator.generate()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WakeColors.SurfaceAlt)
                            ) {
                                Text(label, fontSize = 11.sp, color = WakeColors.Text, maxLines = 1)
                            }
                        }
                    }
                }

                MissionType.SHAKE, MissionType.STEPS, MissionType.SQUATS -> {
                    var hasAccel by remember { mutableStateOf(true) }
                    var liveMag by remember { mutableFloatStateOf(0f) }

                    DisposableEffect(config.type, config.difficulty) {
                        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
                        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                        if (sensor == null) {
                            hasAccel = false
                            return@DisposableEffect onDispose {}
                        }
                        val threshold = when (config.type) {
                            MissionType.SHAKE -> when (config.difficulty) {
                                com.wakeme.alarm.model.MissionDifficulty.EASY -> 11f
                                com.wakeme.alarm.model.MissionDifficulty.HARD, com.wakeme.alarm.model.MissionDifficulty.EXPERT -> 16f
                                else -> 13f
                            }
                            MissionType.STEPS -> 2.1f
                            else -> 3.4f // Squats vertical impulse
                        }
                        val minGapMs = when (config.type) {
                            MissionType.SHAKE -> 180L
                            MissionType.STEPS -> 380L
                            else -> 850L
                        }
                        var gravity = 9.81f
                        var lastHit = 0L
                        val listener = object : SensorEventListener {
                            override fun onSensorChanged(event: SensorEvent) {
                                val x = event.values[0]
                                val y = event.values[1]
                                val z = event.values[2]
                                val mag = sqrt(x * x + y * y + z * z)
                                gravity = gravity * 0.86f + mag * 0.14f
                                val dyn = abs(mag - gravity)
                                liveMag = dyn
                                val now = System.currentTimeMillis()
                                if (dyn > threshold && now - lastHit > minGapMs) {
                                    lastHit = now
                                    lastMotionAtMs = now
                                    completedCount++
                                    if (!isTimeMode && completedCount >= config.targetCount) markDone()
                                }
                            }

                            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                        }
                        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                        onDispose { sm.unregisterListener(listener) }
                    }

                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .background(WakeColors.SurfaceAlt, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (isTimeMode) "${remainingSec}s" else "$completedCount",
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WakeColors.Sunrise
                            )
                            Text(
                                if (isTimeMode) "$completedCount ${config.type.unitLabel}" else "of ${config.targetCount} ${config.type.unitLabel}",
                                fontSize = 11.sp,
                                color = WakeColors.Muted
                            )
                        }
                    }
                    Text(
                        when (config.type) {
                            MissionType.SHAKE -> "Shake your phone briskly (${String.format(java.util.Locale.US, "%.1f", liveMag)} m/s²)"
                            MissionType.STEPS -> "Stand up and walk steadily (${String.format(java.util.Locale.US, "%.1f", liveMag)} m/s²)"
                            else -> "Hold phone and do full squat reps (${String.format(java.util.Locale.US, "%.1f", liveMag)} m/s²)"
                        },
                        fontSize = 12.sp,
                        color = WakeColors.Muted,
                        textAlign = TextAlign.Center
                    )
                    // Fallback tap control ONLY when hardware accelerometer is missing (e.g. emulator)
                    if (!hasAccel || isPractice) {
                        OutlinedButton(onClick = {
                            lastMotionAtMs = System.currentTimeMillis()
                            completedCount++
                            if (!isTimeMode && completedCount >= config.targetCount) markDone()
                        }) {
                            Text(if (!hasAccel) "Simulate +1 (No Sensor)" else "Test +1 Step/Rep")
                        }
                    }
                }

                MissionType.PHOTO -> {
                    val refBmp = remember(config.referencePhotoPath) {
                        config.referencePhotoPath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                    }
                    var lastScore by remember { mutableStateOf<Float?>(null) }

                    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { captured ->
                        if (captured == null) return@rememberLauncherForActivityResult
                        if (refBmp == null) {
                            feedback = "No reference photo saved — completed!"
                            markDone()
                        } else {
                            val score = PhotoSimilarity.computeScore(toGray16x16(refBmp), toGray16x16(captured))
                            lastScore = score
                            if (score >= PhotoSimilarity.PASS_THRESHOLD) {
                                feedback = "Match ${(score * 100).toInt()}%! Awesome."
                                completedCount = 1
                                markDone()
                            } else {
                                feedback = "Match ${(score * 100).toInt()}% (need ${(PhotoSimilarity.PASS_THRESHOLD * 100).toInt()}%) — move closer to the spot!"
                            }
                        }
                    }

                    if (refBmp != null) {
                        Image(
                            bitmap = refBmp.asImageBitmap(),
                            contentDescription = "Reference Spot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Text("Take a matching photo of this spot", fontSize = 12.sp, color = WakeColors.Muted)
                    } else {
                        Text("No reference photo registered yet. Snap any photo to finish.", fontSize = 12.sp, color = WakeColors.Muted, textAlign = TextAlign.Center)
                    }
                    lastScore?.let {
                        Text("Last similarity: ${(it * 100).toInt()}%", fontSize = 12.sp, color = WakeColors.Mint)
                    }
                    Button(
                        onClick = { cameraLauncher.launch(null) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Sunrise)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, null, tint = WakeColors.SunriseDark)
                        Spacer(Modifier.width(6.dp))
                        Text("Take Verification Photo", color = WakeColors.SunriseDark, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (feedback.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (done) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = WakeColors.Mint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        feedback,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (feedback.contains("match", true) || feedback.contains("Correct", true) || feedback.contains("cleared", true) || feedback.contains("Great", true) || feedback.contains("Sharp", true)) {
                            WakeColors.Mint
                        } else {
                            WakeColors.Gold
                        },
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

fun toGray16x16(src: Bitmap): FloatArray {
    val scaled = Bitmap.createScaledBitmap(src, 16, 16, true)
    val pixels = IntArray(256)
    scaled.getPixels(pixels, 0, 16, 0, 0, 16, 16)
    return FloatArray(256) { i ->
        val c = pixels[i]
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        0.299f * r + 0.587f * g + 0.114f * b
    }
}
