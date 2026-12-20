package com.example.diarytripeljump.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Воскресенье — выходной: отметка о пропуске в этот день в подсчёт пропусков не входит. */
fun isRestDay(millis: Long): Boolean =
    java.util.Calendar.getInstance().apply { timeInMillis = millis }[java.util.Calendar.DAY_OF_WEEK] == java.util.Calendar.SUNDAY

/** Пропуск, который считается: отметка о пропуске не в выходной. */
fun countsAsSkip(t: TrainingWithExercises): Boolean = t.training.isSkipped && !isRestDay(t.training.date)

/** Длительность тренировки словами: «45 мин», «2 ч», «1 ч 30 мин». */
fun formatTrainingDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m мин"
        m == 0 -> "$h ч"
        else -> "$h ч $m мин"
    }
}

/**
 * Время тренировки для списка: «10:00–11:30 (1 ч 30 мин)», а без окончания — только «10:00».
 * Окончание хранится длительностью: при переносе тренировки на другой день или время оно сдвигается вместе с началом.
 */
fun trainingTimeRange(start: Long, durationMinutes: Int?): String {
    val fmt = SimpleDateFormat("HH:mm", Locale("ru"))
    val begin = fmt.format(Date(start))
    val duration = durationMinutes?.takeIf { it > 0 } ?: return begin
    return "$begin–${fmt.format(Date(start + duration * 60_000L))} (${formatTrainingDuration(duration)})"
}

enum class TrainingPhase(val label: String) {
    PLANNED("В плане"), ACTIVE("Идёт"), DONE("Выполнена"), MISSED("Пропущена")
}

private val TrainingSession.startMinute: Long get() = date - date % 60_000L

fun TrainingSession.phaseAt(now: Long): TrainingPhase = when {
    isSkipped -> TrainingPhase.MISSED
    startMinute > now -> TrainingPhase.PLANNED
    durationMinutes != null && durationMinutes > 0 ->
        if (now >= startMinute + durationMinutes * 60_000L) TrainingPhase.DONE else TrainingPhase.ACTIVE
    completed == true -> TrainingPhase.DONE
    date < startOfDay(now) -> TrainingPhase.MISSED
    else -> TrainingPhase.ACTIVE
}

/** Разница показаний часов с точностью до минуты; в ту же минуту длительность нулевая. */
fun TrainingSession.minutesAtFinish(now: Long): Int? {
    if (phaseAt(now) != TrainingPhase.ACTIVE || (durationMinutes ?: 0) > 0) return null
    return ((now - startMinute) / 60_000L).toInt()
}

/** Единое представление для календаря, сводок и аналитики. В БД остаются исходные поля. */
fun TrainingSession.atTime(now: Long): TrainingSession = when (phaseAt(now)) {
    TrainingPhase.PLANNED -> copy(completed = false)
    TrainingPhase.ACTIVE -> copy(completed = null)
    TrainingPhase.DONE -> copy(completed = true)
    TrainingPhase.MISSED -> copy(isSkipped = true, completed = false)
}

fun TrainingSession.nextPhaseChange(now: Long): Long = when (phaseAt(now)) {
    TrainingPhase.PLANNED -> startMinute
    TrainingPhase.ACTIVE -> durationMinutes?.takeIf { it > 0 }?.let { startMinute + it * 60_000L }
        ?: java.util.Calendar.getInstance().apply {
            timeInMillis = startOfDay(now)
            add(java.util.Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
    else -> Long.MAX_VALUE
}

/** Результаты старых занятий без отметки окончания не должны превращаться в пропуски. */
fun TrainingWithExercises.forDiary(now: Long, today: Long = startOfDay(now)): TrainingWithExercises {
    val session = training.atTime(now)
    if (!training.isSkipped && session.isSkipped && training.date < today && hasRecordedResults()) {
        return copy(training = training.copy(completed = true))
    }
    return copy(training = session)
}

fun TrainingWithExercises.hasRecordedResults(): Boolean = exerciseResults.any { result ->
    result.result > 0 || RunUp.decode(result.runUpJson).any { !it.isEmpty } ||
        result.setResultsJson.orEmpty().split(",").any { (it.toDoubleOrNull() ?: 0.0) > 0 }
}

fun TrainingWithExercises.blocksMove(day: Long, now: Long): Boolean =
    startOfDay(day) + (training.date - startOfDay(training.date)) > now && hasRecordedResults()
