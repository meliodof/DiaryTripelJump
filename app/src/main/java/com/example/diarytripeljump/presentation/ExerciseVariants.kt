package com.example.diarytripeljump.presentation

import com.example.diarytripeljump.data.*

/** Полное название: «Бросок ядра назад 7,26 кг в шиповках». */
fun Exercise.title(): String = RecordsEngine.exerciseTitle(
    name, isSingleLeg, legSide, inSpikes, inventoryName, inventoryUnit, inventoryValue, defaultUnit, titleLayout
)

fun Exercise.variantKey(): String = RecordsEngine.variantKey(
    name, isSingleLeg, legSide, inSpikes, inventoryName, inventoryUnit, inventoryValue, defaultUnit
)

fun ExerciseResultInput.title(): String = RecordsEngine.exerciseTitle(
    exerciseName, isSingleLeg, legSide, inSpikes, inventoryName, inventoryUnit, inventoryValue, unit, titleLayout
)

fun ExerciseResultInput.variantKey(): String = RecordsEngine.variantKey(
    exerciseName, isSingleLeg, legSide, inSpikes, inventoryName, inventoryUnit, inventoryValue, unit
)

fun ExerciseConfig.title(): String = RecordsEngine.exerciseTitle(
    name, isSingleLeg, legSide, inSpikes, inventoryName, inventoryUnit, inventoryValue, unit, titleLayout
)

fun ExerciseConfig.variantKey(): String = RecordsEngine.variantKey(
    name, isSingleLeg, legSide, inSpikes, inventoryName, inventoryUnit, inventoryValue, unit
)

/** Вес снаряда равен результату (штанга в кг при результате в кг) — отдельно не вводится. */
val ExerciseConfig.isLoadedImplement: Boolean get() = RecordsEngine.isLoadedImplement(inventoryUnit, unit)

val ExerciseConfig.isRunUp: Boolean get() = RunUp.isExercise(name) || TripleJump.isExercise(name)

/** Выполнение упражнения из справочника в форме тренировки. */
fun Exercise.toInput(): ExerciseResultInput = ExerciseResultInput(
    exerciseId = id,
    category = categoryName,
    exerciseName = name,
    result = 0.0,
    unit = defaultUnit,
    reps = 10,
    isSingleLeg = isSingleLeg,
    legSide = legSide,
    inventoryName = inventoryName,
    inventoryUnit = inventoryUnit,
    inventoryValue = if (RecordsEngine.isLoadedImplement(inventoryUnit, defaultUnit)) null else inventoryValue,
    inSpikes = inSpikes,
    runUp = if (RunUp.isExercise(name) || TripleJump.isExercise(name)) emptyList() else null,
    titleLayout = titleLayout
)

/** Новое выполнение тройного прыжка выбранного варианта: попытки с результатом и разбегом. */
fun TripleVariant.toInput(): ExerciseResultInput = ExerciseResultInput(
    exerciseId = 0, exerciseName = name, result = 0.0, unit = ResultUnit.M, inSpikes = inSpikes, runUp = emptyList()
)

/** Новое выполнение по параметрам из конструктора; [exerciseId] = 0 — упражнение найдётся по варианту при сохранении. */
fun ExerciseConfig.toInput(exerciseId: Long = 0): ExerciseResultInput = ExerciseResultInput(
    exerciseId = exerciseId,
    category = category,
    exerciseName = name,
    result = 0.0,
    unit = unit,
    reps = 10,
    isSingleLeg = isSingleLeg,
    legSide = if (isSingleLeg) legSide else null,
    inventoryName = inventoryName,
    inventoryUnit = inventoryUnit,
    inventoryValue = if (isLoadedImplement) null else inventoryValue,
    inSpikes = inSpikes,
    runUp = if (isRunUp) emptyList() else null,
    titleLayout = titleLayout
)

/** Упражнение справочника как конфигурация конструктора. */
fun Exercise.toConfig(): ExerciseConfig = ExerciseConfig(
    name = name,
    category = categoryName ?: com.example.diarytripeljump.data.ExerciseKinds.OTHER,
    isSingleLeg = isSingleLeg,
    legSide = legSide,
    inventoryName = inventoryName,
    inventoryUnit = inventoryUnit,
    inventoryValue = inventoryValue,
    inSpikes = inSpikes,
    unit = defaultUnit,
    titleLayout = titleLayout
)

/** Параметры выполнения как конфигурация конструктора (для правки упражнения прямо в тренировке). */
fun ExerciseResultInput.toConfig(category: String): ExerciseConfig = ExerciseConfig(
    name = exerciseName,
    category = category,
    isSingleLeg = isSingleLeg,
    legSide = legSide,
    inventoryName = inventoryName,
    inventoryUnit = inventoryUnit,
    inventoryValue = inventoryValue,
    inSpikes = inSpikes,
    unit = unit,
    titleLayout = titleLayout
)

/** Выполнение с параметрами из конструктора; результаты попыток сохраняются. */
fun ExerciseResultInput.withConfig(cfg: ExerciseConfig, exerciseId: Long = this.exerciseId): ExerciseResultInput = copy(
    exerciseId = exerciseId,
    category = cfg.category,
    exerciseName = cfg.name,
    unit = cfg.unit,
    isSingleLeg = cfg.isSingleLeg,
    legSide = if (cfg.isSingleLeg) cfg.legSide else null,
    inventoryName = cfg.inventoryName,
    inventoryUnit = cfg.inventoryUnit,
    inventoryValue = if (cfg.isLoadedImplement) null else cfg.inventoryValue,
    inSpikes = cfg.inSpikes,
    runUp = if (cfg.isRunUp) runUp ?: emptyList() else null,
    titleLayout = cfg.titleLayout,
    result = if (cfg.unit == ResultUnit.NONE) 0.0 else result,
    setResults = if (cfg.unit == ResultUnit.NONE) emptyList() else setResults,
    strengthMode = strengthMode.takeIf { cfg.unit == ResultUnit.KG },
    isTimed = if (cfg.unit == ResultUnit.NONE) false else isTimed
)
