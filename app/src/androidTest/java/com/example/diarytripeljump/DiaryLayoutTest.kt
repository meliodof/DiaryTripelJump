package com.example.diarytripeljump

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.CorrectionIssue
import com.example.diarytripeljump.data.CorrectionPlan
import com.example.diarytripeljump.data.CorrectionSteps
import com.example.diarytripeljump.data.IssuePriority
import com.example.diarytripeljump.data.IssueRow
import com.example.diarytripeljump.data.SeasonStats
import com.example.diarytripeljump.ui.analytics.AdviceSteps
import com.example.diarytripeljump.ui.analytics.IssueHeader
import com.example.diarytripeljump.ui.components.ConfirmHost
import com.example.diarytripeljump.ui.home.SeasonStatsRow
import com.example.diarytripeljump.ui.theme.DiaryTripelJumpTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DiaryLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun seasonLabelsFitOnCompactScreen() = checkSeason(320, 1f)

    @Test fun seasonLabelsFitWithLargeText() = checkSeason(288, 1.6f)

    private fun checkSeason(width: Int, scale: Float) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = scale)
            CompositionLocalProvider(LocalDensity provides density) {
                DiaryTripelJumpTheme {
                    Column(Modifier.width(width.dp).verticalScroll(rememberScrollState())) {
                        SeasonStatsRow(SeasonStats(2026, 12, 215, 3, 7, 14.11, 13.78), {}, {}, {})
                    }
                }
            }
        }
        for (label in listOf("Стартов", "Тренировок", "Лучший, м", "215")) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get -> get(layouts) }
            val result = layouts.single()
            assertEquals(label, 1, result.lineCount)
            assertFalse(label, result.hasVisualOverflow)
        }
    }

    @Test fun issueActionsKeepPersonalMarksAndRequireConfirmationToClose() {
        val day = 1_800_000_000_000L
        val plan = CorrectionPlan("rec:30", "Бег 30 м", "сек", true, 3.9, day, "Проверить")
        val issue = mutableStateOf(CorrectionIssue(plan.title, plan))
        compose.setContent {
            DiaryTripelJumpTheme {
                ConfirmHost {
                    Column(Modifier.width(288.dp)) {
                        IssueHeader(IssueRow(issue.value), day, { issue.value = it }, {})
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("В избранное").performClick()
        compose.onNodeWithText("Обычная важность").performClick()
        compose.onNodeWithText("Высокая важность").performClick()
        compose.onNodeWithContentDescription("Действия с проблемой").performClick()
        compose.onNodeWithText("Закрыть проблему").performClick()
        compose.runOnIdle { assertEquals(null, issue.value.closedOn) }
        compose.onNodeWithText("Закрыть").performClick()
        compose.runOnIdle {
            assertEquals(day, issue.value.closedOn)
            assertTrue(issue.value.favorite)
            assertEquals(IssuePriority.HIGH, issue.value.priority)
        }
    }

    @Test fun adviceShowsSeparateSectionsInReadingOrder() {
        compose.setContent {
            DiaryTripelJumpTheme {
                AdviceSteps(CorrectionSteps("Время выросло", "Возможна смена покрытия", "Сверьте покрытие"))
            }
        }
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val labels = listOf("Проблема", "Время выросло", "Возможная причина", "Возможна смена покрытия",
            "Что делать", "Сверьте покрытие")
        labels.zipWithNext().forEach { (first, second) ->
            assertTrue("$first → $second", bounds(first).bottom < bounds(second).top)
        }
    }
}
