package com.example.diarytripeljump.ui.catalog

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.presentation.ComplexUi
import com.example.diarytripeljump.presentation.DiaryViewModel
import com.example.diarytripeljump.presentation.ExerciseConfig
import com.example.diarytripeljump.presentation.title
import com.example.diarytripeljump.presentation.variantKey
import com.example.diarytripeljump.ui.help.FormHelpRow
import com.example.diarytripeljump.ui.help.rememberHelp
import com.example.diarytripeljump.ui.records.GoalEditorDialog
import com.example.diarytripeljump.ui.records.GoalProgressBlock
import com.example.diarytripeljump.ui.records.goalCandidateFor
import com.example.diarytripeljump.ui.training.exerciseCategoryColor

import com.example.diarytripeljump.data.ExerciseKinds

import com.example.diarytripeljump.ui.components.ExpandableTextField
import com.example.diarytripeljump.ui.components.coachTarget
import com.example.diarytripeljump.ui.components.LocalConfirm
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import com.example.diarytripeljump.data.GoalProgress
import com.example.diarytripeljump.data.computeGoalProgress
import com.example.diarytripeljump.ui.theme.extraColors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.Exercise
import com.example.diarytripeljump.data.RecordsEngine
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.AppScreenScaffold
import com.example.diarytripeljump.ui.components.DropdownFilterChip
import com.example.diarytripeljump.ui.components.EmptyState
import com.example.diarytripeljump.ui.components.IconBadge
import com.example.diarytripeljump.ui.components.MenuAction
import com.example.diarytripeljump.ui.components.OverflowMenu
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.ui.components.PositionGroup
import com.example.diarytripeljump.ui.components.PositionHandle
import com.example.diarytripeljump.ui.components.positionTarget
import com.example.diarytripeljump.data.ResultUnit
import androidx.compose.runtime.key
import androidx.compose.material3.Surface
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import com.example.diarytripeljump.ui.components.ToggleChip
import com.example.diarytripeljump.ui.components.destructiveButtonColors
import com.example.diarytripeljump.ui.components.pluralRu
import com.example.diarytripeljump.ui.components.screenContentPadding

private val CategoryFilterOptions = listOf("Все виды", "Беговые", "Техника", "Силовые", "Прыжковые", "ОФП")

private fun matchesCategory(ex: Exercise, filter: Int): Boolean =
    ExerciseKinds.options.getOrNull(filter - 1)?.let { ExerciseKinds.matches(ExerciseKinds.display(ex), it) } ?: true

