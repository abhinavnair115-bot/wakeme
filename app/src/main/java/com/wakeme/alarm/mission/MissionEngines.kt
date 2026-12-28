package com.wakeme.alarm.mission

import com.wakeme.alarm.model.MissionDifficulty
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

data class MathProblem(val expression: String, val answer: Int)

object MathProblemGenerator {
    fun generate(difficulty: MissionDifficulty, rng: Random = Random.Default): MathProblem {
        return when (difficulty) {
            MissionDifficulty.EASY -> {
                val a = rng.nextInt(3, 18)
                val b = rng.nextInt(2, 16)
                if (rng.nextBoolean()) {
                    MathProblem("$a + $b", a + b)
                } else {
                    val hi = maxOf(a, b)
                    val lo = minOf(a, b)
                    MathProblem("$hi - $lo", hi - lo)
                }
            }
            MissionDifficulty.NORMAL -> {
                when (rng.nextInt(3)) {
                    0 -> {
                        val a = rng.nextInt(14, 65)
                        val b = rng.nextInt(12, 48)
                        MathProblem("$a + $b", a + b)
                    }
                    1 -> {
                        val a = rng.nextInt(4, 13)
                        val b = rng.nextInt(3, 12)
                        MathProblem("$a × $b", a * b)
                    }
                    else -> {
                        val a = rng.nextInt(35, 99)
                        val b = rng.nextInt(11, 34)
                        MathProblem("$a - $b", a - b)
                    }
                }
            }
            MissionDifficulty.HARD -> {
                when (rng.nextInt(3)) {
                    0 -> {
                        val a = rng.nextInt(12, 26)
                        val b = rng.nextInt(6, 13)
                        val c = rng.nextInt(5, 35)
                        MathProblem("$a × $b + $c", a * b + c)
                    }
                    1 -> {
                        val a = rng.nextInt(110, 420)
                        val b = rng.nextInt(65, 210)
                        MathProblem("$a + $b", a + b)
                    }
                    else -> {
                        val div = rng.nextInt(4, 13)
                        val ans = rng.nextInt(6, 22)
                        val num = div * ans
                        val c = rng.nextInt(3, 19)
                        MathProblem("$num ÷ $div + $c", ans + c)
                    }
                }
            }
            MissionDifficulty.EXPERT -> {
                val a = rng.nextInt(14, 34)
                val b = rng.nextInt(7, 16)
                val c = rng.nextInt(18, 75)
                if (rng.nextBoolean()) {
                    MathProblem("$a × $b + $c", a * b + c)
                } else {
                    val prod = a * b
                    val sub = rng.nextInt(12, minOf(prod - 5, 90))
                    MathProblem("$a × $b - $sub", prod - sub)
                }
            }
        }
    }
}

object MemorySequenceGenerator {
    /**
     * Generates a non-repeating-adjacent tile sequence so every step is unmistakably visible.
     */
    fun generate(gridSize: Int, length: Int, rng: Random = Random.Default): List<Int> {
        val totalCells = (gridSize * gridSize).coerceAtLeast(4)
        val targetLen = length.coerceIn(2, totalCells)
        val seq = ArrayList<Int>(targetLen)
        while (seq.size < targetLen) {
            val next = rng.nextInt(totalCells)
            if (seq.isEmpty() || seq.last() != next) {
                seq.add(next)
            }
        }
        return seq
    }

    fun gridSizeFor(difficulty: MissionDifficulty): Int = when (difficulty) {
        MissionDifficulty.EASY, MissionDifficulty.NORMAL -> 3
        MissionDifficulty.HARD, MissionDifficulty.EXPERT -> 4
    }

    fun sequenceLengthFor(difficulty: MissionDifficulty): Int = when (difficulty) {
        MissionDifficulty.EASY -> 3
        MissionDifficulty.NORMAL -> 4
        MissionDifficulty.HARD -> 5
        MissionDifficulty.EXPERT -> 6
    }
}

object TypingPhraseBank {
    private val defaultPhrases = listOf(
        "Today I choose focus over snooze.",
        "Small steps every morning build great days.",
        "Rise early and own your hours.",
        "My goals are stronger than my pillow.",
        "One calm breath, feet on the floor.",
        "Discipline beats motivation before sunrise.",
        "Clear mind, bright start, steady pace.",
        "Show up for yourself first thing today."
    )

    fun pick(customPhrase: String, rng: Random = Random.Default): String {
        val trimmed = customPhrase.trim()
        if (trimmed.length >= 6) return trimmed
        return defaultPhrases[rng.nextInt(defaultPhrases.size)]
    }

    fun matches(target: String, input: String): Boolean {
        val normTarget = target.trim().replace(Regex("\\s+"), " ")
        val normInput = input.trim().replace(Regex("\\s+"), " ")
        return normTarget.equals(normInput, ignoreCase = true)
    }
}

data class StroopItem(
    val wordLabel: String,
    val inkColorIndex: Int,
    val optionLabels: List<String>
)

object StroopChallengeGenerator {
    val paletteLabels = listOf("Red", "Blue", "Green", "Amber")

    fun generate(rng: Random = Random.Default): StroopItem {
        val inkIdx = rng.nextInt(paletteLabels.size)
        var wordIdx = rng.nextInt(paletteLabels.size)
        if (wordIdx == inkIdx) wordIdx = (wordIdx + 1) % paletteLabels.size
        return StroopItem(
            wordLabel = paletteLabels[wordIdx].uppercase(),
            inkColorIndex = inkIdx,
            optionLabels = paletteLabels
        )
    }
}

/**
 * Offline grayscale perceptual matcher for the Photo Match mission.
 * Uses mean-centered normalized correlation (tolerates brightness changes) + luminance fallback.
 */
object PhotoSimilarity {
    const val PASS_THRESHOLD = 0.42f

    fun computeScore(reference: FloatArray, current: FloatArray): Float {
        if (reference.isEmpty() || reference.size != current.size) return 0f
        val n = reference.size
        var meanR = 0f
        var meanC = 0f
        for (i in 0 until n) {
            meanR += reference[i]
            meanC += current[i]
        }
        meanR /= n
        meanC /= n

        var num = 0f
        var denR = 0f
        var denC = 0f
        var mad = 0f
        for (i in 0 until n) {
            val dr = reference[i] - meanR
            val dc = current[i] - meanC
            num += dr * dc
            denR += dr * dr
            denC += dc * dc
            mad += abs(reference[i] - current[i])
        }
        mad /= n
        val denom = sqrt(denR * denC)
        val ncc = if (denom > 1e-4f) (num / denom).coerceIn(-1f, 1f) else 0f
        val lumaSim = (1f - mad / 255f).coerceIn(0f, 1f)
        // Blend structural correlation (70%) + absolute brightness likeness (30%)
        return (ncc.coerceAtLeast(0f) * 0.7f + lumaSim * 0.3f).coerceIn(0f, 1f)
    }
}
