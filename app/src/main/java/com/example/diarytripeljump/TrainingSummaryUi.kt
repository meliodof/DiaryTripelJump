package com.example.diarytripeljump

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.ui.components.*
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainingSummaryDialog(rows: List<TrainingWithExercises>, onDismiss: () -> Unit) {
    val today = rememberTodayStart()
    var range by rememberSaveable { mutableStateOf("30 дней") }
    var customFrom by rememberSaveable { mutableLongStateOf(today) }
    var customTo by rememberSaveable { mutableLongStateOf(today) }
    var picking by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val from = when (range) {
        "Всё время" -> Long.MIN_VALUE
        "Свой период" -> customFrom
        else -> Calendar.getInstance().apply {
            timeInMillis = today
            if (range == "Этот год") set(Calendar.DAY_OF_YEAR, 1)
            else add(Calendar.DAY_OF_YEAR, -(if (range == "7 дней") 6 else if (range == "90 дней") 89 else 29))
        }.timeInMillis
    }
    val end = if (range == "Свой период") Calendar.getInstance().apply {
        timeInMillis = customTo; add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis - 1 else Long.MAX_VALUE
    val now = System.currentTimeMillis()
    val summary = remember(rows, from, end, today) { trainingSummary(rows, from, minOf(end, now)) }
    val previous = remember(rows, from, end, today) {
        if (from == Long.MIN_VALUE) null else {
            val lastDay = startOfDay(minOf(end, now))
            val current = Calendar.getInstance().apply { timeInMillis = lastDay }
            val prior = Calendar.getInstance().apply { timeInMillis = from }
            while (current.timeInMillis >= from) {
                prior.add(Calendar.DAY_OF_YEAR, -1)
                current.add(Calendar.DAY_OF_YEAR, -1)
            }
            trainingSummary(rows, prior.timeInMillis, from - 1)
        }
    }
    var opened by remember(range, from, end, query) { mutableStateOf<ExerciseFrequency?>(null) }
    var sessionId by remember { mutableStateOf<Long?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Сводка тренировок", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Закрыть") }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("7 дней", "30 дней", "90 дней", "Этот год", "Всё время", "Свой период").forEach {
                                FilterChip(selected = range == it, onClick = { range = it }, label = { Text(it) })
                            }
                        }
                        if (range == "Свой период") {
                            DateField("С", customFrom, { picking = "from" }, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            DateField("По", customTo, { picking = "to" }, Modifier.fillMaxWidth())
                        }
                    }
                    item {
                        AppCard {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${summary.sessions} ${pluralRu(summary.sessions, "тренировка", "тренировки", "тренировок")}", style = MaterialTheme.typography.headlineSmall)
                                Text("Выполнено: ${summary.sessions} · запланировано: ${summary.planned}")
                                Text("Без отметки: ${summary.unmarked}")
                                Text("Пропусков: ${summary.skipped}")
                                Text("Дней с тренировками: ${summary.activeDays}")
                                HorizontalDivider()
                                Text("Записей упражнений: ${summary.exercises}")
                                Text("В среднем на тренировку: " + if (summary.sessions == 0) "—" else String.format(Locale("ru"), "%.1f", summary.averageExercises))
                                Text("Разных вариантов упражнений: ${summary.frequencies.size}")
                                Text("Указанных подходов: ${summary.sets}")
                                HorizontalDivider()
                                Text("Общая длительность: ${summary.minutes / 60} ч ${summary.minutes % 60} мин")
                                Text("Средняя длительность: " + if (summary.durationCount == 0) "—" else "${summary.minutes / summary.durationCount} мин")
                                Text("Длительность указана у ${summary.durationCount} из ${summary.sessions} тренировок.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    previous?.let { prior ->
                        item {
                            AppCard { Column(Modifier.padding(16.dp)) {
                                Text("Предыдущий период той же длины", style = MaterialTheme.typography.titleMedium)
                                Text("Выполнено тренировок: ${prior.sessions} → ${summary.sessions}")
                                Text("Дней с тренировками: ${prior.activeDays} → ${summary.activeDays}")
                                Text("Записей упражнений: ${prior.exercises} → ${summary.exercises}")
                            } }
                        }
                    }
                    item {
                        Text("Частота упражнений", style = MaterialTheme.typography.titleMedium)
                        Text("Чаще всего выполняемые упражнения — в начале списка.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(query, { query = it }, label = { Text("Найти упражнение") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    val shown = summary.frequencies.filter { it.title.contains(query.trim(), ignoreCase = true) }
                    if (shown.isEmpty()) item { Text(if (summary.sessions == 0) "За этот период тренировок нет" else "Упражнения не найдены") }
                    items(shown) { exercise ->
                        AppCard(onClick = { opened = exercise }) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(exercise.title, style = MaterialTheme.typography.titleMedium)
                                Text("Записей: ${exercise.entries} · тренировок: ${exercise.sessions}")
                                Text("Указанных подходов: ${exercise.sets}")
                            }
                        }
                    }
                }
            }
        }
    }
    opened?.let { exercise ->
        AlertDialog(onDismissRequest = { opened = null }, title = { Text(exercise.title) },
            text = { LazyColumn { items(exercise.dates) { (id, date) ->
                TextButton(onClick = { sessionId = id }) { Text(java.text.SimpleDateFormat("d MMMM yyyy · HH:mm", Locale("ru")).format(java.util.Date(date))) }
            } } }, confirmButton = { TextButton(onClick = { opened = null }) { Text("Закрыть") } })
    }
    rows.firstOrNull { it.training.id == sessionId }?.let { row ->
        AlertDialog(onDismissRequest = { sessionId = null }, title = { Text("Тренировка") },
            text = { LazyColumn { items(row.exerciseResults.inSessionOrder()) { e ->
                Text(RecordsEngine.exerciseTitle(e.exerciseName, e.isSingleLeg, e.legSide, e.inSpikes,
                    e.inventoryName, e.inventoryUnit, e.inventoryValue, e.resultUnit, e.titleLayout), Modifier.padding(vertical = 6.dp))
            } } }, confirmButton = { TextButton(onClick = { sessionId = null }) { Text("Назад") } })
    }
    picking?.let { target ->
        AppDatePickerDialog(
            initialMillis = if (target == "from") customFrom else customTo,
            onDismiss = { picking = null },
            minMillis = if (target == "to") customFrom else null,
            maxMillis = today,
            onConfirm = {
                if (target == "from") { customFrom = it; if (customTo < it) customTo = it } else customTo = it
                picking = null
            }
        )
    }
}
