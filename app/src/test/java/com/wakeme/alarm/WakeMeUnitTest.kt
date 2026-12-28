package com.wakeme.alarm

import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.mission.MathProblemGenerator
import com.wakeme.alarm.mission.MemorySequenceGenerator
import com.wakeme.alarm.mission.PhotoSimilarity
import com.wakeme.alarm.mission.StroopChallengeGenerator
import com.wakeme.alarm.mission.TypingPhraseBank
import com.wakeme.alarm.model.AlarmItem
import com.wakeme.alarm.model.AlarmTonePreset
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.model.MissionDifficulty
import com.wakeme.alarm.model.MissionType
import com.wakeme.alarm.model.TaskTargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

class WakeMeUnitTest {

    @Test
    fun mathGenerator_producesValidPositiveIntegerAnswers() {
        val rng = Random(42)
        for (diff in MissionDifficulty.entries) {
            repeat(20) {
                val p = MathProblemGenerator.generate(diff, rng)
                assertTrue("Expression should be non-empty", p.expression.isNotBlank())
                assertTrue("Answer should be non-negative for ${p.expression}", p.answer >= 0)
            }
        }
    }

    @Test
    fun memorySequence_avoidsAdjacentDuplicates() {
        val rng = Random(7)
        val seq = MemorySequenceGenerator.generate(gridSize = 3, length = 6, rng = rng)
        assertEquals(6, seq.size)
        for (i in 1 until seq.size) {
            assertNotEquals("Adjacent cells must differ", seq[i - 1], seq[i])
        }
        assertTrue(seq.all { it in 0..8 })
    }

    @Test
    fun typingPhraseBank_matchesNormalizedAndCustom() {
        val custom = TypingPhraseBank.pick("  Stand up and drink water  ")
        assertEquals("Stand up and drink water", custom)
        assertTrue(TypingPhraseBank.matches("Rise early and own your hours.", "  rise early  and own your hours. "))
        assertFalse(TypingPhraseBank.matches("Rise early", "Sleep late"))
    }

    @Test
    fun stroopGenerator_wordAndInkAlwaysDiffer() {
        val rng = Random(99)
        repeat(25) {
            val item = StroopChallengeGenerator.generate(rng)
            assertNotEquals(
                item.wordLabel.lowercase(),
                item.optionLabels[item.inkColorIndex].lowercase()
            )
        }
    }

    @Test
    fun photoSimilarity_scoresIdenticalHighAndOppositeLow() {
        val ref = FloatArray(256) { i -> ((i % 16) * 16).toFloat() }
        val same = ref.copyOf()
        val inverted = FloatArray(256) { i -> 255f - ref[i] }
        val brightShifted = FloatArray(256) { i -> (ref[i] + 25f).coerceAtMost(255f) }

        assertTrue(PhotoSimilarity.computeScore(ref, same) > 0.99f)
        assertTrue(PhotoSimilarity.computeScore(ref, brightShifted) >= PhotoSimilarity.PASS_THRESHOLD)
        assertTrue(PhotoSimilarity.computeScore(ref, inverted) < PhotoSimilarity.PASS_THRESHOLD)
    }

    @Test
    fun alarmStore_roundTripsAmountAndTimeModesAndClamps() {
        val alarm = AlarmItem(
            id = 555,
            hour = 6,
            minute = 15,
            label = "Gym & Study",
            enabled = true,
            repeatDays = setOf(1, 3, 5),
            tonePreset = AlarmTonePreset.HIGH_ENERGY,
            volumePct = 95,
            fadeInSeconds = 30,
            maxSnoozes = 1,
            wakeUpCheckMinutes = 5,
            missions = listOf(
                MissionConfig(MissionType.MATH, MissionDifficulty.HARD, TaskTargetMode.AMOUNT, 5, 45),
                MissionConfig(MissionType.STEPS, MissionDifficulty.NORMAL, TaskTargetMode.TIME, 30, 90),
                MissionConfig(MissionType.TYPING, MissionDifficulty.EASY, TaskTargetMode.AMOUNT, 2, 60, customPhrase = "Feet on the floor")
            )
        )
        val json = AlarmStore.serializeAlarmsJson(listOf(alarm))
        val parsed = AlarmStore.parseAlarmsJson(json)
        assertEquals(1, parsed.size)
        val p = parsed.first()
        assertEquals(6, p.hour)
        assertEquals(15, p.minute)
        assertEquals(setOf(1, 3, 5), p.repeatDays)
        assertEquals(3, p.missions.size)
        assertEquals(TaskTargetMode.AMOUNT, p.missions[0].targetMode)
        assertEquals(5, p.missions[0].targetCount)
        assertEquals(TaskTargetMode.TIME, p.missions[1].targetMode)
        assertEquals(90, p.missions[1].durationSeconds)
        assertEquals("Feet on the floor", p.missions[2].customPhrase)

        // Verify bounds clamping on malformed/extreme JSON
        val bad = AlarmStore.parseAlarmsJson(
            """[{"id":1,"hour":99,"minute":-5,"volumePct":500,"missions":[{"type":"STEPS","targetMode":"TIME","targetCount":9999,"durationSeconds":2}]}]"""
        ).first()
        assertEquals(23, bad.hour)
        assertEquals(0, bad.minute)
        assertEquals(100, bad.volumePct)
        assertEquals(MissionType.STEPS.maxCount, bad.missions.first().targetCount)
        assertEquals(10, bad.missions.first().durationSeconds)
    }

    @Test
    fun alarmStore_computesNextTriggerAndCountdown() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.MONDAY.let { Calendar.DECEMBER }, 28, 7, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarmSameDay = AlarmItem(hour = 8, minute = 30, repeatDays = emptySet())
        val trigger = AlarmStore.computeNextTriggerMillis(alarmSameDay, base.timeInMillis)
        assertEquals("1h 30m", AlarmStore.formatCountdown(trigger, base.timeInMillis))

        val alarmNextDay = AlarmItem(hour = 6, minute = 0, repeatDays = emptySet())
        val triggerNext = AlarmStore.computeNextTriggerMillis(alarmNextDay, base.timeInMillis)
        assertEquals("23h 0m", AlarmStore.formatCountdown(triggerNext, base.timeInMillis))
    }

    @Test
    fun missionSummary_formatsAmountAndTimeCleanly() {
        val amt = MissionConfig(MissionType.STEPS, targetMode = TaskTargetMode.AMOUNT, targetCount = 40)
        val timed = MissionConfig(MissionType.TYPING, targetMode = TaskTargetMode.TIME, durationSeconds = 75)
        assertEquals("Walk Steps · 40 steps", amt.summary())
        assertEquals("Typing · 75s", timed.summary())
    }
}
