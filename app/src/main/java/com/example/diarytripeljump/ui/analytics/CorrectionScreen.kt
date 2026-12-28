package com.example.diarytripeljump.ui.analytics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.presentation.DiaryViewModel
import com.example.diarytripeljump.ui.competitions.EditCompetitionDialog
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.EmptyState
import com.example.diarytripeljump.ui.components.IconBadge
import com.example.diarytripeljump.ui.components.LocalConfirm
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.ui.components.rememberTabMotion
import com.example.diarytripeljump.ui.components.StatusPill
import com.example.diarytripeljump.ui.components.rememberTodayStart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AdviceLink(val label: String, val open: () -> Unit)

internal fun correctionDate(day: Long) = SimpleDateFormat("d MMM yy", Locale("ru")).format(Date(day))

@Composable
internal fun CorrectionScreen(
    viewModel: DiaryViewModel, onBack: () -> Unit, onOpenSeries: (Long) -> Unit
) {
    val sessions = viewModel.allTrainingsWithExercises.collectAsState().value
    val starts = viewModel.allCompetitions.collectAsState().value
    val ratings = viewModel.wellbeing.collectAsState().value
    val plan = viewModel.correctionPlan.collectAsState().value
    val history by viewModel.issueHistory.collectAsState()
    var filter by rememberSaveable(stateSaver = IssueFilterSaver) { mutableStateOf(IssueFilter()) }
    val today = rememberTodayStart()
    val report by produceState<CorrectionReport?>(null, sessions, ratings, starts, plan, today) {
        value = withContext(Dispatchers.Default) {
            correctionReport(sessions, ratings, starts, System.currentTimeMillis(), plan)
        }
    }
    var hiddenAdvice by rememberSaveable(today) { mutableStateOf(listOf<String>()) }
    var hiddenMetrics by rememberSaveable(today) { mutableStateOf(listOf<String>()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var graphId by rememberSaveable { mutableStateOf<String?>(null) }
    var competitionId by rememberSaveable { mutableStateOf<Long?>(null) }
    val adviceList = rememberLazyListState()
    val metricList = rememberLazyListState()
    val motion = rememberTabMotion(tab)
    fun accept(selection: CorrectionPlan) {
        filter = IssueFilter(order = filter.order)
        hiddenAdvice = hiddenAdvice - selection.issueKey
        viewModel.setCorrectionPlan(selection)
        tab = 0
        adviceList.requestScrollToItem(0)
    }
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AnalyticsHeader("Коррекция", HelpTopic.F_CORRECTION, "correction.help", onBack)
        val data = report
        if (data == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }
        competitionId?.let { id ->
            starts.firstOrNull { it.id == id }?.let { competition ->
                EditCompetitionDialog(competition, viewModel) { competitionId = null }
            }
        }
        data.signals.firstOrNull { it.plan.id == graphId }?.let { signal ->
            val periods = remember(data.first, data.today) {
                val middle = offsetDate(data.today, -14)
                listOf(MetricPeriod(data.first, middle), MetricPeriod(middle, offsetDate(data.today, 1)))
            }
            MetricDetailsDialog(signal.series, periods, emptyList(), cs.primary, emptyList(),
                correction = signal, onDismiss = { graphId = null })
        }
        fun source(selection: CorrectionPlan): AdviceLink? {
            val rowId = selection.story?.seriesRowId
            val startId = selection.story?.competitionId
            return when {
                rowId != null -> if (sessions.any { session -> session.exerciseResults.any { it.id == rowId } })
                    AdviceLink("Показать разбег") { onOpenSeries(rowId) } else null
                startId != null -> if (starts.any { it.id == startId })
                    AdviceLink("Открыть старт") { competitionId = startId } else null
                data.signals.any { it.plan.id == selection.id } ->
                    AdviceLink("График и записи") { graphId = selection.id }
                else -> null
            }
        }
        // Фиксируем первый показ независимо от поиска, порядка и прокрутки.
        LaunchedEffect(data.advice, plan) { viewModel.observeIssues(data.advice) }
        val rows = remember(data.advice, plan, history, hiddenAdvice) {
            correctionIssues(data.advice, plan, history).filter {
                it.onControl || it.issue.closedOn != null || it.issue.key !in hiddenAdvice
            }
        }
        val matches = remember(rows, filter) {
            filter.applyTo(rows)
        }
        val visible = data.signals.filter { it.plan.id !in hiddenMetrics }
        SegmentedControl(listOf("Советы", "Показатели"), tab, onSelect = { tab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        LazyColumn(Modifier.fillMaxSize().then(motion), state = if (tab == 0) adviceList else metricList,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 0) {
                item(key = "filters") {
                    IssueFilters(rows, filter, matches.size) { filter = it }
                }
                if (matches.isEmpty()) item(key = "empty") {
                    val comparable = data.signals.any { it.previous != null }
                    when {
                        filter.favorites || filter.kind != null || filter.query.isNotBlank() ->
                            EmptyState(Icons.Default.Tune, "Совпадений нет",
                                "Измените запрос или сбросьте фильтры.")
                        filter.closed -> EmptyState(Icons.Default.Check, "Закрытых проблем пока нет",
                            "В меню карточки выберите «Закрыть проблему», чтобы сохранить разбор здесь.")
                        hiddenAdvice.isNotEmpty() -> EmptyState(Icons.Default.VisibilityOff, "Советы скрыты",
                            "Верните скрытые карточки, чтобы снова увидеть рекомендации.")
                        data.advice.isNotEmpty() -> EmptyState(Icons.Default.Check, "Все проблемы закрыты",
                            "Чтобы вернуться к разбору, выберите «Закрытые».",
                            actionLabel = "Открыть архив", onAction = { filter = filter.copy(closed = true) })
                        comparable -> AppCard {
                            Box(Modifier.fillMaxWidth().padding(12.dp)) {
                                AdviceStep(Icons.Default.BarChart, cs.secondary, "Сейчас",
                                    "За 30 дней заметного ухудшения нет. Сопоставимых показателей — " +
                                        data.signals.count { it.previous != null } + ".")
                            }
                        }
                        else -> EmptyState(Icons.Default.BarChart, "Пока мало данных",
                            "Сравниваем два отрезка по 15 дней. В каждом нужны два дня с одним упражнением. Для разбега запишите четыре попытки подряд с одной отметки.")
                    }
                }
                items(matches, key = { "issue:" + it.issue.key }) { row ->
                    val issue = row.issue
                    val accent = issue.priority == IssuePriority.HIGH && issue.closedOn == null
                    AppCard(Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, if (accent) cs.primary else cs.outlineVariant.copy(alpha = 0.72f))) {
                        Column(Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            IssueHeader(row, today, viewModel::updateIssue) {
                                hiddenAdvice = hiddenAdvice + issue.key
                            }
                            when {
                                row.onControl -> ControlBody(issue, data.followUp, source(issue.plan)) {
                                    viewModel.setCorrectionPlan(null)
                                }
                                row.tip != null -> AdviceBody(row.tip, plan == null, source(issue.plan)) {
                                    accept(issue.plan)
                                }
                                else -> SavedIssueBody(issue) {
                                    viewModel.updateIssue(issue.reopen())
                                    filter = IssueFilter(order = filter.order)
                                    adviceList.requestScrollToItem(0)
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "summary") { CorrectionSummary(data) }
                items(visible, key = { "signal:" + it.plan.id }) { signal ->
                    SignalCard(signal, canStart = plan == null, accept = { accept(signal.plan) },
                        showChart = { graphId = signal.plan.id },
                        dismiss = { hiddenMetrics = hiddenMetrics + signal.plan.id })
                }
            }
            val hidden = when {
                tab != 0 -> hiddenMetrics
                filter.closed -> emptyList()
                else -> hiddenAdvice
            }
            if (hidden.isNotEmpty()) item(key = "restore") {
                TextButton(onClick = {
                    if (tab == 0) hiddenAdvice = emptyList() else hiddenMetrics = emptyList()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Вернуть скрытые · " + hidden.size)
                }
            }
        }
    }
}

@Composable
private fun AdviceBody(tip: CorrectionAdvice, canStart: Boolean, source: AdviceLink?, accept: () -> Unit) {
    var details by rememberSaveable(tip.target.id) { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Text(tip.context, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    AdviceSteps(tip.steps)
    Disclosure("Данные и проверка", details) { details = !details }
    AnimatedVisibility(visible = details) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CorrectionFacts(tip.facts)
            if (tip.seriesRowId == null && tip.target.id != START_REALIZATION) {
                Text("Стрелка показывает переход от первых 15 дней к последним. Для результатов и оценок берём медиану за каждый отрезок.",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Text("Как проверить", style = MaterialTheme.typography.titleSmall)
            Text(tip.check, style = MaterialTheme.typography.bodyMedium)
            Text("Показатель для контроля — «${tip.target.title}».",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
    source?.let { SourceButton(it) }
    if (canStart) Button(onClick = accept, modifier = Modifier.fillMaxWidth()) {
        Text("Взять на контроль")
    }
}

@Composable
private fun SavedIssueBody(issue: CorrectionIssue, reopen: () -> Unit) {
    if (issue.closedOn == null) {
        Text("В текущем отчёте этой проблемы нет. Сохранён разбор от " + correctionDate(issue.plan.day) + ".",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PlanExplanation(issue.plan)
    if (issue.facts.isNotEmpty()) {
        var details by rememberSaveable(issue.key) { mutableStateOf(false) }
        Disclosure("Данные на момент разбора", details) { details = !details }
        if (details) CorrectionFacts(issue.facts)
    }
    if (issue.closedOn != null) {
        OutlinedButton(onClick = reopen, modifier = Modifier.fillMaxWidth()) { Text("Открыть снова") }
    }
}

@Composable
private fun SourceButton(source: AdviceLink) {
    OutlinedButton(onClick = source.open, modifier = Modifier.fillMaxWidth()) { Text(source.label) }
}

@Composable
private fun CorrectionFacts(facts: List<Pair<String, String>>) {
    if (facts.isEmpty()) return
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            facts.forEach { (label, value) -> Fact(label, value) }
        }
    }
}

@Composable
internal fun AdviceSteps(steps: CorrectionSteps) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdviceStep(Icons.Default.BarChart, cs.error, "Проблема", steps.problem)
        val label = if ('\n' in steps.cause) "Возможные причины" else "Возможная причина"
        AdviceStep(Icons.Default.Lightbulb, cs.tertiary, label, steps.cause)
        AdviceStep(Icons.Default.Tune, cs.primary, "Что делать", steps.action)
    }
}

@Composable
private fun AdviceStep(icon: ImageVector, tint: Color, label: String, description: String) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.medium, color = tint.copy(alpha = 0.09f), contentColor = cs.onSurface) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconBadge(icon, tint, size = 28.dp, iconSize = 17.dp)
                Text(label, style = MaterialTheme.typography.titleMedium)
            }
            description.lineSequence().filter { it.isNotBlank() }.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun CorrectionSummary(data: CorrectionReport) {
    var details by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val top = data.currentTop
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("За 30 дней", style = MaterialTheme.typography.titleLarge)
            Text(correctionDate(data.first) + " — " + correctionDate(data.today),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            if (top.size == 3) {
                PeriodValueTile("Ориентир с полного разбега", metres(top.average()), Modifier.fillMaxWidth())
                if (data.jumpDays == 1) Text("Все три попытки с одного дня. Повторите контроль на другой тренировке.",
                    style = MaterialTheme.typography.bodySmall)
            } else Text("До ориентира с полного разбега не хватает зачётных попыток — " + (3 - top.size) + ".",
                style = MaterialTheme.typography.bodyMedium)
            Disclosure("Нагрузка и последний старт", details) { details = !details }
            if (details) {
                Text("Завершённые тренировки", style = MaterialTheme.typography.titleSmall)
                PeriodValues("Первые 15 дней", data.load.earlier.toString(), "Последние 15 дней", data.load.recent.toString())
                data.load.minutes?.let { (before, after) ->
                    Fact("Время тренировок", "$before → $after мин")
                }
                data.volumes.forEach { (name, before, after) ->
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    PeriodValues("Первые 15 дней", before?.let { formatNumber(it) + " кг" } ?: "—",
                        "Последние 15 дней", after?.let { formatNumber(it) + " кг" } ?: "—")
                }
                if (top.isNotEmpty()) Fact("Лучшие попытки", top.joinToString(" · ") { metres(it) })
                data.preparation?.let { ref ->
                    Text("За неделю до старта", style = MaterialTheme.typography.titleSmall)
                    Text("Лучший старт с записями подготовки — " + ref.best.competition.name +
                        " · " + metres(ref.best.result), style = MaterialTheme.typography.bodyMedium)
                    PeriodValues("Перед лучшим", ref.sessionsBeforeBest.toString(), "Последние 7 дней", ref.current.toString())
                    Text("Медиана числа занятий за неделю до старта — " + formatNumber(ref.typical) +
                        ". Учтено стартов с записями — " + ref.starts + ". Это ориентир, а не целевая нагрузка.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                val start = data.lastStart
                val review = data.review
                if (start == null || review == null) Text("Нет стартов с зачётным результатом.")
                else {
                    Text("Последний старт", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    Text(start.competition.name, style = MaterialTheme.typography.titleMedium)
                    Text(correctionDate(start.resultDate), style = MaterialTheme.typography.bodySmall)
                    PeriodValues("До старта", review.potential?.let { metres(it) } ?: "—", "Результат", metres(start.result))
                    review.realization?.let {
                        Fact("Реализация", String.format(Locale("ru"), "%.1f %%", it))
                    }
                    if (review.days == 1 && review.potential != null) Text("Ориентир получен по одному дню.",
                        style = MaterialTheme.typography.bodySmall)
                    Text("Для старта берём среднее трёх лучших зачётных попыток с полного разбега за 30 дней до соревнования.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SignalCard(
    signal: CorrectionSignal, canStart: Boolean, accept: () -> Unit, showChart: () -> Unit, dismiss: () -> Unit
) {
    val plan = signal.plan
    var open by rememberSaveable(plan.id) { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    AppCard {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(signal.status, if (signal.attention) cs.onTertiaryContainer else cs.onSecondaryContainer,
                if (signal.attention) cs.tertiaryContainer else cs.secondaryContainer)
            Disclosure(plan.title, open) { open = !open }
            PeriodValues("Первые 15 дней", signal.previous?.let { plan.display(it) } ?: "—",
                "Последние 15 дней", plan.display(plan.baseline))
            if (open) {
                OutlinedButton(onClick = showChart, modifier = Modifier.fillMaxWidth()) { Text("График и записи") }
                Text("Как рассчитано", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                Text(signal.reason, style = MaterialTheme.typography.bodyMedium)
                Text("Дней с данными — " + signal.earlierDays + " и " + signal.recentDays +
                    ". Показана медиана за каждый отрезок, где есть хотя бы два дня.",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                if (canStart) {
                    Button(onClick = accept, modifier = Modifier.fillMaxWidth()) { Text("Взять на контроль") }
                    Text("Сравним с первыми тремя днями, когда вы снова запишете этот показатель.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text("Скрыть") }
            }
        }
    }
}

@Composable
private fun PlanExplanation(plan: CorrectionPlan) {
    val story = plan.story
    if (story != null) {
        Text(story.context, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        AdviceSteps(CorrectionSteps(problem = story.effect, cause = story.hypothesis, action = plan.action))
        Text("Как проверить", style = MaterialTheme.typography.titleSmall)
        Text(story.check, style = MaterialTheme.typography.bodyMedium)
    } else {
        Text(plan.action, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ControlBody(
    issue: CorrectionIssue, days: List<Pair<Long, Double>>, source: AdviceLink?, finish: () -> Unit
) {
    val plan = issue.plan
    val start = plan.id == START_REALIZATION
    val required = if (start) 1 else 3
    val result = days.takeIf { it.size == required }?.map { it.second }?.correctionMedian()
    val confirm = LocalConfirm.current
    Text("На контроле · " + days.size + " из " + required, style = MaterialTheme.typography.titleMedium)
    if (issue.title != plan.title) Text(plan.title, style = MaterialTheme.typography.titleSmall)
    PlanExplanation(plan)
    PeriodValues("До проверки", plan.display(plan.baseline), "После", result?.let { plan.display(it) } ?: "—")
    if (result == null) {
        val note = when {
            start -> "Ждём следующий старт с тремя зачётными прыжками минимум за два тренировочных дня в предшествующие 30 дней."
            plan.id.startsWith("series:") -> "Нужны три дня с сериями от четырёх разбегов с одной отметки после " + correctionDate(plan.day) + "."
            else -> "Учитываем первые три дня с этим показателем после " + correctionDate(plan.day) + "."
        }
        Text(note, style = MaterialTheme.typography.bodySmall)
    } else {
        val delta = result - plan.baseline
        Text(when {
            abs(delta) < 1e-9 -> "Показатель не изменился"
            (delta < 0) == plan.lower -> "Показатель улучшился"
            else -> "Показатель ухудшился"
        }, style = MaterialTheme.typography.titleMedium)
    }
    days.forEach { (day, value) -> Fact(correctionDate(day), plan.display(value)) }
    source?.let { SourceButton(it) }
    OutlinedButton(onClick = {
        confirm.ask("Завершить контроль?", "Проверка остановится. Если проблема ещё актуальна, она останется в «Советах». Записи дневника сохранятся.",
            "Завершить", false, finish)
    }, modifier = Modifier.fillMaxWidth()) {
        Text(if (result == null) "Остановить контроль" else "Завершить контроль")
    }
}
