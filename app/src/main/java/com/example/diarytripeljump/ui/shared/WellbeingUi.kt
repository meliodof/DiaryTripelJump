package com.example.diarytripeljump.ui.shared

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.presentation.DiaryViewModel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.DailyWellbeing
import com.example.diarytripeljump.data.startOfDay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun wellbeingDate(day: Long) = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(day))

private fun DailyWellbeing.caption() = listOfNotNull(
    physical?.let { "Физически $it/5" }, mental?.let { "Настроение $it/5" }
).joinToString(" · ").ifEmpty { "Заметка за день" }

internal class WellbeingDraft {
    private val changes = mutableStateMapOf<Long, DailyWellbeing>()
    fun entry(day: Long, saved: List<DailyWellbeing>) = changes[day] ?: saved.find { it.day == day }
    fun update(entry: DailyWellbeing) { changes[entry.day] = entry }
    fun forDates(dates: List<Long>) = dates.distinct().mapNotNull { changes[it] }
}

@Composable
internal fun WellbeingFields(viewModel: DiaryViewModel, days: List<Long>, draft: WellbeingDraft) {
    val saved by viewModel.wellbeing.collectAsState()
    days.distinct().forEach { day ->
        key(day) {
            val entry = draft.entry(day, saved)
            var editing by remember { mutableStateOf(false) }
            val available = day <= startOfDay(System.currentTimeMillis())
            val caption = when {
                !available -> "Можно заполнить в день события"
                entry == null -> "Отметить силы и настроение"
                entry.physical == null && entry.mental == null && entry.note == null -> "Будет удалено при сохранении"
                else -> entry.caption()
            }
            OutlinedButton(onClick = { editing = true }, enabled = available, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = CardTextSpacing) {
                    Text("Самочувствие · " + wellbeingDate(day))
                    Text(caption, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (editing) WellbeingDialog(entry ?: DailyWellbeing(day, null, null), entry != null,
                { editing = false }) { draft.update(it); editing = false }
        }
    }
}

@Composable
private fun WellbeingDialog(entry: DailyWellbeing, existing: Boolean, dismiss: () -> Unit, save: (DailyWellbeing) -> Unit) {
    var physical by remember { mutableStateOf(entry.physical) }
    var mental by remember { mutableStateOf(entry.mental) }
    var note by remember { mutableStateOf(entry.note.orEmpty()) }
    val empty = physical == null && mental == null && note.isBlank()
    AlertDialog(onDismissRequest = dismiss, title = { Text("Самочувствие · " + wellbeingDate(entry.day)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Одна запись на день для всех событий. Изменения вступят в силу при сохранении формы. Можно заполнить только одну шкалу. Повторное нажатие снимает оценку.",
                    style = MaterialTheme.typography.bodySmall)
                ScoreRow("Физическое состояние", "1 — нет сил, 5 — много сил", physical) { physical = it }
                ScoreRow("Психологическое состояние", "1 — подавленное настроение, 5 — отличное", mental) { mental = it }
                OutlinedTextField(value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Заметка") }, placeholder = { Text("Сон, усталость, стресс") }, maxLines = 5)
                if (empty && existing) Text("Пустая запись будет удалена.", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } },
        confirmButton = {
            TextButton(enabled = existing || !empty, onClick = {
                save(entry.copy(physical = physical, mental = mental, note = note.trim().ifBlank { null }))
            }) { Text(if (empty && existing) "Удалить запись" else "Применить") }
        })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoreRow(label: String, hint: String, score: Int?, change: (Int?) -> Unit) {
    Column(verticalArrangement = CardTextSpacing) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(hint, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (value in 1..5) {
                FilterChip(selected = score == value, onClick = { change(value.takeUnless { it == score }) },
                    label = { Text(value.toString()) })
            }
        }
    }
}
