package com.example.flashcards.data

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Deterministic FSRS-6 memory model.
 *
 * FSRS-6 uses 21 parameters and whole-day elapsed intervals. Same-day reviews
 * are represented by elapsedDays == 0; sub-day learning steps are scheduling
 * policy and are handled separately by the app (currently 10 minutes after Again).
 */
object Fsrs6 {
    private val weights = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001,
        1.8722, 0.1666, 0.796, 1.4835, 0.0614, 0.2629, 1.6483,
        0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542
    )

    /** A defensive copy of the published 21 default FSRS-6 weights. */
    val defaultWeights: DoubleArray get() = weights.copyOf()

    const val DEFAULT_DESIRED_RETENTION = 0.90
    const val MAX_INTERVAL_DAYS = 36_500
    private const val MIN_STABILITY = 0.1

    data class Memory(val stability: Double, val difficulty: Double)
    data class Result(val memory: Memory, val intervalDays: Double, val retrievability: Double)

    /** Initial memory state after the first rating (1=Again, 2=Hard, 3=Good, 4=Easy). */
    fun initial(rating: Int): Memory {
        require(rating in 1..4) { "rating must be 1..4" }
        val stability = weights[rating - 1].coerceAtLeast(MIN_STABILITY)
        val difficulty = (weights[4] - exp(weights[5] * (rating - 1)) + 1.0).coerceIn(1.0, 10.0)
        return Memory(stability, difficulty)
    }

    /** Probability of recall after an integer number of elapsed calendar days. */
    fun retrievability(elapsedDays: Double, stability: Double): Double {
        require(elapsedDays.isFinite() && elapsedDays >= 0.0 && elapsedDays == elapsedDays.toInt().toDouble()) {
            "FSRS-6 elapsedDays must be a non-negative whole number"
        }
        require(stability.isFinite() && stability > 0.0) { "stability must be positive and finite" }
        if (elapsedDays == 0.0) return 1.0
        val decay = weights[20]
        val factor = 0.9.pow(-1.0 / decay) - 1.0
        return (1.0 + factor * elapsedDays / stability.coerceAtLeast(MIN_STABILITY)).pow(-decay)
    }

    /**
     * Applies one FSRS-6 review and calculates the next whole-day interval.
     * Ratings follow the FSRS convention: 1=Again, 2=Hard, 3=Good, 4=Easy.
     */
    fun review(
        previous: Memory?,
        elapsedDays: Double,
        rating: Int,
        desiredRetention: Double = DEFAULT_DESIRED_RETENTION
    ): Result {
        require(rating in 1..4) { "rating must be 1..4" }
        require(elapsedDays.isFinite() && elapsedDays >= 0.0 && elapsedDays == elapsedDays.toInt().toDouble()) {
            "FSRS-6 elapsedDays must be a non-negative whole number"
        }
        require(desiredRetention.isFinite() && desiredRetention in 0.70..0.97) {
            "desiredRetention must be between 0.70 and 0.97"
        }

        if (previous == null) {
            val first = initial(rating)
            return Result(first, interval(first.stability, desiredRetention), 1.0)
        }

        require(previous.stability.isFinite() && previous.stability > 0.0)
        require(previous.difficulty.isFinite() && previous.difficulty in 1.0..10.0)
        val s = previous.stability.coerceAtLeast(MIN_STABILITY)
        val d = previous.difficulty
        val r = retrievability(elapsedDays, s)

        // Difficulty is updated for the stored state, but FSRS-6 stability
        // formulas use the PREVIOUS review's difficulty (d), not newDifficulty.
        val easyInitialDifficulty = weights[4] - exp(weights[5] * 3.0) + 1.0
        val deltaDifficulty = -weights[6] * (rating - 3) * (10.0 - d) / 9.0
        val newDifficulty = (weights[7] * easyInitialDifficulty + (1.0 - weights[7]) * (d + deltaDifficulty))
            .coerceIn(1.0, 10.0)

        val nextStability = when {
            // FSRS-6 uses the short-term formula for EVERY same-day grade,
            // including Again. Inter-day lapse logic is only used when t >= 1.
            elapsedDays == 0.0 -> {
                val sameDay = s * exp(weights[17] * (rating - 3 + weights[18])) * s.pow(-weights[19])
                if (rating >= 2) sameDay.coerceAtLeast(s) else sameDay
            }
            rating == 1 -> {
                val forgotten = weights[11] * d.pow(-weights[12]) *
                    ((s + 1.0).pow(weights[13]) - 1.0) * exp(weights[14] * (1.0 - r))
                // Reference FSRS-6 also caps post-lapse stability by the
                // short-term bound S / exp(w17 * w18).
                val shortTermCap = s / exp(weights[17] * weights[18])
                forgotten.coerceAtMost(shortTermCap)
            }
            else -> {
                val hardPenalty = if (rating == 2) weights[15] else 1.0
                val easyBonus = if (rating == 4) weights[16] else 1.0
                val increase = 1.0 + exp(weights[8]) * (11.0 - d) * s.pow(-weights[9]) *
                    (exp((1.0 - r) * weights[10]) - 1.0) * hardPenalty * easyBonus
                (s * increase).coerceAtLeast(s)
            }
        }.coerceIn(MIN_STABILITY, MAX_INTERVAL_DAYS.toDouble())

        val memory = Memory(nextStability.coerceIn(MIN_STABILITY, MAX_INTERVAL_DAYS.toDouble()), newDifficulty)
        return Result(memory, interval(memory.stability, desiredRetention), r)
    }

    /** Converts stability to the nearest whole-day interval, clamped to app limits. */
    fun interval(stability: Double, desiredRetention: Double = DEFAULT_DESIRED_RETENTION): Double {
        require(stability.isFinite() && stability > 0.0) { "stability must be positive and finite" }
        require(desiredRetention.isFinite() && desiredRetention in 0.70..0.97)
        val decay = weights[20]
        val factor = 0.9.pow(-1.0 / decay) - 1.0
        val raw = stability / factor * (desiredRetention.pow(-1.0 / decay) - 1.0)
        return raw.roundToInt().coerceIn(1, MAX_INTERVAL_DAYS).toDouble()
    }
}
