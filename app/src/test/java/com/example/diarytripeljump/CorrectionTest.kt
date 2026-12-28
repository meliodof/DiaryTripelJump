package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class CorrectionTest {
    private fun day(index: Int) = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.JANUARY, 1)
        add(Calendar.DAY_OF_MONTH, index)
    }.timeInMillis

    private fun session(index: Int, time: Double, completed: Boolean = true): TrainingWithExercises {
        val row = TrainingSession(id = index.toLong(), date = day(index), completed = completed)
        return TrainingWithExercises(row, listOf(ExerciseResult(exerciseId = 1, trainingSessionId = row.id,
            exerciseName = "Бег 30 м", result = time, resultUnit = ResultUnit.SECONDS, date = row.date)))
    }

    private fun report(rows: List<TrainingWithExercises>, plan: CorrectionPlan? = null) =
        correctionReport(rows, emptyList(), emptyList(), day(29), plan)

    @Test fun sprintUsesBestPerDayAndMedianAcrossDays() {
        val data = report(listOf(session(-1, 3.0), session(0, 3.6), session(14, 3.8),
            session(15, 4.6), session(15, 3.9), session(23, 4.1), session(24, 3.0, false), session(30, 3.0)))
        val signal = data.signals.single()
        assertEquals(3.7, signal.previous!!, 0.0001)
        assertEquals(4.0, signal.plan.baseline, 0.0001)
        assertTrue(signal.attention)
        assertTrue(signal.plan.lower)
        assertEquals(2, signal.recentDays)
    }

    @Test fun chartAndAdviceUseTheSameDaysAndExcludeSkippedResults() {
        val rows = listOf(session(1, 3.52), session(6, 3.60), session(6, 3.58),
            session(16, 3.91), session(21, 3.75), session(23, 3.30, false))
        val data = report(rows)
        val signal = data.signals.single()
        val tip = data.advice.single()
        assertEquals(signal.plan, tip.control)
        assertEquals(listOf(day(1), day(6), day(16), day(21)), signal.series.samples.map { it.date })
        assertEquals(listOf(3.60, 3.58), signal.series.samples[1].values)
        assertTrue(tip.effect.contains("3,55"))
        assertTrue(tip.effect.contains("3,83"))
        assertTrue(tip.hypothesis.isNotBlank() && tip.action.isNotBlank())
    }

    @Test fun followUpSkipsBaselineDayAndStopsAfterThreeDistinctDays() {
        val rows = listOf(session(2, 3.9), session(3, 3.8), session(3, 4.1),
            session(9, 3.7), session(20, 3.6), session(21, 3.5))
        val plan = report(listOf(session(18, 3.9), session(23, 3.9))).signals.single().plan.copy(day = day(2))
        val result = report(rows, plan)
        assertEquals(listOf(3.8, 3.7, 3.6), result.followUp.map { it.second })
        assertEquals(3.7, result.followUp.map { it.second }.correctionMedian(), 0.0001)
        assertTrue(report(rows, plan.copy(id = "other")).followUp.isEmpty())
    }

    @Test fun missingRatingsAreNotZeroAndOneDayIsInsufficient() {
        val ratings = listOf(DailyWellbeing(day(18), 2, null), DailyWellbeing(day(23), 3, 5))
        val signal = correctionReport(emptyList(), ratings, emptyList(), day(29), null).signals.single()
        assertNull(signal.previous)
        assertTrue(signal.attention)
        assertEquals(2.5, signal.plan.baseline, 0.0)
        assertEquals("wellbeing:physical", signal.plan.id)
    }

    @Test fun fullRunUpExcludesFoulsAndCompetitionDay() {
        val marks = RunUp.encodeAll(listOf(RunUpAttempt(0.0), RunUpAttempt(0.5), RunUpAttempt(-0.2)))
        fun jumps(index: Int) = session(index, 0.0).let { row ->
            row.copy(exerciseResults = listOf(row.exerciseResults.single().copy(exerciseName = TripleJump.FULL,
                resultUnit = ResultUnit.M, setResultsJson = "14.1,15.5,13.9", runUpJson = marks)))
        }
        val comp = Competition(id = 1, name = "Старт", date = day(23), status = CompetitionStatus.COMPLETED)
        val data = report(listOf(jumps(21), jumps(22), jumps(23)))
        assertEquals(listOf(14.1, 14.1, 14.1), data.currentTop)
        assertTrue(data.signals.single { it.plan.id.startsWith("foul:") }.attention)
        val review = jumpReview(listOf(jumps(21), jumps(22), jumps(23)), StartWithResult(comp, 14.0))
        assertEquals(listOf(14.1, 14.1, 13.9), review.top)
        assertNull(jumpReview(listOf(jumps(21), jumps(23)), StartWithResult(comp, 14.0)).potential)
    }

    @Test fun volumeIsNotARecordOrAPerformanceDecline() {
        val rows = listOf(3, 5, 19, 21).map { index ->
            val row = session(index, 0.0)
            val lift = row.exerciseResults.single().copy(exerciseName = "Присед", resultUnit = ResultUnit.KG,
                sets = 1, reps = 2, setResultsJson = if (index < 15) "70,70" else "50,50",
                strengthMode = StrengthMode.VOLUME)
            row.copy(exerciseResults = listOf(lift, lift.copy(strengthMode = StrengthMode.MAXIMUM, setResultsJson = "80,90")))
        }
        val data = report(rows)
        assertEquals(280.0, data.volumes.single().second!!, 0.0)
        assertEquals(200.0, data.volumes.single().third!!, 0.0)
        assertEquals(90.0, data.signals.single().plan.baseline, 0.0)
        assertFalse(data.signals.single().attention)
    }

    @Test fun preparationNeedsThreeStartsAndExcludesCompetitionDays() {
        val starts = listOf(8, 18, 28).mapIndexed { index, d ->
            Competition(id = d.toLong(), name = "Старт " + d, date = day(d),
                attemptsJson = listOf("13.80", "14.20", "14.00")[index], status = CompetitionStatus.COMPLETED)
        }
        val rows = listOf(1, 11, 12, 13, 18, 21, 22, 28).map { session(it, 3.8) }
        assertNull(correctionReport(rows, emptyList(), starts.take(2), day(29), null).preparation)
        val ref = correctionReport(rows, emptyList(), starts, day(29), null).preparation!!
        assertEquals(18L, ref.best.competition.id)
        assertEquals(3, ref.sessionsBeforeBest)
        assertEquals(2.0, ref.typical, 0.0)
        assertEquals(1, ref.current)
    }

    private fun board(index: Int, vararg marks: Double, movedAt: Int = -1): TrainingWithExercises {
        val row = session(index, 0.0)
        return row.copy(exerciseResults = listOf(row.exerciseResults.single().copy(
            exerciseName = RunUp.NAME, resultUnit = ResultUnit.CM,
            runUpJson = RunUp.encodeAll(marks.mapIndexed { i, value ->
                RunUpAttempt(value, moveFeet = if (i == movedAt) 0.5 else null)
            }))))
    }

    @Test fun stableFoulsAllowTrialButMixedSeriesAndRecentMovesDoNot() {
        val stable = board(27, 0.4, 0.45, 0.5, 0.4, 0.35)
        val advice = report(listOf(stable)).advice.single()
        assertTrue(advice.action.contains("отнести"))
        assertTrue(advice.target.id.startsWith("series:foul:"))
        assertEquals(100.0, advice.target.baseline, 1e-8)
        val mixed = board(28, -0.7, 0.9, 0.5, 0.4)
        assertTrue(report(listOf(mixed)).advice.single().target.id.startsWith("series:spread:"))
        val moved = board(28, 0.4, 0.4, 0.4, 0.5, 0.3, movedAt = 2)
        assertTrue(report(listOf(moved)).advice.isEmpty())
        assertTrue(report(listOf(board(28, 0.5, 0.5, 0.5))).advice.isEmpty())
    }

    @Test fun boardLinkShowsOnlyTheSameExerciseAfterItsLastMove() {
        val source = board(23, -0.7, 0.3, 0.4, 0.5, 0.5, 0.4, movedAt = 1)
        val row = source.exerciseResults.single().copy(id = 41L)
        val other = row.copy(id = 42L, exerciseName = TripleJump.FULL,
            runUpJson = RunUp.encodeAll(List(4) { RunUpAttempt(0.0) }))
        val sessions = listOf(source.copy(exerciseResults = listOf(row, other)))
        val tip = report(sessions).advice.single()
        val id = requireNotNull(tip.control.story?.seriesRowId)
        assertEquals(41L, id)
        val all = runUpShots(sessions, emptyList())
        assertEquals(10, all.size)
        val view = requireNotNull(RunUpTarget.build(all, RunUpScope.Series(id), day(29)))
        assertEquals(listOf(0.4, 0.5, 0.5, 0.4), view.shots.map { it.feet })
        assertEquals(tip.target.baseline, view.stability().foulPercent, 1e-8)
        assertEquals("2", view.shots.first().ref?.key)
        assertNull(RunUpTarget.build(all, RunUpScope.Series(404L), day(29)))
    }

    @Test fun movingCloserCannotIntroduceFouls() {
        val short = board(23, -0.6, -0.5, -0.6, -0.5)
        val risk = board(24, -0.6, -0.5, -0.6, -0.2)
        assertTrue(report(listOf(short)).advice.single().action.contains("поднести"))
        assertFalse(report(listOf(risk)).advice.single().action.contains("поднести"))
        val plan = report(listOf(short)).advice.single().control.copy(day = day(23))
        val after = report(listOf(short, risk, board(25, 0.0, 0.0, 0.0)), plan)
        assertEquals(listOf(day(24)), after.followUp.map { it.first })
        assertEquals(0.475, after.followUp.single().second, 1e-8)
    }

    @Test fun improvementInStrengthAndDeclineInSprintProduceOneLinkedRecommendation() {
        val rows = listOf(1, 8, 18, 25).map { d ->
            val recent = d >= 15
            val row = session(d, if (recent) 3.71 else 3.56)
            val lift = row.exerciseResults.single().copy(exerciseName = "Взятие на грудь",
                resultUnit = ResultUnit.KG, strengthMode = StrengthMode.MAXIMUM, result = if (recent) 115.0 else 105.0)
            val jump = lift.copy(exerciseName = "Прыжок с места", resultUnit = ResultUnit.M,
                strengthMode = null, result = if (recent) 2.92 else 3.0)
            row.copy(exerciseResults = row.exerciseResults + lift + jump)
        }
        val data = report(rows)
        val advice = data.advice.single()
        val lift = data.signals.single { it.plan.unit == "кг" }
        assertFalse(lift.attention)
        assertNull(lift.plan.story)
        assertEquals("Бег 30 м", advice.target.title)
        assertTrue(advice.target.lower)
        assertEquals(3, advice.facts.size)
        assertTrue(advice.facts.any { it.first == "Прыжок с места" })
        assertTrue(advice.effect.contains("медленнее на 0,15 сек"))
        assertTrue(advice.effect.contains("короче на 0,08 м"))
        assertEquals(advice.action, advice.control.action)
        val story = requireNotNull(advice.control.story)
        assertEquals(advice.hypothesis, story.hypothesis)
        assertEquals(advice.effect, story.effect)
        assertEquals(advice.check, story.check)
    }

    @Test fun recoveryUsesActualDurationAndDoesNotInventHoursForMissingSessions() {
        val rows = listOf(1, 8, 18, 25).map { d ->
            val row = session(d, if (d < 15) 3.56 else 3.75)
            row.copy(training = row.training.copy(durationMinutes = if (d < 15) 75 else 96))
        }
        val scores = rows.map { DailyWellbeing(it.training.date, if (it.training.date < day(15)) 5 else 2, null) }
        fun recovery(input: List<TrainingWithExercises>) =
            correctionReport(input, scores, emptyList(), day(29), null).advice.first()
        val tip = recovery(rows)
        val withoutRatings = report(rows)
        assertEquals(150 to 192, withoutRatings.load.minutes)
        assertNull(report(rows.drop(2)).load.minutes)
        assertEquals("wellbeing:physical", tip.target.id)
        assertEquals(1, correctionReport(rows, scores, emptyList(), day(29), null).advice.size)
        assertFalse(withoutRatings.advice.any { it.target.id.startsWith("wellbeing:") })
        assertTrue(tip.hypothesis.contains("28"))
        assertTrue(tip.effect.contains("Физическое состояние"))
        assertTrue(tip.effect.contains("Бег 30 м"))
        assertTrue(tip.facts.any { it.first == "Время тренировок" && it.second.contains("28") })
        val nearlySame = rows.map { row ->
            if (row.training.date < day(15)) row else row.copy(training = row.training.copy(durationMinutes = 76))
        }
        assertFalse(recovery(nearlySame).facts.any { it.first == "Время тренировок" })
        assertFalse(recovery(rows.dropLast(1) + session(25, 3.75)).facts.any { it.first == "Время тренировок" })
    }

    @Test fun competitionAdviceUsesStageWithBestJumpAndNextComparableStart() {
        val rows = listOf(3, 4, 18, 21).map { d ->
            val row = session(d, 0.0)
            row.copy(exerciseResults = listOf(row.exerciseResults.single().copy(exerciseName = TripleJump.FULL,
                resultUnit = ResultUnit.M, setResultsJson = "14.52,14.52")))
        }
        val comp = Competition(id = 1, name = "Кубок", date = day(10), status = CompetitionStatus.COMPLETED,
            hasQualification = true, qualificationDate = day(10), finalDate = day(11),
            qualificationAttemptsJson = "13.98", attemptsJson = "13.70",
            qualificationRunUpJson = RunUp.encodeAll(listOf(0.0, 0.5, 0.5).map { RunUpAttempt(it) }),
            runUpJson = RunUp.encodeAll(List(3) { RunUpAttempt(0.0) }))
        val advice = correctionReport(rows, emptyList(), listOf(comp), day(29), null).advice.single()
        assertEquals(START_REALIZATION, advice.target.id)
        assertTrue(advice.context.contains("Квалификация"))
        assertTrue(advice.hypothesis.contains("Заступы"))
        assertTrue(advice.effect.contains("13,98 м"))
        assertTrue(advice.effect.contains("0,54 м"))
        assertEquals(comp.id, advice.control.story?.competitionId)
        assertEquals(13.98 * 100 / 14.52, advice.target.baseline, 1e-8)
        val emotions = listOf(4, 6, 8, 10).map { DailyWellbeing(day(it), null, if (it == 10) 2 else 4) }
        val linked = correctionReport(rows, emotions, listOf(comp), day(29), null).advice.single()
        assertTrue(linked.hypothesis.contains("Заступы"))
        assertTrue(linked.hypothesis.contains("Настроение"))
        assertEquals(advice.effect, linked.effect)
        assertEquals(advice.action, linked.action)
        val strongerFinal = comp.copy(qualifiedForFinal = true, attemptsJson = "14.10")
        val sameStart = correctionReport(rows, emptyList(), listOf(strongerFinal), day(29),
            advice.control.copy(day = day(10)))
        assertTrue(sameStart.followUp.isEmpty())
        val next = Competition(id = 2, name = "Первенство", date = day(25), attemptsJson = "14.50",
            status = CompetitionStatus.COMPLETED)
        val control = correctionReport(rows, emptyList(), listOf(comp, next), day(29), advice.control.copy(day = day(12)))
        assertEquals(14.5 * 100 / 14.52, control.followUp.single().second, 1e-8)
        assertTrue(correctionReport(rows.take(1), emptyList(), listOf(comp), day(29), null).advice.isEmpty())
    }

    @Test fun adviceSeparatesObservationExplanationAndActionFromDiaryFigures() {
        val data = report(listOf(session(2, 3.5), session(7, 3.6), session(18, 3.8), session(26, 3.9)))
        val tip = data.advice.single()
        val steps = tip.steps
        assertEquals(tip.effect, steps.problem)
        assertEquals(tip.hypothesis, steps.cause)
        assertEquals(tip.action, steps.action)
        assertTrue(tip.facts.any { it.second.contains("3,85") })
    }

    @Test fun stableAndSparseDataDoNotGenerateProblems() {
        val stable = report(listOf(session(1, 3.6), session(8, 3.6), session(19, 3.6), session(28, 3.6)))
        assertTrue(stable.advice.isEmpty())
        assertEquals("Стабильно", stable.signals.single().status)
        val sparse = report(listOf(session(19, 3.6), session(28, 3.7)))
        assertTrue(sparse.advice.isEmpty())
        assertNull(sparse.signals.single().previous)
        assertTrue(report(listOf(board(25, 0.0, 0.0, 0.0, 0.0))).advice.isEmpty())
    }

    @Test fun summarySeparatesShortAndFullApproaches() {
        val rows = listOf(18, 25).map { index ->
            val row = session(index, 0.0)
            row.copy(exerciseResults = listOf(TripleJump.SHORT, TripleJump.FULL).map { name ->
                row.exerciseResults.single().copy(exerciseName = name, resultUnit = ResultUnit.M,
                    setResultsJson = if (name == TripleJump.SHORT) "12.40,12.50" else "14.10,14.30")
            })
        }
        val data = report(rows)
        assertEquals(setOf(TripleJump.SHORT, TripleJump.FULL), data.signals.map { it.plan.title }.toSet())
        assertEquals(14.23, data.currentTop.average(), 0.005)
        assertTrue(report(rows.take(1)).currentTop.size < 3)
    }

    @Test fun recoveryNeedsOnlyRecordedRatings() {
        val data = correctionReport(emptyList(), listOf(DailyWellbeing(day(18), 2, null),
            DailyWellbeing(day(20), 2, null)), emptyList(), day(29), null)
        assertEquals("wellbeing:physical", data.advice.single().target.id)
        assertTrue(data.signals.none { it.plan.id == "wellbeing:mental" })
    }

    @Test fun officialResultDoesNotInferBoardFoulsFromInvalidAttempts() {
        // Первенство России U23 в помещении, 11.02.2024, финал юниоров, стр. 17, место 1.
        val start = Competition(id = 42, date = day(28), name = "Первенство России U23",
            status = CompetitionStatus.COMPLETED, attemptsJson = "15.91, X, 15.60, X, 16.25, 14.40")
        val data = correctionReport(emptyList(), emptyList(), listOf(start), day(29), null)
        val last = requireNotNull(data.lastStart)
        assertEquals(start.id, last.competition.id)
        assertEquals(16.25, last.result, 0.0001)
        assertTrue(last.competition.boardAtBestStage(day(29))?.second.orEmpty().isEmpty())
        assertTrue(data.advice.isEmpty())
    }
}
