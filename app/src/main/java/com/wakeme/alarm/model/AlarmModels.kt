package com.wakeme.alarm.model

import java.util.UUID

enum class TaskTargetMode(val label: String) {
    AMOUNT("By Amount"),
    TIME("By Time")
}

enum class MissionType(
    val label: String,
    val shortDesc: String,
    val unitLabel: String,
    val defaultCount: Int,
    val minCount: Int,
    val maxCount: Int,
    val defaultSeconds: Int
) {
    MATH("Math", "Solve arithmetic problems to prove you're awake.", "problems", 3, 1, 20, 45),
    MEMORY("Memory Tiles", "Recall & tap the illuminated tile pattern.", "rounds", 3, 1, 10, 60),
    SHAKE("Shake", "Shake your phone briskly using the accelerometer.", "shakes", 25, 5, 150, 30),
    TYPING("Typing", "Type the morning phrase accurately (no paste).", "phrases", 2, 1, 10, 60),
    STEPS("Walk Steps", "Get out of bed and walk real steps.", "steps", 25, 5, 250, 60),
    SQUATS("Squats", "Hold phone and complete vertical squat reps.", "reps", 10, 3, 80, 45),
    STROOP("Color Match", "Tap the ink color, not the word meaning.", "matches", 6, 2, 30, 45),
    PHOTO("Photo Match", "Photograph your saved spot (sink, desk, door).", "photos", 1, 1, 1, 60)
}

enum class MissionDifficulty(val label: String) {
    EASY("Easy"),
    NORMAL("Normal"),
    HARD("Hard"),
    EXPERT("Expert")
}

data class MissionConfig(
    val type: MissionType = MissionType.MATH,
    val difficulty: MissionDifficulty = MissionDifficulty.NORMAL,
    val targetMode: TaskTargetMode = TaskTargetMode.AMOUNT,
    val targetCount: Int = type.defaultCount,
    val durationSeconds: Int = type.defaultSeconds,
    val customPhrase: String = "",
    val referencePhotoPath: String? = null
) {
    fun summary(): String = when {
        type == MissionType.PHOTO -> "Photo Match"
        targetMode == TaskTargetMode.TIME -> "${type.label} · ${durationSeconds}s"
        else -> "${type.label} · $targetCount ${type.unitLabel}"
    }
}

enum class AlarmTonePreset(val label: String) {
    SUNRISE_CHIME("Sunrise Chime"),
    CLASSIC_BELL("Classic Bell"),
    HIGH_ENERGY("High Energy"),
    GENTLE_PULSE("Gentle Pulse"),
    CUSTOM_AUDIO("Local Audio File")
}

enum class AmbientSound(val label: String, val subtitle: String) {
    BROWN_NOISE("Brown Noise", "Deep rumble for deep sleep"),
    PINK_NOISE("Pink Noise", "Balanced soft static"),
    WHITE_NOISE("White Noise", "Clean broadband mask"),
    RAIN("Soft Rain", "Filtered gentle rainfall"),
    OCEAN("Ocean Waves", "Slow rolling tide")
}

data class AlarmItem(
    val id: Int = (UUID.randomUUID().hashCode() and 0x7FFFFFFF),
    val hour: Int = 7,
    val minute: Int = 0,
    val label: String = "Wake Up",
    val enabled: Boolean = true,
    /** ISO day numbers: 1 = Mon .. 7 = Sun. Empty means one-shot. */
    val repeatDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val tonePreset: AlarmTonePreset = AlarmTonePreset.SUNRISE_CHIME,
    val customAudioUri: String? = null,
    val volumePct: Int = 90,
    val fadeInSeconds: Int = 15,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val maxSnoozes: Int = 2,
    val strictVolume: Boolean = true,
    val wakeUpCheckMinutes: Int = 5,
    val missions: List<MissionConfig> = listOf(MissionConfig(MissionType.MATH, MissionDifficulty.NORMAL, TaskTargetMode.AMOUNT, 3)),
    val isQuickAlarm: Boolean = false
)

data class WakeLogEntry(
    val alarmLabel: String,
    val dismissedAtMs: Long,
    val missionSummary: String,
    val elapsedSec: Int
)

data class WakeStats(
    val currentStreak: Int = 0,
    val totalDismissed: Int = 0,
    val avgDismissSec: Int = 0,
    val history: List<WakeLogEntry> = emptyList()
)
