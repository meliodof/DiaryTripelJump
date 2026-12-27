package com.example.diarytripeljump.ui.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.example.diarytripeljump.ui.components.LocalConfirm
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.presentation.DiaryViewModel
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.StatusPill
import com.example.diarytripeljump.ui.components.rememberTodayStart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun dateLabel(day: Long) = SimpleDateFormat("d MMM yy", Locale("ru")).format(Date(day))

private fun CorrectionPlan.display(value: Double): String {
    val number = when (unit) {
        "%", "из 5" -> String.format(Locale("ru"), "%.1f", value)
        "ст." -> String.format(Locale("ru"), "%.2f", value)
        else -> preparationValue(value, unit)
    }
    return number + " " + unit
}

@Composable
internal fun CorrectionScreen(viewModel: DiaryViewModel, onBack: () -> Unit) {
    val sessions = viewModel.allTrainingsWithExercises.collectAsState().value
    val starts = viewModel.allCompetitions.collectAsState().value
    val ratings = viewModel.wellbeing.collectAsState().value
    val plan = viewModel.correctionPlan.collectAsState().value
    val today = rememberTodayStart()
    val report by produceState<CorrectionReport?>(null, sessions, ratings, starts, plan, today) {
        value = withContext(Dispatchers.Default) {
            correctionReport(sessions, ratings, starts, System.currentTimeMillis(), plan)
        }
    }
    var hidden by rememberSaveable(today) { mutableStateOf(listOf<String>()) }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AnalyticsHeader("Коррекция", HelpTopic.F_CORRECTION, "correction.help", onBack)
        val data = report
        if (data == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }
        val advice = data.advice.filter { it.target.id != plan?.id && it.target.id !in hidden }
        val visible = data.signals.filter { it.plan.id !in hidden && it.plan.id != plan?.id }
        LazyColumn(Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (plan != null) item(key = "control") {
                ControlCard(plan, data.followUp) { viewModel.setCorrectionPlan(null) }
            }
            if (advice.isNotEmpty()) {
                item(key = "recommendations") {
                    Text("Советы · " + advice.size, style = MaterialTheme.typography.titleMedium)
                }
                itemsIndexed(advice, key = { _, tip -> "advice:" + tip.target.id + ":" + tip.title }) { index, tip ->
                    AdviceCard(tip, initiallyOpen = index == 0 && plan == null, canStart = plan == null,
                        accept = {
                            viewModel.setCorrectionPlan(tip.control)
                            list.requestScrollToItem(0)
                        },
                        dismiss = { hidden = hidden + tip.target.id })
                }
            } else if (data.advice.isEmpty() && plan == null) item(key = "empty") {
                val comparable = data.signals.any { it.previous != null }
                AppCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (comparable) "Нет явного ухудшения" else "Собираем данные",
                            style = MaterialTheme.typography.titleMedium)
                        Text(if (comparable) "Сохраните условия контрольных упражнений. После следующих записей сравнение обновится."
                            else "Для сравнения нужны два дня с одним показателем в каждом из двух отрезков по 15 дней. Для проверки отметки запишите четыре разбега подряд без её переноса.",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item(key = "summary") { CorrectionSummary(data) }
            if (visible.isNotEmpty()) item(key = "signals") {
                Text("Показатели", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp))
            }
            items(visible, key = { "signal:" + it.plan.id }) { signal ->
                SignalCard(signal, canStart = plan == null,
                    accept = {
                        viewModel.setCorrectionPlan(signal.plan)
                        list.requestScrollToItem(0)
                    },
                    dismiss = { hidden = hidden + signal.plan.id })
            }
            if (hidden.isNotEmpty()) item(key = "restore") {
                TextButton(onClick = { hidden = emptyList() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Вернуть скрытые · " + hidden.size)
                }
            }
            item(key = "method") {
                Text("Пороги нужны для самопроверки. На результат могут влиять условия, техника и восстановление.",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AdviceCard(
    tip: CorrectionAdvice, initiallyOpen: Boolean, canStart: Boolean,
    accept: () -> Unit, dismiss: () -> Unit
) {
    var open by rememberSaveable(tip.target.id) { mutableStateOf(initiallyOpen) }
    val cs = MaterialTheme.colorScheme
    AppCard {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Disclosure(tip.title, open) { open = !open }
            Text(tip.context, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            if (open) {
                Text("Что изменилось", style = MaterialTheme.typography.titleSmall)
                Surface(shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerLow) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                        tip.facts.forEach { (label, value) -> Fact(label, value) }
                    }
                }
                Text("Возможная причина", style = MaterialTheme.typography.titleSmall)
                Text(tip.hypothesis, style = MaterialTheme.typography.bodyMedium)
                Surface(shape = MaterialTheme.shapes.medium, color = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Что изменить", style = MaterialTheme.typography.titleSmall)
                        Text(tip.action, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Как проверить", style = MaterialTheme.typography.titleSmall)
                Text(tip.check, style = MaterialTheme.typography.bodyMedium)
                if (canStart) Button(onClick = accept, modifier = Modifier.fillMaxWidth()) {
                    Text("Взять на контроль")
                }
                TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text("Скрыть совет") }
            } else {
                tip.facts.firstOrNull()?.let { (label, value) -> Fact(label, value) }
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
            Text(dateLabel(data.first) + " — " + dateLabel(data.today),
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
                PeriodValues("Первые 15 дней", data.earlierSessions.toString(), "Последние 15 дней", data.recentSessions.toString())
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
                    Text(dateLabel(start.resultDate), style = MaterialTheme.typography.bodySmall)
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
private fun SignalCard(signal: CorrectionSignal, canStart: Boolean, accept: () -> Unit, dismiss: () -> Unit) {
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
                Text("Что проверить", style = MaterialTheme.typography.titleSmall)
                Text(plan.action, style = MaterialTheme.typography.bodyMedium)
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
private fun ControlCard(plan: CorrectionPlan, days: List<Pair<Long, Double>>, finish: () -> Unit) {
    val start = plan.id == START_REALIZATION
    val required = if (start) 1 else 3
    val result = days.takeIf { it.size == required }?.map { it.second }?.correctionMedian()
    val confirm = LocalConfirm.current
    AppCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("На контроле · " + days.size + " из " + required, style = MaterialTheme.typography.titleMedium)
            Text(plan.title, style = MaterialTheme.typography.titleLarge)
            Text(plan.action, style = MaterialTheme.typography.bodyMedium)
            PeriodValues("До проверки", plan.display(plan.baseline), "После", result?.let { plan.display(it) } ?: "—")
            if (result == null) {
                val note = when {
                    start -> "Ждём следующий старт с тремя зачётными прыжками минимум за два тренировочных дня в предшествующие 30 дней."
                    plan.id.startsWith("series:") -> "Нужны три дня с сериями от четырёх разбегов с одной отметки после " + dateLabel(plan.day) + "."
                    else -> "Учитываем первые три дня с этим показателем после " + dateLabel(plan.day) + "."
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
            days.forEach { (day, value) -> Fact(dateLabel(day), plan.display(value)) }
            OutlinedButton(onClick = {
                confirm.ask("Завершить контроль?", "Карточка проверки исчезнет. Все записи дневника сохранятся.",
                    "Завершить", false, finish)
            }, modifier = Modifier.fillMaxWidth()) {
                Text(if (result == null) "Остановить контроль" else "Завершить контроль")
            }
        }
    }
}
