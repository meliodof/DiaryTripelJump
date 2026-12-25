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
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.ui.shared.FullscreenWindow
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun MetricDetailsDialog(
    metric: AnalyticsSeries,
    periods: List<PeriodStats>,
    available: List<AnalyticsSeries>,
    accent: Color,
    starts: List<String>,
    onDismiss: () -> Unit
) {
    val reports = remember(metric, periods) { periods.map { metric.detailsFor(it.from, it.to) } }
    val volume = metric.id.isVolumeSeries()
    val cs = MaterialTheme.colorScheme
    val date = remember { SimpleDateFormat("dd.MM.yyyy", Locale("ru")) }
    fun value(number: Double) = preparationValue(number, metric.unit) + " " + metric.unit
    val baseline = reports.first().total
    val jumps = remember(available, metric.id) {
        available.filter { it.id != metric.id && PrepAnalysis.jumpSource(it) != null }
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
                PeriodBlock(i, period) {
                    starts.getOrNull(i)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    val total = report.total
                    if (total == null) Text("Нет результатов")
                    else {
                        Text((if (volume) "Объём · " else if (metric.group == SeriesGroup.EXERCISE ||
                            metric.group == SeriesGroup.START) "Лучший · " else "Максимум · ") + value(total),
                            style = MaterialTheme.typography.titleLarge)
                        report.average?.let { Text((if (volume) "За занятие · " else "Среднее · ") + value(it)) }
                        if (i > 0 && baseline != null) {
                            val delta = total - baseline
                            val percent = if (baseline == 0.0) "" else
                                String.format(Locale("ru"), " (%+.1f %%)", delta * 100 / abs(baseline))
                            Text(if (delta == 0.0) "Как в периоде 1" else
                                (if (delta > 0) "+" else "−") + value(abs(delta)) + percent + " к периоду 1")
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
                            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider()
                                if (entry.values.distinct().size == 1) Text("Все значения одинаковые")
                                else entry.values.forEachIndexed { n, v -> Text((n + 1).toString() + ".   " + value(v)) }
                            }
                        }
                    }
                }
            }
        }
    }, confirmButton = { Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Закрыть") } })
}

@Composable
private fun ComparisonChart(metric: AnalyticsSeries, periods: List<PeriodStats>, jumps: List<AnalyticsSeries>) {
    val palette = themeColors().take(2) + SeriesColors
    val date = remember { SimpleDateFormat("d MMM yy", Locale("ru")) }
    var overlay by rememberSaveable { mutableStateOf(false) }
    var allTime by rememberSaveable { mutableStateOf(false) }
    var hidden by rememberSaveable { mutableStateOf(listOf<String>()) }
    val sources = if (overlay) listOf(metric) + jumps else listOf(metric)
    val lines = remember(sources, periods, allTime, palette) {
        sources.flatMapIndexed { sourceIndex, source ->
            val label = when {
                source.id == PrepAnalysis.COMPETITION_JUMP -> "Соревнования"
                PrepAnalysis.jumpSource(source) == null -> source.title
                TripleJump.isShort(source.title) -> if (source.title.endsWith(RecordsEngine.spikesSuffix(true)))
                    "Короткий в шиповках" else "Короткий без шиповок"
                else -> "Полный разбег · тренировки"
            }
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
    val visible = remember(lines, hidden) { lines.filter { it.points.isNotEmpty() && it.series.id !in hidden } }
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
                OutlinedButton(onClick = { overlay = !overlay; hidden = emptyList() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (overlay) "Убрать наложение" else "Наложить графики тройного")
                }
                SegmentedControl(listOf("Все периоды", "Всё время"), if (allTime) 1 else 0,
                    onSelect = { allTime = it == 1; hidden = emptyList() })
            }
            Text(when {
                mixed -> "У каждой линии свой диапазон от минимума до максимума. Точные значения — по нажатию."
                allTime -> "По календарным датам за всю историю"
                metric.id.isVolumeSeries() -> "Объём за день от начала каждого периода"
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
                val checked = line.points.isNotEmpty() && id !in hidden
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
