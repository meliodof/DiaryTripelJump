package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.*
import org.junit.Test

class ExerciseKindsTest {
    @Test fun hurdleStepDrillMatchesBothKinds() {
        for (ex in listOf(
            Exercise(name = "Прыжки через барьер в шаге через шаг", categoryName = ExerciseKinds.STRENGTH),
            Exercise(name = "Прыжки через барьеры через шаг", categoryName = ExerciseKinds.STRENGTH),
            Exercise(name = "Прыжки в шаге через шаг", inventoryName = "Барьеры")
        )) {
            val kinds = ExerciseKinds.display(ex)
            assertTrue(ExerciseKinds.matches(kinds, ExerciseKinds.JUMP))
            assertTrue(ExerciseKinds.matches(kinds, ExerciseKinds.TECH))
            assertFalse(ExerciseKinds.matches(kinds, ExerciseKinds.STRENGTH))
        }
    }

    @Test fun savedSelectionTakesPriorityOverSuggestion() {
        val ex = Exercise(name = "Прыжки через барьер в шаге", categoryName = ExerciseKinds.stored(ExerciseKinds.TECH))
        assertEquals(ExerciseKinds.TECH, ExerciseKinds.display(ex))
        assertFalse(ExerciseKinds.matches(ExerciseKinds.display(ex), ExerciseKinds.JUMP))
        assertEquals(listOf(ExerciseKinds.RUN), ExerciseKinds.suggest("Бег через барьеры"))
        assertEquals(listOf(ExerciseKinds.RUN), ExerciseKinds.suggest("60 м"))
        assertFalse(ExerciseKinds.RUN in ExerciseKinds.suggest("Тройной с полного разбега"))
    }
}
