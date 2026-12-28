package com.example.diarytripeljump.data

import java.util.Calendar
import java.util.Locale

/** Снимок объяснения и ссылки на исходную запись на день принятия совета. */
internal data class CorrectionStory(
    val context: String, val hypothesis: String, val effect: String, val check: String,
    val seriesRowId: Long? = null, val competitionId: Long? = null,
    val kind: IssueKind? = null
)

/** Выбранный контроль сохраняет исходный уровень, даже если окно анализа уже сдвинулось. */
internal data class CorrectionPlan(
    val id: String, val title: String, val unit: String, val lower: Boolean,
    val baseline: Double, val day: Long, val action: String,
    val story: CorrectionStory? = null
)

internal fun CorrectionPlan.display(value: Double): String {
    val number = when (unit) {
        "%", "из 5" -> String.format(Locale("ru"), "%.1f", value)
        "ст." -> String.format(Locale("ru"), "%.2f", value)
        else -> preparationValue(value, unit)
    }
    return number + " " + unit
}

internal data class CorrectionSignal(
    val plan: CorrectionPlan, val previous: Double?, val earlierDays: Int, val recentDays: Int,
    val status: String, val attention: Boolean, val reason: String,
    val series: AnalyticsSeries
)

/** Общая длительность сопоставима, только когда заполнены все занятия обоих отрезков. */
internal data class CorrectionLoad(val earlier: Int, val recent: Int, val minutes: Pair<Int, Int>?)

internal data class CorrectionReport(
    val first: Long, val today: Long,
    val load: CorrectionLoad,
    val signals: List<CorrectionSignal>, val followUp: List<Pair<Long, Double>>,
    val lastStart: StartWithResult?, val review: JumpReview?, val currentTop: List<Double>,
    val jumpDays: Int, val volumes: List<Triple<String, Double?, Double?>>,
    val preparation: PreparationReference?,
    val advice: List<CorrectionAdvice>
)

/** Сравниваем только заполненные недели. Пустая неделя может означать пропуски в дневнике. */
internal data class PreparationReference(
    val best: StartWithResult, val sessionsBeforeBest: Int, val typical: Double, val starts: Int, val current: Int
)

private fun preparationReference(
    sessions: List<TrainingWithExercises>, starts: List<StartWithResult>, today: Long, now: Long
): PreparationReference? {
    fun count(end: Long, cutoff: Long): Int {
        val from = offsetDate(end, -7)
        return sessions.count { it.training.date in from until end && it.training.phaseAt(cutoff) == TrainingPhase.DONE }
    }
    val weeks = starts.mapNotNull { start ->
        val end = start.competition.performanceDates().minOrNull() ?: startOfDay(start.resultDate)
        val count = count(end, end - 1)
        if (count > 0) start to count else null
    }
    if (weeks.size < 3) return null
    val best = weeks.maxBy { it.first.result }
    return PreparationReference(best.first, best.second, weeks.map { it.second.toDouble() }.correctionMedian(),
        weeks.size, count(offsetDate(today, 1), now))
}

internal fun offsetDate(day: Long, days: Int) = Calendar.getInstance().apply {
    timeInMillis = day
    add(Calendar.DAY_OF_MONTH, days)
}.timeInMillis

internal fun List<Double>.correctionMedian(): Double {
    val ordered = sorted()
    return (ordered[(size - 1) / 2] + ordered[size / 2]) / 2.0
}

private enum class Measure { PERFORMANCE, FOUL, SPREAD, RATING }

