package com.example.diarytripeljump.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.diarytripeljump.ui.theme.extraColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Отступ между названием, значением и пояснением внутри одного блока. */
internal val CardTextSpacing = Arrangement.spacedBy(6.dp)

/**
 * Базовая карточка приложения: плоская, тональная, с тонкой обводкой вместо тяжёлых теней.
 * Если передан [onClick] — карточка кликабельна и получает ripple.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    if (onClick != null) {
        // лёгкое проседание под пальцем: карточка отвечает на нажатие сразу
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(targetValue = if (pressed) 0.985f else 1f, label = "cardPress")
        Surface(
            onClick = onClick,
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            shape = shape,
            color = containerColor,
            border = border,
            interactionSource = interaction
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border
        ) {
            Column(content = content)
        }
    }
}

/** Заголовок секции в sentence case + необязательное действие справа. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = CardTextSpacing) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Круглый значок с иконкой на тонированном фоне. */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    container: Color = tint.copy(alpha = 0.14f),
    size: androidx.compose.ui.unit.Dp = 40.dp,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp
) {
    val background = container.compositeOver(MaterialTheme.colorScheme.surface)
    val foregroundLuminance = tint.luminance()
    val backgroundLuminance = background.luminance()
    val contrast = (maxOf(foregroundLuminance, backgroundLuminance) + 0.05f) /
        (minOf(foregroundLuminance, backgroundLuminance) + 0.05f)
    val iconColor = if (contrast >= 3f) tint else if (backgroundLuminance > 0.179f) Color.Black else Color.White
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.medium)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Небольшая «таблетка» со статусом: «PB», «Сегодня», «Пропуск». */
@Composable
fun StatusPill(
    text: String,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** Распределяем ширину с учётом полных подписей и чисел при системном масштабе шрифта. */
@Composable
fun StatTiles(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(modifier = modifier.fillMaxWidth(), content = content) { tiles, constraints ->
        val gap = 10.dp.roundToPx()
        val widths = tiles.map { it.maxIntrinsicWidth(Constraints.Infinity) + 1 }
        val gaps = gap * (tiles.size - 1).coerceAtLeast(0)
        val needed = widths.sum() + gaps
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(needed, constraints.minWidth)
        val stacked = needed > width
        val extra = (width - needed).coerceAtLeast(0)
        val cells = tiles.mapIndexed { index, tile ->
            val cellWidth = if (stacked) width else widths[index] +
                extra / tiles.size + (if (index < extra % tiles.size) 1 else 0)
            tile.measure(Constraints.fixedWidth(cellWidth))
        }
        val height = if (stacked) cells.sumOf { it.height } + gaps else cells.maxOfOrNull { it.height } ?: 0
        layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var offset = 0
            cells.forEach { cell ->
                if (stacked) cell.placeRelative(0, offset) else cell.placeRelative(offset, 0)
                offset += (if (stacked) cell.height else cell.width) + gap
            }
        }
    }
}

