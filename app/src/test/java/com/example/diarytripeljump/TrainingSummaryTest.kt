package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.*
import org.junit.Test

class TrainingSummaryTest {
    @Test fun excludesSkippedAndFutureAndKeepsUnmeasuredExercises() {
        fun row(id: Long, date: Long, skipped: Boolean = false, duration: Int? = null) = TrainingWithExercises(
            TrainingSession(id = id, date = date, isSkipped = skipped, durationMinutes = duration, completed = true),
            listOf(ExerciseResult(exerciseId = 1, exerciseName = "Разминка", trainingSessionId = id,
                date = date, result = 0.0, resultUnit = ResultUnit.NONE, sets = 3)))
        val result = trainingSummary(listOf(row(1, 100, duration = 60), row(2, 200),
            row(3, 300, skipped = true), row(4, 900), row(5, 310).let { it.copy(training = it.training.copy(completed = false)) },
            row(6, 320).let { it.copy(training = it.training.copy(completed = null)) }), 100, 500)
        assertEquals(2, result.sessions)
        assertEquals(1, result.skipped)
        assertEquals(1, result.planned)
        assertEquals(1, result.unmarked)
        assertEquals(2, result.exercises)
        assertEquals(1.0, result.averageExercises, 0.001)
        assertEquals(60L, result.minutes)
        assertEquals(1, result.durationCount)
        assertEquals(6L, result.sets)
        assertEquals(2, result.frequencies.single().sessions)
    }

    @Test fun emptyPeriodHasNoInventedAverages() {
        val result = trainingSummary(emptyList(), 0, 100)
        assertEquals(0, result.sessions)
        assertEquals(0.0, result.averageExercises, 0.001)
        assertEquals(0, result.durationCount)
        assertTrue(result.frequencies.isEmpty())
    }
}
