package com.example.diarytripeljump.ui.analytics

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.presentation.DiaryViewModel
import com.example.diarytripeljump.ui.training.exerciseCategoryColor

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import com.example.diarytripeljump.data.SeriesGroup
import com.example.diarytripeljump.data.baseExerciseId
import com.example.diarytripeljump.data.isVolumeSeries
import com.example.diarytripeljump.data.startOfDay
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import com.example.diarytripeljump.ui.theme.readableOn
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import com.example.diarytripeljump.ui.components.AppDatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.HelpTopic
import com.example.diarytripeljump.data.PrepAnalysis
import com.example.diarytripeljump.data.PrepMetric
import com.example.diarytripeljump.data.PeriodStats
import com.example.diarytripeljump.data.AnalyticsSeries
import com.example.diarytripeljump.data.ExerciseKinds
import com.example.diarytripeljump.data.TripleJump
import com.example.diarytripeljump.data.RecordsEngine
import com.example.diarytripeljump.data.performanceDates
import com.example.diarytripeljump.data.datedAttempts
import com.example.diarytripeljump.data.levelLabel
import com.example.diarytripeljump.ui.components.PositionHandle
import com.example.diarytripeljump.ui.components.PositionGroup
import com.example.diarytripeljump.ui.components.positionTarget
import com.example.diarytripeljump.ui.components.SegmentedControl
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import com.example.diarytripeljump.data.StartWithResult
import com.example.diarytripeljump.data.preparationValue
import com.example.diarytripeljump.data.formatNumber
import com.example.diarytripeljump.data.formatTrainingDuration
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.coachTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val Better = Color(0xFF1F9D61)
private fun day(millis: Long) = SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(Date(millis))
private fun startLabel(s: StartWithResult) = "${s.competition.name} · ${day(s.resultDate)} · ${preparationValue(s.result, "м")} м"

private fun shiftDay(date: Long, days: Int): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = startOfDay(date)
    add(java.util.Calendar.DAY_OF_MONTH, days)
}.timeInMillis

private data class ComparisonWindow(val id: Long, val limit: Long)