/** Плитка с ключевой метрикой: иконка, крупное число, подпись. */
@Composable
fun StatTile(
    value: String,
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    AppCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconBadge(icon = icon, tint = tint, size = 34.dp, iconSize = 18.dp)
            Column(verticalArrangement = CardTextSpacing) {
                Text(
                    text = value,
                    style = com.example.diarytripeljump.ui.theme.NumberLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Пустое состояние: иконка, заголовок, пояснение и (опционально) кнопка действия. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    AppCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconBadge(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                container = MaterialTheme.colorScheme.primaryContainer,
                size = 56.dp,
                iconSize = 28.dp
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.size(4.dp))
                androidx.compose.material3.FilledTonalButton(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

/** Сегментированный переключатель на всю ширину (вместо вкладок/ряда чипов). */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().clip(shape).background(cs.surfaceContainerHigh).padding(4.dp)
    ) {
        // Равная высота всех сегментов, включая подписи в две строки.
        val capacity = (maxWidth.value / (84f * fontScale)).toInt().coerceIn(1, options.size)
        val rows = (options.size + capacity - 1) / capacity
        val columns = (options.size + rows - 1) / rows
        fun widthAt(row: Int) = minOf(columns, options.size - row * columns)
        val active = selectedIndex.coerceIn(options.indices)
        val line = active / columns
        val left = animateFloatAsState((active % columns).toFloat() / widthAt(line), tween(270), label = "tabLeft")
        val top = animateFloatAsState(line.toFloat() / rows, tween(270), label = "tabTop")
        val span = animateFloatAsState(1f / widthAt(line), tween(270), label = "tabWidth")
        Layout(
            modifier = Modifier.fillMaxWidth().selectableGroup().drawBehind {
                val x = if (layoutDirection == LayoutDirection.Ltr) left.value else 1f - left.value - span.value
                val inset = 1.dp.toPx()
                val radius = 16.dp.toPx()
                drawRoundRect(cs.primaryContainer, Offset(x * size.width + inset, top.value * size.height + inset),
                    Size((span.value * size.width - 2 * inset).coerceAtLeast(0f),
                        (size.height / rows - 2 * inset).coerceAtLeast(0f)), CornerRadius(radius))
            },
            content = {
                options.forEachIndexed { index, label ->
                    val selected = index == active
                    val color by animateColorAsState(
                        if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        tween(190), label = "tabText"
                    )
                    Box(Modifier.clip(RoundedCornerShape(16.dp))
                        .selectable(selected, role = Role.Tab, onClick = { onSelect(index) })
                        .padding(horizontal = 5.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = if (options.size > 2) MaterialTheme.typography.labelMedium
                            else MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
                    }
                }
            }
        ) { children, constraints ->
            val w = constraints.maxWidth
            val h = children.mapIndexed { i, cell ->
                cell.maxIntrinsicHeight(w / widthAt(i / columns))
            }.maxOrNull()!!.coerceAtLeast(48.dp.roundToPx()).coerceAtMost(constraints.maxHeight / rows)
            val cells = children.mapIndexed { i, cell ->
                cell.measure(Constraints.fixed(w / widthAt(i / columns), h))
            }
            layout(w, h * rows) {
                cells.forEachIndexed { i, cell -> cell.placeRelative((i % columns) * cell.width, i / columns * h) }
            }
        }
    }
}

@Composable
internal fun DiarySearchField(
    query: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Очистить поиск")
                }
            }
        } else null,
        singleLine = true,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
internal fun FavoriteButton(selected: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (selected) Icons.Default.Star else Icons.Default.StarBorder,
            contentDescription = if (selected) "Убрать из избранного" else "В избранное",
            tint = if (selected) MaterialTheme.extraColors.gold else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Фильтр-чип с выпадающим списком: заменяет три ряда мелких чипов одним компактным рядом. */
@Composable
fun DropdownFilterChip(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        FilterChip(
            selected = selectedIndex != 0,
            onClick = { expanded = true },
            label = { Text(text = if (selectedIndex == 0) title else options[selectedIndex]) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                )
            }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, label ->
                DropdownMenuItem(
                    text = { Text(text = label) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                    trailingIcon = if (index == selectedIndex) {
                        { Icon(imageVector = Icons.Default.Check, contentDescription = null) }
                    } else null
                )
            }
        }
    }
}

/** Фильтр-чип «вкл/выкл» с галочкой в выбранном состоянии. */
@Composable
fun ToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) cs.primaryContainer else cs.surface, tween(200), label = "chipFill")
    val ink by animateColorAsState(if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant, tween(200), label = "chipText")
    val line by animateColorAsState(if (selected) cs.primary else cs.outlineVariant, tween(200), label = "chipLine")
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, line),
        colors = FilterChipDefaults.filterChipColors(containerColor = fill, selectedContainerColor = fill,
            labelColor = ink, selectedLabelColor = ink),
        label = { Text(label, modifier = Modifier.padding(vertical = 3.dp)) }
    )
}

data class MenuAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/** Кнопка «⋮» с меню действий — вместо ряда мелких иконок в каждой карточке. */
@Composable
fun OverflowMenu(
    actions: List<MenuAction>,
    modifier: Modifier = Modifier,
    contentDescription: String = "Действия"
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            actions.forEach { action ->
                val color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = { Text(text = action.label, color = color) },
                    leadingIcon = {
                        Icon(imageVector = action.icon, contentDescription = null, tint = color)
                    },
                    onClick = {
                        expanded = false
                        action.onClick()
                    }
                )
            }
        }
    }
}

/** Аватар для верхней панели: фото профиля или иконка. */
@Composable
fun ProfileAvatarButton(
    avatarUri: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            // Если файл фото пропал, показываем иконку, а не пустой круг
            var failed by remember(avatarUri) { mutableStateOf(false) }
            if (!avatarUri.isNullOrBlank() && !failed) {
                AsyncImage(
                    model = avatarUri,
                    contentDescription = "Профиль",
                    modifier = Modifier.size(size),
                    contentScale = ContentScale.Crop,
                    onError = { failed = true }
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Профиль",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(size * 0.6f)
                )
            }
        }
    }
}

/** Склонение: 1 день, 2 дня, 5 дней. */
fun pluralRu(n: Int, one: String, few: String, many: String): String {
    val abs = kotlin.math.abs(n)
    val lastTwo = abs % 100
    val last = abs % 10
    return when {
        lastTwo in 11..14 -> many
        last == 1 -> one
        last in 2..4 -> few
        else -> many
    }
}

