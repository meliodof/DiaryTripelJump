package com.example.diarytripeljump.ui.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.ui.components.*

internal val IssueFilterSaver = listSaver<IssueFilter, Any>(
    save = { listOf(it.query, it.kind?.name.orEmpty(), it.favorites, it.closed, it.order.name) },
    restore = { values ->
        IssueFilter(values[0] as String, IssueKind.entries.find { it.name == values[1] },
            values[2] as Boolean, values[3] as Boolean,
            IssueOrder.entries.find { it.name == values[4] } ?: IssueOrder.PRIORITY)
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IssueFilters(
    rows: List<IssueRow>, filter: IssueFilter, matches: Int, change: (IssueFilter) -> Unit
) {
    val closed = rows.count { it.issue.closedOn != null }
    val states = listOf("Открытые · " + (rows.size - closed), "Закрытые · " + closed)
    val kinds = IssueKind.entries.filter { kind -> kind == filter.kind || rows.any { it.issue.kind == kind } }
    Column(Modifier.fillMaxWidth().coachTarget("correction.filters")) {
        DiarySearchField(filter.query, { change(filter.copy(query = it)) }, "Проблема или упражнение")
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DropdownFilterChip(states.first(), states, if (filter.closed) 1 else 0,
                { change(filter.copy(closed = it == 1)) })
            ToggleChip("Избранное", filter.favorites, { change(filter.copy(favorites = !filter.favorites)) })
            DropdownFilterChip("Вид", listOf("Все виды") + kinds.map { it.label },
                kinds.indexOfFirst { it == filter.kind } + 1,
                { change(filter.copy(kind = kinds.getOrNull(it - 1))) })
            DropdownFilterChip(IssueOrder.PRIORITY.label, IssueOrder.entries.map { it.label },
                filter.order.ordinal, { change(filter.copy(order = IssueOrder.entries[it])) })
        }
        if (filter.query.isNotBlank() || filter.kind != null || filter.favorites) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (filter.favorites) "В избранном" else "Найдено") + " · " + matches,
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = { change(IssueFilter(closed = filter.closed, order = filter.order)) }) {
                    Text("Сбросить фильтры")
                }
            }
        }
    }
}

private fun CorrectionIssue.durationLabel(today: Long): String {
    val days = elapsedDays(today)
    val duration = "$days " + DiaryAssistant.plural(days, "день", "дня", "дней")
    return when {
        closedOn != null -> "Закрыта " + correctionDate(closedOn) +
            if (days == 0) " · в день появления" else " · была открыта " + duration
        days == 0 -> "Впервые замечена сегодня"
        else -> "Замечена " + correctionDate(firstSeen) + " · " + duration
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IssueHeader(
    row: IssueRow, today: Long, update: (CorrectionIssue) -> Unit, hide: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val issue = row.issue
    val confirm = LocalConfirm.current
    Column(verticalArrangement = CardTextSpacing) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(issue.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            FavoriteButton(issue.favorite, { update(issue.copy(favorite = !issue.favorite)) })
            if (issue.closedOn == null) {
                OverflowMenu(buildList {
                    add(MenuAction("Закрыть проблему", Icons.Default.Check) {
                        val message = if (row.onControl)
                            "Контроль завершится. Разбор останется в «Закрытых». Записи дневника сохранятся."
                        else "Разбор останется в «Закрытых». Оттуда проблему можно открыть снова."
                        confirm.ask("Закрыть проблему?", message, "Закрыть", false) { update(issue.close(today)) }
                    })
                    if (!row.onControl) add(MenuAction("Временно скрыть", Icons.Default.VisibilityOff, onClick = hide))
                }, contentDescription = "Действия с проблемой")
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically) {
            if (issue.title != issue.kind.label) {
                StatusPill(issue.kind.label, cs.onSecondaryContainer, cs.secondaryContainer)
            }
            val priorities = listOf(IssuePriority.NORMAL, IssuePriority.HIGH, IssuePriority.LOW)
            val names = priorities.map { it.label + " важность" }
            DropdownFilterChip(names.first(), names, priorities.indexOf(issue.priority),
                { update(issue.copy(priority = priorities[it])) })
        }
        Text(issue.durationLabel(today), style = MaterialTheme.typography.labelMedium, color = cs.primary)
    }
}
