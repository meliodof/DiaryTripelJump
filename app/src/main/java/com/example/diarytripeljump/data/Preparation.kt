package com.example.diarytripeljump.data

import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Аналитика подготовки к старту (функции Ф9, Ф10 и Ф14 ТЗ): что было в подготовке и как это связано с результатом.
 * Никаких прогнозов и правил-советов: только факты из дневника и их сравнение. Подготовка — период из нескольких
 * недель до старта; показатель берётся «в начале» и «в конце» периода (лучший результат в первой и последней
 * трети), изменение — Δ = x_кон − x_нач и δ = Δ / x_нач · 100 %. Сравнение двух подготовок показывает, чем
 * подготовка к лучшему старту отличалась от другой, — это и есть вывод для коррекции.
 */

/** Прошедший старт с результатом: лучшая попытка финала и квалификации. */
data class StartWithResult(val competition: Competition, val result: Double, val resultDate: Long = competition.date)

/** Показатель в период подготовки: значение в начале и в конце периода и лучшее за период. */
data class PrepMetric(
    val id: String,
    val title: String,
    val unit: String,
    val lowerIsBetter: Boolean,
    val start: Double,
    val end: Double,
    val best: Double,
    val sessions: Int
) {
    val change: Double get() = end - start
    val changePercent: Double? get() = if (start != 0.0) change / abs(start) * 100 else null
    /** Изменение к лучшему (для бега на время лучше меньше); null — без изменений. */
    val improved: Boolean? get() = when {
        id.isVolumeSeries() || abs(change) < 1e-9 -> null
        lowerIsBetter -> change < 0
        else -> change > 0
    }
}

/** Подготовка к старту: период, нагрузка, разбег и показатели. */
data class Preparation(
    val start: StartWithResult,
    val from: Long,
    val to: Long,
    val weeks: Int,
    val trainings: Int,
    val minutes: Int,
    val volume: Int,
    val skipped: Int,
    val runUpHits: Int,
    val runUpFouls: Int,
    val runUpShorts: Int,
    val metrics: List<PrepMetric>
) {
    val days: Int get() = ((to - from) / 86_400_000.0).roundToInt().coerceAtLeast(1)
    val trainingsPerWeek: Double get() = trainings * 7.0 / days
    val volumePerWeek: Double get() = volume * 7.0 / days
    val runUpAttempts: Int get() = runUpHits + runUpFouls + runUpShorts
    /** Доля заступов среди попыток с отметкой разбега, %; null — отметок нет. */
    val foulShare: Double? get() = if (runUpAttempts == 0) null else runUpFouls * 100.0 / runUpAttempts
}

/** Независимый диапазон календарных дат без обязательной привязки к соревнованию. */
data class PeriodStats(
    val from: Long,
    val to: Long,
    val trainings: Int,
    val minutes: Int,
    val volume: Int,
    val skipped: Int,
    val runUpHits: Int,
    val runUpFouls: Int,
    val runUpShorts: Int,
    val metrics: List<PrepMetric>
) {
    val days: Int get() = ((to - from) / 86_400_000.0).roundToInt().coerceAtLeast(1)
    val trainingsPerWeek: Double get() = trainings * 7.0 / days
    val volumePerWeek: Double get() = volume * 7.0 / days
    val runUpAttempts: Int get() = runUpHits + runUpFouls + runUpShorts
    /** Доля заступов среди попыток с отметкой разбега, %; null — отметок нет. */
    val foulShare: Double? get() = if (runUpAttempts == 0) null else runUpFouls * 100.0 / runUpAttempts
}

/** Отличие двух подготовок: о чём, на сколько процентов и текст вывода. */
data class PrepDifference(val title: String, val percent: Double, val text: String, val favoursBetter: Boolean)

object PrepAnalysis {
    const val COMPETITION_JUMP = "start:tj"

    /** В один ряд входят только зачётные попытки классического тройного на стартах и его ручные записи. */
    fun comparisonSeries(series: List<AnalyticsSeries>): List<AnalyticsSeries> {
        val jumpIds = setOf(false, true).map { spikes ->
            "rec:" + RecordsEngine.manualRecordKey(TripleJump.CATEGORY, false, true, ResultUnit.M, false, null, null, spikes)
        }
        val starts = series.filter { it.group == SeriesGroup.START && it.unit == "м" &&
            (it.id == COMPETITION_JUMP || it.id in jumpIds) }
            .flatMap { it.samples }.sortedBy { it.date }
        return buildList {
            if (starts.isNotEmpty()) add(AnalyticsSeries(COMPETITION_JUMP, TripleJump.CATEGORY,
                "м", SeriesGroup.START, false, starts))
            addAll(series.filter { it.group == SeriesGroup.EXERCISE ||
                it.group == SeriesGroup.RUN_UP || it.group == SeriesGroup.BODY })
        }.sortedBy { it.title }
    }

