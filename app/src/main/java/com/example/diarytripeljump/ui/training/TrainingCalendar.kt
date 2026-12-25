package com.example.diarytripeljump.ui.training

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.ui.help.FormHelpRow

import com.example.diarytripeljump.data.performanceDates
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.Competition
import com.example.diarytripeljump.data.TrainingWithExercises
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.border
import com.example.diarytripeljump.data.TrainingPeriod
import com.example.diarytripeljump.data.PeriodRules
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.diarytripeljump.data.startOfDay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect as GeoRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.diarytripeljump.ui.components.*

private val PeriodColorOptions = listOf(
    "#2E7D6B", "#2B5CA8", "#B8471F", "#8E44AD", "#C79100", "#D81B60", "#00838F", "#6D4C41"
)

/** Карточка периода: цветная полоса слева, даты, длительность, статус и прогресс текущего периода. */
@Composable
internal fun PeriodCard(
    period: TrainingPeriod,
    todayStart: Long,
    onShow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val color = parseHexColor(period.colorHex)
    val fmt = remember { SimpleDateFormat("d MMM yyyy", Locale("ru")) }
    val start = startOfDay(period.startDate)
    val end = startOfDay(period.endDate)
    val totalDays = (Math.round((end - start) / 86_400_000.0) + 1).toInt()
    val status = when {
        todayStart < start -> 0
        todayStart > end -> 2
        else -> 1
    }
    val passed = if (status == 1) (Math.round((todayStart - start) / 86_400_000.0) + 1).toInt() else 0

    AppCard(
        onClick = onShow,
        containerColor = color.copy(alpha = if (status == 1) 0.10f else 0.04f),
        border = BorderStroke(1.dp, color.copy(alpha = if (status == 1) 0.55f else 0.25f))
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(color)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, top = 8.dp, bottom = 12.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                        Text(text = period.name, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        Text(
                            text = "${fmt.format(Date(period.startDate))} — ${fmt.format(Date(period.endDate))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    OverflowMenu(
                        actions = listOf(
                            MenuAction("Редактировать", Icons.Default.Edit, onClick = onEdit),
                            MenuAction("Удалить", Icons.Default.DeleteOutline, destructive = true, onClick = onDelete)
                        )
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = when (status) {
                            0 -> "Впереди"
                            1 -> "Идёт сейчас"
                            else -> "Завершён"
                        },
                        contentColor = if (status == 1) Color.White else color,
                        containerColor = if (status == 1) color else color.copy(alpha = 0.16f)
                    )
                    StatusPill(
                        text = "$totalDays ${pluralRu(totalDays, "день", "дня", "дней")}",
                        contentColor = cs.onSurfaceVariant,
                        containerColor = cs.surfaceContainerHigh
                    )
                }
                if (status == 1) {
                    Column(modifier = Modifier.padding(end = 12.dp), verticalArrangement = CardTextSpacing) {
                        LinearProgressIndicator(
                            progress = { passed.toFloat() / totalDays },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = color,
                            trackColor = color.copy(alpha = 0.18f)
                        )
                        Text(
                            text = "День $passed из $totalDays",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Окно «Подготовительный период»: название, даты начала и окончания, цвет на календаре. */
@Composable
fun PeriodEditorDialog(
    initial: TrainingPeriod?,
    existingPeriods: List<TrainingPeriod> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (name: String, start: Long, end: Long, colorHex: String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val today = remember { startOfDay(System.currentTimeMillis()) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var start by remember { mutableStateOf(initial?.startDate ?: today) }
    var end by remember { mutableStateOf(initial?.endDate ?: (today + 28L * 24 * 60 * 60 * 1000)) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: PeriodColorOptions.first()) }
    var showNameError by remember { mutableStateOf(false) }
    var pickingStart by remember { mutableStateOf(false) }

    // Два периода с одной датой начала недопустимы; вложенность и общий конец — можно
    val effectiveStart = minOf(start, end)
    val conflict = remember(existingPeriods, effectiveStart, initial?.id) {
        PeriodRules.findStartConflict(existingPeriods, effectiveStart, initial?.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_PERIOD) {
            Text(
                text = if (initial == null) "Подготовительный период" else "Редактировать период",
                fontWeight = FontWeight.Bold
            )
        } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpandableTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) showNameError = false
                    },
                    label = { Text("Название периода") },
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text("Введите название") }
                    } else null,
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                // Даты выбираются одним календарём-диапазоном; быстрые варианты — от даты начала
                val rangeFmt = remember { SimpleDateFormat("d MMM yyyy", Locale("ru")) }
                val days = (Math.round((startOfDay(maxOf(start, end)) - startOfDay(minOf(start, end))) / 86_400_000.0) + 1).toInt()
                Surface(
                    onClick = { pickingStart = true },
                    shape = RoundedCornerShape(14.dp),
                    color = parseHexColor(colorHex).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, parseHexColor(colorHex).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, tint = parseHexColor(colorHex))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                            Text(
                                text = "${rangeFmt.format(Date(minOf(start, end)))} — ${rangeFmt.format(Date(maxOf(start, end)))}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "$days ${pluralRu(days, "день", "дня", "дней")} · нажмите, чтобы выбрать на календаре",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 6, 8, 12).forEach { weeks ->
                        val presetEnd = minOf(start, end) + (weeks * 7 - 1) * 86_400_000L
                        FilterChip(
                            selected = days == weeks * 7,
                            onClick = {
                                start = minOf(start, end)
                                end = presetEnd
                            },
                            label = { Text("$weeks нед.") }
                        )
                    }
                }
                if (conflict != null) {
                    val fmtC = SimpleDateFormat("d MMMM yyyy", Locale("ru"))
                    Text(
                        text = "Период «${conflict.name}» уже начинается ${fmtC.format(Date(conflict.startDate))}. " +
                            "Выберите другую дату начала — период может вкладываться в другой или заканчиваться в тот же день.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.error
                    )
                }

                Text(text = "Цвет на календаре", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PeriodColorOptions.forEach { hex ->
                        val selected = hex.equals(colorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Выбрано",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = conflict == null, onClick = {
                if (name.isBlank()) showNameError = true
                else onSave(name.trim(), minOf(start, end), maxOf(start, end), colorHex)
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (pickingStart) {
        PeriodRangePickerDialog(
            initialStart = minOf(start, end),
            initialEnd = maxOf(start, end),
            onDismiss = { pickingStart = false },
            onConfirm = { s, e ->
                start = s
                end = e
                pickingStart = false
            }
        )
    }
}

/** Выбор периода на одном календаре: первое нажатие — начало, второе — конец, диапазон подсвечивается. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodRangePickerDialog(
    initialStart: Long,
    initialEnd: Long,
    onDismiss: () -> Unit,
    onConfirm: (start: Long, end: Long) -> Unit
) {
    // DateRangePicker работает в UTC: переводим локальные даты в UTC-полночь и обратно
    fun toUtc(local: Long): Long {
        val c = Calendar.getInstance().apply { timeInMillis = local }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
    fun fromUtc(utc: Long): Long {
        val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
        return Calendar.getInstance().apply {
            clear()
            set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = toUtc(initialStart),
        initialSelectedEndDateMillis = toUtc(initialEnd)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                onClick = {
                    val s = state.selectedStartDateMillis ?: return@TextButton
                    val e = state.selectedEndDateMillis ?: return@TextButton
                    onConfirm(fromUtc(s), fromUtc(e))
                }
            ) { Text("Готово") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    ) {
        DateRangePicker(
            state = state,
            modifier = Modifier.weight(1f),
            title = {
                Text(
                    text = "Выберите начало и конец периода",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                )
            },
            showModeToggle = false
        )
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun calDayKey(millis: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

internal fun formatDayTitle(millis: Long): String {
    return SimpleDateFormat("EEEE, d MMMM", Locale("ru"))
        .format(Date(millis))
        .replaceFirstChar { it.uppercase() }
}

/** Календарь месяца: крупные ячейки (≈48dp), индикаторы тренировок, пропусков и стартов. */
@Composable
fun CompactTrainingCalendarWidget(
    currentMonth: Calendar,
    onMonthChange: (Calendar) -> Unit,
    selectedDateMillis: Long?,
    onDateSelected: (Long) -> Unit,
    trainingsList: List<TrainingWithExercises>,
    competitionsList: List<Competition> = emptyList(),
    periods: List<TrainingPeriod> = emptyList(),
    /** Перенос записей дня: удерживайте день с тренировкой и перетащите его на другой. */
    onMoveDay: ((fromDay: Long, toDay: Long) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val monthFormat = remember { SimpleDateFormat("LLLL yyyy", Locale("ru")) }

    // перетаскивание дня: границы ячеек в координатах окна, откуда тянем и где сейчас палец
    val cellBounds = remember { HashMap<Long, GeoRect>() }
    var dragFrom by remember { mutableStateOf<Long?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    val dropTarget = dragFrom?.let { cellBounds.entries.firstOrNull { (_, r) -> r.contains(dragPos) }?.key }
    val monthTitle = remember(currentMonth.timeInMillis) {
        monthFormat.format(currentMonth.time).replaceFirstChar { it.uppercase() }
    }

    val trainedKeys = remember(trainingsList) {
        trainingsList.filter { !it.training.isSkipped && it.training.completed == true }.map { calDayKey(it.training.date) }.toSet()
    }
    val pendingKeys = remember(trainingsList) {
        trainingsList.filter { !it.training.isSkipped && it.training.completed != true }.map { calDayKey(it.training.date) }.toSet()
    }
    val skippedKeys = remember(trainingsList) {
        trainingsList.filter { it.training.isSkipped }.map { calDayKey(it.training.date) }.toSet()
    }
    val competitionKeys = remember(competitionsList) {
        competitionsList.flatMap { it.performanceDates() }.map(::calDayKey).toSet()
    }

    // Границы периодов — по началу дня, чтобы сравнение было по датам, а не по времени
    val periodRanges = remember(periods) {
        periods.map { Triple(it, startOfDay(it.startDate), startOfDay(it.endDate)) }
    }
    val monthPeriods = remember(periods, currentMonth.timeInMillis) {
        val first = (currentMonth.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis.let { startOfDay(it) }
        val last = (currentMonth.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }.timeInMillis.let { startOfDay(it) }
        periodRanges.filter { (_, st, en) -> st <= last && en >= first }.map { it.first }
    }

    val selectedKey = selectedDateMillis?.let { calDayKey(it) }
    val todayKey = calDayKey(rememberTodayStart())

    val weeks = remember(currentMonth.timeInMillis) {
        val cal = currentMonth.clone() as Calendar
        cal.set(Calendar.DAY_OF_MONTH, 1)
        var offset = cal.get(Calendar.DAY_OF_WEEK) - 2
        if (offset < 0) offset += 7
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<Calendar?>()
        repeat(offset) { cells.add(null) }
        for (d in 1..maxDays) {
            val dayCal = cal.clone() as Calendar
            dayCal.set(Calendar.DAY_OF_MONTH, d)
            cells.add(dayCal)
        }
        while (cells.size % 7 != 0) cells.add(null)
        cells.chunked(7)
    }

    val isCurrentMonth = remember(currentMonth.timeInMillis) {
        val now = Calendar.getInstance()
        now.get(Calendar.YEAR) == currentMonth.get(Calendar.YEAR) &&
            now.get(Calendar.MONTH) == currentMonth.get(Calendar.MONTH)
    }

    AppCard {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val newCal = currentMonth.clone() as Calendar
                    newCal.add(Calendar.MONTH, -1)
                    onMonthChange(newCal)
                }) {
                    Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "Предыдущий месяц")
                }

                Text(
                    text = monthTitle,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center
                )

                if (!isCurrentMonth || selectedKey != todayKey) {
                    TextButton(onClick = {
                        onMonthChange(Calendar.getInstance())
                        onDateSelected(System.currentTimeMillis())
                    }) { Text(text = "Сегодня") }
                }

                IconButton(onClick = {
                    val newCal = currentMonth.clone() as Calendar
                    newCal.add(Calendar.MONTH, 1)
                    onMonthChange(newCal)
                }) {
                    Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Следующий месяц")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEachIndexed { column, dayCal ->
                        if (dayCal == null) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val key = calDayKey(dayCal.timeInMillis)
                            val dayStart = startOfDay(dayCal.timeInMillis)
                            val isSelected = key == selectedKey
                            val isToday = key == todayKey
                            val hasCompetition = key in competitionKeys
                            val hasTraining = key in trainedKeys
                            val pending = key in pendingKeys
                            val hasSkipped = key in skippedKeys

                            // Периоды могут вкладываться: «главный» — самый короткий, остальные — тонкие полоски снизу
                            val covering = periodRanges.filter { (_, st, en) -> dayStart in st..en }
                            val period = covering.minWithOrNull(
                                compareBy<Triple<TrainingPeriod, Long, Long>> { it.third - it.second }.thenByDescending { it.second }
                            )
                            val otherPeriods = covering.filter { it !== period }.take(2)
                            val periodColor = period?.let { parseHexColor(it.first.colorHex) }
                            val isPeriodStart = period != null && dayStart == period.second
                            val isPeriodEnd = period != null && dayStart == period.third
                            val isEdge = isPeriodStart || isPeriodEnd
                            val canDrag = onMoveDay != null && (hasTraining || pending || hasSkipped)
                            val isDragSource = dragFrom == dayStart
                            val isDropTarget = dropTarget == dayStart && dragFrom != dayStart

                            val dotOnSelected = Color.White
                            var circleModifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) cs.primary else Color.Transparent)
                            circleModifier = when {
                                isDropTarget -> circleModifier.border(BorderStroke(2.5.dp, cs.tertiary), CircleShape)
                                isSelected -> circleModifier
                                isToday -> circleModifier.border(BorderStroke(1.5.dp, cs.primary), CircleShape)
                                else -> circleModifier
                            }
                            val onFill = isSelected

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .onGloballyPositioned { cellBounds[dayStart] = it.boundsInRoot() }
                                    .alpha(if (isDragSource) 0.4f else 1f)
                                    .then(
                                        if (!canDrag) Modifier else Modifier.pointerInput(dayStart) {
                                            // долгое нажатие и перетаскивание переносит записи дня на другую дату
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { local ->
                                                    dragFrom = dayStart
                                                    dragPos = (cellBounds[dayStart]?.topLeft ?: Offset.Zero) + local
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDrag = { change, delta ->
                                                    change.consume()
                                                    dragPos += delta
                                                },
                                                onDragEnd = {
                                                    val from = dragFrom
                                                    val to = cellBounds.entries.firstOrNull { (_, r) -> r.contains(dragPos) }?.key
                                                    dragFrom = null
                                                    if (from != null && to != null && to != from) onMoveDay?.invoke(from, to)
                                                },
                                                onDragCancel = { dragFrom = null }
                                            )
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                // Период — обводка без заливки: сплошной контур через неделю,
                                // скругляется на днях начала и окончания периода
                                if (periodColor != null) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val stroke = 1.6.dp.toPx()
                                        val bandH = size.height * 0.78f
                                        val top = (size.height - bandH) / 2 + stroke / 2
                                        val bottom = top + bandH - stroke
                                        val r = (bottom - top) / 2
                                        val inset = 3.dp.toPx() + stroke / 2
                                        val left = if (isPeriodStart) inset else 0f
                                        val right = if (isPeriodEnd) size.width - inset else size.width
                                        val outline = Path()
                                        when {
                                            isPeriodStart && isPeriodEnd ->
                                                outline.addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(r)))
                                            isPeriodStart -> {
                                                outline.moveTo(right, top)
                                                outline.lineTo(left + r, top)
                                                outline.arcTo(GeoRect(left, top, left + 2 * r, bottom), 270f, -180f, false)
                                                outline.lineTo(right, bottom)
                                            }
                                            isPeriodEnd -> {
                                                outline.moveTo(left, top)
                                                outline.lineTo(right - r, top)
                                                outline.arcTo(GeoRect(right - 2 * r, top, right, bottom), 270f, 180f, false)
                                                outline.lineTo(left, bottom)
                                            }
                                            else -> {
                                                outline.moveTo(0f, top)
                                                outline.lineTo(size.width, top)
                                                outline.moveTo(0f, bottom)
                                                outline.lineTo(size.width, bottom)
                                            }
                                        }
                                        drawPath(outline, periodColor, style = Stroke(width = stroke))
                                    }
                                }
                                // Внешние (вложенные) периоды — непрерывные линии снизу ячейки
                                if (otherPeriods.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        otherPeriods.forEach { (p, st, en) ->
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .padding(
                                                        start = if (dayStart == st) 6.dp else 0.dp,
                                                        end = if (dayStart == en) 6.dp else 0.dp
                                                    )
                                                    .background(parseHexColor(p.colorHex).copy(alpha = 0.8f))
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = circleModifier.clickable { onDateSelected(dayCal.timeInMillis) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = dayCal.get(Calendar.DAY_OF_MONTH).toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isToday || isEdge || hasTraining || hasCompetition) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> cs.onPrimary
                                                isToday -> cs.primary
                                                else -> cs.onSurface
                                            }
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.height(5.dp)
                                        ) {
                                            if (hasCompetition) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(if (onFill) dotOnSelected else cs.tertiary))
                                            }
                                            if (hasTraining) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(if (onFill) dotOnSelected else cs.primary))
                                            }
                                            if (pending) {
                                                Box(Modifier.size(5.dp).border(1.dp, if (onFill) dotOnSelected else cs.onSurface, CircleShape))
                                            }
                                            if (hasSkipped) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(if (onFill) dotOnSelected else cs.error))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                color = cs.outlineVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem(color = cs.primary, label = "Выполнена")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).border(1.dp, cs.onSurface, CircleShape))
                    Text(" В плане / идёт", style = MaterialTheme.typography.labelSmall)
                }
                LegendItem(color = cs.error, label = "Пропуск")
                LegendItem(color = cs.tertiary, label = "Старт")
            }
            if (dragFrom != null) {
                Text("Отпустите на нужном дне", style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary, modifier = Modifier.padding(horizontal = 8.dp))
            }
            if (monthPeriods.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    monthPeriods.forEach { period ->
                        LegendItem(color = parseHexColor(period.colorHex), label = period.name)
                    }
                    if (monthPeriods.size > 1) {
                        Text(
                            text = "линия снизу — внешний период",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