private data class DailyMetric(
    val id: String, val title: String, val unit: String, val lower: Boolean,
    val kind: Measure, val days: Map<Long, Double>,
    val attempts: Map<Long, List<Double>> = emptyMap()
) {
    fun signal(first: Long, middle: Long, today: Long, loadUp: Boolean): CorrectionSignal? {
        val prior = days.filterKeys { it in first until middle }.values.toList()
        val recent = days.filterKeys { it in middle..today }.values.toList()
        if (recent.size < 2) return null
        val before = prior.takeIf { it.size >= 2 }?.correctionMedian()
        val current = recent.correctionMedian()
        val change = before?.let { current - it }
        val worsening = change?.let { if (lower) it else -it }
        val threshold = when (kind) {
            Measure.PERFORMANCE -> (before ?: 0.0) * PrepAnalysis.NOTABLE_PERCENT / 100.0
            Measure.FOUL -> 10.0
            Measure.SPREAD -> 0.1
            Measure.RATING -> 0.5
        }
        val warning = when (kind) {
            Measure.RATING -> current <= 2.5
            Measure.FOUL -> current >= 100.0 / 3
            Measure.SPREAD -> current >= 0.5
            Measure.PERFORMANCE -> false
        }
        val attention = warning || (worsening != null && worsening > 0 && worsening + 1e-9 >= threshold)
        val status = when {
            attention -> "Проверить"
            worsening == null -> "Нет сравнения"
            worsening < 0 && -worsening + 1e-9 >= threshold -> "Улучшение"
            else -> "Стабильно"
        }
        val reason = when (kind) {
            Measure.RATING -> "Оценки по шкале от 1 до 5. Повод для проверки — уровень до 2,5 или снижение на 0,5 балла."
            Measure.FOUL -> "Доля заступов за день при трёх и более отметках. Ориентир — треть попыток или рост на 10 процентных пунктов."
            Measure.SPREAD -> "Стандартное отклонение попаданий за день при трёх и более отметках. Ориентир — 0,5 стопы или рост на 0,1 стопы."
            Measure.PERFORMANCE -> "Берём лучший результат каждого дня. " +
                (if (lower) "Меньше — лучше." else "Больше — лучше.") + " Порог изменения — 3 %."
        }
        val action = when {
            !attention -> "Сохраните условия выполнения и повторите контроль в другой день."
            kind == Measure.RATING -> "Сопоставьте оценки с отдыхом и нагрузкой. Перед интенсивной работой обсудите восстановление с тренером."
            kind == Measure.FOUL -> "Проверьте исходную отметку в серии с одинаковым разбегом. Сравните заступы и недоступы до переноса отметки."
            kind == Measure.SPREAD -> "Сделайте серию с одной отметки. Сверьте ритм последних шагов на видео и повторяемость попадания."
            loadUp -> "Занятий стало больше. Повторите контроль после обычного отдыха при той же разминке и технике."
            unit == "сек" && lower -> "Проверьте способ хронометража, покрытие и обувь. Повторите отрезок в тех же условиях."
            unit == "сек" -> "Повторите замер с тем же способом отсчёта и одинаковыми условиями выполнения."
            unit == "кг" -> "Проверьте технику и восстановление. Сравнивайте только подходы на максимум при одинаковой амплитуде."
            else -> "Повторите упражнение при той же разминке и на том же покрытии. Сравните технику по видео."
        }
        // График и совет используют одни и те же дни и отфильтрованные попытки.
        val group = when (kind) {
            Measure.PERFORMANCE -> SeriesGroup.EXERCISE
            Measure.RATING -> SeriesGroup.WELLBEING
            Measure.FOUL, Measure.SPREAD -> SeriesGroup.RUN_UP
        }
        val samples = days.filterKeys { it in first..today }.toSortedMap().map { (day, value) ->
            SeriesSample(day, attempts[day] ?: listOf(value))
        }
        return CorrectionSignal(CorrectionPlan(id, title, unit, lower, current, today, action),
            before, prior.size, recent.size, status, attention, reason,
            AnalyticsSeries(id, title, unit, group, lower, samples))
    }
}

