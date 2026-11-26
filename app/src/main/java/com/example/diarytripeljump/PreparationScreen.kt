package com.example.diarytripeljump

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.HelpTopic
import com.example.diarytripeljump.data.PrepAnalysis
import com.example.diarytripeljump.data.PrepMetric
import com.example.diarytripeljump.data.Preparation
import com.example.diarytripeljump.data.StartWithResult
import com.example.diarytripeljump.data.formatNumber
import com.example.diarytripeljump.data.formatTrainingDuration
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.ToggleChip
import com.example.diarytripeljump.ui.components.coachTarget
import com.example.diarytripeljump.ui.components.pluralRu
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val Better = Color(0xFF1F9D61)
private fun day(millis: Long) = SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(Date(millis))
private fun startLabel(s: StartWithResult) = "${s.competition.name} · ${day(s.competition.date)} · ${formatNumber(s.result)} м"

/**
 * «Подготовка к старту»: что было в подготовке к выбранному старту и чем она отличалась от подготовки к другому.
 * Без прогнозов и советов — только факты дневника: нагрузка, разбег, показатели в начале и в конце периода,
 * и сравнение с подготовкой к лучшему старту (что стоит повторить).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreparationScreen(viewModel: DiaryViewModel, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val trainings by viewModel.allTrainingsWithExercises.collectAsState()
    val competitions by viewModel.allCompetitions.collectAsState()
    val series by viewModel.analyticsSeries.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val starts = remember(competitions) { PrepAnalysis.starts(competitions, now) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var compareId by rememberSaveable { mutableStateOf<Long?>(null) }
    var weeks by rememberSaveable { mutableStateOf(PrepAnalysis.DEFAULT_WEEKS) }
    var choosing by remember { mutableStateOf(false) }
    var choosingCompare by remember { mutableStateOf(false) }

    val selected = starts.firstOrNull { it.competition.id == selectedId } ?: starts.firstOrNull()
    val other = selected?.let { s -> starts.firstOrNull { it.competition.id == compareId && it.competition.id != s.competition.id } ?: PrepAnalysis.bestOther(starts, s) }
    val prep = remember(selected, weeks, trainings, competitions, series) {
        selected?.let { PrepAnalysis.build(it, weeks, trainings, competitions, series) }
    }
    val otherPrep = remember(other, weeks, trainings, competitions, series) {
        other?.let { PrepAnalysis.build(it, weeks, trainings, competitions, series) }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
            Text("Подготовка к старту", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            HelpIconButton(onClick = rememberHelp(HelpTopic.F_PREPARATION), id = "prep.help")
        }
        if (selected == null || prep == null) {
            Text(
                "Прошедших стартов с результатом пока нет. Внесите старт с попытками на вкладке «Соревнования» — здесь появится, что было в подготовке к нему.",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp)
            )
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // выбор старта и длины периода
            item(key = "choose") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth().coachTarget("prep.start"), shape = RoundedCornerShape(12.dp)) {
                        Text(startLabel(selected), modifier = Modifier.weight(1f), maxLines = 1)
                        Icon(Icons.Default.ExpandMore, contentDescription = null)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.coachTarget("prep.weeks")) {
                        PrepAnalysis.WEEK_OPTIONS.forEach { w -> ToggleChip("$w нед.", weeks == w, { weeks = w }) }
                    }
                }
            }
            item(key = "summary") { SummaryCard(prep) }
            item(key = "metrics") { MetricsCard(prep) }
            item(key = "compare") {
                CompareCard(prep, otherPrep, onChoose = { choosingCompare = true })
            }
        }
    }

    if (choosing) StartPicker("Старт", starts, selected, onPick = { selectedId = it.competition.id; compareId = null; choosing = false }, onDismiss = { choosing = false })
    if (choosingCompare && selected != null) StartPicker(
        "Сравнить с", starts.filter { it.competition.id != selected.competition.id }, other,
        onPick = { compareId = it.competition.id; choosingCompare = false }, onDismiss = { choosingCompare = false }
    )
}

@Composable
private fun StartPicker(title: String, starts: List<StartWithResult>, current: StartWithResult?, onPick: (StartWithResult) -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(starts, key = { it.competition.id }) { s ->
                    Column(modifier = Modifier.fillMaxWidth().clickable { onPick(s) }.padding(vertical = 10.dp)) {
                        Text(s.competition.name, style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (s.competition.id == current?.competition?.id) FontWeight.Bold else FontWeight.Normal)
                        Text("${day(s.competition.date)} · ${formatNumber(s.result)} м", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

/** Старт и нагрузка в подготовке к нему. */
@Composable
private fun SummaryCard(p: Preparation) {
    val cs = MaterialTheme.colorScheme
    AppCard(modifier = Modifier.coachTarget("prep.summary")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.start.competition.name, style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${formatNumber(p.start.result)} м", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(day(p.start.competition.date), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            HorizontalDivider(color = cs.outlineVariant)
            Text("Подготовка: ${p.weeks} нед. до старта, с ${day(p.from)}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Fact("Тренировок", "${p.trainings} (${formatNumber((p.trainingsPerWeek * 10).roundToInt() / 10.0)} в неделю)")
            if (p.minutes > 0) Fact("Время", formatTrainingDuration(p.minutes))
            Fact("Объём", "${p.volume} ${pluralRu(p.volume, "повторение", "повторения", "повторений")} (${p.volumePerWeek.roundToInt()} в неделю)")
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

/** Показатели: начало и конец периода и изменение (Δ и %), зелёным — к лучшему. */
@Composable
private fun MetricsCard(p: Preparation) {
    val cs = MaterialTheme.colorScheme
    AppCard(modifier = Modifier.coachTarget("prep.metrics")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Показатели в подготовке", style = MaterialTheme.typography.titleMedium)
            if (p.metrics.isEmpty()) {
                Text("В эти недели нет упражнений с результатами и в начале, и в конце периода.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            p.metrics.forEach { m -> MetricRow(m) }
            if (p.metrics.isNotEmpty()) Text(
                "Начало и конец — лучший результат в первой и последней трети периода.",
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetricRow(m: PrepMetric) {
    val cs = MaterialTheme.colorScheme
    val color = when (m.improved) { true -> Better; false -> cs.error; null -> cs.onSurfaceVariant }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(m.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            Text("${formatNumber(m.start)} → ${formatNumber(m.end)} ${m.unit}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        val sign = if (m.change > 0) "+" else if (m.change < 0) "−" else ""
        Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
            Text(
                "$sign${formatNumber(abs(m.change))} ${m.unit}" + (m.changePercent?.let { " · $sign${formatNumber((abs(it) * 10).roundToInt() / 10.0)} %" } ?: ""),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

/** Сравнение с подготовкой к другому старту: заметные отличия, отмеченные те, что были перед лучшим результатом. */
@Composable
private fun CompareCard(a: Preparation, b: Preparation?, onChoose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AppCard(modifier = Modifier.coachTarget("prep.compare")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Сравнение подготовок", style = MaterialTheme.typography.titleMedium)
            if (b == null) {
                Text("Для сравнения нужен ещё один старт с результатом.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                return@Column
            }
            OutlinedButton(onClick = onChoose, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Text("С: ${startLabel(b.start)}", modifier = Modifier.weight(1f), maxLines = 1)
                Icon(Icons.Default.ExpandMore, contentDescription = null)
            }
            val better = if (a.start.result >= b.start.result) a else b
            Text(
                "Лучший результат — «${better.start.competition.name}», ${formatNumber(better.start.result)} м. " +
                    "Отмечено то, что было в подготовке к нему: это стоит повторить.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
            )
            val diffs = remember(a, b) { PrepAnalysis.compare(a, b) }
            if (diffs.isEmpty()) {
                Text("Заметных отличий нет: показатели и нагрузка перед стартами почти одинаковые.", style = MaterialTheme.typography.bodyMedium)
            }
            diffs.forEach { d ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(modifier = Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape)
                        .background(if (d.favoursBetter) Better else cs.outlineVariant))
                    Spacer(Modifier.width(10.dp))
                    Text(d.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
            }
            Text(
                "Совпадение не доказывает причину: это факты из дневника, их стоит обсудить с тренером.",
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant
            )
        }
    }
}
