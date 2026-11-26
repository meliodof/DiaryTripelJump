package com.example.diarytripeljump

import com.example.diarytripeljump.data.ChartData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Расчёты для вида графиков на экране «Визуализация»: деления шкалы, плавная линия, итог за период, даты. */
class ChartLookTest {

    @Test
    fun niceTicks_roundSteps() {
        // тройной в метрах: деления через 0,25 м (13,5 · 13,75 · 14 · 14,25), а не через 0,235
        val t = ChartData.niceTicks(13.37, 14.31, 5)
        assertTrue(t.size in 4..7)
        val step = t[1] - t[0]
        assertTrue(listOf(0.1, 0.2, 0.25, 0.5).any { kotlin.math.abs(it - step) < 1e-9 })
        assertTrue(t.first() >= 13.37 - 1e-9 && t.last() <= 14.31 + 1e-9)
        // присед в кг: круглые десятки
        assertEquals(listOf(100.0, 120.0, 140.0, 160.0), ChartData.niceTicks(95.0, 165.0, 5))
    }

    @Test
    fun monotoneSlopes_noOvershoot() {
        // ровный участок и экстремум: наклон 0, линия не выходит за значения точек
        val m = ChartData.monotoneSlopes(floatArrayOf(0f, 1f, 2f, 3f), floatArrayOf(5f, 5f, 8f, 6f))
        assertEquals(0f, m[1], 1e-6f)          // на ровном участке без горба
        assertEquals(0f, m[2], 1e-6f)          // в вершине касательная горизонтальна
        // растущий ряд — наклоны неотрицательны
        val up = ChartData.monotoneSlopes(floatArrayOf(0f, 1f, 2f, 4f), floatArrayOf(1f, 2f, 4f, 4.5f))
        assertTrue(up.all { it >= 0f })
    }

    @Test
    fun summary_directionRespectsLowerIsBetter() {
        val jump = ChartData.summary(listOf(13.2, 13.5, 13.62), lowerIsBetter = false)!!
        assertEquals(13.62, jump.last, 1e-9)
        assertEquals(0.42, jump.change, 1e-9)
        assertEquals(true, jump.improved)
        assertNotNull(jump.changePercent)
        // бег: время уменьшилось — это улучшение
        val run = ChartData.summary(listOf(7.4, 7.2), lowerIsBetter = true)!!
        assertEquals(true, run.improved)
        assertEquals(7.2, run.best, 1e-9)
        // одна точка — направления нет
        assertNull(ChartData.summary(listOf(10.0), false)!!.improved)
        assertNull(ChartData.summary(emptyList(), false))
    }

    @Test
    fun dateTicks_firstLastAndEven() {
        val dates = (1L..10L).toList()
        assertEquals(listOf(1L, 6L, 10L), ChartData.dateTicks(dates, 3))  // первая, середина, последняя
        assertEquals(listOf(1L, 2L), ChartData.dateTicks(listOf(2L, 1L, 2L), 5))
        assertFalse(ChartData.dateTicks(dates, 5).zipWithNext().any { (a, b) -> a >= b })
    }
}
