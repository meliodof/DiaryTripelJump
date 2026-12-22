package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiarySelectionTest {
    @Test fun levelFollowsNameUntilOverridden() {
        val event = Competition(name = "Чемпионат Самарской области")
        assertEquals("Областной", event.levelLabel())
        assertEquals("Городской", event.copy(name = "Первенство г. Самары").levelLabel())
        assertEquals("Всероссийский", event.copy(name = "Кубок России в г. Самаре").levelLabel())
        assertEquals("Международный", event.copy(name = "ЧЕМПИОНАТ МИРА").levelLabel())
        assertEquals("Городской", event.copy(levelOverride = "Городской").levelLabel())
        assertNull(event.copy(name = "Мемориал памяти тренера").levelLabel())
    }

    @Test fun customLabelPreservesBlockPositionsAndCanBeCleared() {
        val layout = TitleGrammar.withTitle("A2E", "  Прыжки через шаг  ")
        assertEquals("Прыжки через шаг", TitleGrammar.compose("Прыжки", false, null,
            true, "Барьеры", "", layout))
        assertEquals("A2E", TitleGrammar.withTitle(layout, null))
        assertNull(TitleGrammar.withTitle("AAA", " "))
    }

    @Test fun customRangeIncludesFirstDayAndExcludesStart() {
        val day = 86_400_000L
        val end = startOfDay(1_780_000_000_000L)
        val begin = end - 3 * day
        val sprint = AnalyticsSeries("run", "30 м", "с", SeriesGroup.EXERCISE, true,
            listOf(SeriesSample(begin - 1, listOf(3.0)), SeriesSample(begin, listOf(4.0)),
                SeriesSample(end - 1, listOf(3.8)), SeriesSample(end, listOf(3.5))))
        val start = StartWithResult(Competition(name = "Старт", date = end), 14.2)
        val report = PrepAnalysis.build(start, 6, emptyList(), emptyList(), listOf(sprint), begin, end)
        assertEquals(3, report.days)
        assertEquals(4.0, report.metrics.single().start, 0.001)
        assertEquals(3.8, report.metrics.single().end, 0.001)
        assertEquals(3.8, PrepAnalysis.bestInPeriod(sprint, begin, end)!!, 0.001)
        assertEquals(4.0, PrepAnalysis.bestInPeriod(sprint.copy(lowerIsBetter = false), begin, end)!!, 0.001)
        assertNull(PrepAnalysis.bestInPeriod(sprint, begin + 1, end - 1))
    }
}
