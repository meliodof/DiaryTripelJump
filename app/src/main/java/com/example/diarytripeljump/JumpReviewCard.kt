package com.example.diarytripeljump

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.coachTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun reviewDate(time: Long) = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(time))

@Composable
internal fun JumpReviewCard(viewModel: DiaryViewModel, start: StartWithResult?) {
    val rows = viewModel.allTrainingsWithExercises.collectAsState().value
    val competitions by viewModel.allCompetitions.collectAsState()
    val ratings = viewModel.wellbeing.collectAsState().value
    var expanded by rememberSaveable { mutableStateOf(false) }
    val today = startOfDay(System.currentTimeMillis())
    val report = key(rows, ratings, start, today) {
        produceState<JumpReview?>(null) {
            value = withContext(Dispatchers.Default) { jumpReview(rows, ratings, start, System.currentTimeMillis()) }
        }.value
    }
    AppCard(modifier = Modifier.coachTarget("analytics.review")) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(start?.let { "Подсказка · " + it.competition.name } ?: "Подсказка на сегодня",
                style = MaterialTheme.typography.titleMedium)
            if (report == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Text(reviewDate(report.from) + " — " + reviewDate(report.through), style = MaterialTheme.typography.bodySmall)
                val base = report.potential
                Text(if (base == null) "Полный разбег · ${report.top.size} из 3 попыток"
                    else "Ориентир · ${metres(base)}", style = MaterialTheme.typography.titleLarge)
                report.result?.let { result ->
                    Text("На старте · " + metres(result) + (report.realization?.let {
                        String.format(Locale("ru"), " · реализация %.1f %%", it)
                    } ?: " · пока без процента"), style = MaterialTheme.typography.titleSmall)
                }
                Text(report.advice, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (expanded) "Скрыть расчёт" else "Как получена подсказка")
                }
                if (expanded) {
                    HorizontalDivider()
                    Text("Потенциал прыжка", style = MaterialTheme.typography.titleSmall)
                    Text("Ориентир — среднее трёх лучших зачётных попыток с полного разбега за 30 дней. Для соревнования берутся дни до первого выступления. Реализация — лучший результат старта, делённый на ориентир, в процентах.")
                    if (report.top.isNotEmpty()) Text(report.top.joinToString(" · ") { metres(it) } +
                        "\nТренировок с зачётными прыжками — ${report.sessions}.")
                    if (start == null) Text("Для расчёта реализации выберите соревнование с результатом.")
                    Text("Что учтено", style = MaterialTheme.typography.titleSmall)
                    report.evidence.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text("Сначала учитываются силы и настроение, затем попадания на брусок, динамика упражнений и результат старта. Пороги для внимания — средняя оценка до 2,5 из 5 хотя бы за два дня, треть заступов или разброс от половины стопы при четырёх отметках, снижение лучшего результата от 3 %. Это ориентиры для обсуждения с тренером. Ветер и покрытие не учтены.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
