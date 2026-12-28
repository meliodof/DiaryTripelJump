package com.example.diarytripeljump.ui.analytics

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.presentation.DiaryViewModel

import com.example.diarytripeljump.ui.components.ExpandableTextField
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.data.RunUpView
import com.example.diarytripeljump.data.markSeries
import com.example.diarytripeljump.data.previewMark
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.HelpTopic
import com.example.diarytripeljump.data.RunUp
import com.example.diarytripeljump.data.RunUpAttempt
import com.example.diarytripeljump.data.RunUpScope
import com.example.diarytripeljump.data.RunUpShot
import com.example.diarytripeljump.data.RunUpTarget
import com.example.diarytripeljump.data.runUpShots
import com.example.diarytripeljump.data.stability
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.AppDatePickerDialog
import com.example.diarytripeljump.ui.components.ToggleChip
import com.example.diarytripeljump.ui.components.pluralRu
import com.example.diarytripeljump.ui.theme.extraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

private fun dayLabel(millis: Long) = SimpleDateFormat("d MMMM", Locale("ru")).format(Date(millis))

/**
 * Раздел «Попадания на разбеге»: прозрачный, но объёмный кусок дорожки с бруском в 3D и тепловые отпечатки стопы —
 * носок там, сколько стоп введено в попытке (0 — брусок, плюс — заступ, минус — недоступ), чем чаще, тем теплее.
 * Нажатие на отпечаток показывает последнюю попытку в этом месте и позволяет оставить к ней комментарий.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RunUpScreen(viewModel: DiaryViewModel, onBack: () -> Unit, seriesRowId: Long? = null) {
    val cs = MaterialTheme.colorScheme
    val gold = MaterialTheme.extraColors.gold
    val trainings by viewModel.allTrainingsWithExercises.collectAsState()
    val competitions by viewModel.allCompetitions.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val shots = remember(trainings, competitions) { runUpShots(trainings, competitions) }
    val sessions = remember(shots) { RunUpTarget.sessions(shots) }
    val requestedSeries = seriesRowId?.let { RunUpScope.Series(it) }
    var scope by remember(seriesRowId) { mutableStateOf<RunUpScope>(requestedSeries ?: RunUpScope.Last) }
    var chooseStart by remember { mutableStateOf(false) }
    var choosingSession by remember { mutableStateOf(false) }
    var pickingFrom by remember { mutableStateOf(false) }
    var periodFrom by remember { mutableStateOf<Long?>(null) }
    var picked by remember(scope) { mutableStateOf<RunUpShot?>(null) }
    var editingNote by remember { mutableStateOf<RunUpShot?>(null) }
    val view = remember(shots, scope) { RunUpTarget.build(shots, scope, now) }

    val scopeLabel = when (val s = scope) {
        RunUpScope.Last -> sessions.firstOrNull { it.id == view?.shots?.firstOrNull()?.sourceId }?.label ?: "последняя тренировка"
        is RunUpScope.Session -> sessions.firstOrNull { it.id == s.id }?.label ?: "выбранная тренировка"
        is RunUpScope.Series -> view?.shots?.firstOrNull()?.let { it.seriesLabel + " · " + dayLabel(it.date) }
            ?: "Серия из коррекции"
        is RunUpScope.Days -> if (s.days <= 31) "за месяц" else "за 3 месяца"
        RunUpScope.All -> "за всё время"
        is RunUpScope.Period -> "${dayLabel(s.from)} — ${dayLabel(s.to)}"
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        AnalyticsHeader("Попадания на разбеге", HelpTopic.F_RUNUP_TARGET, "runup.help", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "scope") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (requestedSeries != null) {
                        ToggleChip("Из коррекции", scope == requestedSeries, { scope = requestedSeries })
                    }
                    ToggleChip("Последняя", scope == RunUpScope.Last, { scope = RunUpScope.Last })
                    val selectedId = (scope as? RunUpScope.Session)?.id
                    ToggleChip("Тренировка…", selectedId?.startsWith("t:") == true, { chooseStart = false; choosingSession = true })
                    ToggleChip("Соревнование…", selectedId?.startsWith("c:") == true, { chooseStart = true; choosingSession = true })
                    ToggleChip("Месяц", scope == RunUpScope.Days(30), { scope = RunUpScope.Days(30) })
                    ToggleChip("3 месяца", scope == RunUpScope.Days(91), { scope = RunUpScope.Days(91) })
                    ToggleChip("Всё время", scope == RunUpScope.All, { scope = RunUpScope.All })
                    ToggleChip("Период…", scope is RunUpScope.Period, { pickingFrom = true })
                }
            }
            if (view != null) item(key = "stability") {
                val stats = remember(view) { view.stability() }
                fun number(value: Double) = String.format(Locale("ru"), "%.2f", value)
                AppCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = CardTextSpacing) {
                        Text("Стабильность разбега", style = MaterialTheme.typography.titleMedium)
                        Text(scopeLabel, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        Fact("Разброс", stats.spread?.let { number(it) + " ст." } ?: "Нужны две отметки")
                        Fact("Среднее расстояние до линии", number(stats.meanDistance) + " ст.")
                        Fact("Заступы", view.fouls.toString() + " из " + view.shots.size +
                            String.format(Locale("ru"), " (%.1f %%)", stats.foulPercent))
                        Text("Разброс показывает повторяемость. Даже при нулевом разбросе все попытки могут быть заступами.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        if (scope == RunUpScope.Last || scope is RunUpScope.Session || scope is RunUpScope.Series) {
                            MarkCorrection(view)
                        }
                    }
                }
            }
            item(key = "target") {
                AppCard {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Постановка стопы", style = MaterialTheme.typography.titleMedium)
                        if (view == null) {
                            Text(
                                if (shots.isEmpty()) "Попыток с отметкой попадания в брусок пока нет." else "В этом охвате попыток с отметкой нет.",
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant
                            )
                            return@Column
                        }
                        Text("${view.shots.size} ${pluralRu(view.shots.size, "попытка", "попытки", "попыток")}",
                            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        val placed = remember(view) { RunUpTarget.stacks(view.shots) }
                        // кусок дорожки: от −span до +span стоп, не меньше ±2 стоп, кратно половине стопы
                        val span = remember(view) { max(2.0, ceil((view.shots.maxOf { abs(it.feet) } + 0.5) * 2) / 2) }
                        RunUpBoard3D(
                            placed = placed, median = view.median, span = span, picked = picked, onPick = { picked = it },
                            start = gold,
                            modifier = Modifier.fillMaxWidth().height(380.dp).clip(MaterialTheme.shapes.medium)
                        )
                        // шкала в попаданиях: какой цвет сколько раз; ступени зависят от самого частого места в охвате
                        val bins = remember(view) { heatBins(placeCounts(view.shots.map { it.feet }).values.maxOrNull() ?: 0) }
                        Text("Попаданий в одно место", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            bins.forEach { bin ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(width = 22.dp, height = 12.dp).clip(CircleShape).background(bin.color))
                                    Spacer(Modifier.width(5.dp))
                                    Text(bin.label, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                                }
                            }
                        }
                        picked?.let { s ->
                            val hitsHere = view.shots.count { it.feet == s.feet }
                            Text("Последняя попытка в этой точке", style = MaterialTheme.typography.titleSmall)
                            Column(verticalArrangement = CardTextSpacing) {
                                Text(s.sourceLabel, style = MaterialTheme.typography.bodyMedium)
                                if (s.seriesLabel.isNotBlank()) {
                                    Text(s.seriesLabel, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                }
                            }
                            Fact("Положение стопы", RunUp.describe(RunUpAttempt(boardFeet = s.feet)))
                            Fact("Попаданий в эту точку", hitsHere.toString())
                            if (!s.note.isNullOrBlank()) {
                                Text("«${s.note}»", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            }
                            if (s.ref != null) {
                                TextButton(onClick = { editingNote = s }, contentPadding = PaddingValues(0.dp)) {
                                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (s.note.isNullOrBlank()) "Комментарий к попытке" else "Изменить комментарий")
                                }
                            }
                        }
                        Fact("Точно", view.hits.toString())
                        Fact("Заступы", view.fouls.toString())
                        Fact("Недоступы", view.shorts.toString())
                    }
                }
            }
        }
    }

    if (choosingSession) {
        AlertDialog(
            onDismissRequest = { choosingSession = false },
            title = { Text(if (chooseStart) "Выберите соревнование" else "Выберите тренировку") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    val filtered = sessions.filter { it.competition == chooseStart }
                    if (filtered.isEmpty()) item {
                        Text(if (chooseStart) "Нет соревнований с отметками на бруске." else "Нет тренировок с отметками на бруске.")
                    }
                    items(filtered, key = { it.id }) { s ->
                        Column(modifier = Modifier.fillMaxWidth().clickable {
                            scope = RunUpScope.Session(s.id)
                            choosingSession = false
                        }.padding(vertical = 12.dp), verticalArrangement = CardTextSpacing) {
                            Text(s.label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (s.competition) FontWeight.Medium else FontWeight.Normal)
                            Text("${s.shots} ${pluralRu(s.shots, "попытка", "попытки", "попыток")} с отметкой", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingSession = false }) { Text("Закрыть") } }
        )
    }
    editingNote?.let { s ->
        var text by remember(s) { mutableStateOf(s.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Комментарий к попытке") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${dayLabel(s.date)} · ${RunUp.describe(RunUpAttempt(boardFeet = s.feet))}",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant
                    )
                    ExpandableTextField(
                        value = text, onValueChange = { text = it.take(300) },
                        placeholder = { Text("Например: сбился на последних шагах") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    s.ref?.let { viewModel.saveAttemptNote(it, text.trim()) }
                    picked = s.copy(note = text.trim().ifEmpty { null })
                    editingNote = null
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingNote = null }) { Text("Отмена") } }
        )
    }
    if (pickingFrom) {
        AppDatePickerDialog(initialMillis = now - 30 * 86_400_000L, onDismiss = { pickingFrom = false }) { from ->
            pickingFrom = false
            periodFrom = from
        }
    }
    periodFrom?.let { from ->
        AppDatePickerDialog(initialMillis = now, onDismiss = { periodFrom = null }) { to ->
            scope = RunUpScope.Period(minOf(from, to), maxOf(from, to))
            periodFrom = null
        }
    }
}

@Composable
private fun MarkCorrection(view: RunUpView) {
    val groups = remember(view) { view.markSeries() }
    var expanded by remember(view) { mutableStateOf(false) }
    var index by remember(view) { mutableStateOf(0) }
    val series = groups[index]
    var choice by remember(series) { mutableStateOf(1) }
    Disclosure("Проверить сдвиг отметки", expanded) { expanded = !expanded }
    if (!expanded) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (groups.size > 1) {
            SegmentedControl(groups.mapIndexed { i, group ->
                (i + 1).toString() + " · " + group.first().seriesLabel.ifBlank { "Серия" }
            }, index, onSelect = { index = it })
        }
        Text("Что изменилось бы при том же ритме и длине шагов?",
            style = MaterialTheme.typography.titleSmall)
        SegmentedControl(listOf("Ближе на ½ стопы", "Как было", "Дальше на ½ стопы"),
            choice, onSelect = { choice = it })
        val before = remember(series) { series.previewMark(0.0) }
        val after = remember(series, choice) { series.previewMark((choice - 1) * 0.5) }
        fun change(a: Int, b: Int) = if (choice == 1) a.toString() else "$a → $b"
        Fact("Точно", change(before.hits, after.hits))
        Fact("Заступы", change(before.fouls, after.fouls))
        Fact("Недоступы", change(before.shorts, after.shorts))
        Text("Ближе или дальше — относительно бруска. Расчёт не меняет отметку и результаты в дневнике.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
