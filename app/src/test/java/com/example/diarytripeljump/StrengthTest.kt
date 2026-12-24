package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StrengthTest {
    private val lift = ExerciseResult(
        exerciseId = 1, trainingSessionId = 10, exerciseName = "Рывок",
        date = 100L, result = 60.0, resultUnit = ResultUnit.KG, sets = 2, reps = 2,
        setResultsJson = "50,50,60,60", strengthMode = StrengthMode.VOLUME
    )

    @Test fun volumeCountsActualRepetitionsOnce() {
        assertEquals(220.0, lift.volumeKg()!!, 1e-9)
        assertEquals(210.0, lift.copy(repsPerSetJson = "3,1", setResultsJson = "50,50,50,60").volumeKg()!!, 1e-9)
        assertNull(lift.copy(setResultsJson = "50,0,60,60").volumeKg())
        assertNull(lift.copy(setResultsJson = "50,60").volumeKg())
        assertNull(lift.copy(isTimed = true).volumeKg())
        assertNull(lift.copy(resultUnit = ResultUnit.M).volumeKg())
    }

    @Test fun volumeMaximumAndUnmarkedAreIndependent() {
        val series = ChartData.buildSeries(listOf(
            lift, lift.copy(trainingSessionId = 11, date = 500L),
            lift.copy(strengthMode = StrengthMode.MAXIMUM, setResultsJson = "50,70,60,65"),
            lift.copy(strengthMode = null, setResultsJson = "90")
        ), emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals(3, series.size)
        val volume = series.single { it.id.isVolumeSeries() }
        val maximum = series.single { it.id.startsWith(StrengthMode.MAXIMUM.prefix) }
        assertEquals(440.0, PrepAnalysis.bestInPeriod(volume, 0, 600)!!, 1e-9)
        assertEquals(220.0, PrepAnalysis.bestInPeriod(volume, 0, 500)!!, 1e-9)
        assertEquals(70.0, PrepAnalysis.bestInPeriod(maximum, 0, 600)!!, 1e-9)
        assertNull(PrepAnalysis.bestInPeriod(volume, 600, 700))
        assertEquals(volume.id.baseExerciseId(), maximum.id.baseExerciseId())
    }

    @Test fun competitionSelectionIncludesBothRoundsAndExcludesOtherEvents() {
        val shots = listOf(RunUpShot(10, 0.0, true, "c:1"), RunUpShot(20, 0.5, true, "c:1"),
            RunUpShot(20, -0.5, true, "c:2"), RunUpShot(20, 0.0, false, "t:1"))
        val view = RunUpTarget.build(shots, RunUpScope.Session("c:1"), 30)!!
        assertEquals(2, view.shots.size)
        assertEquals(1, view.hits)
        assertEquals(1, view.fouls)
        assertEquals(0, view.shorts)
    }
}