    fun jumpSource(metric: AnalyticsSeries): String? = when {
        metric.id == COMPETITION_JUMP -> "Соревнования"
        metric.group == SeriesGroup.EXERCISE && metric.unit == "м" &&
            metric.title.removeSuffix(RecordsEngine.spikesSuffix(true)).let {
                TripleJump.isClassicTrainingExercise(it) || TripleJump.isExercise(it)
            } -> "Тренировки"
        else -> null
    }

    private const val DAY = 86_400_000L
    const val DEFAULT_WEEKS = 6
    val WEEK_OPTIONS = listOf(4, 6, 8, 12)

    /** Отличие считается заметным от 3 %: меньше — в пределах обычного разброса. */
    const val NOTABLE_PERCENT = 3.0

    /** Объём за период: повторения во всех подходах (при работе на время — подходы, у разбега — попытки). */
    fun volume(trainings: List<TrainingWithExercises>, from: Long, to: Long): Int =
        trainings.filter { it.training.date in from until to && it.training.phaseAt(to - 1) == TrainingPhase.DONE }
            .sumOf { t ->
                t.exerciseResults.sumOf { r ->
                    val sets = (r.sets ?: 1).coerceAtLeast(1)
                    val perSet = SetResults.parseReps(r.repsPerSetJson)
                    when {
                        r.runUpJson != null -> RunUp.decode(r.runUpJson).size
                        r.isTimed -> sets
                        perSet != null -> perSet.sum()
                        else -> sets * (r.reps ?: 1).coerceAtLeast(1)
                    }
                }
            }

    /** Прошедшие старты с результатом, свежие первыми. */
    fun starts(competitions: List<Competition>, now: Long): List<StartWithResult> =
        competitions
            .mapNotNull { c ->
                c.datedAttempts(startOfDay(now)).maxByOrNull { it.value }?.let { StartWithResult(c, it.value, it.date) }
            }
            .sortedByDescending { it.resultDate }

    /**
     * Подготовка к старту [start] за [weeks] недель до него. [series] — показатели дневника (как на графиках);
     * в подготовку входят те, у которых есть результаты и в начале, и в конце периода. Сами старты не входят.
     */
    fun build(
        start: StartWithResult,
        weeks: Int,
        trainings: List<TrainingWithExercises>,
        competitions: List<Competition>,
        series: List<AnalyticsSeries>,
        fromInclusive: Long? = null,
        untilExclusive: Long? = null
    ): Preparation {
        val to = untilExclusive ?: startOfDay(start.resultDate)
        val from = fromInclusive ?: (to - weeks * 7 * DAY)
        require(from < to && to <= startOfDay(start.resultDate))
        val stats = period(from, to, trainings, competitions, series)
        return with(stats) {
            Preparation(start, from, to, weeks, trainings = this.trainings, minutes = minutes,
                volume = volume, skipped = skipped, runUpHits = runUpHits, runUpFouls = runUpFouls,
                runUpShorts = runUpShorts, metrics = metrics)
        }
    }

    fun period(from: Long, to: Long, trainings: List<TrainingWithExercises>,
        competitions: List<Competition>, series: List<AnalyticsSeries>, now: Long = to - 1): PeriodStats {
        require(from < to)
        val part = (to - from) / 3
        val inPeriod = trainings.filter { it.training.date in from until to && it.training.date <= now }
        val done = inPeriod.filter { it.training.phaseAt(minOf(now, to - 1)) == TrainingPhase.DONE }
        val shots = runUpShots(done, competitions.filter {
            it.status != CompetitionStatus.CANCELLED && it.status != CompetitionStatus.SKIPPED
        }).filter { it.date in from until to && it.date <= now }
        val metrics = series.filter {
            it.id == COMPETITION_JUMP || it.group == SeriesGroup.EXERCISE ||
                it.group == SeriesGroup.RUN_UP || it.group == SeriesGroup.BODY
        }.mapNotNull { s ->
            val samples = s.samples.filter { it.date in from until to && it.values.isNotEmpty() }
            fun best(list: List<SeriesSample>) = aggregatePeriod(s, list)
            val first = best(samples.filter { it.date < from + part }) ?: return@mapNotNull null
            val last = best(samples.filter { it.date >= to - part }) ?: return@mapNotNull null
            PrepMetric(s.id, s.title, s.unit, s.lowerIsBetter, first, last, best(samples)!!, samples.size)
        }.sortedByDescending { it.sessions }
        return PeriodStats(
            from = from, to = to,
            trainings = done.size,
            minutes = done.sumOf { it.training.durationMinutes ?: 0 },
            volume = volume(done, from, to),
            skipped = inPeriod.count { countsAsSkip(it) },
            runUpHits = shots.count { it.feet == 0.0 },
            runUpFouls = shots.count { it.feet > 0 },
            runUpShorts = shots.count { it.feet < 0 },
            metrics = metrics
        )
    }

