package com.example.diarytripeljump.ui.training

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.ui.help.FormHelpRow

import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.*
import com.example.diarytripeljump.data.RunUpAttempt
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect as GeoRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import com.example.diarytripeljump.ui.components.*

/** Строка формы разбега. [board]: 0 — не указано, 1 — заступил, 2 — не доступил, 3 — попал. [move]: 0 — нет, 1 — отнёс, 2 — поднёс. */
private data class RunUpRow(
    /** Результат попытки тройного в метрах; «0» — незачёт. */
    val result: String = "",
    val board: Int = 0,
    val boardFeet: String = "",
    val move: Int = 0,
    val moveCm: String = "",
    val moveFeet: String = ""
) {
    fun toAttempt(): RunUpAttempt {
        val feet = boardFeet.toDoubleOrNull()
        val sign = if (move == 2) -1 else 1
        return RunUpAttempt(
            boardFeet = when (board) {
                1 -> feet
                2 -> feet?.let { -it }
                3 -> 0.0
                else -> null
            },
            moveCm = moveCm.toDoubleOrNull()?.takeIf { move != 0 }?.let { it * sign },
            moveFeet = moveFeet.toDoubleOrNull()?.takeIf { move != 0 }?.let { it * sign }
        )
    }
}

private fun plainNumber(value: Double): String = Math.abs(value).let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }

private fun RunUpAttempt.toRow(): RunUpRow {
    val moved = moveCm ?: moveFeet
    return RunUpRow(
        board = when {
            boardFeet == null -> 0
            boardFeet > 0 -> 1
            boardFeet < 0 -> 2
            else -> 3
        },
        boardFeet = boardFeet?.takeIf { it != 0.0 }?.let { plainNumber(it) } ?: "",
        move = when {
            moved == null -> 0
            moved > 0 -> 1
            else -> 2
        },
        moveCm = moveCm?.let { plainNumber(it) } ?: "",
        moveFeet = moveFeet?.let { plainNumber(it) } ?: ""
    )
}