/** Вкладка «Каталог»: переключатель «Упражнения / Комплексы». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    modifier: Modifier = Modifier,
    viewModel: DiaryViewModel,
    onOpenProfile: () -> Unit = {}
) {
    val confirm = LocalConfirm.current
    val cs = MaterialTheme.colorScheme
    val rawExercises by viewModel.allExercises.collectAsState()
    val complexes by viewModel.complexes.collectAsState()
    val athleteProfile by viewModel.athleteProfile.collectAsState()
    val inventoryItems by viewModel.inventoryItems.collectAsState()

    // одно название с разными свойствами (ядро 5 кг / 7,26 кг, шиповки) — разные упражнения
    val exercises = remember(rawExercises) { rawExercises.distinctBy { it.variantKey() } }

    val goals by viewModel.goals.collectAsState()
    val records by viewModel.records.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var categoryFilter by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableIntStateOf(0) } // 0: по добавлению, 1: А→Я, 2: Я→А
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }

    var goalExercise by remember { mutableStateOf<Exercise?>(null) }
    val goalByKey = remember(goals) { goals.associateBy { it.recordKey } }
    val bestByKey = remember(records) { records.filter { !it.isAnti }.associate { it.key to it.best } }

    var showExerciseEditor by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<Exercise?>(null) }
    var exerciseToDelete by remember { mutableStateOf<Exercise?>(null) }
    var pendingCatalogVariant by remember { mutableStateOf<Pair<Exercise, ExerciseConfig>?>(null) }
    var showInventoryDialog by remember { mutableStateOf(false) }

    var showComplexEditor by remember { mutableStateOf(false) }
    var editingComplex by remember { mutableStateOf<ComplexUi?>(null) }
    var complexToDelete by remember { mutableStateOf<ComplexUi?>(null) }

    val collator = remember { java.text.Collator.getInstance(java.util.Locale("ru")) }
    val query = searchQuery.trim()

    val titles = remember(exercises) { exercises.associate { it.id to it.title() } }
    val filtered = remember(exercises, categoryFilter, query, sortMode, onlyFavorites) {
        val base = exercises
            .filter { matchesCategory(it, categoryFilter) }
            .filter { !onlyFavorites || it.isFavorite }
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || titles.getValue(it.id).contains(query, ignoreCase = true) }
        when (sortMode) {
            1 -> base.sortedWith { a, b -> collator.compare(titles.getValue(a.id), titles.getValue(b.id)) }
            2 -> base.sortedWith { a, b -> collator.compare(titles.getValue(b.id), titles.getValue(a.id)) }
            else -> base.sortedBy { it.id }
        }
    }

    val filteredComplexes = remember(complexes, query, sortMode) {
        val base = complexes.filter { block ->
            query.isBlank() || block.complex.name.contains(query, ignoreCase = true) ||
                block.exercises.any { it.title().contains(query, ignoreCase = true) }
        }
        when (sortMode) {
            1 -> base.sortedWith { a, b -> collator.compare(a.complex.name.trim(), b.complex.name.trim()) }
            2 -> base.sortedWith { a, b -> collator.compare(b.complex.name.trim(), a.complex.name.trim()) }
            else -> base.sortedBy { it.complex.id }
        }
    }

    val tabMotion = com.example.diarytripeljump.ui.components.rememberTabMotion(tab)
    AppScreenScaffold(
        modifier = modifier,
        title = "Каталог",
        onHelp = rememberHelp(HelpTopic.CATALOG),
        avatarUri = athleteProfile?.avatarUriString,
        onOpenProfile = onOpenProfile,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (tab == 0) {
                        editingExercise = null
                        showExerciseEditor = true
                    } else {
                        editingComplex = null
                        showComplexEditor = true
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(if (tab == 0) "Упражнение" else "Комплекс") },
                containerColor = cs.primary,
                contentColor = cs.onPrimary
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(inner, extraBottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SegmentedControl(
                    options = listOf("Упражнения (${exercises.size})", "Комплексы (${complexes.size})"),
                    selectedIndex = tab,
                    onSelect = { tab = it }
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (tab == 0) "Поиск упражнения" else "Поиск комплекса") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .coachTarget("catalog.search")
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .coachTarget("catalog.filters")
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DropdownFilterChip(
                        title = "Сортировка",
                        options = listOf("Сортировка", "А → Я", "Я → А"),
                        selectedIndex = sortMode,
                        onSelect = { sortMode = it }
                    )
                    if (tab == 0) {
                        ToggleChip(label = "Избранное", selected = onlyFavorites, onClick = { onlyFavorites = !onlyFavorites })
                        ToggleChip(label = "Инвентарь", selected = false, onClick = { showInventoryDialog = true })
                    }
                }
            }

            if (tab == 0) {
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryFilterOptions.forEachIndexed { index, label ->
                            ToggleChip(label, categoryFilter == index, { categoryFilter = if (index == categoryFilter) 0 else index })
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    val filtering = query.isNotBlank() || onlyFavorites || categoryFilter != 0
                    item {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                            EmptyState(
                                icon = if (onlyFavorites) Icons.Default.Star else Icons.Default.FitnessCenter,
                                title = if (filtering) "Ничего не найдено" else "Упражнений нет",
                                message = if (filtering) "Измените поиск или фильтры."
                                else "Добавьте упражнения — их можно выбирать в тренировках и собирать в комплексы.",
                                actionLabel = if (filtering) null else "Добавить упражнение",
                                onAction = { editingExercise = null; showExerciseEditor = true }
                            )
                        }
                    }
                } else {
                    items(filtered, key = { "exercise-" + it.id }) { ex ->
                        val cand = goalCandidateFor(ex)
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                            ExerciseCatalogRow(
                                exercise = ex,
                                goalProgress = goalByKey[cand.key]?.let { computeGoalProgress(it, bestByKey[cand.key]) },
                                onToggleFavorite = { viewModel.setExerciseFavorite(ex, !ex.isFavorite) },
                                onSetGoal = { goalExercise = ex },
                                onEdit = { editingExercise = ex; showExerciseEditor = true },
                                onDelete = { exerciseToDelete = ex }
                            )
                        }
                    }
                }
            } else {
                if (filteredComplexes.isEmpty()) {
                    item {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                            EmptyState(
                                icon = Icons.Default.Layers,
                                title = if (complexes.isEmpty()) "Комплексов пока нет" else "Ничего не найдено",
                                message = if (complexes.isEmpty()) "Объедините несколько упражнений в комплекс и добавляйте его в тренировку одним нажатием."
                                else "Измените поисковый запрос.",
                                actionLabel = if (complexes.isEmpty()) "Создать комплекс" else null,
                                onAction = { editingComplex = null; showComplexEditor = true }
                            )
                        }
                    }
                } else {
                    items(filteredComplexes, key = { "complex-" + it.complex.id }) { c ->
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                            ComplexCard(
                                complex = c,
                                onEdit = { editingComplex = c; showComplexEditor = true },
                                onReorder = { ids ->
                                    viewModel.saveComplex(c.complex.id, c.complex.name, c.complex.description, ids)
                                },
                                onDelete = { complexToDelete = c }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExerciseEditor) {
        val target = editingExercise
        ExerciseEditorDialog(
            initial = target,
            initialCategory = EXERCISE_CATEGORIES.getOrNull(categoryFilter - 1),
            inventoryItems = inventoryItems,
            inventoryActions = viewModel.inventoryActions,
            onDismiss = { showExerciseEditor = false },
            onConfirm = { cfg ->
                when {
                    target == null -> {
                        viewModel.saveExerciseToDatabase(cfg)
                        showExerciseEditor = false
                    }
                    // изменилось то, что отличает упражнение (снаряд, шиповки, нога, название) — спросить, заменить или создать
                    cfg.variantKey() != target.variantKey() || cfg.name.trim() != target.name.trim() -> {
                        pendingCatalogVariant = target to cfg
                        showExerciseEditor = false
                    }
                    else -> confirm.save("Упражнение «${target.name}»") {
                        viewModel.updateExercise(target, cfg)
                        showExerciseEditor = false
                    }
                }
            }
        )
    }

    pendingCatalogVariant?.let { (old, cfg) ->
        AlertDialog(
            onDismissRequest = { pendingCatalogVariant = null },
            title = { Text("Упражнение изменилось") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Было: ${old.title()}", style = MaterialTheme.typography.bodyMedium)
                    Text("Стало: ${cfg.title()}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Заменить — упражнение в справочнике получит новые параметры. Создать новое — в справочнике " +
                            "будут оба. Прошлые тренировки и рекорды не меняются.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveExerciseToDatabase(cfg)
                    pendingCatalogVariant = null
                }) { Text("Создать новое") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.updateExercise(old, cfg)
                    pendingCatalogVariant = null
                }) { Text("Заменить") }
            }
        )
    }

    goalExercise?.let { ex ->
        val cand = goalCandidateFor(ex)
        val existing = goalByKey[cand.key]
        GoalEditorDialog(
            candidates = listOf(cand),
            fixed = cand,
            existing = existing,
            currentBestFor = { key -> bestByKey[key] },
            onDismiss = { goalExercise = null },
            onSave = { c, target, deadline ->
                val save = {
                    viewModel.saveGoal(c.key, c.name, c.displayName, c.unit, target, c.lowerIsBetter, deadline)
                    goalExercise = null
                }
                if (existing != null) confirm.save("Цель «${existing.displayName}»") { save() } else save()
            },
            onDelete = existing?.let { g ->
                {
                    confirm.delete("цель", "Цель «${g.displayName}» будет удалена. Рекорды не изменятся.") {
                        viewModel.deleteGoal(g.recordKey)
                        goalExercise = null
                    }
                }
            }
        )
    }

    if (showInventoryDialog) {
        InventoryManagerDialog(
            items = inventoryItems,
            actions = viewModel.inventoryActions,
            onDismiss = { showInventoryDialog = false }
        )
    }

    exerciseToDelete?.let { target ->
        DeleteExerciseDialog(
            name = target.title(),
            onDismiss = { exerciseToDelete = null },
            onConfirm = {
                viewModel.deleteExerciseFromCatalog(target)
                exerciseToDelete = null
            }
        )
    }

    if (showComplexEditor) {
        ComplexEditorDialog(
            initial = editingComplex,
            allExercises = exercises,
            onDismiss = { showComplexEditor = false },
            onSave = { name, description, ids ->
                val save = {
                    viewModel.saveComplex(editingComplex?.complex?.id, name, description, ids)
                    showComplexEditor = false
                }
                val editing = editingComplex
                if (editing != null) confirm.save("Комплекс «${editing.complex.name}»") { save() } else save()
            }
        )
    }

    complexToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { complexToDelete = null },
            title = { Text("Удалить комплекс?", fontWeight = FontWeight.Bold) },
            text = { Text("Комплекс «${target.complex.name}» будет удалён. Сами упражнения и прошлые тренировки не изменятся.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteComplex(target.complex)
                        complexToDelete = null
                    },
                    colors = destructiveButtonColors()
                ) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { complexToDelete = null }) { Text("Отмена") } }
        )
    }
}

/** Подтверждение удаления упражнения из справочника. */
@Composable
fun DeleteExerciseDialog(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Удалить упражнение?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "«$name» будет удалено из справочника и из всех комплексов. " +
                    "Результаты в прошлых тренировках и рекорды сохранятся."
            )
        },
        confirmButton = {
            Button(onClick = onConfirm, colors = destructiveButtonColors()) { Text("Удалить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ExerciseCatalogRow(
    exercise: Exercise,
    goalProgress: GoalProgress?,
    onToggleFavorite: () -> Unit,
    onSetGoal: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    // нажатие на упражнение открывает конструктор
    val category = ExerciseKinds.display(exercise)
    val accent = exerciseCategoryColor(category, cs.primary)
    val hasGoal = exercise.defaultUnit != ResultUnit.NONE && !com.example.diarytripeljump.data.RunUp.isExercise(exercise.name)
    val goalLabel = if (goalProgress == null) "Поставить цель" else "Изменить цель"
    AppCard(onClick = onEdit, containerColor = accent.copy(alpha = 0.13f).compositeOver(cs.surfaceContainerLow),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasGoal) {
                IconButton(onClick = onSetGoal) {
                    Icon(Icons.Default.Flag, contentDescription = goalLabel,
                        tint = if (goalProgress == null) cs.onSurfaceVariant else MaterialTheme.extraColors.gold)
                }
            } else Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                // снаряд, шиповки и нога — прямо в названии
                Text(
                    text = exercise.styledTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                val unit = when (exercise.defaultUnit) {
                    ResultUnit.KG -> "кг"
                    ResultUnit.M -> "м"
                    ResultUnit.CM -> "см"
                    ResultUnit.SECONDS -> "сек"
                    ResultUnit.REPS -> "повторения"
                    ResultUnit.NONE -> "без измерения"
                }
                val measure = if (com.example.diarytripeljump.data.RunUp.isExercise(exercise.name)) "разбег" else unit
                Text(
                    text = listOf(ExerciseKinds.shortLabels(category), measure).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                if (goalProgress != null) {
                    GoalProgressBlock(goalProgress, modifier = Modifier.clickable(onClick = onSetGoal).padding(top = 4.dp))
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (exercise.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (exercise.isFavorite) "Убрать из избранного" else "В избранное",
                    tint = if (exercise.isFavorite) MaterialTheme.extraColors.gold else cs.onSurfaceVariant
                )
            }
            OverflowMenu(
                actions = listOfNotNull(
                    if (hasGoal) MenuAction(goalLabel, Icons.Default.Flag, onClick = onSetGoal) else null,
                    MenuAction("Редактировать", Icons.Default.Edit, onClick = onEdit),
                    MenuAction("Удалить", Icons.Default.DeleteOutline, destructive = true, onClick = onDelete)
                )
            )
        }
    }
}

@Composable
private fun ComplexCard(complex: ComplexUi, onEdit: () -> Unit, onReorder: (List<Long>) -> Unit, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val n = complex.exercises.size
    // нажатие на карточку открывает редактирование состава и порядка
    AppCard(onClick = onEdit) {
        Column(modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = Icons.Default.Layers, tint = cs.tertiary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                    Text(complex.complex.name, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    Text(
                        text = "$n ${pluralRu(n, "упражнение", "упражнения", "упражнений")}",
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
            if (!complex.complex.description.isNullOrBlank()) {
                Text(
                    text = complex.complex.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, end = 12.dp)
                )
            }
            if (complex.exercises.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp, end = 12.dp), color = cs.outlineVariant)
                ComplexMembers(
                    exercises = complex.exercises,
                    onReorder = onReorder,
                    modifier = Modifier.padding(top = 8.dp, end = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun ComplexMembers(
    exercises: List<Exercise>,
    onReorder: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    onReplace: ((Long) -> Unit)? = null,
    onRemove: ((Long) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    PositionGroup {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            exercises.forEachIndexed { index, exercise ->
                key(exercise.id) {
                    val color = exerciseCategoryColor(ExerciseKinds.display(exercise), cs.primary)
                    Surface(
                        modifier = Modifier.fillMaxWidth().positionTarget(index),
                        color = color.copy(alpha = 0.12f).compositeOver(cs.surfaceContainerLow),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PositionHandle(
                                index = index, count = exercises.size, color = color,
                                onMove = { target ->
                                    if (target in exercises.indices && index != target) {
                                        val ids = exercises.map { it.id }.toMutableList()
                                        ids.add(target, ids.removeAt(index))
                                        onReorder(ids)
                                    }
                                }
                            )
                            val textAction = if (onReplace != null) Modifier.clickable(onClickLabel = "Заменить упражнение") {
                                onReplace(exercise.id)
                            } else Modifier
                            Text(
                                exercise.styledTitle(),
                                modifier = Modifier.weight(1f).then(textAction).padding(horizontal = 6.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurface
                            )
                            if (onRemove != null) {
                                IconButton(onClick = { onRemove(exercise.id) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Убрать из комплекса", tint = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Создание и редактирование комплекса: название, описание, состав и порядок упражнений. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComplexEditorDialog(
    initial: ComplexUi?,
    allExercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String?, exerciseIds: List<Long>) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(initial?.complex?.name ?: "") }
    var description by remember { mutableStateOf(initial?.complex?.description ?: "") }
    var selected by remember { mutableStateOf<List<Long>>(initial?.exercises?.map { it.id } ?: emptyList()) }
    var showError by remember { mutableStateOf(false) }

    val byId = remember(allExercises, initial) {
        (initial?.exercises.orEmpty() + allExercises).associateBy { it.id }
    }
    var pickerOpen by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_COMPLEX) { Text(if (initial == null) "Новый комплекс" else "Редактировать комплекс", fontWeight = FontWeight.Bold) } },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpandableTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название комплекса") },
                    isError = showError && name.isBlank(),
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                ExpandableTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Описание (необязательно)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Состав · " + selected.size, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    TextButton(enabled = allExercises.isNotEmpty(), onClick = {
                        replacing = null
                        pickerOpen = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Добавить")
                    }
                }
                if (selected.isEmpty()) {
                    Text(if (allExercises.isEmpty()) "Сначала создайте упражнения в каталоге." else "Выберите минимум два упражнения.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                } else {
                    Text("Номер — порядок, название — замена.", style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant)
                    ComplexMembers(
                        exercises = selected.mapNotNull { byId[it] },
                        onReorder = { selected = it },
                        onReplace = { replacing = it; pickerOpen = true },
                        onRemove = { id -> selected = selected.filterNot { it == id } }
                    )
                }
                if (showError && selected.size < 2) {
                    Text("Добавьте минимум два упражнения", style = MaterialTheme.typography.bodySmall, color = cs.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank() || selected.size < 2) showError = true
                else onSave(name.trim(), description.trim().ifBlank { null }, selected)
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
    if (pickerOpen) {
        ComplexPicker(allExercises, selected, replacing, onDismiss = { pickerOpen = false }) {
            selected = it
            pickerOpen = false
        }
    }
}

@Composable
private fun ComplexPicker(
    options: List<Exercise>,
    selected: List<Long>,
    replacing: Long?,
    onDismiss: () -> Unit,
    onApply: (List<Long>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var added by remember { mutableStateOf(emptyList<Long>()) }
    val available = remember(options, selected, query) {
        options.filter { ex ->
            ex.id !in selected && (ex.title().contains(query.trim(), ignoreCase = true) ||
                ExerciseKinds.shortLabels(ExerciseKinds.display(ex)).contains(query.trim(), ignoreCase = true))
        }.sortedByDescending { it.isFavorite }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (replacing == null) "Добавить упражнения" else "Заменить упражнение") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название или вид") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true
                )
                if (available.isEmpty()) {
                    Text(if (query.isBlank()) "Все упражнения уже в комплексе." else "Ничего не найдено.")
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(available, key = { it.id }) { ex ->
                        val checked = ex.id in added
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (replacing != null) onApply(selected.map { if (it == replacing) ex.id else it })
                                else added = if (checked) added - ex.id else added + ex.id
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (replacing == null) Checkbox(checked = checked, onCheckedChange = null)
                            Column(Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
                                Text(ex.styledTitle(), style = MaterialTheme.typography.bodyMedium)
                                Text(ExerciseKinds.shortLabels(ExerciseKinds.display(ex)),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (replacing == null) {
                Button(onClick = { onApply(selected + added) }, enabled = added.isNotEmpty()) {
                    Text("Добавить · " + added.size)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
