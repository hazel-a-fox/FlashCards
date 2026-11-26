package com.example.flashcards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class Fsrs6Test {
    @Test fun defaultWeightsHaveFsrs6LengthAndAreDefensiveCopies() {
        val first = Fsrs6.defaultWeights
        assertEquals(21, first.size)
        first[0] = 999.0
        assertEquals(0.212, Fsrs6.defaultWeights[0], 0.0)
    }

    @Test fun initialGoodStateMatchesFsrs6DefaultParameters() {
        val state = Fsrs6.initial(3)
        assertEquals(2.3065, state.stability, 1e-12)
        assertEquals(2.118103970459015, state.difficulty, 1e-12)
    }

    @Test fun forgettingCurveIsNinetyPercentAtStability() {
        assertEquals(0.9, Fsrs6.retrievability(3.0, 3.0), 1e-12)
    }

    @Test fun successfulReviewUsesElapsedRetrievabilityAndFsrs6StabilityFormula() {
        val previous = Fsrs6.Memory(2.3065, 2.118103970459015)
        val result = Fsrs6.review(previous, 3.0, 3)
        assertEquals(0.8809479557659419, result.retrievability, 1e-12)
        assertEquals(2.1112142357853942, result.memory.difficulty, 1e-12)
        assertEquals(13.826903694354572, result.memory.stability, 1e-10)
        assertEquals(14.0, result.intervalDays, 0.0)
    }

    @Test fun sameDaySuccessfulReviewNeverReducesStability() {
        val previous = Fsrs6.Memory(2.3065, 2.118103970459015)
        val result = Fsrs6.review(previous, 0.0, 3)
        assertEquals(previous.stability, result.memory.stability, 1e-12)
        assertTrue(result.memory.stability >= previous.stability)
    }

    @Test fun sameDayAgainUsesShortTermFormulaRatherThanInterDayLapseFormula() {
        val previous = Fsrs6.Memory(2.3065, 2.118103970459015)
        val result = Fsrs6.review(previous, 0.0, 1)
        assertEquals(0.7750839828558982, result.memory.stability, 1e-12)
    }

    @Test fun interDayLapseUsesPreviousDifficultyAndCannotIncreaseStability() {
        val previous = Fsrs6.Memory(2.3065, 2.118103970459015)
        val result = Fsrs6.review(previous, 3.0, 1)
        assertEquals(0.6368506992409603, result.memory.stability, 1e-12)
        assertTrue(result.memory.stability <= previous.stability)
    }

    @Test fun interDayLapseAppliesFsrs6ShortTermStabilityCap() {
        val previous = Fsrs6.Memory(0.2, 1.0)
        val result = Fsrs6.review(previous, 365.0, 1)
        assertEquals(0.19034559986687016, result.memory.stability, 1e-12)
    }

    @Test fun intervalsAreRoundedToWholeDaysAndClamped() {
        assertEquals(2.0, Fsrs6.interval(2.3065, 0.9), 0.0)
        assertEquals(1.0, Fsrs6.interval(0.1, 0.9), 0.0)
        assertEquals(36_500.0, Fsrs6.interval(36_500.0, 0.7), 0.0)
    }

    @Test fun fsrs6RejectsFractionalElapsedDays() {
        assertThrows(IllegalArgumentException::class.java) {
            Fsrs6.review(Fsrs6.Memory(2.0, 5.0), 0.25, 3)
        }
    }

    @Test fun invalidRatingsAndRetentionAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { Fsrs6.initial(0) }
        assertThrows(IllegalArgumentException::class.java) { Fsrs6.review(null, 0.0, 3, 0.5) }
    }
}
