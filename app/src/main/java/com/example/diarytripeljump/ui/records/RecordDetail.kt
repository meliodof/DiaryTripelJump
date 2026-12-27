package com.example.diarytripeljump.ui.records

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.ui.catalog.styledTitle
import com.example.diarytripeljump.ui.help.HelpIconButton
import com.example.diarytripeljump.ui.help.rememberHelp

import com.example.diarytripeljump.ui.components.coachTarget
import com.example.diarytripeljump.data.*
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.diarytripeljump.ui.components.ChartWindow
import com.example.diarytripeljump.ui.components.pinchZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.diarytripeljump.data.ChartRange
import com.example.diarytripeljump.data.ExerciseGoal
import com.example.diarytripeljump.data.RecordInsights
import com.example.diarytripeljump.data.RecordPoint
import com.example.diarytripeljump.data.RecordSummary
import com.example.diarytripeljump.data.ResultUnit
import com.example.diarytripeljump.data.computeGoalProgress
import com.example.diarytripeljump.data.formatRecordDelta
import com.example.diarytripeljump.data.formatRecordValue
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.IconBadge
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.ui.components.StatusPill
import com.example.diarytripeljump.ui.components.pluralRu
import com.example.diarytripeljump.ui.theme.NumberHero
import com.example.diarytripeljump.ui.theme.NumberLarge
import com.example.diarytripeljump.ui.theme.NumberMedium
import com.example.diarytripeljump.ui.theme.extraColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

private fun fullDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))

/** Экран рекорда: главное число, график всех результатов, темп до цели и история обновлений. */
@Composable
fun RecordDetailScreen(
    record: RecordSummary,
    goal: ExerciseGoal?,
    onDismiss: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onSetGoal: (() -> Unit)? = null,
    competitions: List<Competition> = emptyList()
) {
    val cs = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = cs.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                    Text(
                        text = styledTitle(record.displayName, record.name),
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    HelpIconButton(onClick = rememberHelp(HelpTopic.F_RECORD_DETAIL), id = "detail.help")
                    if (onEdit != null) {
                        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Редактировать") }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.coachTarget("detail.hero")) { RecordHero(record, goal) }
                    Box(modifier = Modifier.coachTarget("detail.chart")) { ChartCard(record, goal, competitions) }
                    if (!record.isAnti) Box(modifier = Modifier.coachTarget("detail.goal")) { GoalCard(record, goal, onSetGoal) }
                    FactsRow(record)
                    HistoryCard(record)
                }
            }
        }
    }
}

/** Значение плавно набирается от нуля: рекорд ощущается, а не просто показывается. */
@Composable
private fun countUp(target: Double): Double {
    val value = remember { Animatable(0f) }
    LaunchedEffect(target) {
        value.animateTo(target.toFloat(), tween(durationMillis = 900, easing = FastOutSlowInEasing))
    }
    return if (value.isRunning || value.value == 0f) value.value.toDouble() else target
}

@Composable
private fun RecordHero(record: RecordSummary, goal: ExerciseGoal?) {
    val extra = MaterialTheme.extraColors
    val onHero = extra.onHero
    val points = record.points
    val season = RecordInsights.seasonBest(points, record.lowerIsBetter)
    val latest = RecordInsights.latest(points)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)), MaterialTheme.shapes.extraLarge)
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (record.isAnti) "АНТИ-РЕКОРД" else "ЛИЧНЫЙ РЕКОРД",
                    style = MaterialTheme.typography.labelMedium,
                    color = onHero.copy(alpha = 0.85f)
                )
                Text(text = fullDate(record.bestDate), style = MaterialTheme.typography.labelMedium, color = onHero.copy(alpha = 0.75f))
            }
            Text(text = formatRecordValue(countUp(record.best), record.unit), style = NumberHero, color = onHero, maxLines = 1)
            Row(modifier = Modifier.fillMaxWidth()) {
                HeroStat("СЕЗОН", season?.let { formatRecordValue(it, record.unit) } ?: "—", Modifier.weight(1f))
                HeroStat("ПОСЛЕДНИЙ", latest?.let { formatRecordValue(it.value, record.unit) } ?: "—", Modifier.weight(1f))
                HeroStat("ЦЕЛЬ", goal?.let { formatRecordValue(it.targetValue, record.unit) } ?: "—", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    val onHero = MaterialTheme.extraColors.onHero
    Column(modifier = modifier, verticalArrangement = CardTextSpacing) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = onHero.copy(alpha = 0.7f), maxLines = 1)
        Text(text = value, style = NumberMedium, color = onHero, maxLines = 1)
    }
}

