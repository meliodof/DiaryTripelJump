package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WellbeingAndStabilityTest {
    private fun stats(vararg values: Double) = RunUpTarget.build(
        values.map { RunUpShot(1L, it, false) }, RunUpScope.All, 2L
    )!!.stability()

    @Test fun oneMarkHasNoSpread() {
        assertNull(stats(0.0).spread)
    }

    @Test fun consistentFoulsAreStableButInaccurate() {
        val result = stats(0.5, 0.5, 0.5)
        assertEquals(0.0, result.spread!!, 0.0001)
        assertEquals(0.5, result.meanDistance, 0.0001)
        assertEquals(100.0, result.foulPercent, 0.0001)
    }

    @Test fun oppositeErrorsDoNotCancel() {
        val result = stats(-1.0, 1.0)
        assertEquals(1.0, result.spread!!, 0.0001)
        assertEquals(1.0, result.meanDistance, 0.0001)
        assertEquals(50.0, result.foulPercent, 0.0001)
    }

    @Test fun missingScoresAreNotZeros() {
        val series = wellbeingSeries(listOf(DailyWellbeing(3L, 4, null),
            DailyWellbeing(2L, null, 3), DailyWellbeing(1L, 2, null)))
        assertEquals(listOf(2.0, 4.0), series.first().samples.flatMap { it.values })
        assertEquals(listOf(3.0), series.last().samples.flatMap { it.values })
        assertEquals(0, wellbeingSeries(listOf(DailyWellbeing(1L, null, null, "Отдых"))).size)
    }

    @Test fun movingStartAwayReducesOverstepsWithoutChangingSavedMarks() {
        val marks = listOf(-0.5, 0.0, 0.5, 0.5).map { RunUpShot(1L, it, false) }
        assertEquals(MarkPreview(2, 0, 2), marks.previewMark(0.5))
        assertEquals(MarkPreview(1, 3, 0), marks.previewMark(-0.5))
        assertEquals(MarkPreview(1, 2, 1), marks.previewMark(0.0))
    }

    @Test fun qualificationAndFinalRemainSeparateEvenOnOneDay() {
        val meet = Competition(id = 7, name = "Кубок", date = 100L, hasQualification = true,
            qualificationRunUpJson = RunUp.encodeAll(listOf(RunUpAttempt(boardFeet = -0.5))),
            runUpJson = RunUp.encodeAll(listOf(RunUpAttempt(boardFeet = 0.5))))
        val view = RunUpTarget.build(runUpShots(emptyList(), listOf(meet)), RunUpScope.Session("c:7"), 101L)!!
        assertEquals(listOf("Квалификация", "Финал"), view.markSeries().map { it.first().seriesLabel })
        assertEquals(listOf(0, 1), view.markSeries().map { it.previewMark(0.0).fouls })
    }

    @Test fun repeatedExercisesAreDifferentSeries() {
        val shots = listOf(11L, 12L).map { id ->
            RunUpShot(1L, 0.0, false, "t:5", ref = AttemptRef(false, id, "0"), seriesLabel = TripleJump.FULL)
        }
        assertEquals(2, RunUpTarget.build(shots, RunUpScope.Last, 2L)!!.markSeries().size)
    }
}
