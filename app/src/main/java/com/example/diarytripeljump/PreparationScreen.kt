package com.example.diarytripeljump

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import com.example.diarytripeljump.data.SeriesGroup
import com.example.diarytripeljump.data.startOfDay
import com.example.diarytripeljump.ui.components.DateField
import com.example.diarytripeljump.ui.components.AppDatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.diarytripeljump.data.Preparation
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

@Composable
fun PreparationScreen(viewModel: DiaryViewModel, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val trainings by viewModel.allTrainingsWithExercises.collectAsState()
    val competitions by viewModel.allCompetitions.collectAsState()
    val series by viewModel.analyticsSeries.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val starts = remember(competitions) { PrepAnalysis.starts(competitions, now) }
    var ids by rememberSaveable { mutableStateOf(listOf<Long>()) }
    var metricIds by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var beginnings by rememberSaveable { mutableStateOf(hashMapOf<Long, Long>()) }
    var endings by rememberSaveable { mutableStateOf(hashMapOf<Long, Long>()) }
    var showToday by rememberSaveable { mutableStateOf(true) }
    var choosing by remember { mutableStateOf(false) }
    var choosingMetrics by remember { mutableStateOf(false) }
    val selected = starts.filter { it.competition.id in ids }.ifEmpty { starts.take(1) }
    val available = remember(series) {
        series.filter { it.group == SeriesGroup.EXERCISE || it.group == SeriesGroup.RUN_UP || it.group == SeriesGroup.BODY }
            .sortedBy { it.title }
    }
    val metrics = available.filter { metricIds?.contains(it.id) ?: true }
    val reports = remember(selected, beginnings, endings, trainings, competitions, metrics) {
        selected.map { start ->
            val id = start.competition.id
            val limit = startOfDay(start.resultDate)
            val end = endings[id]?.takeIf { it <= limit } ?: limit
            val begin = beginnings[id]?.takeIf { it < end } ?: shiftDay(end, -7 * PrepAnalysis.DEFAULT_WEEKS)
            PrepAnalysis.build(start, PrepAnalysis.DEFAULT_WEEKS, trainings, competitions, metrics, begin, end)
        }
    }
    val shownMetrics = remember(metrics, reports, metricIds) {
        if (metricIds != null) metrics else metrics.filter { metric ->
            reports.any { report -> metric.samples.any { it.date in report.from until report.to && it.values.isNotEmpty() } }
        }
    }
    if (choosing) SelectionDialog("Соревнования", starts, selected, ::startLabel,
        { choosing = false }) { list -> ids = list.map { it.competition.id }; showToday = false; choosing = false }
    if (choosingMetrics) SelectionDialog("Упражнения и показатели", available, metrics,
        { it.title + " · " + it.unit }, { choosingMetrics = false }) { list ->
        metricIds = list.map { it.id }
        choosingMetrics = false
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
            Text("Подготовка к старту", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            HelpIconButton(onClick = rememberHelp(HelpTopic.F_PREPARATION), id = "prep.help")
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (reports.isEmpty()) {
                item { JumpReviewCard(viewModel, null) }
                item { Text("Добавьте результат соревнования, чтобы сравнить подготовку к стартам.", color = cs.onSurfaceVariant) }
                return@LazyColumn
            }
            item {
                Column {
                    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth().coachTarget("prep.start")) {
                        Text("Выбрать старты · " + selected.size)
                    }
                    TextButton(onClick = { showToday = !showToday }) {
                        Text(if (showToday) "Показать подсказки к выбранным стартам" else "Показать подсказку на сегодня")
                    }
                }
            }
            if (showToday) item(key = "today") { JumpReviewCard(viewModel, null) }
            item {
                Column {
                    Text("Сравнение по датам", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { choosingMetrics = true }, enabled = available.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().coachTarget("prep.metrics")) {
                        Text(if (metricIds == null) "Упражнения и показатели · все" else "Выбрано показателей · " + metrics.size)
                    }
                    Text("Обе даты входят в сравнение. Подсказка всегда учитывает 30 дней. Объём включает повторения, подходы на время и попытки разбега.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            items(reports, key = { it.start.competition.id }) { report ->
                val id = report.start.competition.id
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!showToday) JumpReviewCard(viewModel, report.start)
                    SummaryCard(report, report == reports.first(),
                        { beginnings = HashMap(beginnings).apply { put(id, it) } },
                        { endings = HashMap(endings).apply { put(id, shiftDay(it, 1)) } })
                }
            }
            item {
                Text(if (shownMetrics.isEmpty()) "Нет показателей для выбранных стартов. Проверьте выбор упражнений."
                    else "Лучшие результаты за период. Стрелка показывает изменение от первой трети периода к последней.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            items(shownMetrics, key = { it.id }) { metric ->
                AppCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(metric.title, style = MaterialTheme.typography.titleMedium)
                        reports.forEachIndexed { index, report ->
                            if (index > 0) HorizontalDivider()
                            Text(report.start.competition.name + " · " + day(report.start.resultDate),
                                style = MaterialTheme.typography.bodySmall)
                            val best = remember(metric, report.from, report.to) {
                                PrepAnalysis.bestInPeriod(metric, report.from, report.to)
                            }
                            Text(best?.let { preparationValue(it, metric.unit) + " " + metric.unit } ?: "Нет данных",
                                style = MaterialTheme.typography.titleMedium)
                            report.metrics.find { it.id == metric.id }?.let { MetricRow(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SelectionDialog(title: String, options: List<T>, selected: List<T>, label: (T) -> String,
    dismiss: () -> Unit, applySelection: (List<T>) -> Unit) {
    var draft by remember(options) { mutableStateOf(selected) }
    var query by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        Column {
            OutlinedTextField(query, { query = it }, label = { Text("Поиск") }, singleLine = true)
            TextButton(onClick = { draft = if (draft.size == options.size) emptyList() else options }) {
                Text(if (draft.size == options.size) "Снять все отметки" else "Выбрать все")
            }
            LazyColumn(Modifier.heightIn(max = 330.dp)) {
                items(options.filter { label(it).contains(query.trim(), ignoreCase = true) }) { option ->
                    val checked = option in draft
                    Row(Modifier.fillMaxWidth().toggleable(checked, role = androidx.compose.ui.semantics.Role.Checkbox) {
                        draft = if (it) draft + option else draft.filterNot { entry -> entry == option }
                    }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked, onCheckedChange = null)
                        Text(label(option), Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
    }, confirmButton = {
        TextButton(onClick = { applySelection(draft) }, enabled = draft.isNotEmpty()) { Text("Применить · " + draft.size) }
    }, dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } })
}

/** Старт и нагрузка в подготовке к нему. */
@Composable
private fun SummaryCard(p: Preparation, first: Boolean, from: (Long) -> Unit, through: (Long) -> Unit) {
    var picking by remember { mutableStateOf<Boolean?>(null) }
    val last = shiftDay(p.to, -1)
    picking?.let { isFrom ->
        AppDatePickerDialog(if (isFrom) p.from else last, { picking = null },
            minMillis = if (isFrom) null else p.from,
            maxMillis = if (isFrom) last else shiftDay(p.start.resultDate, -1)) {
            picking = null
            if (isFrom) from(startOfDay(it)) else through(startOfDay(it))
        }
    }
    val cs = MaterialTheme.colorScheme
    AppCard(modifier = if (first) Modifier.coachTarget("prep.summary") else Modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.start.competition.name, style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${preparationValue(p.start.result, "м")} м", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(day(p.start.resultDate), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            HorizontalDivider(color = cs.outlineVariant)
            Row(modifier = if (first) Modifier.coachTarget("prep.weeks") else Modifier,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("От", p.from, { picking = true }, Modifier.weight(1f))
                DateField("До включительно", last, { picking = false }, Modifier.weight(1f))
            }
            Fact("Дней", p.days.toString())
            Fact("Тренировок", "${p.trainings} (${formatNumber((p.trainingsPerWeek * 10).roundToInt() / 10.0)} в неделю)")
            if (p.minutes > 0) Fact("Время", formatTrainingDuration(p.minutes))
            Fact("Объём", "${p.volume} ед. (${p.volumePerWeek.roundToInt()} в неделю)")
            if (p.skipped > 0) Fact("Пропусков", "${p.skipped}")
            if (p.runUpAttempts > 0) Fact("Разбег", "попал ${p.runUpHits} · заступ ${p.runUpFouls} · недоступ ${p.runUpShorts}")
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(120.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MetricRow(m: PrepMetric) {
    val cs = MaterialTheme.colorScheme
    val color = when (m.improved) { true -> Better; false -> cs.error; null -> cs.onSurfaceVariant }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("${preparationValue(m.start, m.unit)} → ${preparationValue(m.end, m.unit)} ${m.unit}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        val sign = if (m.change > 0) "+" else if (m.change < 0) "−" else ""
        Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
            Text(
                "$sign${preparationValue(abs(m.change), m.unit)} ${m.unit}" + (m.changePercent?.let { " · $sign${formatNumber((abs(it) * 10).roundToInt() / 10.0)} %" } ?: ""),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