@Composable
private fun ChartCard(record: RecordSummary, goal: ExerciseGoal?, competitions: List<Competition>) {
    val cs = MaterialTheme.colorScheme
    var range by remember { mutableStateOf(ChartRange.ALL) }
    var byDay by remember(record.key) { mutableStateOf(false) }
    val tabMotion = com.example.diarytripeljump.ui.components.rememberTabMotion(range.ordinal * 2 + if (byDay) 1 else 0)
    val history = remember(record.points, range) { RecordInsights.inRange(record.points, range).sortedBy { it.date } }
    val points = remember(history, byDay) {
        if (byDay) RecordInsights.dailyBest(history, record.lowerIsBetter) else history
    }
    var picked by remember(points) { mutableStateOf<Int?>(null) }
    val shown = points.getOrNull(picked ?: points.lastIndex)

    AppCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                    Text(
                        text = shown?.let { formatRecordValue(it.value, record.unit) } ?: "—",
                        style = NumberLarge,
                        color = cs.onSurface
                    )
                    Text(
                        text = shown?.let { fullDate(it.date) + if (it.isCompetition) " · старт" else " · тренировка" } ?: "Нет результатов",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                Text(
                    text = if (byDay) "${points.size} ${pluralRu(points.size, "день", "дня", "дней")}" else "${points.size} ${pluralRu(points.size, "результат", "результата", "результатов")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
            }
            if (points.isEmpty()) {
                Text(
                    text = "За этот период результатов нет",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp)
                )
            } else {
                if (history.size > 1) SegmentedControl(
                    options = listOf("Все попытки", "Лучшие по дням"),
                    selectedIndex = if (byDay) 1 else 0,
                    onSelect = { byDay = it == 1; picked = null }
                )
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                    ProgressChart(
                        byDay = byDay,
                        points = points,
                        lowerIsBetter = record.lowerIsBetter,
                        target = goal?.targetValue,
                        unit = record.unit,
                        picked = picked,
                        onPick = { picked = it }
                    )
                }
            }
            if (shown != null && shown.isCompetition && RecordInsights.isMainJump(record)) {
                val attempts = remember(shown, competitions) {
                    competitions.flatMap { competition ->
                        competition.datedAttempts(startOfDay(shown.date)).filter {
                            startOfDay(it.date) == startOfDay(shown.date) && kotlin.math.abs(it.value - shown.value) < 0.00001
                        }.map { competition to it }
                    }
                }
                var showAttempts by remember(shown) { mutableStateOf(false) }
                if (attempts.isNotEmpty()) TextButton(onClick = { showAttempts = !showAttempts }) {
                    Text(if (showAttempts) "Скрыть попытки" else "Показать попытки этого результата")
                }
                if (showAttempts) attempts.forEach { (competition, attempt) ->
                    val stage = if (attempt.qualification) "Квалификация" else "Финал"
                    val runUp = RunUp.decode(if (attempt.qualification) competition.qualificationRunUpJson else competition.runUpJson)
                    Text(listOfNotNull(competition.name, "$stage · попытка ${attempt.index + 1}",
                        runUp.getOrNull(attempt.index)?.takeUnless { it.isEmpty }?.let(RunUp::describe),
                        AttemptNotes.decode(competition.attemptNotesJson)[attempt.key]).joinToString("\n"))
                }
            }
            SegmentedControl(
                options = ChartRange.entries.map { it.label },
                selectedIndex = range.ordinal,
                onSelect = { range = ChartRange.entries[it] }
            )
        }
    }
}

