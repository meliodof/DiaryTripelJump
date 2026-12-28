package com.example.diarytripeljump.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/*
 * Расчёты для обзора на вкладке «Аналитика»: попадания на разбеге, подводка к старту и данные виджета.
 * Только функции над данными дневника — без интерфейса и базы, поэтому проверяются тестами (OverviewTest).
 */

private const val DAY = 86_400_000L

// ======================================================================= попадания на разбеге

/**
 * Попытка с разбега: сколько стоп до бруска (плюс — заступ, минус — недоступ).
 * [sourceId] — тренировка («t:id») или старт («c:id»), [sourceLabel] — как её назвать в списке.
 */
data class RunUpShot(
    val date: Long,
    val feet: Double,
    val competition: Boolean,
    val sourceId: String = "",
    val sourceLabel: String = "",
    /** Где лежит попытка — к ней можно оставить комментарий прямо с экрана попаданий. */
    val ref: AttemptRef? = null,
    val note: String? = null,
    val seriesLabel: String = "",
    val inLastSeries: Boolean = true
)

/** Тренировка или старт, в которых отмечали попадание в брусок. */
data class RunUpSession(val id: String, val label: String, val date: Long, val shots: Int, val competition: Boolean)

data class RunUpView(
    val shots: List<RunUpShot>,
    val hits: Int,
    val fouls: Int,
    val shorts: Int,
    /** Типичное отклонение (медиана): на столько стоп смещено облако попыток. */
    val median: Double,
    /** На сколько перенести отметку: плюс — отнести, минус — поднести; 0 — не трогать. */
    val move: Double
)

/** Чьи попытки показывать на экране попаданий. */
sealed class RunUpScope {
    /** Последняя тренировка или старт с отметками. */
    data object Last : RunUpScope()
    /** Выбранная тренировка или старт. */
    data class Session(val id: String) : RunUpScope()
    /** Точная серия из «Коррекции» после последнего переноса отметки. */
    data class Series(val rowId: Long) : RunUpScope()
    /** Последние [days] дней. */
    data class Days(val days: Int) : RunUpScope()
    /** Всё время. */
    data object All : RunUpScope()
    /** Свой период: от [from] до [to] включительно (начала дней). */
    data class Period(val from: Long, val to: Long) : RunUpScope()
}

private fun shortDay(millis: Long) = SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(Date(millis))

internal fun List<RunUpAttempt>.lastMarkStart(): Int =
    indexOfLast { (it.moveFeet ?: 0.0) != 0.0 || (it.moveCm ?: 0.0) != 0.0 } + 1

/** Все попытки с отметкой попадания: из тренировок и стартов, по возрастанию даты. */
fun runUpShots(trainings: List<TrainingWithExercises>, competitions: List<Competition>): List<RunUpShot> =
    (trainings.filter { !it.training.isSkipped && it.training.completed == true }.flatMap { t ->
        val id = "t:${t.training.id}"
        val label = (t.training.customName ?: "Тренировка") + " · " + shortDay(t.training.date)
        t.exerciseResults.filter { it.runUpJson != null }.flatMap { r ->
            val notes = AttemptNotes.decode(r.attemptNotesJson)
            val attempts = RunUp.decode(r.runUpJson)
            val first = attempts.lastMarkStart()
            attempts.mapIndexedNotNull { i, a ->
                val key = AttemptNotes.exerciseKey(i)
                a.boardFeet?.takeIf { it.isFinite() }?.let {
                    RunUpShot(r.date, it, false, id, label, AttemptRef(false, r.id, key), notes[key],
                        r.exerciseName + RecordsEngine.spikesSuffix(r.inSpikes), inLastSeries = i >= first)
                }
            }
        }
    } + competitions.flatMap { c ->
        val id = "c:${c.id}"
        val days = c.performanceDates()
        val label = c.name + " · " + shortDay(days.first()) +
            if (days.size > 1) " — " + shortDay(days.last()) else ""
        val notes = AttemptNotes.decode(c.attemptNotesJson)
        fun part(json: String?, day: Long, stage: String, key: (Int) -> String) =
            RunUp.decode(json).mapIndexedNotNull { i, a ->
                val attemptKey = key(i)
                a.boardFeet?.let {
                    RunUpShot(day, it, true, id, label, AttemptRef(true, c.id, attemptKey), notes[attemptKey], stage)
                }
            }
        part(c.qualificationRunUpJson, c.qualificationDate ?: c.date, "Квалификация", AttemptNotes::qualificationKey) +
            part(c.runUpJson, c.finalDate ?: c.date, if (c.hasQualification) "Финал" else "Выступление", AttemptNotes::finalKey)
    }).sortedBy { it.date }

