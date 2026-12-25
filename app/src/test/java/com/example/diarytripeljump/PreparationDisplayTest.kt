package com.example.diarytripeljump

import com.example.diarytripeljump.ui.shared.WellbeingDraft

import com.example.diarytripeljump.data.DailyWellbeing
import com.example.diarytripeljump.data.preparationValue
import org.junit.Assert.assertEquals
import org.junit.Test

class PreparationDisplayTest {
    @Test fun fixedHundredths() {
        assertEquals("14,10", preparationValue(14.1, "м"))
        assertEquals("3,60", preparationValue(3.6, "сек"))
        assertEquals("0,01", preparationValue(0.009, "с"))
        assertEquals("0,00", preparationValue(0.0, "м"))
    }

    @Test fun onlyChangedDaysStillInScheduleAreSaved() {
        val draft = WellbeingDraft()
        val first = DailyWellbeing(1L, 3, 4)
        val second = DailyWellbeing(2L, 5, null)
        draft.update(first)
        draft.update(second)
        assertEquals(listOf(first), draft.forDates(listOf(1L, 1L)))
        assertEquals(listOf(first, second), draft.forDates(listOf(1L, 2L)))
        assertEquals(emptyList<DailyWellbeing>(), draft.forDates(listOf(3L)))
    }
}