internal fun correctionReport(
    sessions: List<TrainingWithExercises>, ratings: List<DailyWellbeing>, competitions: List<Competition>,
    now: Long, plan: CorrectionPlan?
): CorrectionReport {
    val today = startOfDay(now)
    val first = offsetDate(today, -29)
    val middle = offsetDate(today, -14)
    val since = minOf(first, plan?.day ?: first)
    val done = sessions.filter { it.training.date in since..now && it.training.phaseAt(now) == TrainingPhase.DONE }
    val earlier = done.filter { it.training.date in first until middle }
    val recent = done.filter { it.training.date >= middle }
    val minutes = if (earlier.isNotEmpty() && recent.isNotEmpty() &&
        (earlier + recent).all { (it.training.durationMinutes ?: 0) > 0 }) {
        earlier.sumOf { it.training.durationMinutes ?: 0 } to recent.sumOf { it.training.durationMinutes ?: 0 }
    } else null
    val load = CorrectionLoad(earlier.size, recent.size, minutes)
    val rows = done.sortedBy { it.training.date }.flatMap { session ->
        val day = startOfDay(session.training.date)
        session.exerciseResults.map { it.copy(date = day) }
    }
    val metrics = mutableListOf<DailyMetric>()
    val volumes = mutableListOf<Triple<String, Double?, Double?>>()
    val loads = mutableMapOf<String, Pair<Double, Double>>()
    val exercises = rows.filterNot { RunUp.isExercise(it.exerciseName) }.mapNotNull { row ->
        if (row.resultUnit == ResultUnit.KG && row.strengthMode == null) return@mapNotNull null
        if (TripleJump.isClassicTrainingExercise(row.exerciseName) || TripleJump.isExercise(row.exerciseName)) {
            val valid = row.validJumpValues()
            if (valid.isEmpty()) return@mapNotNull null
            row.copy(setResultsJson = valid.joinToString(","))
        } else row
    }
    val series = ChartData.buildSeries(exercises, emptyList(), emptyList(), emptyList(), emptyList())
    for (s in series) {
        val samples = s.samples.groupBy { it.date }.mapValues { (_, entries) ->
            entries.flatMap { it.values }.filter { it.isFinite() && it > 0 }
        }.filterValues { it.isNotEmpty() }
        if (s.id.isVolumeSeries()) {
            fun sum(from: Long, to: Long) = samples.filterKeys { it in from until to }.values
                .takeIf { it.isNotEmpty() }?.sumOf { it.sum() }
            val a = sum(first, middle)
            val b = sum(middle, offsetDate(today, 1))
            if (a != null || b != null) volumes.add(Triple(s.title, a, b))
            if (a != null && b != null) loads[s.id.baseExerciseId()] = a to b
        } else metrics.add(DailyMetric(s.id, s.title, s.unit, s.lowerIsBetter, Measure.PERFORMANCE,
            samples.mapValues { if (s.lowerIsBetter) it.value.min() else it.value.max() }, samples))
    }
    for (s in wellbeingSeries(ratings.filter { it.day in since..today })) {
        metrics.add(DailyMetric(s.id, s.title, s.unit, false, Measure.RATING,
            s.samples.associate { it.date to it.values.first() }.filterValues { it in 1.0..5.0 }))
    }
    val boardSeries = mutableListOf<BoardSeries>()
    // Не смешиваем работу по разбегу, полный и короткий разбеги, обувь и соревнования.
    rows.filter { it.runUpJson != null }.groupBy { it.exerciseName + RecordsEngine.spikesSuffix(it.inSpikes) }
        .forEach { (name, group) ->
            group.forEach { row -> boardSeries.add(lastBoardSeries(name, row)) }
            val byDay = group.groupBy { it.date }.mapValues { (day, entries) ->
                val shots = entries.flatMap { RunUp.decode(it.runUpJson) }.mapNotNull { mark ->
                    mark.boardFeet?.takeIf { it.isFinite() }?.let { RunUpShot(day, it, false) }
                }
                if (shots.size < 3) null else RunUpTarget.build(shots, RunUpScope.All, now)?.stability()
            }.mapNotNull { (day, stats) -> stats?.let { day to it } }.toMap()
            metrics.add(DailyMetric("foul:" + name, "Заступы · " + name, "%", true, Measure.FOUL,
                byDay.mapValues { it.value.foulPercent }))
            metrics.add(DailyMetric("spread:" + name, "Разброс · " + name, "ст.", true, Measure.SPREAD,
                byDay.mapValues { requireNotNull(it.value.spread) }))
        }
    val signals = metrics.mapNotNull { it.signal(first, middle, today, load.earlier > 0 && load.recent > load.earlier) }
        .sortedWith(compareByDescending<CorrectionSignal> { it.attention }
            .thenByDescending { it.plan.id.startsWith("wellbeing:") }
            .thenByDescending { it.plan.id.startsWith("foul:") || it.plan.id.startsWith("spread:") }
            .thenBy { it.previous == null })
    val starts = PrepAnalysis.starts(competitions, now)
    val last = starts.firstOrNull()
    val jumps = rows.filter { it.date >= first }.groupBy { it.date }
        .mapValues { it.value.flatMap { row -> row.fullJumps() } }.filterValues { it.isNotEmpty() }
    val review = last?.let { jumpReview(sessions, it) }
    // Советы строятся по последней серии каждого варианта. Контроль использует всю историю.
    val recentSeries = boardSeries.filter { it.day >= middle }.groupBy { it.name }.values
        .map { it.last() }.sortedByDescending { it.day }
    val advice = correctionAdvice(signals, recentSeries, loads, load, sessions, last, review, ratings, today)
    val followUp: List<Pair<Long, Double>> = when {
        plan == null -> emptyList()
        plan.id == START_REALIZATION -> starts.asReversed().asSequence()
            .filter { (it.competition.performanceDates().minOrNull() ?: startOfDay(it.resultDate)) > plan.day }
            .mapNotNull { start ->
                jumpReview(sessions, start).takeIf { it.days >= 2 }?.realization?.let { start.resultDate to it }
            }.take(1).toList()
        plan.id.startsWith("series:") -> boardSeries.filter { it.day > plan.day }
            .mapNotNull { series -> series.valueFor(plan.id)?.let { series.day to it } }
            .toMap().toList().sortedBy { it.first }.take(3)
        else -> metrics.firstOrNull { it.id == plan.id }?.days
            ?.filterKeys { it > plan.day }?.toList()?.sortedBy { it.first }?.take(3).orEmpty()
    }
    val explained = signals.map { signal ->
        val tip = advice.firstOrNull { it.target.id == signal.plan.id }
        if (tip == null) signal else signal.copy(plan = tip.control)
    }
    return CorrectionReport(first, today, load, explained, followUp, last,
        review, jumps.values.flatten().sortedDescending().take(3),
        jumps.size, volumes, preparationReference(sessions, starts, today, now), advice)
}
