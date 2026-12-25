package com.example.diarytripeljump.presentation

import com.example.diarytripeljump.data.*
import kotlinx.coroutines.flow.first

/** Вызывается в транзакции сохранения занятия. Идентификаторы принадлежат только этой тренировке. */
internal class TrainingResultWriter(private val repository: TripleJumpRepository) {
    /** Сохраняет упражнения тренировки; упражнения, которых нет в справочнике, добавляются в него. */
    suspend fun save(sessionId: Long, date: Long, inputs: List<ExerciseResultInput>, previous: List<ExerciseResult> = emptyList()) {
        val remaining = previous.associateBy { it.id }.toMutableMap()
        val all = repository.getAllExercises().first()
        val byId = all.associateBy { it.id }
        val byVariant = all.associateByTo(HashMap()) { it.variantKey() }
        inputs.forEachIndexed { position, input ->
            val old = input.sourceResultId?.let { remaining.remove(it) }
            val key = input.variantKey()
            // сначала то же упражнение справочника, если его вариант не менялся; иначе — по названию и свойствам
            val existing = byId[input.exerciseId]?.takeIf { it.variantKey() == key } ?: byVariant[key]
            if (existing != null && input.category != null && input.category != existing.categoryName) {
                repository.updateExercise(existing.copy(categoryName = input.category))
            }
            val exId = existing?.id ?: run {
                val created = Exercise(
                    name = input.exerciseName,
                    categoryName = input.catalogCategory(),
                    defaultUnit = input.unit,
                    isSingleLeg = input.isSingleLeg, legSide = input.legSide, inventoryName = input.inventoryName,
                    inventoryUnit = input.inventoryUnit, inventoryValue = input.inventoryValue, inSpikes = input.inSpikes,
                    titleLayout = input.titleLayout
                )
                val id = repository.insertExercise(created)
                byVariant[key] = created.copy(id = id)
                id
            }
            val hasInventory = !input.inventoryName.isNullOrBlank()
            // у штанги и других нагружаемых снарядов вес снаряда = результат
            val loaded = hasInventory && RecordsEngine.isLoadedImplement(input.inventoryUnit, input.unit)
            val row = ExerciseResult(
                    id = old?.id ?: 0L,
                    sessionPosition = position,
                    stage = old?.stage ?: ExerciseStage.MAIN,
                    hurdleHeightCm = old?.hurdleHeightCm,
                    exerciseId = exId,
                    exerciseName = input.exerciseName,
                    trainingSessionId = sessionId,
                    date = date,
                    result = input.result,
                    resultUnit = input.unit,
                    sets = input.sets,
                    reps = input.reps,
                    setResultsJson = input.setResults.takeIf { it.isNotEmpty() }?.joinToString(","),
                    isSingleLeg = input.isSingleLeg,
                    legSide = if (input.isSingleLeg) input.legSide else null,
                    inventoryName = if (hasInventory) input.inventoryName else null,
                    inventoryUnit = if (hasInventory) input.inventoryUnit else null,
                    inventoryValue = when {
                        !hasInventory -> null
                        loaded -> input.result.takeIf { it > 0 }
                        else -> input.inventoryValue
                    },
                    inSpikes = input.inSpikes,
                    // у тройного разбег хранится с номером попытки (вместе с пустыми), чтобы совпадать с результатами
                    runUpJson = input.runUp?.let { list ->
                        if (TripleJump.isExercise(input.exerciseName)) list.takeIf { a -> a.any { !it.isEmpty } }?.let { RunUp.encodeAll(it) }
                        else RunUp.encode(list)
                    },
                    titleLayout = input.titleLayout,
                    repsPerSetJson = input.repsPerSet?.joinToString(","),
                    isTimed = input.isTimed,
                    notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
                    strengthMode = input.strengthMode.takeIf { input.unit == ResultUnit.KG && !input.isTimed },
                    attemptNotesJson = input.attemptNotes
                )
            if (old == null) repository.insertExerciseResult(row)
            else if (old != row) repository.updateExerciseResult(row)
        }
        remaining.values.forEach { repository.deleteExerciseResult(it) }
    }
}