/**
 * Окно попыток с разбега: попал или нет, сколько стоп, на сколько отнёс или поднёс отметку.
 * [fixedCount] — у старта число попыток задано, и номер попытки сохраняется вместе с пустыми.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RunUpResultsDialog(
    exerciseName: String,
    initial: List<RunUpAttempt>,
    onDismiss: () -> Unit,
    onConfirm: (List<RunUpAttempt>) -> Unit,
    fixedCount: Int? = null,
    /** Тройной прыжок: в каждой попытке ещё и результат; [initialResults] — результаты с тем же номером. */
    withResult: Boolean = false,
    initialResults: List<Double> = emptyList(),
    onConfirmResults: ((List<RunUpAttempt>, List<Double>) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val rows = remember {
        mutableStateListOf<RunUpRow>().apply {
            val count = maxOf(initial.size, if (withResult) initialResults.size else 0)
            addAll((0 until count).map { i ->
                (initial.getOrNull(i)?.toRow() ?: RunUpRow()).let { row ->
                    if (!withResult) row else row.copy(result = initialResults.getOrNull(i)?.let { v -> if (v > 0) plainNumber(v) else "0" } ?: "")
                }
            })
            if (fixedCount != null) {
                while (size < fixedCount) add(RunUpRow())
                while (size > fixedCount) removeAt(lastIndex)
            } else if (isEmpty()) {
                add(RunUpRow())
            }
        }
    }
    val attemptBounds = remember { mutableStateMapOf<Int, GeoRect>() }
    var draggingAttemptIndex by remember { mutableIntStateOf(-1) }
    var draggingAttemptCenterY by remember { mutableFloatStateOf(0f) }
    val attemptDragHaptics = LocalHapticFeedback.current
    fun numeric(v: String) = v.replace(',', '.').filter { it.isDigit() || it == '.' }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_RUNUP) {
            Column(verticalArrangement = CardTextSpacing) {
                Text(text = if (withResult) "Попытки" else "Разбег", style = MaterialTheme.typography.titleLarge)
                Text(text = exerciseName, style = MaterialTheme.typography.bodyMedium, color = cs.primary)
            }
        } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rows.forEachIndexed { i, row ->
                    val currentIndex by rememberUpdatedState(i)
                    val attemptDragHandle = Modifier.pointerInput(rows.size, fixedCount) {
                        if (fixedCount == null) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingAttemptIndex = currentIndex
                                    draggingAttemptCenterY = attemptBounds[currentIndex]?.center?.y ?: 0f
                                    attemptDragHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, delta ->
                                    change.consume()
                                    draggingAttemptCenterY += delta.y
                                    val from = draggingAttemptIndex
                                    val to = attemptBounds.entries.firstOrNull { (index, bounds) ->
                                        index != from && draggingAttemptCenterY in bounds.top..bounds.bottom
                                    }?.key
                                    if (from in rows.indices && to != null && to in rows.indices) {
                                        val moved = rows.removeAt(from)
                                        rows.add(to, moved)
                                        draggingAttemptIndex = to
                                    }
                                },
                                onDragEnd = { draggingAttemptIndex = -1 },
                                onDragCancel = { draggingAttemptIndex = -1 }
                            )
                        }
                    }
                    AppCard(
                        modifier = Modifier
                            .onGloballyPositioned { attemptBounds[i] = it.boundsInRoot() }
                            .alpha(if (draggingAttemptIndex == i) 0.55f else 1f),
                        containerColor = cs.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Попытка ${i + 1}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (rows.size > 1 && fixedCount == null) {
                                    Icon(
                                        imageVector = Icons.Default.DragHandle,
                                        contentDescription = "Удерживайте, чтобы перетащить попытку",
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp).then(attemptDragHandle)
                                    )
                                }
                                if (rows.size > 1 && fixedCount == null) {
                                    IconButton(onClick = { rows.removeAt(i) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Убрать попытку", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            if (withResult) {
                                OutlinedTextField(
                                    value = row.result,
                                    onValueChange = { rows[i] = row.copy(result = numeric(it)) },
                                    label = { Text("Результат") },
                                    suffix = { Text("м") },
                                    supportingText = { Text("0 — незачёт") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            FlowRow(
                                modifier = Modifier.coachTarget("runup.board"),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                listOf(1 to "Заступил", 2 to "Не доступил", 3 to "Попал").forEach { (code, label) ->
                                    ToggleChip(
                                        label = label,
                                        selected = row.board == code,
                                        onClick = { rows[i] = row.copy(board = if (row.board == code) 0 else code) }
                                    )
                                }
                            }
                            if (row.board == 1 || row.board == 2) {
                                OutlinedTextField(
                                    value = row.boardFeet,
                                    onValueChange = { rows[i] = row.copy(boardFeet = numeric(it)) },
                                    label = { Text("Сколько стоп") },
                                    suffix = { Text("ст.") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1 to "Отнёс", 2 to "Поднёс").forEach { (code, label) ->
                                    ToggleChip(
                                        label = label,
                                        selected = row.move == code,
                                        onClick = { rows[i] = row.copy(move = if (row.move == code) 0 else code) }
                                    )
                                }
                            }
                            if (row.move != 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = row.moveCm,
                                        onValueChange = { rows[i] = row.copy(moveCm = numeric(it)) },
                                        label = { Text("В см") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = row.moveFeet,
                                        onValueChange = { rows[i] = row.copy(moveFeet = numeric(it)) },
                                        label = { Text("В стопах") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                if (fixedCount == null) {
                    TextButton(onClick = { rows.add(RunUpRow()) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ещё попытка")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (withResult && onConfirmResults != null) {
                    // пустая попытка (ни результата, ни разбега) не сохраняется
                    val kept = rows.filter { it.result.isNotBlank() || !it.toAttempt().isEmpty }
                    onConfirmResults(kept.map { it.toAttempt() }, kept.map { it.result.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0 })
                } else {
                    val attempts = rows.map { it.toAttempt() }
                    onConfirm(if (fixedCount != null) attempts else attempts.filterNot { it.isEmpty })
                }
            }) { Text("Готово") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
