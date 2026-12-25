package com.example.diarytripeljump.ui.catalog

import com.example.diarytripeljump.presentation.ExerciseConfig
import com.example.diarytripeljump.presentation.InventoryActions
import com.example.diarytripeljump.ui.help.HelpIconButton
import com.example.diarytripeljump.ui.help.rememberHelp
import com.example.diarytripeljump.ui.training.exerciseCategoryColor
import com.example.diarytripeljump.ui.training.getInferredUnitForExercise
import com.example.diarytripeljump.ui.training.getUnitTitle

import com.example.diarytripeljump.data.ExerciseKinds
import com.example.diarytripeljump.ui.components.ExpandableTextField
import com.example.diarytripeljump.ui.components.coachTarget
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import com.example.diarytripeljump.data.InventorySet
import com.example.diarytripeljump.data.InventoryUse
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.diarytripeljump.data.EntryRules
import com.example.diarytripeljump.data.Exercise
import com.example.diarytripeljump.data.InventoryItem
import com.example.diarytripeljump.data.RecordsEngine
import com.example.diarytripeljump.data.ResultUnit
import com.example.diarytripeljump.data.RunUp
import com.example.diarytripeljump.data.TitleGrammar
import com.example.diarytripeljump.data.formatNumber
import kotlin.math.roundToInt

/** Блок конструктора: свойство, которое уточняет упражнение (и разделяет его рекорды). */
private enum class BuilderBlock(val label: String, val positionIndex: Int, val icon: ImageVector) {
    SPIKES("Шиповки", 2, Icons.AutoMirrored.Filled.DirectionsRun),
    INVENTORY("Инвентарь", 1, Icons.Default.FitnessCenter),
    SINGLE_LEG("Одна нога", 0, Icons.AutoMirrored.Filled.DirectionsWalk)
}

internal val EXERCISE_CATEGORIES = ExerciseKinds.options

