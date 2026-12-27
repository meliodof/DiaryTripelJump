package com.example.diarytripeljump.data

import java.util.Calendar
import java.util.Locale

internal data class JumpReview(val top: List<Double>, val days: Int, val result: Double) {
    val potential = top.takeIf { it.size == 3 }?.average()
    val realization = potential?.let { result * 100 / it }
}

internal fun preparationValue(value: Double, unit: String): String =
    if (unit in listOf("м", "сек", "с")) String.format(Locale("ru"), "%.2f", value)
    else formatNumber(value)

internal fun metres(value: Double) = preparationValue(value, "м") + " м"

internal fun ExerciseResult.fullJumps(): List<Double> {
    if (!exerciseName.trim().equals(TripleJump.FULL, true) || resultUnit != ResultUnit.M ||
        isSingleLeg || !inventoryName.isNullOrBlank() || isTimed) return emptyList()
    return validJumpValues()
}

internal fun ExerciseResult.validJumpValues(): List<Double> {
    val marks = RunUp.decode(runUpJson)
    val values = if (setResultsJson.isNullOrBlank()) listOf(result)
        else setResultsJson.split(',').map { it.trim().toDoubleOrNull() ?: 0.0 }
    return values.filterIndexed { i, v -> v.isFinite() && v > 0 && (marks.getOrNull(i)?.boardFeet ?: 0.0) <= 0.0 }
}

/** Три попытки, а не три лучших дня. Для старта исключаем и квалификацию, и финал. */
internal fun jumpReview(rows: List<TrainingWithExercises>, start: StartWithResult): JumpReview {
    val end = minOf(startOfDay(start.resultDate), start.competition.performanceDates().minOrNull() ?: startOfDay(start.resultDate))
    val from = Calendar.getInstance().apply {
        timeInMillis = end
        add(Calendar.DAY_OF_MONTH, -30)
    }.timeInMillis
    val attempts = rows.filter { it.training.date in from until end && it.training.phaseAt(end - 1) == TrainingPhase.DONE }
        .groupBy { startOfDay(it.training.date) }
        .mapValues { (_, days) -> days.flatMap { day -> day.exerciseResults.flatMap { it.fullJumps() } } }
        .filterValues { it.isNotEmpty() }
    return JumpReview(attempts.values.flatten().sortedDescending().take(3), attempts.size, start.result)
}