/** Линия рисуется слева направо; палец на графике показывает значение любой точки. */
@Composable
private fun ProgressChart(
    byDay: Boolean,
    points: List<RecordPoint>,
    lowerIsBetter: Boolean,
    target: Double?,
    unit: ResultUnit,
    picked: Int?,
    onPick: (Int?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val gold = MaterialTheme.extraColors.gold
    val lineColor = if (points.all { it.isCompetition }) gold else cs.primary
    val haptics = LocalHapticFeedback.current
    val last = points.lastIndex
    val window = remember(points, byDay) { ChartWindow(last.coerceIn(1, 64).toFloat()) }
    val positions = remember(points, byDay) {
        val dates = points.map { startOfDay(it.date) }
        if (byDay) {
            val scale = ChartData.positions(dates, byOrder = false)
            dates.map { scale.getValue(it) }
        } else points.indices.map { if (last == 0) 0.5f else it.toFloat() / last }
    }
    fun position(i: Int) = positions[i]
    val visible = points.indices.filter { window.screen(position(it)) in -0.0001f..1.0001f }
    val firstVisible = visible.firstOrNull() ?: 0
    val lastVisible = visible.lastOrNull() ?: last
    val values = points.subList(firstVisible, lastVisible + 1).map { it.value } + listOfNotNull(target)
    LaunchedEffect(window.start, window.zoom, byDay) {
        if (visible.isEmpty()) {
            window.reset()
            onPick(null)
        } else if ((picked ?: last) !in firstVisible..lastVisible) {
            onPick(lastVisible)
        }
    }
    val (low, high) = ChartData.yBounds(values, ChartMode.ABSOLUTE, false)
    val ticks = ChartData.niceTicks(low, high, 4)
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = cs.onSurfaceVariant)
    val labels = ticks.map { measurer.measure(formatRecordValue(it, unit), style) }
    val density = LocalDensity.current
    val left = (labels.maxOfOrNull { it.size.width } ?: 0) + with(density) { 8.dp.toPx() }
    val inset = with(density) { 7.dp.toPx() }
    fun plotWidth(w: Float) = (w - left - 2 * inset).coerceAtLeast(1f)
    fun x(i: Int, w: Float) = left + inset + window.screen(position(i)) * plotWidth(w)
    fun nearest(px: Float, w: Float): Int {
        val fraction = ((px - left - inset) / plotWidth(w)).coerceIn(0f, 1f)
        return points.indices.minBy { abs(window.screen(position(it)) - fraction) }
    }
    fun y(value: Double, h: Float): Float {
        val fraction = ((value - low) / (high - low)).toFloat()
        return h * (0.1f + 0.8f * (if (lowerIsBetter) fraction else 1f - fraction))
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(180.dp).clipToBounds()
                .pinchZoom(window, onZoom = { onPick(null) })
                .pointerInput(points, byDay, left, inset) {
                    detectTapGestures(onDoubleTap = { window.reset(); onPick(null) }) { tap ->
                        onPick(nearest(tap.x, size.width.toFloat()))
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                .pointerInput(points, byDay, left, inset) {
                    var previous = -1
                    detectHorizontalDragGestures(onDragStart = { previous = -1 }) { change, _ ->
                        val i = nearest(change.position.x, size.width.toFloat())
                        if (i != previous) {
                            previous = i
                            onPick(i)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            ticks.forEachIndexed { i, value ->
                val gy = y(value, h)
                drawLine(cs.outlineVariant, Offset(left, gy), Offset(w, gy))
                drawText(labels[i], topLeft = Offset(0f, gy - labels[i].size.height / 2f))
            }
            clipRect(left = left) {
                val start = (firstVisible - 1).coerceAtLeast(0)
                val end = (lastVisible + 1).coerceAtMost(last)
                val line = Path().apply {
                    moveTo(x(start, w), y(points[start].value, h))
                    for (i in start + 1..end) lineTo(x(i, w), y(points[i].value, h))
                }
                val area = Path().apply {
                    addPath(line)
                    lineTo(x(end, w), h)
                    lineTo(x(start, w), h)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.22f), Color.Transparent)))
                if (target != null) {
                    val gy = y(target, h)
                    drawLine(gold, Offset(left, gy), Offset(w, gy), 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
                }
                drawPath(line, lineColor, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
                val showMarkers = (firstVisible until lastVisible).all { x(it + 1, w) - x(it, w) >= 14.dp.toPx() }
                val selected = picked ?: last
                for (i in firstVisible..lastVisible) {
                    if (!showMarkers && i != selected) continue
                    val center = Offset(x(i, w), y(points[i].value, h))
                    val color = if (points[i].isCompetition) gold else cs.primary
                    if (i == selected) drawCircle(cs.surface, 7.dp.toPx(), center)
                    drawCircle(color, (if (i == selected) 4.5.dp else 3.dp).toPx(), center)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val firstDate = fullDate(points[firstVisible].date)
            val lastDate = fullDate(points[lastVisible].date)
            Text(firstDate, style = style)
            if (firstDate != lastDate) Text(lastDate, style = style)
        }
        if (last > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Результат ${(picked ?: last) + 1} из ${points.size}",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                if (window.isZoomed) TextButton(onClick = { window.reset(); onPick(null) }) { Text("Сброс") }
                if (window.zoom < last.coerceAtMost(64)) TextButton(onClick = {
                    val focus = window.screen(position(picked ?: last)).coerceIn(0f, 1f)
                    window.zoomBy(2f, focus)
                }) { Text("Приблизить") }
            }
            if (window.isZoomed) androidx.compose.material3.Slider(
                value = window.slider, onValueChange = {
                    window.slider = it
                    onPick(points.indices.minBy { abs(window.screen(position(it)) - 0.5f) })
                }
            )
        }
    }
}

@Composable
private fun GoalCard(record: RecordSummary, goal: ExerciseGoal?, onSetGoal: (() -> Unit)?) {
    val cs = MaterialTheme.colorScheme
    val extra = MaterialTheme.extraColors
    AppCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(icon = Icons.Default.Flag, tint = extra.gold, size = 38.dp, iconSize = 20.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                    Text(text = "Цель", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Text(
                        text = goal?.let { formatRecordValue(it.targetValue, record.unit) } ?: "Не поставлена",
                        style = NumberMedium,
                        color = cs.onSurface
                    )
                }
                if (goal != null && computeGoalProgress(goal, record.best).achieved) {
                    StatusPill("Достигнута", extra.onGoldContainer, extra.goldContainer)
                }
            }
            if (goal != null) {
                val progress = computeGoalProgress(goal, record.best)
                LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
                val remaining = progress.remaining
                if (remaining != null) {
                    val weeks = RecordInsights.weeksLeft(goal.deadline)
                    val pace = RecordInsights.weeklyPace(record.best, goal.targetValue, goal.deadline)
                    Text(
                        text = if (weeks != null && pace != null) {
                            "Осталось ${formatRecordValue(remaining, record.unit)}: $weeks ${pluralRu(weeks, "неделя", "недели", "недель")}, " +
                                "примерно ${RecordInsights.formatPace(pace, record.unit)} в неделю"
                        } else "Осталось ${formatRecordValue(remaining, record.unit)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface
                    )
                }
            }
            if (onSetGoal != null) {
                FilledTonalButton(onClick = onSetGoal, modifier = Modifier.fillMaxWidth()) {
                    Text(if (goal == null) "Поставить цель" else "Изменить цель")
                }
            }
        }
    }
}

@Composable
private fun FactsRow(record: RecordSummary) {
    val trend = RecordInsights.trend(record.points, record.lowerIsBetter)
    val days = RecordInsights.daysHeld(record.bestDate)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FactTile(record.attempts.toString(), "результатов", Modifier.weight(1f))
        FactTile(days.toString(), "${pluralRu(days, "день", "дня", "дней")} держится", Modifier.weight(1f))
        FactTile(
            value = trend?.let { (if (it >= 0) "+" else "−") + formatRecordValue(abs(it), record.unit) } ?: "—",
            label = "форма",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FactTile(value: String, label: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    AppCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = CardTextSpacing) {
            Text(text = value, style = NumberMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HistoryCard(record: RecordSummary) {
    val cs = MaterialTheme.colorScheme
    val extra = MaterialTheme.extraColors
    val entries = record.history.reversed()
    Text(text = "История рекорда", style = MaterialTheme.typography.titleMedium, color = cs.onBackground)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEachIndexed { index, entry ->
            AppCard(containerColor = if (index == 0) cs.primaryContainer.copy(alpha = 0.32f)
                else cs.surfaceContainerLow, border = null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(
                        icon = if (index == 0) Icons.Default.EmojiEvents else Icons.Default.History,
                        tint = if (index == 0) extra.gold else cs.onSurfaceVariant,
                        size = 36.dp,
                        iconSize = 18.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                        Text(text = formatRecordValue(entry.value, record.unit), style = NumberMedium, color = cs.onSurface)
                        Text(
                            text = buildList {
                                add(fullDate(entry.date))
                                add(if (entry.isCompetition) "старт" else "тренировка")
                                if (!entry.inventoryLabel.isNullOrBlank()) add(entry.inventoryLabel)
                            }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    if (entry.previousValue != null) {
                        StatusPill(
                            text = formatRecordDelta(entry.value, entry.previousValue, record.unit),
                            contentColor = cs.onPrimaryContainer,
                            containerColor = cs.primaryContainer
                        )
                    }
                }
            }
        }
    }
}

/** Маленький график без осей: динамика одним взглядом. */
@Composable
fun Sparkline(values: List<Double>, lowerIsBetter: Boolean, color: Color, modifier: Modifier = Modifier) {
    val reveal = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { reveal.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing)) }
    Canvas(modifier = modifier.clipToBounds()) {
        if (values.isEmpty()) return@Canvas
        val low = values.min()
        val span = values.max() - low
        val inset = minOf(5.dp.toPx(), size.width / 2, size.height / 2)
        val line = Path()
        var lastPoint = Offset.Zero
        values.forEachIndexed { i, value ->
            val x = if (values.size == 1) size.width / 2 else inset + i.toFloat() / values.lastIndex * (size.width - 2 * inset)
            val share = if (span == 0.0) 0.5f else ((value - low) / span).toFloat()
            val y = inset + (if (lowerIsBetter) share else 1f - share) * (size.height - 2 * inset)
            lastPoint = Offset(x, y)
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        clipRect(right = size.width * reveal.value) {
            val area = Path().apply {
                addPath(line)
                lineTo(lastPoint.x, size.height)
                lineTo(inset, size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent)))
            drawPath(line, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color, 3.dp.toPx(), lastPoint)
        }
    }
}

private class Confetti(val x: Float, val delay: Float, val speed: Float, val drift: Float, val spin: Float, val size: Float, val color: Color)

/** Новый рекорд: конфетти, вибрация и разница с прошлым результатом. Нажатие закрывает окно. */
@Composable
fun RecordCelebration(record: RecordSummary, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val extra = MaterialTheme.extraColors
    val haptics = LocalHapticFeedback.current
    val pieces = remember {
        val colors = listOf(extra.gold, cs.primary, cs.secondary, cs.tertiary, Color.White)
        List(110) {
            Confetti(
                x = Random.nextFloat(), delay = Random.nextFloat() * 0.35f, speed = 0.7f + Random.nextFloat() * 0.6f,
                drift = (Random.nextFloat() - 0.5f) * 0.25f, spin = Random.nextFloat() * 900f,
                size = 6f + Random.nextFloat() * 10f, color = colors.random()
            )
        }
    }
    val time = remember { Animatable(0f) }
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(durationMillis = 3000, easing = LinearEasing))
        delay(600)
        onDismiss()
    }
    val previous = record.history.lastOrNull()?.previousValue

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                pieces.forEach { p ->
                    val t = ((time.value - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
                    if (t > 0f) {
                        val center = Offset(
                            (p.x + p.drift * t) * size.width,
                            -40f + t * p.speed * (size.height + 80f)
                        )
                        rotate(degrees = p.spin * t, pivot = center) {
                            drawRect(
                                color = p.color.copy(alpha = (1.3f - t).coerceIn(0f, 1f)),
                                topLeft = Offset(center.x - p.size / 2, center.y - p.size / 3),
                                size = Size(p.size, p.size * 0.6f)
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .padding(32.dp)
                    .scale(pop.value),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = extra.gold, modifier = Modifier.size(72.dp))
                Text(text = "НОВЫЙ РЕКОРД", style = MaterialTheme.typography.titleMedium, color = extra.gold)
                Text(text = formatRecordValue(record.best, record.unit), style = NumberHero, color = Color.White)
                Text(
                    text = record.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                if (previous != null) {
                    Text(
                        text = formatRecordDelta(record.best, previous, record.unit),
                        style = NumberMedium,
                        color = extra.gold
                    )
                }
            }
        }
    }
}

/** Единицы для подсказки на главной: тройной прыжок считается в метрах. */
fun RecordSummary.isMainJump(): Boolean = RecordInsights.isMainJump(this)
