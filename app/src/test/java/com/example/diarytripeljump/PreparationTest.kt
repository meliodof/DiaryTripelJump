package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.data.analytics.dailyPoints
import com.example.diarytripeljump.data.analytics.detailsFor
import com.example.diarytripeljump.data.analytics.jumpOverlayOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Аналитика подготовки к старту: период, начало и конец, нагрузка, сравнение двух подготовок. */
class PreparationTest {
    private val day = 86_400_000L
    private val t0 = startOfDay(1_780_000_000_000L)

    private fun comp(id: Long, daysFrom0: Int, attempts: String, name: String) =
        Competition(id = id, name = name, date = t0 + daysFrom0 * day, attemptsJson = attempts, status = CompetitionStatus.COMPLETED)

    private fun training(id: Long, daysFrom0: Int, reps: Int, minutes: Int = 90) = TrainingWithExercises(
        TrainingSession(id = id, date = t0 + daysFrom0 * day, durationMinutes = minutes),
        listOf(ExerciseResult(id = id, exerciseId = 1, exerciseName = "Присед", trainingSessionId = id, date = t0 + daysFrom0 * day,
            result = 100.0, resultUnit = ResultUnit.KG, sets = 1, reps = reps))
    )

    private fun squat(vararg points: Pair<Int, Double>) = AnalyticsSeries(
        "rec:squat", "Присед", "кг", SeriesGroup.EXERCISE, false,
        points.map { (d, v) -> SeriesSample(t0 + d * day, listOf(v)) }
    )

    @Test
    fun comparisonKeepsTrainingAndCompetitionJumpsSeparate() {
        val training = AnalyticsSeries("rec:full", TripleJump.FULL, "м", SeriesGroup.EXERCISE, false,
            listOf(SeriesSample(t0, listOf(14.30)), SeriesSample(t0 + 5 * day, listOf(13.72))))
        val start = AnalyticsSeries("start:tj", TripleJump.CATEGORY, "м", SeriesGroup.START, false,
            listOf(SeriesSample(t0, listOf(13.80, 14.11))))
        fun manual(name: String, value: Double) = start.copy(
            id = "rec:" + RecordsEngine.manualRecordKey(name, false, true, ResultUnit.M, false, null, null),
            samples = listOf(SeriesSample(t0 + 5 * day, listOf(value))))
        val series = PrepAnalysis.comparisonSeries(listOf(training, start,
            manual(TripleJump.CATEGORY, 14.20), manual("Двойной тройной", 16.80)))
        assertEquals(2, series.size)
        val competition = series.single { it.group == SeriesGroup.START }
        assertEquals("Соревнования", PrepAnalysis.jumpSource(competition))
        assertEquals("Тренировки", PrepAnalysis.jumpSource(training))
        assertNull(PrepAnalysis.jumpSource(training.copy(title = "Двойной тройной")))
        assertEquals(14.11, PrepAnalysis.bestInPeriod(competition, t0, t0 + day)!!, 1e-9)
        assertEquals(14.30, PrepAnalysis.bestInPeriod(training, t0, t0 + day)!!, 1e-9)
        assertNull(PrepAnalysis.bestInPeriod(competition, t0 + day, t0 + 5 * day))
        val stats = PrepAnalysis.period(t0, t0 + 6 * day, emptyList(), emptyList(), series)
        assertEquals(2, stats.metrics.size)
        assertEquals(14.20, stats.metrics.single { it.id == competition.id }.best, 1e-9)
    }

    @Test
    fun overlayOptionsExcludeCurrentSeriesAndKeepBothShortApproaches() {
        val full = AnalyticsSeries("rec:full", TripleJump.FULL, "м", SeriesGroup.EXERCISE, false,
            listOf(SeriesSample(t0, listOf(14.10))))
        val short = full.copy(id = "rec:short", title = TripleJump.SHORT)
        val spikes = short.copy(id = "rec:spikes", title = TripleJump.SHORT + RecordsEngine.spikesSuffix(true))
        val start = full.copy(id = PrepAnalysis.COMPETITION_JUMP, title = TripleJump.CATEGORY, group = SeriesGroup.START)
        val run = full.copy(id = "rec:run", title = "Бег 30 м", unit = "сек")
        val options = listOf(full, short, spikes, start, run, short)
        assertEquals(listOf(full, short, spikes, start), run.jumpOverlayOptions(options))
        assertEquals(listOf(full, spikes, start), short.jumpOverlayOptions(options))
        assertEquals(listOf(full, short, spikes), start.jumpOverlayOptions(options))
        assertTrue(full.jumpOverlayOptions(listOf(run, full)).isEmpty())
    }

    @Test
    fun starts_withBestAttempt_newestFirst() {
        val list = PrepAnalysis.starts(
            listOf(comp(1, 0, "13,10; X; 13,42", "Весна"), comp(2, 30, "13,80", "Лето"), comp(3, 400, "14,0", "Будущее")),
            now = t0 + 60 * day
        )
        assertEquals(listOf(2L, 1L), list.map { it.competition.id })   // будущий старт не входит
        assertEquals(13.42, list[1].result, 1e-9)
    }

    @Test
    fun preparation_startEndAndLoad() {
        val start = StartWithResult(comp(1, 42, "13,5", "Старт"), 13.5)
        // 6 недель до старта: дни 0–41; начало — первые 14 дней, конец — последние 14
        val series = listOf(squat(2 to 100.0, 10 to 105.0, 30 to 110.0, 40 to 115.0, 50 to 999.0))
        val trainings = listOf(training(1, 2, 10), training(2, 10, 10), training(3, 30, 20), training(4, 40, 20), training(5, 45, 99))
        val p = PrepAnalysis.build(start, 6, trainings, emptyList(), series)
        val m = p.metrics.single()
        assertEquals(105.0, m.start, 1e-9)        // лучший в начале периода
        assertEquals(115.0, m.end, 1e-9)          // лучший в конце, после старта не берётся
        assertEquals(10.0, m.change, 1e-9)
        assertEquals(true, m.improved)
        assertEquals(4, p.trainings)              // тренировка после старта не входит
        assertEquals(60, p.volume)
        assertEquals(360, p.minutes)
        assertNull(p.foulShare)
    }

