package com.example.diarytripeljump.data

data class ExerciseFrequency(val title: String, val entries: Int, val sessions: Int, val sets: Long, val dates: List<Pair<Long, Long>>, val key: String)
data class TrainingSummary(
    val sessions: Int, val skipped: Int, val planned: Int, val unmarked: Int, val activeDays: Int, val exercises: Int,
    val averageExercises: Double, val minutes: Long, val durationCount: Int,
    val sets: Long, val frequencies: List<ExerciseFrequency>
)

fun trainingSummary(rows: List<TrainingWithExercises>, from: Long, until: Long): TrainingSummary {
    val selected = rows.filter { it.training.date in from..until }
    val done = selected.filter { !it.training.isSkipped && it.training.completed == true }
    val byId = done.associate { it.training.id to it.training.date }
    val entries = done.flatMap { row -> row.exerciseResults.map { row.training.id to it } }
    val durations = done.mapNotNull { it.training.durationMinutes?.takeIf { minutes -> minutes > 0 } }
    val frequencies = entries.groupBy { (_, e) ->
        e.strengthMode?.prefix.orEmpty() + RecordsEngine.variantKey(e.exerciseName, e.isSingleLeg, e.legSide, e.inSpikes,
            e.inventoryName, e.inventoryUnit, e.inventoryValue, e.resultUnit) + "|" + e.resultUnit.name
    }.map { (key, group) ->
        val e = group.first().second
        ExerciseFrequency(
            RecordsEngine.exerciseTitle(e.exerciseName, e.isSingleLeg, e.legSide, e.inSpikes,
                e.inventoryName, e.inventoryUnit, e.inventoryValue, e.resultUnit, e.titleLayout) + e.strengthMode?.let { " · " + it.label }.orEmpty(),
            group.size, group.map { it.first }.distinct().size,
            group.sumOf { (it.second.sets ?: 0).coerceAtLeast(0).toLong() },
            group.map { it.first }.distinct().map { it to byId.getValue(it) }.sortedByDescending { it.second }, key
        )
    }.sortedWith(compareByDescending<ExerciseFrequency> { it.entries }.thenBy { it.title })
    return TrainingSummary(done.size, selected.count { countsAsSkip(it) },
        selected.count { !it.training.isSkipped && it.training.completed == false },
        selected.count { !it.training.isSkipped && it.training.completed == null },
        done.map { startOfDay(it.training.date) }.distinct().size, entries.size,
        if (done.isEmpty()) 0.0 else entries.size.toDouble() / done.size,
        durations.sumOf { it.toLong() }, durations.size,
        frequencies.sumOf { it.sets }, frequencies)
}


/** Готовые недельные значения для визуализации. Неизвестная длительность не превращается в ноль. */
fun trainingChartSeries(rows: List<TrainingWithExercises>, now: Long): List<AnalyticsSeries> {
    fun monday(date: Long): Long = java.util.Calendar.getInstance().apply {
        timeInMillis = startOfDay(date)
        add(java.util.Calendar.DAY_OF_YEAR, -((get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7))
    }.timeInMillis
    val grouped = rows.groupBy { monday(it.training.date) }
    val first = grouped.keys.minOrNull() ?: return emptyList()
    val last = maxOf(monday(now), grouped.keys.max())
    val calendar = java.util.Calendar.getInstance().apply { timeInMillis = first }
    val weeks = buildList {
        while (calendar.timeInMillis <= last) {
            val date = calendar.timeInMillis
            add(date to trainingSummary(grouped[date].orEmpty(), Long.MIN_VALUE, Long.MAX_VALUE))
            calendar.add(java.util.Calendar.DAY_OF_YEAR, 7)
        }
    }
    fun series(id: String, title: String, unit: String, value: (TrainingSummary) -> Double?) =
        AnalyticsSeries("training:$id", title, unit, SeriesGroup.TRAINING, false,
            weeks.mapNotNull { (date, summary) -> value(summary)?.let { SeriesSample(date, listOf(it)) } })
    return listOf(
        series("done", "Выполненные тренировки за неделю", "трен.") { it.sessions.toDouble() },
        series("planned", "Запланированные тренировки за неделю", "трен.") { it.planned.toDouble() },
        series("skipped", "Пропуски за неделю", "трен.") { it.skipped.toDouble() },
        series("unmarked", "Текущие тренировки за неделю", "трен.") { it.unmarked.toDouble() },
        series("days", "Тренировочные дни за неделю", "дн.") { it.activeDays.toDouble() },
        series("exercises", "Упражнения за неделю", "упр.") { it.exercises.toDouble() },
        series("variety", "Разные упражнения за неделю", "упр.") { it.frequencies.size.toDouble() },
        series("average", "Среднее число упражнений на тренировку", "упр.") { it.averageExercises.takeIf { _ -> it.sessions > 0 } },
        series("sets", "Подходы за неделю", "подх.") { it.sets.toDouble() },
        series("minutes", "Длительность тренировок за неделю", "мин") { it.minutes.toDouble().takeIf { _ -> it.durationCount > 0 } },
        series("average_minutes", "Средняя длительность тренировки", "мин") { it.minutes.toDouble().div(it.durationCount).takeIf { _ -> it.durationCount > 0 } }
    ) + weeks.flatMap { it.second.frequencies }.distinctBy { it.key }.map { exercise ->
        series("frequency:${exercise.key}", "${exercise.title} · записей за неделю", "зап.") { summary ->
            (summary.frequencies.firstOrNull { it.key == exercise.key }?.entries ?: 0).toDouble()
        }
    }
}
