package com.wakeme.alarm.data

import android.content.Context
import android.content.SharedPreferences
import com.wakeme.alarm.model.AlarmItem
import com.wakeme.alarm.model.AlarmTonePreset
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.model.MissionDifficulty
import com.wakeme.alarm.model.MissionType
import com.wakeme.alarm.model.WakeLogEntry
import com.wakeme.alarm.model.WakeStats
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.Locale

object AlarmStore {
    private const val PREFS_NAME = "wakeme_prefs"
    private const val KEY_ALARMS = "alarms_json"
    private const val KEY_LOGS = "wake_logs_json"
    private const val MAX_LOGS = 60

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                }
            }
        }
    }

    fun loadAlarms(): List<AlarmItem> {
        val raw = prefs?.getString(KEY_ALARMS, null) ?: return defaultSeedAlarms()
        return runCatching { parseAlarmsJson(raw) }.getOrElse { defaultSeedAlarms() }
    }

    fun saveAlarms(alarms: List<AlarmItem>) {
        prefs?.edit()?.putString(KEY_ALARMS, serializeAlarmsJson(alarms))?.apply()
    }

    fun upsertAlarm(alarm: AlarmItem): List<AlarmItem> {
        val current = loadAlarms().toMutableList()
        val idx = current.indexOfFirst { it.id == alarm.id }
        if (idx >= 0) current[idx] = alarm else current.add(alarm)
        saveAlarms(current)
        return current
    }

    fun deleteAlarm(alarmId: Int): List<AlarmItem> {
        val updated = loadAlarms().filterNot { it.id == alarmId }
        saveAlarms(updated)
        return updated
    }

    fun recordDismissal(entry: WakeLogEntry) {
        val current = loadLogs().toMutableList()
        current.add(0, entry)
        val trimmed = current.take(MAX_LOGS)
        val arr = JSONArray()
        for (l in trimmed) {
            arr.put(
                JSONObject()
                    .put("label", l.alarmLabel)
                    .put("ts", l.dismissedAtMs)
                    .put("mission", l.missionSummary)
                    .put("sec", l.elapsedSec)
            )
        }
        prefs?.edit()?.putString(KEY_LOGS, arr.toString())?.apply()
    }

    fun loadLogs(): List<WakeLogEntry> {
        val raw = prefs?.getString(KEY_LOGS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                WakeLogEntry(
                    alarmLabel = o.optString("label", "Wake Up"),
                    dismissedAtMs = o.optLong("ts", 0L),
                    missionSummary = o.optString("mission", "Math"),
                    elapsedSec = o.optInt("sec", 0)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun loadStats(nowMs: Long = System.currentTimeMillis()): WakeStats {
        val logs = loadLogs()
        if (logs.isEmpty()) return WakeStats()
        val avg = logs.map { it.elapsedSec }.average().toInt()
        // Count consecutive calendar days with a dismissal
        val dayKeys = logs.map { toDayKey(it.dismissedAtMs) }.toSortedSet(compareByDescending { it })
        var streak = 0
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayKey = toDayKey(cal.timeInMillis)
        if (!dayKeys.contains(todayKey)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (dayKeys.contains(toDayKey(cal.timeInMillis))) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return WakeStats(
            currentStreak = streak,
            totalDismissed = logs.size,
            avgDismissSec = avg,
            history = logs
        )
    }

    private fun toDayKey(ts: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = ts }
        return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
    }

    fun safePhotoFile(baseDir: File, alarmId: Int): File {
        baseDir.mkdirs()
        val target = File(baseDir, "alarm_ref_${alarmId.coerceAtLeast(0)}.jpg")
        require(target.canonicalPath.startsWith(baseDir.canonicalPath + File.separator)) {
            "Invalid photo path"
        }
        return target
    }

    private fun defaultSeedAlarms(): List<AlarmItem> = listOf(
        AlarmItem(
            id = 1001,
            hour = 6,
            minute = 30,
            label = "Morning Rise",
            enabled = false,
            repeatDays = setOf(1, 2, 3, 4, 5),
            tonePreset = AlarmTonePreset.SUNRISE_CHIME,
            missions = listOf(
                MissionConfig(MissionType.MATH, MissionDifficulty.NORMAL, com.wakeme.alarm.model.TaskTargetMode.AMOUNT, 3, 45),
                MissionConfig(MissionType.STEPS, MissionDifficulty.NORMAL, com.wakeme.alarm.model.TaskTargetMode.AMOUNT, 25, 60)
            )
        ),
        AlarmItem(
            id = 1002,
            hour = 8,
            minute = 0,
            label = "Weekend Reset",
            enabled = false,
            repeatDays = setOf(6, 7),
            tonePreset = AlarmTonePreset.GENTLE_PULSE,
            fadeInSeconds = 30,
            missions = listOf(
                MissionConfig(MissionType.TYPING, MissionDifficulty.EASY, com.wakeme.alarm.model.TaskTargetMode.AMOUNT, 2, 45),
                MissionConfig(MissionType.MEMORY, MissionDifficulty.EASY, com.wakeme.alarm.model.TaskTargetMode.TIME, 2, 45)
            )
        )
    )

    fun serializeAlarmsJson(alarms: List<AlarmItem>): String {
        val arr = JSONArray()
        for (a in alarms) {
            val daysArr = JSONArray()
            a.repeatDays.sorted().forEach { daysArr.put(it) }
            val mArr = JSONArray()
            for (m in a.missions) {
                val mo = JSONObject()
                    .put("type", m.type.name)
                    .put("difficulty", m.difficulty.name)
                    .put("targetMode", m.targetMode.name)
                    .put("targetCount", m.targetCount)
                    .put("durationSeconds", m.durationSeconds)
                    .put("customPhrase", m.customPhrase)
                if (!m.referencePhotoPath.isNullOrBlank()) {
                    mo.put("referencePhotoPath", m.referencePhotoPath)
                }
                mArr.put(mo)
            }
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("hour", a.hour)
                    .put("minute", a.minute)
                    .put("label", a.label)
                    .put("enabled", a.enabled)
                    .put("repeatDays", daysArr)
                    .put("tonePreset", a.tonePreset.name)
                    .put("customAudioUri", a.customAudioUri ?: JSONObject.NULL)
                    .put("volumePct", a.volumePct)
                    .put("fadeInSeconds", a.fadeInSeconds)
                    .put("vibrate", a.vibrate)
                    .put("snoozeMinutes", a.snoozeMinutes)
                    .put("maxSnoozes", a.maxSnoozes)
                    .put("strictVolume", a.strictVolume)
                    .put("wakeUpCheckMinutes", a.wakeUpCheckMinutes)
                    .put("missions", mArr)
                    .put("isQuickAlarm", a.isQuickAlarm)
            )
        }
        return arr.toString()
    }

    fun parseAlarmsJson(json: String): List<AlarmItem> {
        val arr = JSONArray(json)
        val out = ArrayList<AlarmItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val daysSet = mutableSetOf<Int>()
            val dArr = o.optJSONArray("repeatDays") ?: JSONArray()
            for (j in 0 until dArr.length()) {
                val d = dArr.optInt(j)
                if (d in 1..7) daysSet.add(d)
            }
            val missions = mutableListOf<MissionConfig>()
            val mArr = o.optJSONArray("missions") ?: JSONArray()
            for (j in 0 until mArr.length()) {
                val mo = mArr.optJSONObject(j) ?: continue
                val type = runCatching { MissionType.valueOf(mo.optString("type", "MATH")) }
                    .getOrDefault(MissionType.MATH)
                val diff = runCatching { MissionDifficulty.valueOf(mo.optString("difficulty", "NORMAL")) }
                    .getOrDefault(MissionDifficulty.NORMAL)
                val mode = runCatching {
                    com.wakeme.alarm.model.TaskTargetMode.valueOf(mo.optString("targetMode", "AMOUNT"))
                }.getOrDefault(com.wakeme.alarm.model.TaskTargetMode.AMOUNT)
                val refPath = mo.optString("referencePhotoPath", "").takeIf { it.isNotBlank() }
                missions.add(
                    MissionConfig(
                        type = type,
                        difficulty = diff,
                        targetMode = mode,
                        targetCount = mo.optInt("targetCount", type.defaultCount).coerceIn(type.minCount, type.maxCount),
                        durationSeconds = mo.optInt("durationSeconds", type.defaultSeconds).coerceIn(10, 600),
                        customPhrase = mo.optString("customPhrase", "").take(160),
                        referencePhotoPath = refPath
                    )
                )
            }
            val uriVal = o.optString("customAudioUri", "").takeIf { it.isNotBlank() && it != "null" }
            out.add(
                AlarmItem(
                    id = o.optInt("id", i + 1),
                    hour = o.optInt("hour", 7).coerceIn(0, 23),
                    minute = o.optInt("minute", 0).coerceIn(0, 59),
                    label = o.optString("label", "Wake Up").take(48),
                    enabled = o.optBoolean("enabled", false),
                    repeatDays = daysSet,
                    tonePreset = runCatching { AlarmTonePreset.valueOf(o.optString("tonePreset", "SUNRISE_CHIME")) }
                        .getOrDefault(AlarmTonePreset.SUNRISE_CHIME),
                    customAudioUri = uriVal,
                    volumePct = o.optInt("volumePct", 90).coerceIn(10, 100),
                    fadeInSeconds = o.optInt("fadeInSeconds", 15).coerceIn(0, 120),
                    vibrate = o.optBoolean("vibrate", true),
                    snoozeMinutes = o.optInt("snoozeMinutes", 5).coerceIn(1, 30),
                    maxSnoozes = o.optInt("maxSnoozes", 2).coerceIn(0, 10),
                    strictVolume = o.optBoolean("strictVolume", true),
                    wakeUpCheckMinutes = o.optInt("wakeUpCheckMinutes", 5).coerceIn(0, 30),
                    missions = missions,
                    isQuickAlarm = o.optBoolean("isQuickAlarm", false)
                )
            )
        }
        return out
    }

    /**
     * Pure calendar calculation for the next alarm trigger timestamp in epoch millis.
     * Supports ISO repeatDays (1 = Monday .. 7 = Sunday) or one-shot when empty.
     */
    fun computeNextTriggerMillis(alarm: AlarmItem, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (alarm.repeatDays.isEmpty()) {
            if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }
        for (offset in 0..7) {
            val candidate = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val isoDay = calendarDayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            if (alarm.repeatDays.contains(isoDay) && candidate.timeInMillis > nowMillis) {
                return candidate.timeInMillis
            }
        }
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun calendarDayToIso(calDay: Int): Int = when (calDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 7 // SUNDAY
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long): String {
        val diffMin = ((targetMillis - nowMillis).coerceAtLeast(0L) + 59_999L) / 60_000L
        val days = diffMin / (24 * 60)
        val hours = (diffMin % (24 * 60)) / 60
        val mins = diffMin % 60
        return when {
            days > 0 -> String.format(Locale.US, "%dd %dh %dm", days, hours, mins)
            hours > 0 -> String.format(Locale.US, "%dh %dm", hours, mins)
            else -> String.format(Locale.US, "%dm", mins.coerceAtLeast(1L))
        }
    }

    fun formatTime12h(hour: Int, minute: Int): Pair<String, String> {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d", h12, minute) to amPm
    }
}