/** Стандартные отступы по краям экрана. */
val ScreenHorizontalPadding = 16.dp

fun screenContentPadding(inner: PaddingValues, extraBottom: androidx.compose.ui.unit.Dp = 24.dp, extraTop: androidx.compose.ui.unit.Dp = 4.dp): PaddingValues =
    PaddingValues(
        start = ScreenHorizontalPadding,
        end = ScreenHorizontalPadding,
        top = inner.calculateTopPadding() + extraTop,
        bottom = inner.calculateBottomPadding() + extraBottom
    )

/** Мягкая кнопка опасного действия (удаление): тонированный фон вместо насыщенно-красной заливки. */
@Composable
fun destructiveButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer
)

/** Начало текущего дня; автоматически обновляется в полночь, чтобы разделы соревнований переключались сами. */
@Composable
fun rememberTodayStart(): Long {
    var today by remember { mutableLongStateOf(com.example.diarytripeljump.data.startOfDay(System.currentTimeMillis())) }
    LaunchedEffect(today) {
        val nextMidnight = java.util.Calendar.getInstance().apply {
            timeInMillis = today
            add(java.util.Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        kotlinx.coroutines.delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(1_000L) + 500L)
        today = com.example.diarytripeljump.data.startOfDay(System.currentTimeMillis())
    }
    return today
}

/** Диалог выбора даты. Принимает и возвращает локальные миллисекунды (начало дня). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    minMillis: Long? = null,
    maxMillis: Long? = null,
    onConfirm: (Long) -> Unit
) {
    // DatePicker работает в UTC: переводим локальную дату в UTC-полночь и обратно
    val local = java.util.Calendar.getInstance().apply { timeInMillis = initialMillis }
    val utcInitial = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH), local.get(java.util.Calendar.DAY_OF_MONTH))
    }.timeInMillis
    val selectableDates = remember(minMillis, maxMillis) {
        object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcTimeMillis }
                val day = java.util.Calendar.getInstance().apply {
                    clear()
                    set(utc.get(java.util.Calendar.YEAR), utc.get(java.util.Calendar.MONTH), utc.get(java.util.Calendar.DAY_OF_MONTH))
                }.timeInMillis
                return (minMillis == null || day >= com.example.diarytripeljump.data.startOfDay(minMillis)) &&
                    (maxMillis == null || day <= com.example.diarytripeljump.data.startOfDay(maxMillis))
            }
        }
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = utcInitial, selectableDates = selectableDates)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val picked = state.selectedDateMillis
                if (picked != null && selectableDates.isSelectableDate(picked)) {
                    val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = picked }
                    val result = java.util.Calendar.getInstance().apply {
                        clear()
                        set(utc.get(java.util.Calendar.YEAR), utc.get(java.util.Calendar.MONTH), utc.get(java.util.Calendar.DAY_OF_MONTH))
                    }.timeInMillis
                    onConfirm(result)
                } else {
                    onDismiss()
                }
            }) { Text("Готово") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    ) {
        DatePicker(state = state)
    }
}

/** Поле-кнопка выбора даты с подписью. */
@Composable
fun DateField(
    label: String,
    millis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val text = SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(Date(millis))
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = CardTextSpacing) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Диалог выбора времени в 24-часовом формате. Возвращает часы и минуты. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val local = java.util.Calendar.getInstance().apply { timeInMillis = initialMillis }
    val state = rememberTimePickerState(
        initialHour = local.get(java.util.Calendar.HOUR_OF_DAY),
        initialMinute = local.get(java.util.Calendar.MINUTE),
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("Готово") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

/** Поле-кнопка выбора времени с подписью; [millis] = null — время не указано, показывается «—». */
@Composable
fun TimeField(
    label: String,
    millis: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = CardTextSpacing) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = millis?.let { SimpleDateFormat("HH:mm", Locale("ru")).format(Date(it)) } ?: "—",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF2E7D6B)): Color =
    try { Color(android.graphics.Color.parseColor(hex)) } catch (e: IllegalArgumentException) { fallback }

/** Один ход анимации на всю вкладку. При прокрутке новые строки появляются сразу. */
@Composable
fun rememberTabMotion(index: Int): Modifier {
    val previous = remember { androidx.compose.runtime.mutableIntStateOf(index) }
    val sign = remember(index) { index.compareTo(previous.intValue) }
    val progress = remember(index) { androidx.compose.animation.core.Animatable(if (sign == 0) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(index) {
        previous.intValue = index
        progress.animateTo(1f, tween(260))
    }
    return Modifier.graphicsLayer {
        alpha = progress.value
        translationX = sign * (1f - progress.value) * 20.dp.toPx()
    }
}
