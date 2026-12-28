package com.example.diarytripeljump.ui.analytics

import com.example.diarytripeljump.ui.components.CardTextSpacing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.data.analytics.dailyPoints
import com.example.diarytripeljump.data.analytics.detailsFor
import com.example.diarytripeljump.data.analytics.jumpOverlayOptions
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.ui.shared.FullscreenWindow
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

/** Правая граница не включается. Для детализации достаточно дат, без пересчёта нагрузки. */
internal data class MetricPeriod(val from: Long, val to: Long)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MetricDetailsDialog(
    metric: AnalyticsSeries,
    periods: List<MetricPeriod>,
    available: List<AnalyticsSeries>,
    accent: Color,
    starts: List<String>,
    correction: CorrectionSignal? = null,
    onDismiss: () -> Unit
) {
    val reports = remember(metric, periods) { periods.map { metric.detailsFor(it.from, it.to) } }
    val volume = metric.id.isVolumeSeries()
    val cs = MaterialTheme.colorScheme
    val date = remember { SimpleDateFormat("dd.MM.yyyy", Locale("ru")) }
    fun value(number: Double) = correction?.plan?.display(number) ?: (preparationValue(number, metric.unit) + " " + metric.unit)
    val baseline = reports.first().total
    val jumps = remember(available, metric.id) {
        metric.jumpOverlayOptions(available)
    }
    FullscreenWindow(onDismissRequest = onDismiss, title = {
        Column(verticalArrangement = CardTextSpacing) {
            PrepAnalysis.jumpSource(metric)?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            Text(metric.title, style = MaterialTheme.typography.titleLarge)
        }
    }, text = {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(periods) { i, period ->
                val report = reports[i]
                PeriodBlock(i, period, starts.getOrNull(i)) {
                    val total = report.total
                    if (correction != null) {
                        val median = if (i == 0) correction.previous else correction.plan.baseline
                        PeriodValues("Медиана", median?.let { value(it) } ?: "—",
                            "Дней с данными", report.entries.size.toString(),
                            accent.copy(alpha = 0.13f).compositeOver(cs.surfaceContainerLow), cs.surface)
                        if (median == null) Text("Для медианы нужны записи за два дня.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    } else if (total == null) {
                        Text("Нет результатов за период", style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant)
                    } else {
                        val label = when {
                            volume -> "Объём"
                            metric.group == SeriesGroup.EXERCISE || metric.group == SeriesGroup.START -> "Лучший"
                            else -> "Максимум"
                        }
                        val average = report.average?.let { value(it) } ?: "—"
                        val averageLabel = if (volume) "За занятие" else "Среднее"
                        val highlight = accent.copy(alpha = 0.13f).compositeOver(cs.surfaceContainerLow)
                        PeriodValues(label, value(total), averageLabel, average, highlight, cs.surface)
                        if (i > 0 && baseline != null) {
                            val delta = total - baseline
                            val improved = when {
                                volume || metric.group !in listOf(SeriesGroup.EXERCISE, SeriesGroup.START) -> null
                                metric.lowerIsBetter -> delta < 0
                                else -> delta > 0
                            }
                            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically) {
                                Text("К периоду 1", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                                if (abs(delta) < 1e-9) Text("Без изменений", style = MaterialTheme.typography.labelLarge)
                                else ChangeBadge(delta, if (baseline == 0.0) null else delta * 100 / abs(baseline),
                                    metric.unit, improved)
                            }
                        }
                    }
                }
            }
            item { ComparisonChart(metric, periods, jumps) }
            reports.forEachIndexed { periodIndex, report ->
                if (report.entries.isNotEmpty()) item {
                    Text("Период " + (periodIndex + 1) + " · записей " + report.entries.size,
                        style = MaterialTheme.typography.titleMedium)
                }
                itemsIndexed(report.entries) { i, entry ->
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    val multiple = entry.values.size > 1
                    AppCard(Modifier.fillMaxWidth(), onClick = if (multiple) ({ expanded = !expanded }) else null,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
                        containerColor = accent.copy(alpha = 0.065f).compositeOver(cs.surface)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(36.dp).background(accent.copy(alpha = 0.18f), CircleShape),
                                contentAlignment = Alignment.Center) { Text((i + 1).toString()) }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(date.format(entry.date), style = MaterialTheme.typography.labelLarge)
                                Text(value(report.trend[i]), style = MaterialTheme.typography.titleLarge)
                                if (multiple) Text("Значений · " + entry.values.size, style = MaterialTheme.typography.bodySmall)
                            }
                            if (multiple) Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                if (expanded) "Скрыть значения" else "Все значения")
                        }
                        if (multiple && expanded) {
                            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (entry.values.distinct().size == 1) {
                                    Text("Все значения одинаковые", style = MaterialTheme.typography.bodyMedium)
                                } else entry.values.forEachIndexed { n, v ->
                                    Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerLow) {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Text("Значение " + (n + 1), Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                            Text(value(v), style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }, confirmButton = { Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Закрыть") } })
}

private fun jumpLabel(source: AnalyticsSeries): String = when {
    source.id == PrepAnalysis.COMPETITION_JUMP -> "Соревнования"
    !TripleJump.isShort(source.title) -> "Полный разбег · тренировки"
    source.title.endsWith(RecordsEngine.spikesSuffix(true)) -> "Короткий разбег · в шиповках"
    else -> "Короткий разбег · без шиповок"
}

@Composable
private fun ComparisonChart(metric: AnalyticsSeries, periods: List<MetricPeriod>, jumps: List<AnalyticsSeries>) {
    val palette = themeColors().take(2) + SeriesColors
    val date = remember { SimpleDateFormat("d MMM yy", Locale("ru")) }
    var choosing by rememberSaveable(metric.id) { mutableStateOf(false) }
    var selectedIds by rememberSaveable(metric.id) { mutableStateOf(listOf<String>()) }
    var allTime by rememberSaveable(metric.id) { mutableStateOf(false) }
    var hidden by rememberSaveable(metric.id) { mutableStateOf(listOf<String>()) }
    val selected = jumps.filter { it.id in selectedIds }
    if (choosing && jumps.isNotEmpty()) {
        SelectionDialog("Наложить тройной", jumps, selected, ::jumpLabel, dismiss = { choosing = false },
            allowEmpty = true, searchable = false) { chosen ->
            val ids = chosen.map { it.id }
            if (ids.toSet() != selectedIds.toSet()) {
                selectedIds = ids
                // Сохраняем видимость периодов, но не оставляем пустой график при удалении последней линии.
                val retained = hidden.filter { it.substringBeforeLast(':') in ids || it.substringBeforeLast(':') == metric.id }
                hidden = if (ids.isEmpty()) emptyList() else retained
            }
            choosing = false
        }
    }
    val sources = listOf(metric) + selected
    val lines = remember(sources, periods, allTime, palette) {
        sources.flatMapIndexed { sourceIndex, source ->
            val label = if (PrepAnalysis.jumpSource(source) == null) source.title else jumpLabel(source)
            val ranges = if (allTime) listOf(Long.MIN_VALUE to Long.MAX_VALUE) else periods.map { it.from to it.to }
            ranges.mapIndexed { i, (from, to) ->
                val id = source.id + ":" + i
                val title = if (allTime) label else "П" + (i + 1) + " · " + label
                val points = source.dailyPoints(from, to, relative = !allTime)
                Plot(source.copy(title = title, id = id), SeriesStyle(id, SeriesStyle.AUTO_COLOR),
                    points, palette[(sourceIndex * ranges.size + i) % palette.size])
            }
        }
    }
    val visible = remember(lines, hidden) {
        val withData = lines.filter { it.points.isNotEmpty() }
        withData.filterNot { it.series.id in hidden }.ifEmpty { withData }
    }
    LaunchedEffect(visible, hidden) {
        if (visible.any { it.series.id in hidden }) hidden = emptyList()
    }
    val mixed = visible.map { it.series.unit }.distinct().size > 1
    val plots = remember(visible, mixed) {
        if (!mixed) visible else visible.map { line ->
            val points = ChartData.transform(line.points.map { RecordPoint(it.date, it.raw, false) },
                ChartMode.NORMALIZED, false)
            Plot(line.series, line.style, points, line.color)
        }
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Динамика · " + (if (mixed) "%" else visible.firstOrNull()?.series?.unit ?: metric.unit),
                style = MaterialTheme.typography.titleMedium)
            if (jumps.isNotEmpty()) {
                OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (selected.isEmpty()) "Наложить тройной" else "Тройной · выбрано " + selected.size)
                }
                SegmentedControl(listOf("Все периоды", "Всё время"), if (allTime) 1 else 0,
                    onSelect = { allTime = it == 1; hidden = emptyList() })
            }
            Text(when {
                mixed -> "У каждой линии свой диапазон от минимума до максимума. Точные значения — по нажатию."
                allTime -> "По календарным датам за всю историю"
                metric.id.isVolumeSeries() -> "Объём за день от начала каждого периода"
                metric.group == SeriesGroup.WELLBEING -> "Оценки по дням от начала каждого периода"
                metric.group == SeriesGroup.RUN_UP -> "Значения по дням от начала каждого периода"
                metric.lowerIsBetter -> "Лучшее время за день · чем меньше, тем лучше"
                else -> "Лучшие значения по дням от начала периода"
            }, style = MaterialTheme.typography.bodySmall)
            if (plots.isNotEmpty()) {
                key(allTime, mixed) {
                    MultiSeriesChart(plots, if (mixed) ChartMode.NORMALIZED else ChartMode.ABSOLUTE,
                        fromZero = false, byOrder = false, unitOverride = null, chartHeight = 200.dp,
                        axisLabel = { if (allTime) date.format(it) else "День " + it })
                }
            } else Text("Нет значений для графика.")
            if (lines.size > 1) Text("Нажмите на строку, чтобы скрыть или вернуть линию.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            lines.forEachIndexed { i, line ->
                val id = line.series.id
                val checked = line in visible
                val enabled = line.points.isNotEmpty() && (!checked || visible.size > 1)
                Surface(onClick = { hidden = if (checked) hidden + id else hidden - id }, enabled = enabled,
                    shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(12.dp).background(line.color, CircleShape))
                        Column(Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                            Text(line.series.title + " · " + line.series.unit, style = MaterialTheme.typography.labelLarge)
                            if (!allTime) {
                                val period = periods[i % periods.size]
                                Text(date.format(period.from) + " — " + date.format(period.to - 1),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            if (line.points.isEmpty()) Text("Нет данных", style = MaterialTheme.typography.bodySmall)
                        }
                        Checkbox(checked = checked, enabled = enabled, onCheckedChange = null)
                    }
                }
            }
        }
    }
}
