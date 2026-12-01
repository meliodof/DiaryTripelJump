package com.example.diarytripeljump.data

data class ExerciseFrequency(val title: String, val entries: Int, val sessions: Int, val sets: Long, val dates: List<Pair<Long, Long>>)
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
        RecordsEngine.variantKey(e.exerciseName, e.isSingleLeg, e.legSide, e.inSpikes,
            e.inventoryName, e.inventoryUnit, e.inventoryValue, e.resultUnit) + "|" + e.resultUnit.name
    }.values.map { group ->
        val e = group.first().second
        ExerciseFrequency(
            RecordsEngine.exerciseTitle(e.exerciseName, e.isSingleLeg, e.legSide, e.inSpikes,
                e.inventoryName, e.inventoryUnit, e.inventoryValue, e.resultUnit, e.titleLayout),
            group.size, group.map { it.first }.distinct().size,
            group.sumOf { (it.second.sets ?: 0).coerceAtLeast(0).toLong() },
            group.map { it.first }.distinct().map { it to byId.getValue(it) }.sortedByDescending { it.second }
        )
    }.sortedWith(compareByDescending<ExerciseFrequency> { it.entries }.thenBy { it.title })
    return TrainingSummary(done.size, selected.count { it.training.isSkipped },
        selected.count { !it.training.isSkipped && it.training.completed == false },
        selected.count { !it.training.isSkipped && it.training.completed == null },
        done.map { startOfDay(it.training.date) }.distinct().size, entries.size,
        if (done.isEmpty()) 0.0 else entries.size.toDouble() / done.size,
        durations.sumOf { it.toLong() }, durations.size,
        frequencies.sumOf { it.sets }, frequencies)
}