    @Test
    fun compare_showsWhatWasDifferentBeforeBetterStart() {
        val good = StartWithResult(comp(1, 42, "14,0", "Лучший"), 14.0)
        val bad = StartWithResult(comp(2, 142, "13,2", "Слабый"), 13.2)
        val series = listOf(squat(2 to 100.0, 40 to 120.0, 102 to 100.0, 140 to 100.0))
        val trainingsGood = (0 until 18).map { training(it.toLong(), 2 + it * 2, 20) }
        val trainingsBad = (0 until 9).map { training(100L + it, 102 + it * 4, 20) }
        val all = trainingsGood + trainingsBad
        val a = PrepAnalysis.build(good, 6, all, emptyList(), series)
        val b = PrepAnalysis.build(bad, 6, all, emptyList(), series)
        val diff = PrepAnalysis.compare(a, b)
        val squatDiff = diff.first { it.title == "Присед" }
        assertEquals(20.0, squatDiff.percent, 1e-6)
        assertTrue(squatDiff.favoursBetter)
        assertTrue(squatDiff.text.contains("на 20 % выше"))
        assertTrue(diff.any { it.title == "Тренировок в неделю" && it.favoursBetter })
        // мелкие отличия не выводятся
        val same = PrepAnalysis.compare(a, a)
        assertTrue(same.isEmpty())
    }

    @Test
    fun bestOther_excludesSelected() {
        val s1 = StartWithResult(comp(1, 0, "13,0", "A"), 13.0)
        val s2 = StartWithResult(comp(2, 10, "14,0", "B"), 14.0)
        assertEquals(2L, PrepAnalysis.bestOther(listOf(s1, s2), s1)!!.competition.id)
        assertNull(PrepAnalysis.bestOther(listOf(s1), s1))
    }

    @Test
    fun independentPeriodsExcludeTheNextDayAndUnfinishedSessions() {
        val rows = listOf(training(1, 0, 3), training(2, 1, 5), training(3, 2, 9))
        val earlier = PrepAnalysis.period(t0, t0 + day, rows, emptyList(), emptyList())
        val later = PrepAnalysis.period(t0 + day, t0 + 3 * day, rows, emptyList(), emptyList(), t0 + 2 * day)
        assertEquals(1, earlier.trainings)
        assertEquals(3, earlier.volume)
        assertEquals(1, later.trainings)
        assertEquals(5, later.volume)
    }

    @Test
    fun compareStagesUsingOnlyValidAttempts() {
        val event = comp(1, 1, "14.10,X,14.20", "Финал").copy(
            hasQualification = true, qualificationDate = t0, qualificationAttemptsJson = "14.30,X"
        )
        val marks = event.datedAttempts(t0 + day)
        assertEquals(3, marks.size)
        assertEquals(14.30, marks.filter { it.qualification }.maxOf { it.value }, 1e-9)
        assertEquals(14.20, marks.filterNot { it.qualification }.maxOf { it.value }, 1e-9)
    }

    @Test
    fun timeDetailsSortEntriesAndExcludeNextPeriod() {
        val run = AnalyticsSeries("rec:run", "Бег", "сек", SeriesGroup.EXERCISE, true, listOf(
            SeriesSample(t0 + day, listOf(3.9, 3.7)),
            SeriesSample(t0, listOf(4.1)),
            SeriesSample(t0 + 2 * day, listOf(2.0)),
            SeriesSample(t0, emptyList())
        ))
        val report = run.detailsFor(t0, t0 + 2 * day)
        assertEquals(listOf(4.1, 3.7), report.trend)
        assertEquals(3, report.count)
        assertEquals(3.9, report.average!!, 0.0001)
        assertEquals(3.7, report.total!!, 0.0001)
        val empty = run.detailsFor(t0 - day, t0)
        assertNull(empty.average)
        assertNull(empty.total)
    }

    @Test
    fun volumeDetailsSumLoadsButMaximumUsesBestAttempt() {
        val series = squat(0 to 90.0, 1 to 100.0)
        assertEquals(100.0, series.detailsFor(t0, t0 + 2 * day).total!!, 0.001)
        val volume = series.copy(id = "volume:rec:squat", samples = listOf(
            SeriesSample(t0, listOf(300.0, 200.0)), SeriesSample(t0 + day, listOf(400.0))
        )).detailsFor(t0, t0 + 2 * day)
        assertEquals(listOf(500.0, 400.0), volume.trend)
        assertEquals(900.0, volume.total!!, 0.001)
        assertEquals(450.0, volume.average!!, 0.001)
    }

    @Test
    fun overlayKeepsCalendarGapsAndSeparatesVolumeFromBest() {
        val m = squat(0 to 60.0, 0 to 70.0, 2 to 90.0, 3 to 110.0)
        val points = m.dailyPoints(t0, t0 + 3 * day, true)
        assertEquals(listOf(1L, 3L), points.map { it.date })
        assertEquals(listOf(70.0, 90.0), points.map { it.value })
        assertEquals(60.0, m.copy(lowerIsBetter = true).dailyPoints(t0, t0 + day, true).single().value, 0.001)
        val volume = m.copy(id = "volume:rec:squat").dailyPoints(t0, t0 + day, false).single()
        assertEquals(t0, volume.date)
        assertEquals(130.0, volume.value, 0.001)
    }
}
