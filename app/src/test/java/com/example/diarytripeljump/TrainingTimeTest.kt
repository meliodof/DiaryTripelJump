package com.example.diarytripeljump

import com.example.diarytripeljump.data.TrainingPhase
import com.example.diarytripeljump.data.TrainingSession
import com.example.diarytripeljump.data.phaseAt
import com.example.diarytripeljump.data.minutesAtFinish
import com.example.diarytripeljump.data.nextPhaseChange
import com.example.diarytripeljump.data.formatTrainingDuration
import com.example.diarytripeljump.data.trainingTimeRange
import com.example.diarytripeljump.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class TrainingTimeTest {

    private fun at(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 12, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun duration_inWords() {
        assertEquals("45 мин", formatTrainingDuration(45))
        assertEquals("2 ч", formatTrainingDuration(120))
        assertEquals("1 ч 30 мин", formatTrainingDuration(90))
    }

    @Test
    fun range_withEnd() {
        assertEquals("10:00–11:30 (1 ч 30 мин)", trainingTimeRange(at(10, 0), 90))
    }

    @Test
    fun range_withoutEnd_showsStartOnly() {
        assertEquals("18:15", trainingTimeRange(at(18, 15), null))
        // пропуски хранили длительность 0 — это тоже «не указано»
        assertEquals("18:15", trainingTimeRange(at(18, 15), 0))
    }

    @Test fun plannedRunningAndAutomaticEnd() {
        val session = TrainingSession(date = at(10, 0), durationMinutes = 90, completed = false)
        assertEquals(TrainingPhase.PLANNED, session.phaseAt(at(9, 59)))
        assertEquals(TrainingPhase.ACTIVE, session.phaseAt(at(10, 0)))
        assertEquals(at(11, 30), session.nextPhaseChange(at(11, 29)))
        assertEquals(TrainingPhase.DONE, session.phaseAt(at(11, 30)))
        assertEquals(TrainingPhase.MISSED, session.copy(isSkipped = true).phaseAt(at(12, 0)))
    }

    @Test fun timestampsFollowDisplayedClockMinutes() {
        val session = TrainingSession(date = at(10, 0) + 47_000)
        assertEquals(1, session.minutesAtFinish(at(10, 1)))
        assertEquals(TrainingPhase.DONE, session.copy(durationMinutes = 15).phaseAt(at(10, 15)))
    }

    @Test fun noEndUsesButtonOrNextLocalDay() {
        val session = TrainingSession(date = at(20, 0))
        assertEquals(null, session.minutesAtFinish(at(19, 59)))
        assertEquals(38, session.minutesAtFinish(at(20, 38)))
        val midnight = session.nextPhaseChange(at(23, 59))
        assertEquals(TrainingPhase.ACTIVE, session.phaseAt(midnight - 1))
        assertEquals(TrainingPhase.MISSED, session.phaseAt(midnight))
        assertEquals(TrainingPhase.DONE, session.copy(completed = true).phaseAt(midnight))
    }

    @Test fun midnightPreservesEvidenceAndHonorsExplicitSkip() {
        val date = at(12, 0)
        val now = date + 86_400_000L
        val result = ExerciseResult(exerciseId = 1, trainingSessionId = 2, date = date,
            result = 0.0, resultUnit = ResultUnit.M, setResultsJson = "0,14.1")
        val row = TrainingWithExercises(TrainingSession(id = 2, date = date), listOf(result))
        assertEquals(true, row.forDiary(now).training.completed)
        assertEquals(true, row.copy(exerciseResults = emptyList()).forDiary(now).training.isSkipped)
        assertEquals(true, row.copy(training = row.training.copy(isSkipped = true)).forDiary(now).training.isSkipped)
        assertEquals(true, row.blocksMove(now + 86_400_000L, now))
        assertEquals(false, row.blocksMove(date, now))
    }

    @Test fun onlyFinishedSessionsAndStandaloneResultsContributeToRecords() {
        val date = at(10, 0)
        val row = ExerciseResult(exerciseId = 1, trainingSessionId = 1, date = date,
            result = 14.1, resultUnit = ResultUnit.M)
        val done = TrainingWithExercises(TrainingSession(id = 1, date = date, completed = true), listOf(row))
        val active = done.copy(training = done.training.copy(completed = null))
        val plan = done.copy(training = done.training.copy(completed = false))
        val missed = done.copy(training = done.training.copy(isSkipped = true))
        val separate = row.copy(trainingSessionId = null, date = date - 1)
        assertEquals(listOf(row, separate),
            eligibleResults(listOf(done, active, plan, missed), listOf(separate)))
    }
}
