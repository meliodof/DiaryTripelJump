package com.example.diarytripeljump.data

import java.util.Calendar
import java.util.Locale

internal data class JumpReview(
    val from: Long, val through: Long, val top: List<Double>, val sessions: Int,
    val result: Double?, val advice: String, val evidence: List<String>
) {
    val potential = top.takeIf { it.size == 3 }?.average()
    val realization = potential?.let { base -> result?.let { it * 100 / base } }
}

private fun dayOffset(day: Long, offset: Int) = Calendar.getInstance().apply {
    timeInMillis = startOfDay(day)
    add(Calendar.DAY_OF_MONTH, offset)
}.timeInMillis

internal fun preparationValue(value: Double, unit: String): String =
    if (unit in listOf("м", "сек", "с")) String.format(Locale("ru"), "%.2f", value)
    else formatNumber(value)

internal fun metres(value: Double) = preparationValue(value, "м") + " м"

private fun ExerciseResult.fullJumps(): List<Double> {
    if (!exerciseName.trim().equals(TripleJump.FULL, true) || resultUnit != ResultUnit.M ||
        isSingleLeg || !inventoryName.isNullOrBlank() || isTimed) return emptyList()
    val marks = RunUp.decode(runUpJson)
    val values = if (setResultsJson.isNullOrBlank()) listOf(result)
        else setResultsJson.split(',').map { it.trim().toDoubleOrNull() ?: 0.0 }
    return values.filterIndexed { i, v -> v.isFinite() && v > 0 && (marks.getOrNull(i)?.boardFeet ?: 0.0) <= 0.0 }
}

