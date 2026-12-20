package com.example.diarytripeljump.data

import java.util.Calendar

/** Фаза соревнования относительно сегодняшнего дня. */
enum class CompetitionPhase { UPCOMING, CURRENT, PAST }

/** Дни личных выступлений, а не все дни проведения турнира. */
fun Competition.performanceDates(): List<Long> = buildList {
    if (hasQualification) qualificationDate?.let { add(it) }
    if (!hasQualification || qualifiedForFinal) finalDate?.let { add(it) }
    if (isEmpty()) add(date)
}.map(::startOfDay).distinct().sorted()

/** Пустое время допустимо: расписание может быть ещё неизвестно. */
fun competitionScheduleError(
    periodStart: Long,
    periodEnd: Long,
    qualificationDate: Long?,
    qualificationTime: String?,
    finalDate: Long?,
    finalTime: String?
): String? {
    val start = startOfDay(periodStart)
    val end = startOfDay(periodEnd)
    val qualification = qualificationDate?.let(::startOfDay)
    val final = finalDate?.let(::startOfDay)
    val timePattern = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")
    fun validTime(value: String?) = value.isNullOrBlank() || timePattern.matches(value.trim())
    return when {
        end < start -> "Окончание периода не может быть раньше его начала"
        qualification != null && qualification !in start..end -> "Дата квалификации должна входить в период соревнований"
        final != null && final !in start..end -> "Дата выступления должна входить в период соревнований"
        qualification != null && !validTime(qualificationTime) -> "Время квалификации: введите часы и минуты, например 09:30"
        final != null && !validTime(finalTime) -> "Время выступления: введите часы и минуты, например 14:30"
        qualification != null && final != null && final < qualification -> "Финал не может быть раньше квалификации"
        qualification != null && qualification == final &&
            !qualificationTime.isNullOrBlank() && !finalTime.isNullOrBlank() &&
            finalTime.trim() < qualificationTime.trim() -> "Время финала не может быть раньше квалификации"
        else -> null
    }
}

fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * Автоматическое определение раздела по периоду соревнования:
 * будущий период — «Предстоящие», текущий день внутри периода — «Текущие», завершённый период — «Прошедшие».
 * Пропущенные и отменённые старты всегда попадают в «Прошедшие».
 */
fun Competition.phase(todayStart: Long = startOfDay(System.currentTimeMillis())): CompetitionPhase {
    if (status == CompetitionStatus.SKIPPED || status == CompetitionStatus.CANCELLED) return CompetitionPhase.PAST
    val day = startOfDay(periodStartDate ?: date)
    val endDay = startOfDay(periodEndDate ?: date)
    return when {
        day > todayStart -> CompetitionPhase.UPCOMING
        endDay >= todayStart -> CompetitionPhase.CURRENT
        else -> CompetitionPhase.PAST
    }
}

data class CompetitionAttempt(val date: Long, val value: Double, val index: Int, val qualification: Boolean) {
    val key get() = if (qualification) AttemptNotes.qualificationKey(index) else AttemptNotes.finalKey(index)
}

fun Competition.datedAttempts(today: Long): List<CompetitionAttempt> {
    if (status == CompetitionStatus.SKIPPED || status == CompetitionStatus.CANCELLED ||
        !TripleJump.isClassicCompetitionEvent(eventType)) return emptyList()
    fun stage(raw: String?, day: Long, qualification: Boolean): List<CompetitionAttempt> {
        if (startOfDay(day) > today) return emptyList()
        val text = raw.orEmpty().trim()
        // Старые записи разделяли попытки точкой с запятой и использовали десятичную запятую.
        val tokens = when {
            ';' in text -> text.split(';')
            Regex("[0-9]+,[0-9]{1,2}").matches(text) -> listOf(text)
            else -> text.split(',')
        }
        return tokens.mapIndexedNotNull { i, token ->
            token.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.let {
                CompetitionAttempt(day, it, i, qualification)
            }
        }
    }
    return stage(qualificationAttemptsJson, qualificationDate ?: date, true) +
        stage(attemptsJson, finalDate ?: date, false)
}