/** Разброс относительно среднего и расстояние до линии — разные характеристики. */
data class RunUpStability(val spread: Double?, val meanDistance: Double, val foulPercent: Double)

fun RunUpView.stability(): RunUpStability {
    val mean = shots.map { it.feet }.average()
    val spread = if (shots.size < 2) null else kotlin.math.sqrt(
        shots.sumOf { (it.feet - mean) * (it.feet - mean) } / shots.size
    )
    return RunUpStability(spread, shots.map { abs(it.feet) }.average(), 100.0 * fouls / shots.size)
}

/** Перенос старта от бруска уменьшает координату носка при неизменном разбеге. */
internal data class MarkPreview(val hits: Int, val fouls: Int, val shorts: Int)

internal fun List<RunUpShot>.previewMark(shiftFeet: Double): MarkPreview {
    val differences = map { it.feet - shiftFeet }
    return MarkPreview(differences.count { abs(it) <= 1e-9 },
        differences.count { it > 1e-9 }, differences.count { it < -1e-9 })
}

internal fun RunUpView.markSeries() = shots.groupBy {
    Triple(it.sourceId, it.ref?.ownerId, it.seriesLabel)
}.values.toList()

object RunUpTarget {
    /** Смещение меньше этого (в стопах) — отметку не двигать. */
    const val TOLERANCE = 0.25
    /** Совет по отметке — не меньше чем по стольким попыткам. */
    const val MIN_FOR_ADVICE = 4

    /** Тренировки и старты с отметками, новые сверху. */
    fun sessions(shots: List<RunUpShot>): List<RunUpSession> =
        shots.groupBy { it.sourceId }.map { (id, list) -> RunUpSession(id, list.first().sourceLabel, list.maxOf { it.date }, list.size, list.first().competition) }
            .sortedByDescending { it.date }

    /** Попытки выбранного охвата; null — попыток нет. */
    fun build(shots: List<RunUpShot>, scope: RunUpScope, now: Long): RunUpView? {
        val chosen = when (scope) {
            RunUpScope.Last -> sessions(shots.filter { it.date <= now }).firstOrNull()?.let { s -> shots.filter { it.sourceId == s.id } }.orEmpty()
            is RunUpScope.Session -> shots.filter { it.sourceId == scope.id }
            is RunUpScope.Series -> shots.filter {
                !it.competition && it.ref?.ownerId == scope.rowId && it.inLastSeries
            }
            is RunUpScope.Days -> shots.filter { it.date in (now - scope.days * DAY)..now }
            RunUpScope.All -> shots
            is RunUpScope.Period -> shots.filter { it.date >= startOfDay(scope.from) && it.date < startOfDay(scope.to) + DAY }
        }
        if (chosen.isEmpty()) return null
        val sorted = chosen.map { it.feet }.sorted()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2] else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        val move = if (chosen.size >= MIN_FOR_ADVICE && abs(median) >= TOLERANCE) Math.round(median * 2) / 2.0 else 0.0
        return RunUpView(chosen, chosen.count { it.feet == 0.0 }, chosen.count { it.feet > 0 }, chosen.count { it.feet < 0 }, median, move)
    }

    /**
     * Где рисовать каждую попытку. По горизонтали — ровно то, что введено: сколько стоп до бруска
     * (0 — брусок, плюс — заступ правее, минус — недоступ левее). По вертикали ничего случайного нет:
     * попытки с одинаковым значением ставятся друг на друга столбиком, от старых к новым,
     * поэтому высота столбика — сколько раз было такое попадание.
     */
    fun stacks(shots: List<RunUpShot>): List<Pair<RunUpShot, Int>> =
        shots.sortedBy { it.date }.groupBy { it.feet }.flatMap { (_, same) -> same.mapIndexed { i, s -> s to i } }

    /** Ширина «пятна» одной попытки на тепловой карте, стоп: меньше точности, с которой отмечают попадание. */
    const val HEAT_SIGMA = 0.25

    /**
     * Тепловая карта, как в футболе: плотность попыток вдоль шкалы от [from] до [to] стоп в [samples] точках.
     * Каждая попытка — гауссово пятно шириной [sigma]; значения нормированы к 1 в самом «горячем» месте.
     */
    fun heat(shots: List<RunUpShot>, from: Double, to: Double, samples: Int, sigma: Double = HEAT_SIGMA): DoubleArray {
        val out = DoubleArray(samples)
        if (shots.isEmpty() || samples < 2) return out
        for (k in 0 until samples) {
            val f = from + (to - from) * k / (samples - 1)
            out[k] = shots.sumOf { s -> val z = (f - s.feet) / sigma; kotlin.math.exp(-0.5 * z * z) }
        }
        val peak = out.max()
        if (peak > 0) for (k in out.indices) out[k] /= peak
        return out
    }
}

