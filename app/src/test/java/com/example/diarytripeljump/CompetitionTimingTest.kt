package com.example.diarytripeljump

import com.example.diarytripeljump.data.*
import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class CompetitionTimingTest {
    private fun day(day: Int, hour: Int = 0): Long = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.NOVEMBER, day, hour, 0)
    }.timeInMillis

    @Test fun periodIncludesBothBoundaryDays() {
        val competition = Competition(name = "Старт", date = day(23), periodStartDate = day(20), periodEndDate = day(24))
        assertEquals(CompetitionPhase.UPCOMING, competition.phase(day(19)))
        assertEquals(CompetitionPhase.CURRENT, competition.phase(day(20)))
        assertEquals(CompetitionPhase.CURRENT, competition.phase(day(24)))
        assertEquals(CompetitionPhase.PAST, competition.phase(day(25)))
    }

    @Test fun legacyCompetitionKeepsItsSingleDay() {
        val competition = Competition(name = "Старый старт", date = day(20, 15), eventTime = "15:00")
        assertEquals(CompetitionPhase.CURRENT, competition.phase(day(20)))
        assertEquals(CompetitionPhase.PAST, competition.phase(day(21)))
        assertEquals(listOf(day(20)), competition.performanceDates())
    }

    @Test fun cancelledAndSkippedPeriodsStayInHistory() {
        val competition = Competition(name = "Старт", date = day(25), periodStartDate = day(20), periodEndDate = day(28))
        for (status in listOf(CompetitionStatus.CANCELLED, CompetitionStatus.SKIPPED)) {
            assertEquals(CompetitionPhase.PAST, competition.copy(status = status).phase(day(21)))
        }
    }

    @Test fun calendarShowsOnlyPersonalPerformanceDays() {
        val competition = Competition(name = "Старт", date = day(23), hasQualification = true,
            periodStartDate = day(20), periodEndDate = day(25), qualificationDate = day(21), finalDate = day(23))
        assertEquals(listOf(day(21), day(23)), competition.performanceDates())
        assertEquals(listOf(day(21)), competition.copy(qualifiedForFinal = false).performanceDates())
        assertEquals(listOf(day(21)), competition.copy(finalDate = day(21, 18)).performanceDates())
    }

    @Test fun singleDayAndUnknownTimesAreAllowed() {
        assertNull(competitionScheduleError(day(20), day(20), day(20), "", day(20), null))
        assertNull(competitionScheduleError(day(20), day(25), null, null, day(24), "14:30"))
        assertNull(competitionScheduleError(day(20), day(25), day(21), "10:00", null, null))
    }

    @Test fun rejectsReversedPeriodAndDatesOutsideIt() {
        assertNotNull(competitionScheduleError(day(25), day(20), null, null, day(22), null))
        assertNotNull(competitionScheduleError(day(20), day(25), day(19), null, day(25), null))
        assertNotNull(competitionScheduleError(day(20), day(25), day(20), null, day(26), null))
        assertNull(competitionScheduleError(day(20), day(25), day(20), null, day(25), null))
    }

    @Test fun finalCannotPrecedeQualification() {
        assertNotNull(competitionScheduleError(day(20), day(25), day(23), null, day(22), null))
        assertNotNull(competitionScheduleError(day(20), day(25), day(23), "14:00", day(23), "09:00"))
        assertNull(competitionScheduleError(day(20), day(25), day(23), "14:00", day(24), "09:00"))
    }

    @Test fun timeUsesValid24HourClock() {
        for (invalid in listOf("24:00", "12:60", "9:00", "12345", "::", "ab:cd")) {
            assertNotNull(invalid, competitionScheduleError(day(20), day(20), null, null, day(20), invalid))
        }
        for (valid in listOf("00:00", "09:00", "23:59")) {
            assertNull(competitionScheduleError(day(20), day(20), null, null, day(20), valid))
        }
    }
}
