package com.example.diarytripeljump.data

/** Цель относится к выполнению упражнения, а не ко всему справочнику. */
enum class StrengthMode(val label: String, val prefix: String) {
    VOLUME("На объём", "volume:"),
    MAXIMUM("На максимум", "maximum:")
}

fun String.isVolumeSeries() = startsWith(StrengthMode.VOLUME.prefix)

fun String.baseExerciseId(): String =
    StrengthMode.entries.firstOrNull { startsWith(it.prefix) }?.let { removePrefix(it.prefix) } ?: this

/** В SetResults вес уже развёрнут по каждому повторению. Незаполненную схему не экстраполируем. */
fun ExerciseResult.volumeKg(): Double? {
    if (isTimed || resultUnit != ResultUnit.KG) return null
    val weights = setResultsJson?.split(',')?.map {
        it.trim().toDoubleOrNull()?.takeIf { v -> v.isFinite() && v > 0 } ?: return null
    } ?: return null
    val counts = if (!repsPerSetJson.isNullOrBlank()) {
        repsPerSetJson.split(',').map { it.trim().toIntOrNull()?.takeIf { n -> n > 0 } ?: return null }
    } else null
    val expected = if (counts != null) {
        if (sets != null && sets != counts.size) return null
        counts.sumOf { it.toLong() }
    } else {
        val times = reps?.takeIf { it > 0 } ?: return null
        val count = (sets ?: 1).takeIf { it > 0 } ?: return null
        count.toLong() * times
    }
    if (expected != weights.size.toLong()) return null
    return weights.sum().takeIf { it.isFinite() }
}
