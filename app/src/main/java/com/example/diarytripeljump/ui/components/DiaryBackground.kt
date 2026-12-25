package com.example.diarytripeljump.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.DiaryPattern

/** Рисунок остаётся неподвижным за прокручиваемыми экранами. */
fun Modifier.diaryPattern(pattern: DiaryPattern, tint: Color, preview: Boolean = false): Modifier {
    if (pattern == DiaryPattern.NONE) return this
    return drawWithCache {
        val factor = if (preview) 0.53f else 1f
        val step = 32.dp.toPx() * factor
        val ink = tint.copy(alpha = if (preview) 0.36f else if (pattern == DiaryPattern.DOTS) 0.15f else 0.075f)
        val lines = Path()
        val stroke = Stroke(if (preview) 1.dp.toPx() else 1.2.dp.toPx())
        when (pattern) {
            DiaryPattern.TRACK -> {
                var y = -size.width
                while (y < size.height + step * 3) {
                    repeat(4) { lane ->
                        val top = y + lane * step * 0.42f
                        lines.moveTo(0f, top + size.width * 0.62f)
                        lines.cubicTo(size.width * 0.47f, top + size.width * 0.62f,
                            size.width * 0.42f, top, size.width, top)
                    }
                    y += step * 5
                }
            }
            DiaryPattern.WAVES -> {
                var y = 0f
                while (y < size.height + step) {
                    var x = 0f
                    lines.moveTo(x, y)
                    while (x < size.width) {
                        lines.relativeCubicTo(step, -step, step * 2, step, step * 3, 0f)
                        x += step * 3
                    }
                    y += step * 0.8f
                }
            }
            DiaryPattern.GRID -> {
                var x = step / 2
                while (x < size.width) {
                    lines.moveTo(x, 0f); lines.lineTo(x, size.height)
                    x += step
                }
                var y = step / 2
                while (y < size.height) {
                    lines.moveTo(0f, y); lines.lineTo(size.width, y)
                    y += step
                }
            }
            else -> Unit
        }
        onDrawBehind {
            if (pattern == DiaryPattern.DOTS) {
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) {
                        drawCircle(ink, 1.45.dp.toPx(), Offset(x, y))
                        x += step
                    }
                    y += step
                }
            } else drawPath(lines, ink, style = stroke)
        }
    }
}

@Composable
fun PatternPicker(selected: DiaryPattern, onSelect: (DiaryPattern) -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Узор фона") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Выберите узор для всех разделов. Его цвет зависит от темы.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            DiaryPattern.entries.forEach { pattern ->
                val active = selected == pattern
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                    .background(if (active) cs.primaryContainer else cs.surface)
                    .selectable(active, role = Role.RadioButton, onClick = { onSelect(pattern) })
                    .padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(60.dp, 46.dp).clip(MaterialTheme.shapes.small)
                        .background(cs.background).diaryPattern(pattern, cs.primary, preview = true))
                    Text(pattern.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                        color = if (active) cs.onPrimaryContainer else cs.onSurface)
                    RadioButton(selected = active, onClick = null)
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
