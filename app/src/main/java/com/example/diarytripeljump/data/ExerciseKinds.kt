package com.example.diarytripeljump.data

/** Виды для фильтров. Первый выбранный вид задаёт цвет карточки. */
object ExerciseKinds {
    const val RUN = "Беговое упражнение"
    const val TECH = "Упражнение на технику тройного прыжка"
    const val STRENGTH = "Силовое упражнение"
    const val JUMP = "Прыжковое упражнение"
    const val GPP = "Упражнение ОФП"
    const val OTHER = "Без вида"
    val options = listOf(RUN, TECH, STRENGTH, JUMP, GPP)
    const val separator = " · "
    private const val prefix = "Виды: "

    fun split(value: String?): List<String> = value.orEmpty().removePrefix(prefix).split(separator)
        .map { it.trim() }.filter { it.isNotEmpty() }.map {
            when (it) {
                "Беговые" -> RUN
                "Силовые" -> STRENGTH
                "Прыжковые" -> JUMP
                "ОФП" -> GPP
                else -> it
            }
        }.distinct()

    fun shortLabels(value: String): String = split(value).joinToString(separator) {
        when (it) {
            RUN -> "Бег"
            TECH -> "Техника тройного"
            STRENGTH -> "Сила"
            JUMP -> "Прыжки"
            GPP -> "ОФП"
            else -> it
        }
    }

    fun matches(value: String?, kind: String): Boolean {
        val kinds = split(value)
        return kind in kinds || (TripleJump.CATEGORY in kinds && kind in listOf(JUMP, TECH))
    }

    private val runningDistance = Regex("""^\d+\s*м(?:\s|$)""")

    private val bounds = Regex("""^(?:двойной|пятерной|пятискок|десятерной|десятискок|пятерный|десятерный|с места)(?:\s|$)""")

    fun suggest(name: String, inventory: String? = null): List<String> {
        val n = name.trim().lowercase().replace('ё', 'е')
        val hurdle = "барьер" in n || inventory.orEmpty().contains("барьер", true)
        val jumping = bounds.containsMatchIn(n) || listOf("прыж", "прыг", "многоскок", "тройной").any { it in n }
        return when {
            n.startsWith("бег") || n.startsWith("спринт") || n.startsWith("ускорен") || runningDistance.containsMatchIn(n) -> listOf(RUN)
            (jumping || hurdle) && ("в шаге" in n || "через шаг" in n || "тройной" in n) -> listOf(JUMP, TECH)
            jumping -> listOf(JUMP)
            RunUp.isExercise(name) -> listOf(TECH)
            listOf("присед", "штанг", "жим", "тяга").any { it in n } -> listOf(STRENGTH)
            listOf("пресс", "планка", "подтягив", "метание", "бросок ядра").any { it in n } -> listOf(GPP)
            else -> emptyList()
        }
    }

    fun stored(value: String): String = prefix + value.removePrefix(prefix)
    fun display(ex: Exercise): String {
        val raw = ex.categoryName.orEmpty()
        if (raw.startsWith(prefix) && raw != stored(OTHER) && raw != prefix) return raw.removePrefix(prefix)
        if (raw == TripleJump.CATEGORY) return raw
        val suggested = suggest(ex.name, ex.inventoryName)
        if (raw.removePrefix(prefix).isBlank() || raw.removePrefix(prefix) == OTHER || raw == "Пользовательские" ||
            (suggested == listOf(JUMP, TECH) && split(raw).size == 1 &&
                (ex.name.contains("барьер", true) || ex.inventoryName.orEmpty().contains("барьер", true))))
            return suggested.joinToString(separator).ifBlank { OTHER }
        return split(raw).joinToString(separator)
    }
}
