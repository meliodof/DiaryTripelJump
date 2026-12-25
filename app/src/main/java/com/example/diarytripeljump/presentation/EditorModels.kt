package com.example.diarytripeljump.presentation

import com.example.diarytripeljump.data.*

/** Параметры упражнения, задаваемые в справочнике. */
data class ExerciseConfig(
    val name: String,
    val category: String,
    val isSingleLeg: Boolean,
    val legSide: String?,
    val inventoryName: String?,
    val inventoryUnit: ResultUnit?,
    val inventoryValue: Double?,
    val inSpikes: Boolean = false,
    /** В чём измеряется результат: от неё зависит, является ли снаряд «нагружаемым» (штанга при результате в кг). */
    val unit: ResultUnit = ResultUnit.KG,
    /** Где в названии стоят нога, снаряд и шиповки; null — автоматически. */
    val titleLayout: String? = null
)

/** Что отслеживается: вес или рост. */
enum class BodyKind(val title: String, val unit: String, val resultUnit: ResultUnit) {
    WEIGHT("Вес", "кг", ResultUnit.KG),
    HEIGHT("Рост", "см", ResultUnit.CM);

    fun of(m: BodyMeasurement): Double? = if (this == WEIGHT) m.weightKg else m.heightCm
}

/** Действия со справочником инвентаря: одни и те же в каталоге, тренировке и рекордах. */
data class InventoryActions(
    val add: (name: String, unit: ResultUnit?) -> Unit = { _, _ -> },
    val update: (item: InventoryItem, name: String, unit: ResultUnit?) -> Unit = { _, _, _ -> },
    val delete: (item: InventoryItem) -> Unit = {}
)