@Composable
fun PreparationScreen(viewModel: DiaryViewModel, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val trainings by viewModel.allTrainingsWithExercises.collectAsState()
    val competitions by viewModel.allCompetitions.collectAsState()
    val series by viewModel.analyticsSeries.collectAsState()
    val now = remember(trainings, competitions) { System.currentTimeMillis() }
    val starts = remember(competitions, now) { PrepAnalysis.starts(competitions, now) }
    var ids by rememberSaveable { mutableStateOf(listOf<Long>()) }
    val metricIds by viewModel.comparisonMetrics.collectAsState()
    var showLoad by rememberSaveable { mutableStateOf(false) }
    var beginnings by rememberSaveable { mutableStateOf(hashMapOf<Long, Long>()) }
    var endings by rememberSaveable { mutableStateOf(hashMapOf<Long, Long>()) }
    var byStart by rememberSaveable { mutableStateOf(false) }
    val exercises by viewModel.allExercises.collectAsState()
    val groups = remember(exercises) {
        exercises.groupBy { e ->
            "rec:" + RecordsEngine.exerciseRecordKey(e.name.trim(), e.isSingleLeg, e.legSide, e.defaultUnit, e.inSpikes,
                RecordsEngine.recordInventory(e.inventoryName, e.inventoryUnit, e.inventoryValue, e.defaultUnit))
        }.mapValues { (_, variants) -> variants.flatMap { ExerciseKinds.split(ExerciseKinds.display(it)) }.distinct() }
    }
    var choosing by remember { mutableStateOf(false) }
    var choosingMetrics by remember { mutableStateOf(false) }
    val selected = remember(starts, ids) {
        val byId = starts.associateBy { it.competition.id }
        ids.mapNotNull { byId[it] }.ifEmpty { starts.take(2) }
    }
    var reverseDates by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val available = remember(series) {
        PrepAnalysis.comparisonSeries(series)
    }
    fun kindsFor(metric: AnalyticsSeries) = groups[metric.id.baseExerciseId()].orEmpty()
        .filterNot { it == ExerciseKinds.OTHER || it == "Пользовательские" }
        .ifEmpty { ExerciseKinds.suggest(metric.title) }
    val metrics = remember(available, metricIds) {
        val byId = available.associateBy { it.id }
        metricIds?.mapNotNull { byId[it] } ?: available
    }
    val tomorrow = shiftDay(now, 1)
    val tabMotion = com.example.diarytripeljump.ui.components.rememberTabMotion(if (byStart) 1 else 0)
    val windows = if (byStart) selected.map { event ->
        val limit = minOf(startOfDay(event.resultDate), event.competition.performanceDates().first())
        ComparisonWindow(event.competition.id, limit)
    } else listOf(ComparisonWindow(-1L, tomorrow), ComparisonWindow(-2L, tomorrow))
        .let { if (reverseDates) it.reversed() else it }
    val reports = remember(windows, beginnings, endings, trainings, competitions, metrics, now) {
        windows.map { window ->
            val defaultEnd = if (window.id == -1L) shiftDay(tomorrow, -30) else window.limit
            val end = endings[window.id]?.takeIf { it <= window.limit } ?: defaultEnd
            val begin = beginnings[window.id]?.takeIf { it < end }
                ?: shiftDay(end, if (byStart) -7 * PrepAnalysis.DEFAULT_WEEKS else -30)
            PrepAnalysis.period(begin, end, trainings, competitions, metrics, now)
        }
    }
    val shownMetrics = remember(metrics, reports, metricIds) {
        if (metricIds != null) metrics else metrics.filter { metric ->
            reports.any { report -> metric.samples.any { it.date in report.from until report.to && it.values.isNotEmpty() } }
        }
    }
    val order = metricIds ?: shownMetrics.map { it.id }
    fun moveWindow(index: Int, target: Int) {
        if (byStart) {
            val updated = selected.map { it.competition.id }.toMutableList()
            updated.add(target, updated.removeAt(index))
            ids = updated
        } else reverseDates = !reverseDates
    }
    if (choosing) SelectionDialog("Соревнования", starts, selected, ::startLabel,
        { choosing = false }) { list -> ids = list.map { it.competition.id }; choosing = false }
    if (choosingMetrics) SelectionDialog("Показатели", available, shownMetrics,
        { listOfNotNull(it.title, PrepAnalysis.jumpSource(it), it.unit).joinToString(" · ") }, { choosingMetrics = false }, groups = { metric ->
            if (metric.group == SeriesGroup.START) listOf(TripleJump.CATEGORY)
            else if (metric.group != SeriesGroup.EXERCISE) listOf(metric.group.label)
            else {
                val kinds = kindsFor(metric)
                val sections = kinds.flatMap { kind ->
                    if (kind == TripleJump.CATEGORY) listOf(ExerciseKinds.TECH, ExerciseKinds.JUMP) else listOf(kind)
                }.ifEmpty { listOf("Другие упражнения") }.map { ExerciseKinds.shortLabels(it) }.distinct()
                if (PrepAnalysis.jumpSource(metric) == null) sections else (sections + TripleJump.CATEGORY).distinct()
            }
        }) { list ->
        viewModel.selectComparisonMetrics(list.map { it.id })
        choosingMetrics = false
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        AnalyticsHeader("Сравнение периодов", HelpTopic.F_PREPARATION, "prep.help", onBack)
        PositionGroup {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "mode") {
                    SegmentedControl(listOf("По датам", "Старты"), if (byStart) 1 else 0,
                        { byStart = it == 1 }, Modifier.coachTarget("prep.mode"))
                }
                if (byStart) {
                    if (starts.isEmpty()) {
                        item { Text("Добавьте результат тройного прыжка в соревнованиях.") }
                        return@LazyColumn
                    }
                    item {
                        OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth().then(tabMotion).coachTarget("prep.start")) {
                            Text("Выбрать соревнования · " + selected.size)
                        }
                    }
                    item(key = "competitions") { androidx.compose.foundation.layout.Box(tabMotion.animateItem()) { CompetitionComparison(selected, now, ::moveWindow) } }
                }
                item(key = "ranges") {
                    AppCard(modifier = Modifier.animateItem().then(tabMotion).coachTarget("prep.weeks")) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = CardTextSpacing) {
                            if (byStart) Text("Даты подготовки", style = MaterialTheme.typography.titleSmall)
                            PositionGroup {
                                windows.forEachIndexed { index, window ->
                                    DateRangeRow(reports[index], window, index, windows.size, { moveWindow(index, it) },
                                        { beginnings = HashMap(beginnings).apply { put(window.id, it) } },
                                        { endings = HashMap(endings).apply { put(window.id, shiftDay(it, 1)) } })
                                }
                            }
                            Disclosure("Нагрузка", showLoad) { showLoad = !showLoad }
                            if (showLoad) reports.forEachIndexed { index, report ->
                                Text("Период " + (index + 1), style = MaterialTheme.typography.titleSmall)
                                LoadDetails(report)
                            }
                        }
                    }
                }
                item(key = "picker") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Показатели", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { choosingMetrics = true }, enabled = available.isNotEmpty(),
                            modifier = Modifier.coachTarget("prep.metrics")) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("Выбрать")
                        }
                    }
                }
                if (shownMetrics.isEmpty()) {
                    item { Text(if (available.isEmpty()) "Пока нет результатов для сравнения."
                        else "Нажмите «Выбрать», чтобы добавить показатели.", color = cs.onSurfaceVariant) }
                }
                itemsIndexed(shownMetrics, key = { _, metric -> metric.id }) { index, metric ->
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    var showDetails by rememberSaveable { mutableStateOf(false) }
                    val values = remember(metric, reports) {
                        reports.map { PrepAnalysis.bestInPeriod(metric, it.from, it.to) }
                    }
                    val category = kindsFor(metric).firstOrNull()
                    val source = if (metric.id.isVolumeSeries()) "Сумма за период" else PrepAnalysis.jumpSource(metric)
                    val accent = if (metric.group == SeriesGroup.START) cs.tertiary else exerciseCategoryColor(category, cs.primary)
                    if (showDetails && reports.isNotEmpty()) {
                        MetricDetailsDialog(metric, reports.map { MetricPeriod(it.from, it.to) }, available, accent,
                            if (byStart) selected.map { it.competition.name } else emptyList(),
                            onDismiss = { showDetails = false })
                    }
                    AppCard(modifier = Modifier.positionTarget(index).animateItem().then(tabMotion),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
                        containerColor = accent.copy(alpha = 0.065f).compositeOver(cs.surface),
                        onClick = { expanded = !expanded }) {
                        Column(Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PositionHandle(index, shownMetrics.size, onMove = { target ->
                                    val updated = order.toMutableList()
                                    val destination = updated.indexOf(shownMetrics[target].id)
                                    if (destination >= 0 && updated.remove(metric.id)) {
                                        updated.add(destination, metric.id)
                                        viewModel.selectComparisonMetrics(updated)
                                        if (listState.layoutInfo.visibleItemsInfo.none { it.key == shownMetrics[target].id }) {
                                            val first = listState.layoutInfo.visibleItemsInfo.find { it.key == metric.id }
                                            if (first != null) scope.launch { listState.scrollToItem(first.index - index + target) }
                                        }
                                    }
                                }, color = accent, label = "Показатель")
                                Column(Modifier.weight(1f).padding(horizontal = 6.dp), verticalArrangement = CardTextSpacing) {
                                    source?.let {
                                        Text(it, style = MaterialTheme.typography.labelMedium,
                                            color = if (metric.group == SeriesGroup.START) cs.tertiary else cs.onSurfaceVariant)
                                    }
                                    Text(metric.title, style = MaterialTheme.typography.titleMedium)
                                }
                                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    if (expanded) "Свернуть" else "Динамика")
                            }
                            val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) 1 else 2
                            values.chunked(columns).forEachIndexed { pair, results ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    results.forEachIndexed { column, value ->
                                        val period = pair * columns + column
                                        PeriodValueTile(
                                            "Период " + (period + 1),
                                            value?.let { preparationValue(it, metric.unit) + " " + metric.unit } ?: "—",
                                            Modifier.weight(1f)
                                        ) { showDetails = true }
                                    }
                                }
                            }
                            if (expanded) {
                                Text("Первая и последняя треть периода", style = MaterialTheme.typography.titleSmall)
                                reports.forEachIndexed { periodIndex, report ->
                                    PeriodBlock(periodIndex, MetricPeriod(report.from, report.to)) {
                                        val change = report.metrics.find { it.id == metric.id }
                                        if (change != null) MetricRow(change)
                                        else Text(
                                            if (values[periodIndex] == null) "Нет результатов за период"
                                            else "Для сравнения нужны записи в первой и последней трети.",
                                            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(onClick = { showDetails = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Подробнее по датам")
                                }
                                TextButton(onClick = { viewModel.selectComparisonMetrics(order.filterNot { it == metric.id }) },
                                    modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                    Text("Убрать из сравнения")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompetitionComparison(selected: List<StartWithResult>, now: Long, move: (Int, Int) -> Unit) {
    if (selected.isEmpty()) return
    val best = selected.maxOf { it.result }
    val cs = MaterialTheme.colorScheme
    PositionGroup {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            selected.forEachIndexed { index, event ->
                val competition = event.competition
                androidx.compose.runtime.key(competition.id) {
                    var details by rememberSaveable(competition.id) { mutableStateOf(false) }
                    val gap = best - event.result
                    AppCard(modifier = Modifier.fillMaxWidth().positionTarget(index)) {
                        Column(Modifier.padding(start = 10.dp, end = 14.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = CardTextSpacing) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PositionHandle(index, selected.size, { move(index, it) }, label = "Соревнование")
                                Disclosure(competition.name, details) { details = !details }
                            }
                            Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(shortDate(event.resultDate), Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = CardTextSpacing) {
                                        Text(preparationValue(event.result, "м") + " м",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (gap == 0.0) cs.primary else cs.onSurface)
                                        if (gap > 0) Text("−" + preparationValue(gap, "м") + " м",
                                            style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                    }
                                }
                            }
                            androidx.compose.animation.AnimatedVisibility(visible = details) {
                                Column(Modifier.fillMaxWidth().padding(start = 6.dp, top = 6.dp, end = 4.dp)) {
                                    val attempts = competition.datedAttempts(startOfDay(now))
                                    competition.levelLabel()?.let { Fact("Уровень", it) }
                                    competition.placement?.takeIf { it.isNotBlank() }?.let { Fact("Место", it) }
                                    if (competition.hasQualification || attempts.any { it.qualification }) {
                                        fun stage(qualifying: Boolean) = attempts.filter { it.qualification == qualifying }
                                            .maxOfOrNull { it.value }?.let { preparationValue(it, "м") + " м" } ?: "—"
                                        Fact("Квалификация", stage(true))
                                        Fact("Финал", stage(false))
                                    }
                                    Fact("Зачётных попыток", attempts.size.toString())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> SelectionDialog(title: String, options: List<T>, selected: List<T>, label: (T) -> String,
    dismiss: () -> Unit, groups: (T) -> List<String> = { listOf("") },
    allowEmpty: Boolean = false, searchable: Boolean = true, applySelection: (List<T>) -> Unit) {
    var draft by remember(options) { mutableStateOf(selected.toSet()) }
    var query by remember { mutableStateOf("") }
    var opened by remember { mutableStateOf<String?>(null) }
    val sections = remember(options, query, groups) {
        options.flatMap { option -> groups(option).map { it to option } }
            .filter { (group, option) -> group.contains(query.trim(), true) || label(option).contains(query.trim(), true) }
            .groupBy({ it.first }, { it.second }).toSortedMap()
    }
    val visible = sections.values.flatten().toSet()
    fun toggle(items: Collection<T>) {
        draft = if (draft.containsAll(items)) draft.subtract(items.toSet()) else draft.union(items)
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column {
            if (searchable) OutlinedTextField(query, { query = it }, label = { Text("Поиск") }, singleLine = true)
            if (allowEmpty && !searchable) {
                TextButton(onClick = { draft = emptySet() }, enabled = draft.isNotEmpty()) { Text("Снять все отметки") }
            } else TextButton(onClick = { toggle(visible) }, enabled = visible.isNotEmpty()) {
                Text(when {
                    visible.isEmpty() -> "Ничего не найдено"
                    draft.containsAll(visible) -> if (query.isBlank()) "Снять все отметки" else "Снять найденные"
                    query.isBlank() -> "Выбрать все"
                    else -> "Выбрать найденные"
                })
            }
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                sections.forEach { (group, members) ->
                    val open = group.isEmpty() || query.isNotBlank() || opened == group
                    if (group.isNotEmpty()) item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = draft.containsAll(members), onCheckedChange = { toggle(members) })
                            val title = group + " · " + members.count { it in draft } + "/" + members.size
                            if (query.isBlank()) Disclosure(title, open) { opened = if (open) null else group }
                            else Text(title, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    if (open) items(members) { option ->
                        val checked = option in draft
                        Row(Modifier.fillMaxWidth().toggleable(checked, role = androidx.compose.ui.semantics.Role.Checkbox) {
                            toggle(listOf(option))
                        }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked, onCheckedChange = null)
                            Text(label(option), Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
        }
    }, confirmButton = {
        TextButton(onClick = { applySelection(draft.toList()) }, enabled = allowEmpty || draft.isNotEmpty()) {
            Text(if (draft.isEmpty() && allowEmpty) "Без наложения" else "Применить · " + draft.size)
        }
    }, dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } })
}

private fun shortDate(date: Long) = SimpleDateFormat("dd.MM.yy", Locale("ru")).format(Date(date))

@Composable
internal fun Disclosure(label: String, open: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Свернуть" else "Раскрыть")
    }
}

@Composable
private fun DateRangeRow(p: PeriodStats, window: ComparisonWindow, index: Int, count: Int, move: (Int) -> Unit, from: (Long) -> Unit, through: (Long) -> Unit) {
    var picking by remember(window.id) { mutableStateOf<Boolean?>(null) }
    val last = shiftDay(p.to, -1)
    picking?.let { isFrom ->
        AppDatePickerDialog(if (isFrom) p.from else last, { picking = null },
            minMillis = if (isFrom) null else p.from,
            maxMillis = if (isFrom) last else shiftDay(window.limit, -1)) {
            picking = null
            if (isFrom) from(startOfDay(it)) else through(startOfDay(it))
        }
    }
    Row(Modifier.fillMaxWidth().positionTarget(index), verticalAlignment = Alignment.CenterVertically) {
        PositionHandle(index, count, move, label = "Период")
        TextButton(onClick = { picking = true }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
            Text(shortDate(p.from))
        }
        Text("—")
        TextButton(onClick = { picking = false }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
            Text(shortDate(last))
        }
    }
}

@Composable
private fun LoadDetails(p: PeriodStats) {
    Fact("Дней", p.days.toString())
    Fact("Тренировок", "${p.trainings} (${formatNumber((p.trainingsPerWeek * 10).roundToInt() / 10.0)} в неделю)")
    if (p.minutes > 0) Fact("Время", formatTrainingDuration(p.minutes))
    Fact("Объём", "${p.volume} ед. (${p.volumePerWeek.roundToInt()} в неделю)")
    if (p.skipped > 0) Fact("Пропусков", "${p.skipped}")
    if (p.runUpAttempts > 0) Fact("Разбег", "попал ${p.runUpHits} · заступ ${p.runUpFouls} · недоступ ${p.runUpShorts}")
}


@Composable
internal fun Fact(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth.value < 254f * scale
        if (stacked) {
            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalArrangement = CardTextSpacing) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleSmall)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

@Composable
internal fun PeriodValues(
    left: String, first: String, right: String, second: String,
    leftColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    rightColor: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 264.dp * scale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodValueTile(left, first, Modifier.fillMaxWidth(), leftColor)
                PeriodValueTile(right, second, Modifier.fillMaxWidth(), rightColor)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodValueTile(left, first, Modifier.weight(1f), leftColor)
                PeriodValueTile(right, second, Modifier.weight(1f), rightColor)
            }
        }
    }
}

@Composable
internal fun PeriodValueTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = CardTextSpacing) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
    val shape = MaterialTheme.shapes.medium
    if (onClick == null) Surface(modifier = modifier, shape = shape, color = color, content = content)
    else Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, content = content)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeriodBlock(
    index: Int,
    period: MetricPeriod,
    title: String? = null,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = themeColors().take(2) + SeriesColors
    val tint = colors[index % colors.size]
    AppCard(Modifier.fillMaxWidth(), containerColor = cs.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.small, color = tint.copy(alpha = 0.14f)) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(tint, CircleShape))
                        Text("Период " + (index + 1), style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                    }
                }
                Text(shortDate(period.from) + " — " + shortDate(shiftDay(period.to, -1)),
                    modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant)
            }
            if (!title.isNullOrBlank()) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricRow(m: PrepMetric) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text("${preparationValue(m.start, m.unit)} → ${preparationValue(m.end, m.unit)} ${m.unit}",
            style = MaterialTheme.typography.titleMedium)
        ChangeBadge(m.change, m.changePercent, m.unit, m.improved)
    }
}

@Composable
internal fun ChangeBadge(change: Double, percent: Double?, unit: String, improved: Boolean?) {
    val cs = MaterialTheme.colorScheme
    val tint = when (improved) { true -> Better; false -> cs.error; null -> cs.onSurfaceVariant }
    val fill = tint.copy(alpha = 0.14f).compositeOver(cs.surfaceContainerLow)
    val sign = if (change > 0) "+" else if (change < 0) "−" else ""
    Surface(shape = RoundedCornerShape(8.dp), color = fill) {
        Text(
            sign + preparationValue(abs(change), unit) + " " + unit +
                (percent?.let { " · " + sign + formatNumber((abs(it) * 10).roundToInt() / 10.0) + " %" } ?: ""),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = readableOn(tint, fill),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}
