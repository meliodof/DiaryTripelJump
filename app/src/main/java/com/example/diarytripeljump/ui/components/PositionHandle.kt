package com.example.diarytripeljump.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import kotlin.math.roundToInt

private class Positions {
    // A stable token prevents stale disposal callbacks from unregistering another row.
    val moves = mutableStateMapOf<Int, (Int) -> Unit>()
    val handles = mutableMapOf<Int, Rect>()
    val bounds = mutableMapOf<Any, Pair<Int, Rect>>()
    var source by mutableStateOf<Int?>(null)
    var target by mutableStateOf<Int?>(null)
    var offset by mutableStateOf(Offset.Zero)

    fun at(point: Offset): Int? = bounds.values.firstOrNull { (_, rect) ->
        rect.height > 0 && point in rect
    }?.first

    fun reset() {
        source = null
        target = null
        offset = Offset.Zero
    }
}

private val LocalPositions = compositionLocalOf<Positions?> { null }

/** A group owns only its drop zones. The caller owns list order and persistence. */
@Composable
fun PositionGroup(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPositions provides remember { Positions() }, content = content)
}

fun Modifier.positionTarget(index: Int): Modifier = composed {
    val group = LocalPositions.current ?: return@composed this
    val token = remember(group, index) { Any() }
    val tint = MaterialTheme.colorScheme.primary
    DisposableEffect(group, token) {
        onDispose { group.bounds.remove(token) }
    }
    val feedback = LocalHapticFeedback.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val enabled = group.moves.containsKey(index)
    onGloballyPositioned {
        group.bounds[token] = index to it.boundsInWindow()
        origin = it.positionInWindow()
    }.pointerInput(group, index, enabled) {
        if (!enabled) return@pointerInput
        var ownsDrag = false
        try {
            detectDragGesturesAfterLongPress(
                onDragStart = { point ->
                    val handle = group.handles[index]
                    val touch = origin + point
                    if (group.source == null && handle != null && touch !in handle) {
                        ownsDrag = true
                        group.source = index
                        group.target = index
                        group.offset = touch - handle.center
                        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
                onDragCancel = { if (ownsDrag) group.reset(); ownsDrag = false },
                onDragEnd = {
                    if (ownsDrag) {
                        val to = group.target
                        group.reset()
                        ownsDrag = false
                        if (to != null && to != index) group.moves[index]?.invoke(to)
                    }
                }
            ) { change, delta ->
                if (ownsDrag) {
                    change.consume()
                    group.offset += delta
                    val next = group.at(origin + change.position)
                    if (next != group.target && next != null) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    group.target = next
                }
            }
        } finally {
            if (ownsDrag) group.reset()
        }
    }
        .drawWithContent {
            drawContent()
            val source = group.source
            if (source != null && source != index && group.target == index) {
                val y = if (source < index) size.height else 0f
                drawLine(tint, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
            }
        }
}

/** Both indices are zero-based. Changes are committed once, on release or explicit selection. */
@Composable
fun PositionHandle(
    index: Int,
    count: Int,
    onMove: (Int) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    label: String = "Упражнение"
) {
    val group = LocalPositions.current
    val move by rememberUpdatedState(onMove)
    val feedback = LocalHapticFeedback.current
    var choosing by remember(index, count) { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val active = group?.source == index
    val highlighted = group?.target == index
    val enabled = count > 1 && index in 0 until count
    DisposableEffect(group, index, enabled, count) {
        val action: (Int) -> Unit = { to -> if (to in 0 until count) move(to) }
        if (group != null && enabled) group.moves[index] = action
        onDispose {
            if (group != null && group.moves[index] === action) {
                group.moves.remove(index)
                group.handles.remove(index)
            }
        }
    }
    val background = color.copy(alpha = 0.19f).compositeOver(MaterialTheme.colorScheme.surface)
    val drag = if (group != null && enabled) Modifier.pointerInput(group, index, count) {
        try {
            detectDragGestures(
                onDragStart = {
                    group.source = index
                    group.target = index
                    group.offset = Offset.Zero
                    feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onDragCancel = { group.reset() },
                onDragEnd = {
                    val destination = group.target
                    group.reset()
                    if (destination != null && destination != index && destination in 0 until count) move(destination)
                }
            ) { change, amount ->
                change.consume()
                group.offset += amount
                val next = group.at(origin + change.position)
                if (next != group.target && next != null) {
                    feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                group.target = next
            }
        } finally {
            if (group.source == index) group.reset()
        }
    } else Modifier
    Box(
        modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .onGloballyPositioned {
                origin = it.positionInWindow()
                if (enabled && group != null) group.handles[index] = Rect(origin, Offset(
                    origin.x + it.size.width, origin.y + it.size.height))
            }
            .then(drag)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Выбрать позицию") { choosing = true }
            .semantics {
                contentDescription = "$label, позиция " + (index + 1) + " из " + count
                customActions = buildList {
                    if (index > 0) add(CustomAccessibilityAction("Переместить выше") { move(index - 1); true })
                    if (index + 1 < count) add(CustomAccessibilityAction("Переместить ниже") { move(index + 1); true })
                }
            }, contentAlignment = Alignment.Center
    ) {
        Box(Modifier.sizeIn(minWidth = 34.dp, minHeight = 34.dp)
            .background(if (highlighted) color else background, CircleShape).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center) {
            Text((index + 1).toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = when {
                    !highlighted -> MaterialTheme.colorScheme.onSurface
                    color.luminance() > 0.18f -> Color.Black
                    else -> Color.White
                })
        }
        if (active && group != null) {
            val lift = with(LocalDensity.current) { 56.dp.roundToPx() }
            Popup(alignment = Alignment.Center, offset = IntOffset(group.offset.x.roundToInt(), group.offset.y.roundToInt() - lift)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 6.dp) {
                    Text(group.target?.let { "№ " + (it + 1) } ?: "Отмена",
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    if (choosing) {
        val state = rememberLazyGridState(initialFirstVisibleItemIndex = (index - 4).coerceAtLeast(0))
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Выберите позицию") },
            text = {
                LazyVerticalGrid(columns = GridCells.Adaptive(52.dp), state = state,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 288.dp)) {
                    items(count) { position ->
                        TextButton(onClick = {
                            choosing = false
                            if (position != index) move(position)
                        }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = if (position == index) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                contentColor = if (position == index) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )) { Text((position + 1).toString()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text("Отмена") } }
        )
    }
}