/** Три попытки, а не три лучших дня. Для старта исключаем и квалификацию, и финал. */
internal fun jumpReview(
    rows: List<TrainingWithExercises>, wellbeing: List<DailyWellbeing>, start: StartWithResult?, now: Long
): JumpReview {
    val end = start?.let { minOf(startOfDay(it.resultDate), it.competition.performanceDates().minOrNull() ?: startOfDay(it.resultDate)) }
        ?: dayOffset(now, 1)
    val from = dayOffset(end, -30)
    val cutoff = minOf(now, end - 1)
    val done = rows.filter { it.training.date in from..cutoff && it.training.phaseAt(cutoff) == TrainingPhase.DONE }
    val attempts = done.map { session -> session.exerciseResults.flatMap { it.fullJumps() } }.filter { it.isNotEmpty() }
    val top = attempts.flatten().sortedDescending().take(3)
    val below = top.size == 3 && start != null && start.result + 1e-9 < top.average()
    val recent = dayOffset(end, -7)
    val previous = dayOffset(end, -14)
    val lastWeek = done.count { it.training.date >= recent }
    val priorWeek = done.count { it.training.date in previous until recent }
    val ratings = wellbeing.filter { it.day in recent until end }
    val body = ratings.mapNotNull { it.physical }
    val mood = ratings.mapNotNull { it.mental }
    fun low(scores: List<Int>) = scores.size >= 2 && scores.average() <= 2.5
    fun rating(scores: List<Int>) = if (scores.isEmpty()) "нет оценок" else
        String.format(Locale("ru"), "%.1f из 5 (%d дн.)", scores.average(), scores.size)
    val shots = done.flatMap { session -> session.exerciseResults.filter {
        RunUp.isExercise(it.exerciseName) || it.exerciseName.trim().equals(TripleJump.FULL, true)
    }.flatMap { row -> RunUp.decode(row.runUpJson).mapNotNull { mark ->
        mark.boardFeet?.takeIf { it.isFinite() }?.let { RunUpShot(session.training.date, it, false) }
    } } }
    val board = RunUpTarget.build(shots, RunUpScope.All, cutoff)
    val stability = board?.stability()
    val middle = dayOffset(end, -15)
    val series = ChartData.buildSeries(done.flatMap { session -> session.exerciseResults.filterNot {
        TripleJump.isClassicTrainingExercise(it.exerciseName) || RunUp.isExercise(it.exerciseName)
    } }, emptyList(), emptyList(), emptyList(), emptyList())
    val trends = series.filterNot { it.id.isVolumeSeries() }.mapNotNull { s ->
        val before = PrepAnalysis.bestInPeriod(s, from, middle) ?: return@mapNotNull null
        val after = PrepAnalysis.bestInPeriod(s, middle, end) ?: return@mapNotNull null
        if (!before.isFinite() || !after.isFinite() || before <= 0) return@mapNotNull null
        val change = (after - before) / before * (if (s.lowerIsBetter) -1 else 1)
        Triple(s.title, change, "${s.title} · ${preparationValue(before, s.unit)} → ${preparationValue(after, s.unit)} ${s.unit}")
    }.sortedBy { it.second }
    val decline = trends.firstOrNull { it.second <= -0.03 }
    val evidence = buildList {
        add("Тренировок за 30 дней — ${done.size}. За две последние недели по порядку — $priorWeek и $lastWeek.")
        add("За последние 7 дней физическое состояние — ${rating(body)}, настроение — ${rating(mood)}.")
        add(if (board == null || stability == null) "Нет отметок разбега на тренировках." else
            "Заступы — ${board.fouls} из ${shots.size}. Разброс — " +
                (stability.spread?.let { String.format(Locale("ru"), "%.2f ст.", it) } ?: "нужна ещё одна отметка") +
                " Среднее расстояние до линии — " + String.format(Locale("ru"), "%.2f ст.", stability.meanDistance))
        if (trends.isEmpty()) add("Нет упражнений с результатами в обеих половинах периода.")
        else {
            add("Лучшие результаты за первые и последние 15 дней")
            trends.take(3).forEach { add(it.third) }
        }
    }
    val moreSessions = priorWeek > 0 && lastWeek > priorWeek
    val weakBoard = board != null && shots.size >= 4 && board.fouls * 3 >= shots.size
    val inconsistent = shots.size >= 4 && (stability?.spread ?: 0.0) >= 0.5
    val focus = when {
        low(body) || low(mood) -> {
            val flag = when {
                low(body) && low(mood) -> "Силы и настроение оценены низко."
                low(body) -> "Оценки физического состояния низкие."
                else -> "Оценки настроения низкие."
            }
            flag + when {
                decline != null -> " Также ухудшился результат в упражнении «${decline.first}»."
                weakBoard || inconsistent -> " Есть и отклонения на разбеге."
                moreSessions -> " Занятий стало больше."
                else -> ""
            } +
                " Перед следующей интенсивной работой обсудите с тренером восстановление и объём нагрузки."
        }
        weakBoard ->
            "Частые заступы на тренировках. Проверьте исходную отметку и ритм последних шагов в серии одинаковых разбегов."
        inconsistent ->
            "Постановка стопы различается от попытки к попытке. Повторите серию с одной отметки и сравните разброс при одинаковой длине разбега."
        moreSessions && decline != null -> "Занятий стало больше ($priorWeek → $lastWeek), а результат в упражнении «${decline.first}» ухудшился. Сравните его после обычного дня отдыха при прежней технике и нагрузке."
        decline != null -> "Проверьте упражнение «${decline.first}». Лучший результат снизился минимум на 3 %. Повторите контроль при тех же условиях и сопоставьте с нагрузкой."
        below -> "Сравните видео лучших тренировочных и соревновательных попыток. Проверьте ритм последних шагов и переход от скачка к шагу."
        top.size < 3 -> "Для ориентира нужны три зачётных тройных с полного разбега. Записывайте каждую попытку отдельно вместе с попаданием на брусок."
        attempts.size == 1 -> "Все попытки взяты из одного занятия. Повторите контроль в другой день, чтобы оценить воспроизводимость результата."
        body.size < 2 || mood.size < 2 -> "Отмечайте силы и настроение несколько дней подряд, чтобы сопоставить их с тренировочной нагрузкой."
        shots.size < 4 -> "Соберите хотя бы четыре отметки разбега в одинаковых условиях, чтобы проверить стабильность перед следующим стартом."
        else -> "Повторите контроль с тем же разбегом и сравните три лучшие попытки и точность попадания на брусок."
    }
    val context = when {
        below && start != null -> "На старте результат ниже ориентира на ${metres(top.average() - start.result)}. "
        start != null && top.size == 3 -> "На старте ориентир достигнут. "
        else -> ""
    }
    return JumpReview(from, dayOffset(end, -1), top, attempts.size, start?.result, context + focus, evidence)
}
