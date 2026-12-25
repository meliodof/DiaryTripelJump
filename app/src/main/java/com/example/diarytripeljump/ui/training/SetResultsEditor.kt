package com.example.diarytripeljump.ui.training

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.ui.help.FormHelpRow

import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.ResultUnit
import java.util.*
import com.example.diarytripeljump.data.EntryRules
import com.example.diarytripeljump.data.RecordsEngine
import com.example.diarytripeljump.data.SetResults
import com.example.diarytripeljump.data.formatRecordValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.diarytripeljump.ui.components.*

/**
 * Ввод результатов: полей столько, сколько подходов × повторений, сгруппированы по подходам.
 * У каждого подхода можно отметить, что все его повторения выполнены с одним весом, или задать один вес на все подходы:
 * тогда вводится одно значение, а в список оно записывается на каждое повторение.
 * Лучшая попытка подсвечивается, пустые поля не учитываются.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerSetResultsModalDialog(
    exerciseName: String,
    /** Сколько повторений в каждом подходе. */
    repsBySet: List<Int>,
    unit: ResultUnit,
    isTimed: Boolean = false,
    initialResults: List<Double>,
    onDismiss: () -> Unit,
    onConfirm: (List<Double>) -> Unit,
    /** Подпись плана, если она отличается от числа полей: «3 × 30 сек». */
    planLabel: String = SetResults.label(repsBySet)
) {
    val cs = MaterialTheme.colorScheme
    val sets = repsBySet.size
    val total = repsBySet.sum()
    val starts = repsBySet.runningFold(0) { sum, count -> sum + count }
    fun rangeOf(set: Int) = starts[set] until starts[set + 1]
    val values = remember(repsBySet, initialResults) {
        mutableStateListOf<String>().apply {
            repeat(maxOf(total, initialResults.size)) { i ->
                // без округления: 3.85 должно остаться 3.85, а 130.0 показываться как 130
                add(initialResults.getOrNull(i)?.takeIf { it > 0 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
            }
        }
    }
    var oneForAll by remember(repsBySet) { mutableStateOf(SetResults.sameValueMode(initialResults, repsBySet) == SetResults.ALL) }
    /** Подходы, в которых все повторения выполнены с одним значением. */
    val sameInSet = remember(repsBySet, initialResults) {
        mutableStateListOf<Boolean>().apply { addAll(SetResults.sameBySet(initialResults, repsBySet)) }
    }
    var currentSet by remember(repsBySet) { mutableIntStateOf(0) }
    val multiRepSets = (0 until sets).filter { repsBySet[it] > 1 }

    /** Включённый подход получает первое введённое в нём значение на все повторения. */
    fun setSameInSet(set: Int, same: Boolean) {
        sameInSet[set] = same
        if (same) {
            val range = rangeOf(set)
            val first = range.map { values[it] }.firstOrNull { it.isNotBlank() } ?: ""
            for (i in range) values[i] = first
        }
    }

    /** Общие переключатели: значение разносится на все подходы или на каждый подход сразу. */
    fun applyMode(newMode: Int) {
        oneForAll = newMode == SetResults.ALL
        when (newMode) {
            SetResults.ALL -> {
                val first = values.firstOrNull { it.isNotBlank() } ?: ""
                for (i in 0 until total) values[i] = first
            }
            SetResults.PER_SET -> multiRepSets.forEach { setSameInSet(it, true) }
            else -> for (s in 0 until sets) sameInSet[s] = false
        }
    }

    val unitLabel = when (unit) {
        ResultUnit.SECONDS -> "сек"
        ResultUnit.M -> "м"
        ResultUnit.CM -> "см"
        ResultUnit.KG -> "кг"
        ResultUnit.REPS -> "раз"
        ResultUnit.NONE -> ""
    }
    val word = if (unit == ResultUnit.KG) "вес" else "результат"
    val wordWith = if (unit == ResultUnit.KG) "весом" else "результатом"
    val lowerBetter = RecordsEngine.isLowerBetter(exerciseName, unit)
    val parsed = values.map { it.toDoubleOrNull()?.takeIf { v -> v > 0 } }
    // те же правила, что в рекордах: пустое поле пропускается, введённое значение должно быть верным
    val badIndexes = values.indices.filter { values[it].isNotBlank() && EntryRules.resultError(values[it], unit) != null }
    val valueError = badIndexes.firstOrNull()?.let { EntryRules.resultError(values[it], unit) }
    val filled = parsed.filterNotNull()
    val best = if (lowerBetter) filled.minOrNull() else filled.maxOrNull()
    val bestIndex = if (best == null) -1 else parsed.indexOf(best)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_RESULTS) {
            Column(verticalArrangement = CardTextSpacing) {
                Text(text = "Результаты по подходам", style = MaterialTheme.typography.titleLarge)
                Text(text = exerciseName, style = MaterialTheme.typography.bodyMedium, color = cs.primary)
            }
        } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = if (best != null) cs.primaryContainer else cs.surfaceContainerHigh) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (best != null) Icons.Default.EmojiEvents else Icons.Default.Edit,
                            contentDescription = null,
                            tint = if (best != null) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (best != null) "Лучшая: ${formatRecordValue(best, unit)}, заполнено ${filled.size} из ${values.size}"
                            else "$planLabel: всего ${pluralRu(total, if (isTimed) "подход" else "повторение", if (isTimed) "подхода" else "повторения", if (isTimed) "подходов" else "повторений").let { "$total $it" }}. Пустые значения не учитываются",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (best != null) cs.onPrimaryContainer else cs.onSurfaceVariant
                        )
                    }
                }

                if (total > 1) {
                    FlowRow(
                        modifier = Modifier.coachTarget("results.modes"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ToggleChip(
                            label = "Каждый раз отдельно",
                            selected = !oneForAll && sameInSet.none { it },
                            onClick = { applyMode(SetResults.EACH) }
                        )
                        if (multiRepSets.isNotEmpty() && sets > 1) {
                            ToggleChip(
                                label = "Один $word на каждый подход",
                                selected = !oneForAll && multiRepSets.all { sameInSet[it] },
                                onClick = { applyMode(SetResults.PER_SET) }
                            )
                        }
                        ToggleChip(
                            label = if (sets > 1) "Один $word на все подходы" else "Один $word на весь подход",
                            selected = oneForAll,
                            onClick = { applyMode(SetResults.ALL) }
                        )
                    }
                }

                if (valueError != null) {
                    Text(text = valueError, style = MaterialTheme.typography.bodySmall, color = cs.error)
                }

                if (oneForAll) {
                    SetResultField(
                        number = 1,
                        value = values[0],
                        unitLabel = unitLabel,
                        isBest = bestIndex >= 0,
                        isError = 0 in badIndexes,
                        isLast = true,
                        onChange = { v -> for (i in 0 until total) values[i] = v },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // дополнительные значения не привязаны к плану подходов
                    val groups = (0 until sets).map { rangeOf(it).toList() } +
                        listOfNotNull((total until values.size).toList().takeIf { it.isNotEmpty() })
                    if (groups.size > 1) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { currentSet-- }, enabled = currentSet > 0) {
                                Icon(Icons.Default.KeyboardArrowLeft, "Предыдущий подход")
                            }
                            Text(if (currentSet < sets) "Подход ${currentSet + 1} из $sets" else "Дополнительно")
                            IconButton(onClick = { currentSet++ }, enabled = currentSet < groups.lastIndex) {
                                Icon(Icons.Default.KeyboardArrowRight, "Следующий подход")
                            }
                        }
                    }
                    groups.forEachIndexed { g, group ->
                        if (g != currentSet) return@forEachIndexed
                        val isSet = g < sets
                        if (sets > 1 || !isSet) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (isSet) "Подход ${g + 1}" else "Дополнительные значения",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                if (isSet && group.size > 1) {
                                    ToggleChip(
                                        label = "Все повторения с одним $wordWith",
                                        selected = sameInSet[g],
                                        onClick = { setSameInSet(g, !sameInSet[g]) }
                                    )
                                }
                            }
                        }
                        if (isSet && sameInSet[g]) {
                            SetResultField(
                                number = g + 1,
                                value = values[group.first()],
                                unitLabel = unitLabel,
                                isBest = bestIndex in group,
                                isError = group.first() in badIndexes,
                                isLast = group.last() == values.lastIndex,
                                onChange = { v -> group.forEach { i -> values[i] = v } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            group.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { i ->
                                        SetResultField(
                                            number = i - group.first() + 1,
                                            value = values[i],
                                            unitLabel = unitLabel,
                                            isBest = i == bestIndex,
                                            isError = i in badIndexes,
                                            isLast = i == values.lastIndex,
                                            onChange = { values[i] = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    TextButton(onClick = { values.add(""); currentSet = sets }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isTimed) "Ещё подход" else "Ещё повторение")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = badIndexes.isEmpty(),
                onClick = { onConfirm(values.map { it.toDoubleOrNull() ?: 0.0 }) }
            ) { Text("Готово") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

/** Поле одной попытки: номер в кружке (лучшая — закрашена), число крупно, единица справа. */
@Composable
private fun SetResultField(
    number: Int,
    value: String,
    unitLabel: String,
    isBest: Boolean,
    isLast: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(EntryRules.cleanNumber(v)) },
        isError = isError,
        modifier = modifier,
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium,
        placeholder = { Text("—", style = MaterialTheme.typography.titleMedium) },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (isBest) cs.primary else cs.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$number",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBest) cs.onPrimary else cs.onSurfaceVariant
                )
            }
        },
        suffix = { Text(unitLabel, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (isLast) ImeAction.Done else ImeAction.Next
        ),
        shape = RoundedCornerShape(12.dp)
    )
}
