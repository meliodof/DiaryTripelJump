package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class CorrectionIssuesTest {
    private val today = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, 30)
    }.timeInMillis

    private val sprint = CorrectionPlan("rec:30", "Бег 30 м", "сек", true, 3.9, today, "Сверьте замер")

    private fun tip(plan: CorrectionPlan = sprint, kind: IssueKind = plan.issueKind(), start: Long? = null) =
        CorrectionAdvice(plan.title, "Декабрь", listOf("Жим лёжа" to "85 кг"), "Условия",
            "Изменение", "Сверьте замер", "Повторите", plan, competitionId = start, kind = kind)

    @Test fun searchIncludesExercisesAndCombinesAllFilters() {
        val combined = tip(kind = IssueKind.TRANSFER).copy(title = "Сила и скорость")
        val issue = CorrectionIssue(combined.title, combined.control, favorite = true)
        val rows = correctionIssues(listOf(combined), null, mapOf(issue.key to issue))
        val filter = IssueFilter("  ЛЕЖА  бег ", IssueKind.TRANSFER, favorites = true)
        assertEquals(combined, filter.applyTo(rows).single().tip)
        assertTrue(filter.copy(kind = IssueKind.SPEED).applyTo(rows).isEmpty())
        assertTrue(filter.copy(closed = true).applyTo(rows).isEmpty())
        assertTrue(filter.copy(query = "бег 60").applyTo(rows).isEmpty())
        assertTrue(filter.applyTo(correctionIssues(listOf(combined), null, emptyMap())).isEmpty())
    }

    @Test fun priorityAlphabetAndFirstAppearanceHaveIndependentOrders() {
        fun item(name: String, priority: IssuePriority, age: Int) = IssueRow(CorrectionIssue(
            name, sprint.copy(id = "rec:" + name), firstSeen = offsetDate(today, -age), priority = priority))
        val run = item("Бег", IssuePriority.NORMAL, 3)
        val jump = item("Прыжки", IssuePriority.HIGH, 1)
        val strength = item("Сила", IssuePriority.LOW, 6)
        val rows = listOf(strength, run, jump)
        fun ordered(order: IssueOrder) = IssueFilter(order = order).applyTo(rows)
        assertEquals(listOf(jump, run, strength), ordered(IssueOrder.PRIORITY))
        assertEquals(listOf(run, jump, strength), ordered(IssueOrder.NAME))
        assertEquals(listOf(strength, jump, run), ordered(IssueOrder.REVERSE_NAME))
        assertEquals(listOf(strength, run, jump), ordered(IssueOrder.OLDEST))
        assertEquals(listOf(jump, run, strength), ordered(IssueOrder.NEWEST))
        val pinned = strength.copy(onControl = true)
        assertEquals(pinned, IssueFilter().applyTo(listOf(run, pinned, jump)).first())
    }

    @Test fun archiveFreezesDatesAndFactsAndReopeningUsesFreshData() {
        val initial = correctionIssues(listOf(tip()), null, emptyMap()).single().issue
            .copy(favorite = true, priority = IssuePriority.HIGH)
        val later = offsetDate(today, 8)
        val fresh = tip(sprint.copy(day = later, baseline = 4.0)).copy(facts = listOf("Новые" to "90 кг"))
        val closed = initial.close(offsetDate(today, 2))
        val history = mapOf(closed.key to closed)
        val rows = correctionIssues(listOf(fresh), null, history)
        assertTrue(IssueFilter().applyTo(rows).isEmpty())
        val archived = IssueFilter(query = "лёжа", closed = true).applyTo(rows).single().issue
        assertEquals(initial.plan, archived.plan)
        assertEquals(2, archived.elapsedDays(later))
        assertEquals(0, initial.elapsedDays(offsetDate(today, -1)))
        assertEquals(archived, correctionIssues(emptyList(), null, history).single().issue)
        val reopened = mapOf(closed.key to closed.reopen())
        assertNull(correctionIssues(emptyList(), null, reopened).single().tip)
        val active = correctionIssues(listOf(fresh), null, reopened).single().issue
        assertEquals(fresh.control, active.plan)
        assertEquals(fresh.facts, active.facts)
        assertNull(active.closedOn)
        assertEquals(8, active.elapsedDays(later))
        assertTrue(active.favorite)
        assertEquals(IssuePriority.HIGH, active.priority)
    }

    @Test fun closingOneProblemDoesNotMaskAnotherWithTheSameTargetOrANewCompetition() {
        val recovery = tip(kind = IssueKind.RECOVERY)
        val first = tip(sprint.copy(id = START_REALIZATION), start = 21L)
        val second = first.copy(competitionId = 22L)
        val history = correctionIssues(listOf(recovery, first), null, emptyMap())
            .associate { it.issue.key to it.issue.close(today) }
        val rows = correctionIssues(listOf(tip(), recovery, second), null, history)
        assertEquals(setOf(IssueKind.SPEED, IssueKind.COMPETITION),
            IssueFilter().applyTo(rows).map { it.issue.kind }.toSet())
        assertEquals(2, IssueFilter(closed = true).applyTo(rows).size)
        assertTrue(rows.any { it.tip == second })
    }

    @Test fun controlKeepsItsOriginalSnapshotWithoutDuplicatingTheCurrentAdvice() {
        val initial = correctionIssues(listOf(tip()), null, emptyMap()).single().issue
        val incoming = tip(sprint.copy(day = offsetDate(today, 3), baseline = 4.1))
            .copy(facts = listOf("Другой замер" to "4,1 сек"))
        val history = mapOf(initial.key to initial)
        val row = correctionIssues(listOf(incoming), initial.plan, history).single()
        assertTrue(row.onControl)
        assertEquals(initial, row.issue)
        assertTrue(correctionIssues(emptyList(), null, history).isEmpty())
        assertEquals(incoming, correctionIssues(listOf(incoming), null, history).single().tip)
    }

    @Test fun aSavedProblemDoesNotPretendToHaveCurrentData() {
        val issue = correctionIssues(listOf(tip()), null, emptyMap()).single().issue
        val favorite = issue.copy(favorite = true)
        val saved = correctionIssues(emptyList(), null, mapOf(favorite.key to favorite)).single()
        assertNull(saved.tip)
        assertFalse(saved.onControl)
        assertEquals(favorite, saved.issue)
        assertTrue(correctionIssues(emptyList(), null, mapOf(issue.key to issue)).isEmpty())
        assertEquals(issue.firstSeen, correctionIssues(listOf(tip(sprint.copy(day = offsetDate(today, 1)))),
            null, mapOf(favorite.key to favorite)).single().issue.firstSeen)
    }

    @Test fun kindsFollowTheMeasurementAndNotJustTheName() {
        assertEquals(IssueKind.RUN_UP, sprint.copy(id = "series:spread:Бег").issueKind())
        assertEquals(IssueKind.STRENGTH, sprint.copy(unit = "кг").issueKind())
        assertEquals(IssueKind.JUMP, sprint.copy(unit = "м", title = "Тройной с места").issueKind())
        assertEquals(IssueKind.RECOVERY, sprint.copy(id = "wellbeing:mental").issueKind())
    }
}