/**
 * Конструктор упражнения: название + блоки «Шиповки», «Инвентарь», «Одна нога».
 * Блоки перетаскиваются в поле упражнения (или добавляются нажатием); у каждого сочетания свои рекорды.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditorDialog(
    initial: Exercise?,
    inventoryItems: List<InventoryItem>,
    inventoryActions: InventoryActions,
    onDismiss: () -> Unit,
    onConfirm: (ExerciseConfig) -> Unit,
    /** Параметры выполнения из тренировки — открыть конструктор для правки упражнения прямо в тренировке. */
    initialConfig: ExerciseConfig? = null,
    initialCategory: String? = null
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val start = initialConfig ?: initial?.let {
        ExerciseConfig(
            name = it.name, category = it.categoryName ?: ExerciseKinds.OTHER, isSingleLeg = it.isSingleLeg,
            legSide = it.legSide, inventoryName = it.inventoryName, inventoryUnit = it.inventoryUnit,
            inventoryValue = it.inventoryValue, inSpikes = it.inSpikes, unit = it.defaultUnit, titleLayout = it.titleLayout
        )
    }

    // название до свойств и его продолжение после них: «Прыжки» + в шиповках + «с разбега»
    val startSplit = remember { splitName(start?.name.orEmpty(), start?.titleLayout?.take(3)) }
    var manualTitle by remember { mutableStateOf(TitleGrammar.manualTitle(start?.titleLayout)) }
    var name by remember { mutableStateOf(startSplit.first) }
    var nameAfter by remember { mutableStateOf(startSplit.second) }
    var chosenKinds by remember { mutableStateOf(start?.category?.let(ExerciseKinds::split)) }
    var unit by remember { mutableStateOf(start?.unit ?: ResultUnit.KG) }
    // пока единицу не выбрали вручную, она подсказывается по названию (бег — секунды, присед — кг…)
    var unitTouched by remember { mutableStateOf(start != null) }
    var inSpikes by remember { mutableStateOf(start?.inSpikes ?: false) }
    var singleLeg by remember { mutableStateOf(start?.isSingleLeg ?: false) }
    var legSide by remember { mutableStateOf(start?.legSide) }
    // снарядов в упражнении может быть несколько, у каждого свой вес или размер
    val picked = remember {
        mutableStateListOf<PickedInventory>().apply {
            InventorySet.decode(start?.inventoryName, start?.inventoryUnit, start?.inventoryValue).forEach {
                add(PickedInventory(it.name, it.unit, it.value?.let { v -> formatNumber(v).replace(',', '.') } ?: "", it.many?.toString().orEmpty()))
            }
        }
    }
    var hasInventory by remember { mutableStateOf(picked.isNotEmpty()) }
    var showErrors by remember { mutableStateOf(false) }
    var showCreateInventory by remember { mutableStateOf(false) }
    var showInventoryManager by remember { mutableStateOf(false) }
    var positioning by remember { mutableStateOf<BuilderBlock?>(null) }
    // только что созданный снаряд сразу выбирается, чтобы можно было указать его вес или размер
    var knownInventory by remember { mutableStateOf(inventoryItems.map { it.id }.toSet()) }
    LaunchedEffect(inventoryItems) {
        inventoryItems.firstOrNull { it.id !in knownInventory }?.let { fresh ->
            hasInventory = true
            if (picked.none { it.matches(fresh) }) picked.add(PickedInventory(fresh.name, fresh.unit, ""))
        }
        knownInventory = inventoryItems.map { it.id }.toSet()
    }
    // позиции ноги, снаряда и шиповок в названии
    var layout by remember { mutableStateOf(startSplit.third) }
    // штанга при результате в кг: вес снаряда и есть результат — отдельно не вводится
    fun isLoaded(p: PickedInventory) = RecordsEngine.isLoadedImplement(p.unit, unit)

    /** Выбранные снаряды в полях базы (см. [InventorySet]). */
    fun inventoryFields() = InventorySet.encode(
        if (!hasInventory) emptyList()
        else picked.map { InventoryUse(it.name, it.unit, if (isLoaded(it)) null else it.valueText.toDoubleOrNull(), it.count) }
    )

    fun isAdded(b: BuilderBlock) = when (b) {
        BuilderBlock.SPIKES -> inSpikes
        BuilderBlock.INVENTORY -> hasInventory
        BuilderBlock.SINGLE_LEG -> singleLeg
    }

    fun setAdded(b: BuilderBlock, added: Boolean) {
        positioning = null
        when (b) {
            BuilderBlock.SPIKES -> inSpikes = added
            BuilderBlock.INVENTORY -> {
                hasInventory = added
                if (!added) picked.clear()
            }
            BuilderBlock.SINGLE_LEG -> {
                singleLeg = added
                if (!added) legSide = null
            }
        }
    }

    // --- перетаскивание: координаты в пределах окна диалога ---
    var dragBlock by remember { mutableStateOf<BuilderBlock?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var dropZone by remember { mutableStateOf(Rect.Zero) }
    var rootTopLeft by remember { mutableStateOf(Offset.Zero) }
    val overZone = dragBlock != null && dropZone.contains(dragPos)

    fun drop() {
        val b = dragBlock
        if (b != null && dropZone.contains(dragPos) && !isAdded(b)) {
            setAdded(b, true)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        dragBlock = null
    }

    val inventoryMissing = hasInventory && picked.isEmpty()
    fun valueError(p: PickedInventory): String? = if (p.unit != null) EntryRules.inventoryValueError(p.valueText, p.unit) else null
    val inventoryValueError = if (hasInventory) picked.firstNotNullOfOrNull { valueError(it) } else null
    val baseName = name.ifBlank { manualTitle.orEmpty().trim() }
    val canSave = manualTitle?.isBlank() != true && baseName.isNotBlank() && !inventoryMissing && inventoryValueError == null
    val fields = inventoryFields()
    val inventoryText = RecordsEngine.variantInventory(fields.name, fields.unit, fields.value, unit)
    val suggestedKinds = ExerciseKinds.suggest(joinName(baseName, nameAfter), fields.name)
    val kinds = chosenKinds ?: (listOfNotNull(initialCategory) + suggestedKinds).distinct()
    val category = kinds.joinToString(ExerciseKinds.separator).ifBlank { ExerciseKinds.OTHER }
    val anyBlock = inSpikes || singleLeg || hasInventory
    // При снятии последнего блока введённое продолжение остаётся частью названия.
    val tail = nameAfter.trim()
    val fullName = joinName(baseName, tail)
    val savedLayout = layoutWithContinuation(layout, baseName, tail)
    val preview = RecordsEngine.exerciseTitle(
        joinName(name.ifBlank { "Название" }, tail), singleLeg, legSide, inSpikes,
        fields.name, fields.unit, fields.value, unit, layoutWithContinuation(layout, name.ifBlank { "Название" }, tail)
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = cs.background) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { rootTopLeft = it.boundsInRoot().topLeft }
            ) {
                Column(modifier = Modifier.fillMaxSize().imePadding()) {
                    // Шапка: закрыть · заголовок · сохранить
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                        Text(
                            text = if (start == null) "Новое упражнение" else "Упражнение",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        HelpIconButton(onClick = rememberHelp(HelpTopic.F_BUILDER), id = "builder.help")
                        Button(
                            onClick = {
                                if (!canSave) {
                                    showErrors = true
                                } else {
                                    onConfirm(
                                        ExerciseConfig(
                                            name = fullName,
                                            category = category,
                                            isSingleLeg = singleLeg,
                                            legSide = if (singleLeg) legSide else null,
                                            inventoryName = fields.name,
                                            inventoryUnit = fields.unit,
                                            inventoryValue = fields.value,
                                            inSpikes = inSpikes,
                                            // у разбега своя форма результата, единица не выбирается
                                            unit = if (RunUp.isExercise(fullName)) ResultUnit.CM else unit,
                                            titleLayout = TitleGrammar.withTitle(savedLayout, manualTitle)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) { Text("Сохранить") }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // --- Поле упражнения: сюда перетаскиваются блоки ---
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val zoneBorder by animateColorAsState(
                                targetValue = when {
                                    overZone -> cs.primary
                                    dragBlock != null -> cs.primary.copy(alpha = 0.5f)
                                    else -> cs.outlineVariant
                                },
                                label = "zoneBorder"
                            )
                            val zoneFill by animateColorAsState(
                                targetValue = if (overZone) cs.primaryContainer.copy(alpha = 0.5f) else cs.surfaceContainerLow,
                                label = "zoneFill"
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .coachTarget("builder.zone")
                                    .heightIn(min = 76.dp)
                                    .onGloballyPositioned { dropZone = it.boundsInRoot() }
                                    .drawBehind {
                                        val r = CornerRadius(16.dp.toPx())
                                        drawRoundRect(color = zoneFill, cornerRadius = r)
                                        drawRoundRect(
                                            color = zoneBorder,
                                            cornerRadius = r,
                                            style = Stroke(width = (if (overZone) 2.dp else 1.dp).toPx())
                                        )
                                    }
                                    .animateContentSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExpandableTextField(
                                    value = name,
                                    onValueChange = {
                                        name = it
                                        if (!unitTouched) unit = getInferredUnitForExercise(it, unit)
                                    },
                                    label = { Text("Основа названия") },
                                    placeholder = { Text("Например, прыжки") },
                                    isError = showErrors && baseName.isBlank(),
                                    supportingText = if (showErrors && baseName.isBlank()) {
                                        { Text("Введите название") }
                                    } else null,
                                    singleLine = false,
                                    maxLines = 3,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    textStyle = MaterialTheme.typography.titleMedium,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().coachTarget("builder.name")
                                )
                                if (anyBlock) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        BuilderBlock.entries.filter { isAdded(it) }.forEach { b ->
                                            val caption = when (b) {
                                                BuilderBlock.SPIKES -> "В шиповках"
                                                BuilderBlock.INVENTORY -> inventoryText ?: "Инвентарь"
                                                BuilderBlock.SINGLE_LEG -> RecordsEngine.legSuffix(true, legSide).trim()
                                                    .replaceFirstChar { it.uppercase() }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (positioning == b) cs.primaryContainer else cs.secondaryContainer,
                                                contentColor = if (positioning == b) cs.onPrimaryContainer else cs.onSecondaryContainer
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Row(
                                                        Modifier.weight(1f, fill = false)
                                                            .clickable(onClickLabel = "Положение в названии") {
                                                                positioning = if (positioning == b) null else b
                                                            }
                                                            .heightIn(min = 48.dp).padding(start = 12.dp, end = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(b.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Text(caption, style = MaterialTheme.typography.labelLarge)
                                                    }
                                                    IconButton(onClick = { setAdded(b, false) }) {
                                                        Icon(Icons.Default.Close, "Убрать блок «" + b.label + "»", Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    positioning?.let { block ->
                                        if (manualTitle != null) {
                                            Text("Порядок блоков доступен в автоматическом названии.",
                                                style = MaterialTheme.typography.bodySmall)
                                        } else {
                                            BuilderLabel(block.label + " · положение в названии")
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(
                                                    TitleGrammar.AUTO to "Авто", TitleGrammar.START to "В начале",
                                                    TitleGrammar.MIDDLE to "В середине", TitleGrammar.END to "В конце"
                                                ).forEach { (code, text) ->
                                                    val index = block.positionIndex
                                                    FilterChip(
                                                        selected = layout.getOrElse(index) { TitleGrammar.AUTO } == code,
                                                        onClick = {
                                                            layout = layout.padEnd(3, TitleGrammar.AUTO).toCharArray()
                                                                .also { it[index] = code }.concatToString()
                                                            positioning = null
                                                        },
                                                        label = { Text(text) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (anyBlock || nameAfter.isNotBlank()) {
                                    // название можно продолжить после свойств: «… в шиповках с разбега»
                                    ExpandableTextField(
                                        value = nameAfter,
                                        onValueChange = { nameAfter = it },
                                        label = { Text("Продолжение названия") },
                                        placeholder = { Text("Например, с разбега") },
                                        singleLine = false,
                                        maxLines = 3,
                                        textStyle = MaterialTheme.typography.labelLarge,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().coachTarget("builder.after")
                                    )
                                }
                                if (manualTitle == null) {
                                    Row(
                                        Modifier.fillMaxWidth().clickable(onClickLabel = "Изменить итоговое название") {
                                            positioning = null
                                            manualTitle = if (name.isBlank()) "" else preview
                                        }.heightIn(min = 48.dp).padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            BuilderLabel("В тренировках и рекордах")
                                            Text(if (name.isBlank()) "Задать название" else preview,
                                                style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                        }
                                        Icon(Icons.Default.Edit, "Изменить название", tint = cs.primary)
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = manualTitle.orEmpty(),
                                        onValueChange = { manualTitle = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Итоговое название") },
                                        isError = manualTitle.isNullOrBlank(),
                                        supportingText = { Text(if (manualTitle.isNullOrBlank()) "Введите название" else "Блоки не меняют ручное название.") }
                                    )
                                    TextButton(onClick = { manualTitle = null; positioning = null }) { Text("Вернуть автоматическое") }
                                }
                            }
                        }

                        // В палитре остаются только ещё не добавленные свойства.
                        val available = BuilderBlock.entries.filterNot { isAdded(it) }
                        if (available.isNotEmpty()) {
                            Column(modifier = Modifier.coachTarget("builder.blocks"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                BuilderLabel(if (dragBlock == null) "Добавить блок" else "Перенесите в рамку")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    available.forEach { b ->
                                        PaletteBlock(
                                            block = b,
                                            dragging = dragBlock == b,
                                            onTap = { setAdded(b, true) },
                                            onDragStart = { pos -> dragBlock = b; dragPos = pos },
                                            onDrag = { delta -> if (dragBlock != null) dragPos += delta },
                                            onDragEnd = { drop() },
                                            onDragCancel = { dragBlock = null }
                                        )
                                    }
                                }
                            }
                        }

                        // --- Настройки добавленных блоков ---
                        if (singleLeg) {
                            BlockSettings(title = "Какая нога", icon = BuilderBlock.SINGLE_LEG.icon) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(selected = legSide == null, onClick = { legSide = null }, label = { Text("Любая") })
                                    FilterChip(selected = legSide == "LEFT", onClick = { legSide = "LEFT" }, label = { Text("Левая") })
                                    FilterChip(selected = legSide == "RIGHT", onClick = { legSide = "RIGHT" }, label = { Text("Правая") })
                                    FilterChip(
                                        selected = legSide == TitleGrammar.ALTERNATE,
                                        onClick = { legSide = TitleGrammar.ALTERNATE },
                                        label = { Text("По очереди") }
                                    )
                                }
                            }
                        }
                        if (hasInventory) {
                            BlockSettings(title = "Инвентарь", icon = BuilderBlock.INVENTORY.icon) {
                                Text(
                                    "Можно выбрать несколько и у каждого указать, сколько штук: 2 гантели, 6 барьеров",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    inventoryItems.forEach { item ->
                                        val index = picked.indexOfFirst { it.matches(item) }
                                        FilterChip(
                                            selected = index >= 0,
                                            onClick = {
                                                if (index >= 0) picked.removeAt(index)
                                                else picked.add(PickedInventory(item.name, item.unit, ""))
                                            },
                                            label = { Text(item.name) },
                                            leadingIcon = if (index >= 0) {
                                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                                            } else null
                                        )
                                    }
                                    AssistChip(
                                        onClick = { showCreateInventory = true },
                                        label = { Text("Новый") },
                                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
                                    )
                                    AssistChip(
                                        onClick = { showInventoryManager = true },
                                        label = { Text("Изменить") },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
                                    )
                                }
                                if (showErrors && inventoryMissing) {
                                    Text("Выберите инвентарь или уберите блок", style = MaterialTheme.typography.bodySmall, color = cs.error)
                                }
                                // у каждого снаряда — сколько штук; у инвентаря без единицы нет веса или размера
                                picked.forEachIndexed { i, p ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                        if (p.unit == null) {
                                            Text(
                                                p.name, style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.weight(1f).padding(top = 18.dp)
                                            )
                                        } else {
                                            val error = valueError(p)
                                            OutlinedTextField(
                                                value = p.valueText,
                                                onValueChange = { v ->
                                                    val text = EntryRules.cleanNumber(v)
                                                    // постоянный вес: снаряд не штанга, и результат считается не в кг
                                                    if (isLoaded(p) && text.isNotEmpty()) {
                                                        val low = name.lowercase()
                                                        val throwing = listOf("метан", "брос", "толк").any { low.contains(it) }
                                                        unit = if (throwing) ResultUnit.M else ResultUnit.REPS
                                                        unitTouched = true
                                                    }
                                                    picked[i] = p.copy(valueText = text)
                                                },
                                                // Одна строка удерживает поля на общей высоте; название остаётся видно в подписи.
                                                label = {
                                                    Text(
                                                        "${p.name}: вес или размер",
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                },
                                                suffix = { Text(getUnitTitle(p.unit)) },
                                                isError = showErrors && error != null,
                                                supportingText = when {
                                                    showErrors && error != null -> {
                                                        { Text(error) }
                                                    }
                                                    isLoaded(p) -> {
                                                        { Text("Для штанги оставьте пустым: её вес вводится в попытках как результат") }
                                                    }
                                                    else -> null
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        // сколько штук: 2 гантели, 6 барьеров; пусто — один снаряд
                                        OutlinedTextField(
                                            value = p.countText,
                                            onValueChange = { v -> picked[i] = p.copy(countText = v.filter { it.isDigit() }.take(2)) },
                                            label = { Text("Штук") },
                                            placeholder = { Text("1") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.width(96.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // --- Вид упражнения ---
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BuilderLabel("Виды упражнения")
                            Text("Первый выбранный вид задаёт цвет.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                EXERCISE_CATEGORIES.forEach { cat ->
                                    FilterChip(
                                        selected = cat in kinds,
                                        onClick = {
                                            chosenKinds = if (cat in kinds) kinds - cat else kinds.filter { it in EXERCISE_CATEGORIES } + cat
                                            // силовые измеряются весом — подставляем кг, если единицу ещё не выбирали
                                            if (cat !in kinds && !unitTouched && cat == "Силовое упражнение") unit = ResultUnit.KG
                                        },
                                        label = { Text(ExerciseKinds.shortLabels(cat)) },
                                        leadingIcon = if (cat in kinds) {
                                            { Icon(Icons.Default.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = exerciseCategoryColor(cat, cs.primary).copy(alpha = 0.23f),
                                            selectedLabelColor = cs.onSurface
                                        )
                                    )
                                }
                            }
                        }

                        // --- В чём измеряется результат ---
                        if (RunUp.isExercise(name)) {
                            Text(
                                text = "Вместо результата в тренировке открывается окно попыток: попал или нет, сколько стоп, на сколько отнёс или поднёс отметку.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BuilderLabel("Результат")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(
                                    ResultUnit.KG to "кг", ResultUnit.M to "м", ResultUnit.CM to "см",
                                    ResultUnit.SECONDS to "сек", ResultUnit.REPS to "повторения",
                                    ResultUnit.NONE to "Не измерять"
                                ).forEach { (u, label) ->
                                    FilterChip(
                                        selected = unit == u,
                                        onClick = { unit = u; unitTouched = true },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.size(24.dp))
                    }
                }

                // Блок «в руке» во время перетаскивания
                dragBlock?.let { b ->
                    val halfW = with(density) { 60.dp.toPx() }
                    val halfH = with(density) { 22.dp.toPx() }
                    BlockChip(
                        block = b,
                        highlighted = overZone,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (dragPos.x - rootTopLeft.x - halfW).roundToInt(),
                                    (dragPos.y - rootTopLeft.y - halfH).roundToInt()
                                )
                            }
                            .shadow(8.dp, RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }

    if (showCreateInventory) {
        CreateInventoryDialog(
            existing = inventoryItems,
            onDismiss = { showCreateInventory = false },
            onConfirm = { newName, newUnit ->
                inventoryActions.add(newName, newUnit)
                showCreateInventory = false
            }
        )
    }

    if (showInventoryManager) {
        InventoryManagerDialog(
            items = inventoryItems,
            actions = inventoryActions,
            onDismiss = { showInventoryManager = false },
            onChanged = { old, newName, newUnit ->
                // изменён выбранный снаряд: форма показывает его новые параметры
                val index = picked.indexOfFirst { it.matches(old) }
                if (index >= 0) {
                    val p = picked[index]
                    picked[index] = PickedInventory(newName, newUnit, if (newUnit != old.unit) "" else p.valueText, p.countText)
                }
            }
        )
    }
}

private fun joinName(before: String, after: String): String = listOf(before.trim(), after.trim()).filter { it.isNotEmpty() }.joinToString(" ")

/**
 * Позиции свойств с продолжением названия: свойства, оставленные на «Авто», встают после слов [before],
 * а [after] идёт за ними. Без продолжения позиции не меняются.
 */
private fun layoutWithContinuation(layout: String, before: String, after: String): String {
    if (after.isBlank()) return layout
    val split = TitleGrammar.afterWords(before.trim().split(Regex("\\s+")).count { it.isNotEmpty() })
    return layout.padEnd(3, TitleGrammar.AUTO).take(3).map { if (it == TitleGrammar.AUTO) split else it }.joinToString("")
}

/**
 * Обратно: сохранённое название и позиции — в название до свойств, продолжение и позиции для формы.
 * Позиции «после N слов» в форме снова показываются как «Авто».
 */
private fun splitName(name: String, layout: String?): Triple<String, String, String> {
    val positions = layout ?: TitleGrammar.DEFAULT_LAYOUT
    val count = TitleGrammar.continuationSplit(positions)
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (count == null || count >= words.size) {
        return Triple(name, "", positions.map { if (it in '1'..'9') TitleGrammar.END else it }.joinToString(""))
    }
    return Triple(
        words.take(count).joinToString(" "),
        words.drop(count).joinToString(" "),
        positions.map { if (it in '1'..'9') TitleGrammar.AUTO else it }.joinToString("")
    )
}

/** Снаряд, выбранный в конструкторе; значение и количество — как введены в поля (пустое количество — один). */
private data class PickedInventory(val name: String, val unit: ResultUnit?, val valueText: String, val countText: String = "") {
    fun matches(item: InventoryItem) = name.equals(item.name, ignoreCase = true) && unit == item.unit
    val count: Int? get() = countText.toIntOrNull()?.takeIf { it > 1 }
}

@Composable
private fun BuilderLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Блок добавляется нажатием или перетаскиванием после удержания. */
@Composable
private fun PaletteBlock(
    block: BuilderBlock,
    dragging: Boolean,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    BlockChip(
        block = block,
        faded = dragging,
        modifier = Modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pointerInput(block) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { local -> onDragStart(bounds.topLeft + local) },
                    onDrag = { change, delta ->
                        change.consume()
                        onDrag(delta)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel
                )
            }
            .clickable(onClick = onTap)
    )
}

@Composable
private fun BlockChip(
    block: BuilderBlock,
    modifier: Modifier = Modifier,
    faded: Boolean = false,
    highlighted: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val container = if (highlighted) cs.primary else cs.secondaryContainer
    val content = if (highlighted) cs.onPrimary else cs.onSecondaryContainer
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = container.copy(alpha = if (faded) 0.4f else 1f),
        contentColor = content
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(block.icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(block.label, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun BlockSettings(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerLow) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(cs.secondaryContainer, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(16.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(4.dp))
            }
            content()
        }
    }
}