// ======================================================================= виджет

private const val QUALIFIER = "Квалификация"

/** Один день может включать два отдельных выступления. Время — местное, как в карточке старта. */
data class WidgetStart(
    val name: String,
    val date: Long,
    val time: String?,
    val place: String?,
    val stage: String?
) {
    fun daysLeft(now: Long): Int = Math.round((date - startOfDay(now)) / DAY.toDouble()).toInt()
}

private fun Competition.widgetStarts(): List<WidgetStart> {
    fun String?.clean() = this?.trim()?.takeIf { it.isNotEmpty() }
    val venue = address.clean() ?: location.clean()
    val parts = venue.orEmpty().split(',').mapNotNull { it.clean() }
        .dropWhile { it.equals(country.clean(), ignoreCase = true) }
    val place = parts.joinToString(", ").clean()
        ?: listOfNotNull(city.clean(), streetAndNumber.clean()).joinToString(", ").clean()
    fun entry(day: Long, time: String?, stage: String?) =
        WidgetStart(name, startOfDay(day), time.clean(), place, stage)

    return buildList {
        if (hasQualification && qualificationDate != null) {
            add(entry(qualificationDate, qualificationTime, QUALIFIER))
        }
        if ((!hasQualification || qualifiedForFinal) && finalDate != null) {
            add(entry(finalDate, finalTime.clean() ?: eventTime, if (hasQualification) "Финал" else null))
        }
        // Старые записи без расписания отдельных этапов.
        if (isEmpty()) add(entry(date, eventTime, null))
    }
}

data class WidgetSnapshot(
    val starts: List<WidgetStart>,
    val lastStart: String?,
    val record: String?
) {
    /** Прошедший этап не закрывает следующий. Без времени выступление актуально весь день. */
    fun next(now: Long): WidgetStart? {
        val today = startOfDay(now)
        val clock = SimpleDateFormat("HH:mm", Locale.US).format(Date(now))
        return starts.firstOrNull { start ->
            start.date > today || (start.date == today && (start.time == null || start.time >= clock))
        }
    }

    fun daysLeft(now: Long): Int? = next(now)?.daysLeft(now)

    companion object {
        fun schedule(competitions: List<Competition>, now: Long): List<WidgetStart> {
            val today = startOfDay(now)
            return competitions.asSequence()
                .filter { it.phase(today) != CompetitionPhase.PAST }
                .flatMap { it.widgetStarts().asSequence() }
                .filter { it.date >= today }
                // При неизвестном времени квалификации не подставляем вместо неё финал того же дня.
                .sortedWith(compareBy<WidgetStart> { it.date }.thenBy {
                    it.time ?: if (it.stage == QUALIFIER) "" else "24:00"
                })
                .toList()
        }

        fun of(records: List<RecordSummary>, competitions: List<Competition>, now: Long): WidgetSnapshot {
            val starts = schedule(competitions, now)
            val best = RecordInsights.mainJumpSplit(records).first
            val last = PrepAnalysis.starts(competitions, now).firstOrNull()
            return WidgetSnapshot(
                starts,
                last?.let { formatRecordValue(it.result, ResultUnit.M) },
                best?.let { formatRecordValue(it.best, it.unit) }
            )
        }
    }
}
