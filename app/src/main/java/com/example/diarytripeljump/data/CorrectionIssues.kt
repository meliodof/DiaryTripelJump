package com.example.diarytripeljump.data

import java.text.Collator
import java.util.Locale
import java.util.TimeZone

internal enum class IssueKind(val label: String) {
    RECOVERY("Восстановление"), RUN_UP("Разбег"), SPEED("Бег"), JUMP("Прыжки"),
    STRENGTH("Силовые"), TRANSFER("Сила и результат"), COMPETITION("Старты"), OTHER("Другие")
}

internal enum class IssuePriority(val label: String) {
    HIGH("Высокая"), NORMAL("Обычная"), LOW("Низкая")
}

internal enum class IssueOrder(val label: String) {
    PRIORITY("По важности"), NAME("А → Я"), REVERSE_NAME("Я → А"),
    OLDEST("Сначала давние"), NEWEST("Сначала новые")
}

internal fun CorrectionPlan.issueKind(): IssueKind = story?.kind ?: when {
    id == START_REALIZATION -> IssueKind.COMPETITION
    id.startsWith("wellbeing:") -> IssueKind.RECOVERY
    id.startsWith("series:") || id.startsWith("foul:") || id.startsWith("spread:") -> IssueKind.RUN_UP
    id.startsWith(StrengthMode.MAXIMUM.prefix) || unit == "кг" -> IssueKind.STRENGTH
    unit == "сек" && lower -> IssueKind.SPEED
    unit in listOf("м", "см") && ExerciseKinds.JUMP in ExerciseKinds.suggest(title) -> IssueKind.JUMP
    else -> IssueKind.OTHER
}

// Один и тот же показатель может участвовать в разных разборах. У каждого старта своя карточка.
internal val CorrectionPlan.issueKey: String
    get() = issueKind().name + ":" + id + (story?.competitionId?.let { ":$it" } ?: "")

internal data class CorrectionIssue(
    val title: String,
    val plan: CorrectionPlan,
    val firstSeen: Long = plan.day,
    val priority: IssuePriority = IssuePriority.NORMAL,
    val favorite: Boolean = false,
    val closedOn: Long? = null,
    val reopened: Boolean = false,
    val facts: List<Pair<String, String>> = emptyList()
) {
    val kind get() = plan.issueKind()
    val key get() = plan.issueKey
    val saved get() = favorite || priority != IssuePriority.NORMAL || closedOn != null || reopened

    fun close(today: Long) = copy(closedOn = maxOf(today, firstSeen), reopened = false)
    fun reopen() = copy(closedOn = null, reopened = true)

    // Число прошедших календарных дней с первого показа, с учётом перевода часов.
    fun elapsedDays(today: Long): Int {
        val zone = TimeZone.getDefault()
        fun localDay(time: Long) = (time + zone.getOffset(time)) / 86_400_000L
        return (localDay(closedOn ?: today) - localDay(firstSeen)).toInt().coerceAtLeast(0)
    }
}

internal data class IssueRow(
    val issue: CorrectionIssue,
    val tip: CorrectionAdvice? = null,
    val onControl: Boolean = false
)

/** Закрытая карточка хранит первоначальный разбор. Текущий контроль сохраняет свой базовый замер. */
internal fun correctionIssues(
    advice: List<CorrectionAdvice>, control: CorrectionPlan?, history: Map<String, CorrectionIssue>
): List<IssueRow> {
    val rows = linkedMapOf<String, IssueRow>()
    for (tip in advice) {
        val plan = tip.control
        val old = history[plan.issueKey]
        if (old?.closedOn != null) continue
        val issue = old?.copy(title = tip.title, plan = plan, facts = tip.facts)
            ?: CorrectionIssue(tip.title, plan, facts = tip.facts)
        rows[issue.key] = IssueRow(issue, tip)
    }
    if (control != null) {
        val key = control.issueKey
        val current = rows[key]?.issue
        val previous = history[key] ?: current
        val facts = listOfNotNull(previous, current).firstOrNull { it.plan == control }?.facts.orEmpty()
        val issue = previous?.copy(plan = control, closedOn = null, facts = facts)
            ?: CorrectionIssue(control.title, control)
        rows[key] = IssueRow(issue, onControl = true)
    }
    // Не выдаём старую рекомендацию за актуальную. Архив и личные отметки остаются доступны.
    for (issue in history.values) {
        if (issue.saved && issue.key !in rows) rows[issue.key] = IssueRow(issue)
    }
    return rows.values.toList()
}

internal data class IssueFilter(
    val query: String = "",
    val kind: IssueKind? = null,
    val favorites: Boolean = false,
    val closed: Boolean = false,
    val order: IssueOrder = IssueOrder.PRIORITY
) {
    private fun String.normalized() = lowercase().replace('ё', 'е')

    fun applyTo(rows: List<IssueRow>): List<IssueRow> {
        val words = query.normalized().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val collator = Collator.getInstance(Locale("ru")).apply { strength = Collator.PRIMARY }
        val alphabet = Comparator<IssueRow> { a, b -> collator.compare(a.issue.title, b.issue.title) }
        val sort: Comparator<IssueRow> = when (order) {
            IssueOrder.PRIORITY -> compareBy<IssueRow> { it.issue.priority }
            IssueOrder.NAME -> alphabet
            IssueOrder.REVERSE_NAME -> alphabet.reversed()
            IssueOrder.OLDEST -> compareBy { it.issue.firstSeen }
            IssueOrder.NEWEST -> compareByDescending { it.issue.firstSeen }
        }
        return rows.filter { row ->
            val issue = row.issue
            (issue.closedOn != null) == closed && (!favorites || issue.favorite) &&
                (kind == null || kind == issue.kind) && (words.isEmpty() || run {
                    val plan = issue.plan
                    val text = listOfNotNull(issue.title, issue.kind.label, plan.title, plan.story?.context,
                        plan.story?.effect, plan.story?.hypothesis, plan.action,
                        plan.story?.check, issue.facts.joinToString(" ") { it.first }).joinToString(" ").normalized()
                    words.all { it in text }
                })
        }.sortedWith(compareByDescending<IssueRow> { it.onControl }
            .then(sort).then(alphabet).thenBy { it.issue.key })
    }
}
