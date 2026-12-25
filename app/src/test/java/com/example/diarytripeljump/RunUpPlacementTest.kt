package com.example.diarytripeljump

import com.example.diarytripeljump.ui.analytics.binFor
import com.example.diarytripeljump.ui.analytics.heatBins
import com.example.diarytripeljump.ui.analytics.heatColor
import com.example.diarytripeljump.ui.analytics.placeCounts
import com.example.diarytripeljump.ui.analytics.toeZ

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тепловая карта на 3D-виде «Попадания на разбеге»: где пятно и насколько оно тёплое. */
class RunUpPlacementTest {

    @Test
    fun alongTrack_exactlyEnteredFeet() {
        assertEquals(0.13f, toeZ(0.0), 1e-6f)                 // попал — носок на бруске
        assertEquals(0.20f + 0.30f, toeZ(1.0), 1e-6f)         // заступ на стопу — за линией заступа
        assertEquals(-0.45f, toeZ(-1.5), 1e-6f)               // недоступ полторы стопы — до бруска
    }

    @Test
    fun counts_onePlaceOnePrint() {
        // три попытки в бруске, одна — заступ на стопу: два отпечатка, без разброса
        assertEquals(mapOf(0.0 to 3, 1.0 to 1), placeCounts(listOf(0.0, 0.0, 0.0, 1.0)))
    }

    @Test
    fun bins_eachCountUpToSix() {
        val bins = heatBins(4)
        assertEquals(listOf("1", "2", "3", "4"), bins.map { it.label })
        assertEquals(0f, bins.binFor(1).level, 1e-6f)          // реже всего — синий
        assertEquals(1f, bins.binFor(4).level, 1e-6f)          // чаще всего — красный
        assertEquals(listOf("1"), heatBins(1).map { it.label })
        assertTrue(heatBins(0).isEmpty())
    }

    @Test
    fun bins_rangesWhenMany_scaleWithScope() {
        // за месяц в самое частое место 10 попаданий — 5 ступеней диапазонами, без пропусков и наложений
        val bins = heatBins(10)
        assertEquals(listOf("1–3", "4–5", "6", "7–8", "9–10"), bins.map { it.label })
        (1..10).forEach { n -> assertEquals(1, bins.count { n in it.from..it.to }) }
        assertEquals("9–10", bins.binFor(10).label)
        // за всё время шкала другая: та же тройка попаданий уже «холоднее»
        assertTrue(heatBins(30).binFor(3).level < heatBins(4).binFor(3).level)
    }

    @Test
    fun heatColor_coldToHot() {
        val cold = heatColor(0f); val hot = heatColor(1f)
        assertTrue(cold.blue > cold.red)
        assertTrue(hot.red > hot.blue)
    }
}