    fun bestInPeriod(series: AnalyticsSeries, from: Long, to: Long): Double? {
        return aggregatePeriod(series, series.samples.filter { it.date in from until to })
    }

    private fun aggregatePeriod(series: AnalyticsSeries, samples: List<SeriesSample>): Double? {
        val values = samples.asSequence().flatMap { it.values.asSequence() }
        return when {
            series.id.isVolumeSeries() -> values.sum().takeIf { it > 0 }
            series.lowerIsBetter -> values.minOrNull()
            else -> values.maxOrNull()
        }
    }

    /** Лучший старт среди [all], кроме [except]: с ним по умолчанию сравнивается выбранный. */
    fun bestOther(all: List<StartWithResult>, except: StartWithResult): StartWithResult? =
        all.filter { it.competition.id != except.competition.id }.maxByOrNull { it.result }

    private fun pct(a: Double, b: Double): Double = if (b == 0.0) 0.0 else (a - b) / abs(b) * 100

    private fun fmt(v: Double): String = formatNumber(v)

    /**
     * Чем подготовка [a] отличалась от [b]: уровень показателей перед стартом, тренировки и объём в неделю, заступы.
     * Сначала самые большие отличия; мелкие (меньше [NOTABLE_PERCENT]) не выводятся. [favoursBetter] — отличие
     * в пользу подготовки к старту с лучшим результатом: это то, что стоит повторить.
     */
    fun compare(a: Preparation, b: Preparation): List<PrepDifference> {
        val aBetter = a.start.result >= b.start.result
        val na = "«${a.start.competition.name}»"
        val nb = "«${b.start.competition.name}»"
        val out = mutableListOf<PrepDifference>()
        val byId = b.metrics.associateBy { it.id }
        a.metrics.forEach { ma ->
            val mb = byId[ma.id] ?: return@forEach
            val p = pct(ma.end, mb.end)
            if (abs(p) < NOTABLE_PERCENT) return@forEach
            val higher = p > 0
            val aIsBetterLevel = if (ma.lowerIsBetter) !higher else higher
            val word = if (ma.lowerIsBetter) (if (higher) "медленнее" else "быстрее") else (if (higher) "выше" else "ниже")
            out += PrepDifference(
                ma.title, p,
                "Перед $na ${ma.title.lowercase()} — ${fmt(ma.end)} ${ma.unit}, перед $nb — ${fmt(mb.end)} ${mb.unit}: " +
                    "на ${abs(p).roundToInt()} % $word.",
                favoursBetter = !ma.id.isVolumeSeries() && aIsBetterLevel == aBetter
            )
        }
        fun load(title: String, va: Double, vb: Double, unit: String, moreIsGood: Boolean?) {
            if (vb <= 0 && va <= 0) return
            val p = if (vb > 0) pct(va, vb) else 100.0
            if (abs(p) < NOTABLE_PERCENT * 3) return   // нагрузка колеблется сильнее: заметно от 10 %
            val more = p > 0
            fun v(x: Double) = fmt(x) + if (unit.isEmpty()) "" else " $unit"
            out += PrepDifference(
                title, p,
                "$title в подготовке к $na — ${v(va)}, к $nb — ${v(vb)}: " +
                    "${if (more) "больше" else "меньше"} на ${abs(p).roundToInt()} %.",
                favoursBetter = moreIsGood?.let { (more == it) == aBetter } ?: (more == aBetter)
            )
        }
        load("Тренировок в неделю", round1(a.trainingsPerWeek), round1(b.trainingsPerWeek), "", null)
        load("Объём в неделю", a.volumePerWeek.roundToInt().toDouble(), b.volumePerWeek.roundToInt().toDouble(), "повторений", null)
        val fa = a.foulShare; val fb = b.foulShare
        if (fa != null && fb != null && abs(fa - fb) >= 10) {
            out += PrepDifference(
                "Заступы", fa - fb,
                "Заступов в подготовке к $na — ${fa.roundToInt()} % попыток, к $nb — ${fb.roundToInt()} %.",
                favoursBetter = (fa < fb) == aBetter
            )
        }
        return out.sortedByDescending { abs(it.percent) }
    }

    private fun round1(v: Double) = (v * 10).roundToInt() / 10.0
}
