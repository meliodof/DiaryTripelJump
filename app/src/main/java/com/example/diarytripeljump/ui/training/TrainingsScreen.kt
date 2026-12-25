package com.example.diarytripeljump.ui.training

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.ui.shared.FullscreenWindow

import com.example.diarytripeljump.presentation.ComplexUi
import com.example.diarytripeljump.presentation.DiaryViewModel
import com.example.diarytripeljump.presentation.ExerciseConfig
import com.example.diarytripeljump.presentation.ExerciseResultInput
import com.example.diarytripeljump.presentation.InventoryActions
import com.example.diarytripeljump.presentation.title
import com.example.diarytripeljump.presentation.toConfig
import com.example.diarytripeljump.presentation.toInput
import com.example.diarytripeljump.presentation.variantKey
import com.example.diarytripeljump.presentation.withConfig
import com.example.diarytripeljump.ui.catalog.ComplexEditorDialog
import com.example.diarytripeljump.ui.catalog.DeleteExerciseDialog
import com.example.diarytripeljump.ui.catalog.EXERCISE_CATEGORIES
import com.example.diarytripeljump.ui.catalog.ExerciseEditorDialog
import com.example.diarytripeljump.ui.catalog.styledTitle
import com.example.diarytripeljump.ui.competitions.EditCompetitionDialog
import com.example.diarytripeljump.ui.help.FormHelpRow
import com.example.diarytripeljump.ui.help.HelpIconButton
import com.example.diarytripeljump.ui.help.rememberHelp
import com.example.diarytripeljump.ui.records.RecordDetailScreen
import com.example.diarytripeljump.ui.shared.AttemptNotesDialog
import com.example.diarytripeljump.ui.shared.AttemptNotesList
import com.example.diarytripeljump.ui.shared.WellbeingDraft
import com.example.diarytripeljump.ui.shared.WellbeingFields

import com.example.diarytripeljump.data.blocksMove
import com.example.diarytripeljump.data.TrainingPhase
import com.example.diarytripeljump.data.StrengthMode
import com.example.diarytripeljump.data.volumeKg
import com.example.diarytripeljump.data.ExerciseKinds

import com.example.diarytripeljump.data.inSessionOrder
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.Exercise
import com.example.diarytripeljump.data.ExerciseResult
import com.example.diarytripeljump.data.ResultUnit
import com.example.diarytripeljump.data.TrainingType
import com.example.diarytripeljump.data.TrainingWithExercises
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.imePadding
import com.example.diarytripeljump.data.DailyWellbeing
import com.example.diarytripeljump.data.EntryRules
import com.example.diarytripeljump.data.Competition
import com.example.diarytripeljump.data.CompetitionStatus
import com.example.diarytripeljump.data.levelLabel
import com.example.diarytripeljump.data.performanceDates
import com.example.diarytripeljump.ui.theme.NumberLarge
import com.example.diarytripeljump.data.RecordSummary
import com.example.diarytripeljump.data.InventoryItem
import com.example.diarytripeljump.data.TrainingPeriod
import com.example.diarytripeljump.data.PeriodRules
import com.example.diarytripeljump.data.startOfDay
import com.example.diarytripeljump.data.TrainingStartTime
import com.example.diarytripeljump.data.formatTrainingDuration
import com.example.diarytripeljump.data.trainingTimeRange
import com.example.diarytripeljump.data.RecordsEngine
import com.example.diarytripeljump.data.RunUp
import com.example.diarytripeljump.data.SetResults
import com.example.diarytripeljump.data.formatRecordValue
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.example.diarytripeljump.ui.components.*

@Composable
fun TrainingsScreen(
    modifier: Modifier = Modifier,
    viewModel: DiaryViewModel,
    onOpenProfile: () -> Unit = {},
    /** Открыть окно новой тренировки сразу, например с главного экрана. */
    openNewTraining: Boolean = false,
    onNewTrainingOpened: () -> Unit = {}
) {
    val confirm = LocalConfirm.current
    val complexes by viewModel.complexes.collectAsState()
    val trainingsList by viewModel.allTrainingsWithExercises.collectAsState()
    val rawExercisesList by viewModel.allExercises.collectAsState()
    val competitionsList by viewModel.allCompetitions.collectAsState()
    val athleteProfile by viewModel.athleteProfile.collectAsState()
    val inventoryItems by viewModel.inventoryItems.collectAsState()
    val trainingPeriods by viewModel.trainingPeriods.collectAsState()
    val records by viewModel.records.collectAsState()
    val goals by viewModel.goals.collectAsState()
    // подробности упражнения из сохранённой тренировки и его полная история
    var openedExercise by remember { mutableStateOf<ExerciseResult?>(null) }
    var openedRecordKey by remember { mutableStateOf<String?>(null) }
    var editingPeriod by remember { mutableStateOf<TrainingPeriod?>(null) }
    var showPeriodDialog by remember { mutableStateOf(false) }

    // Дубликаты справочника убираются по варианту: одно название с разными свойствами — разные упражнения
    val exercisesList = remember(rawExercisesList) {
        rawExercisesList.distinctBy { it.variantKey() }
    }

    // rememberSaveable: при возврате на вкладку открыт тот же месяц и день, а не сегодняшний
    var calendarMonth by rememberSaveable { mutableStateOf(Calendar.getInstance()) }
    var selectedDateMillis by rememberSaveable { mutableStateOf<Long?>(System.currentTimeMillis()) }

    var showAddTrainingDialog by remember { mutableStateOf(false) }
    LaunchedEffect(openNewTraining) {
        if (openNewTraining) {
            selectedDateMillis = System.currentTimeMillis()
            showAddTrainingDialog = true
            onNewTrainingOpened()
        }
    }
    var editingTrainingItem by remember { mutableStateOf<TrainingWithExercises?>(null) }
    var editingSkippedTrainingItem by remember { mutableStateOf<TrainingWithExercises?>(null) }
    var showMarkSkippedDialog by remember { mutableStateOf(false) }
    var warningMessage by remember { mutableStateOf<String?>(null) }
    var trainingToDelete by remember { mutableStateOf<TrainingWithExercises?>(null) }
    var exerciseToRemove by remember { mutableStateOf<Pair<TrainingWithExercises, ExerciseResult>?>(null) }
    var exerciseToEdit by remember { mutableStateOf<ExerciseResult?>(null) }
    // перенос дня перетаскиванием в календаре ждёт подтверждения
    var moveSession by remember { mutableStateOf<TrainingWithExercises?>(null) }
    var pendingMove by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    val activeTrainingsOnSelectedDay = remember(trainingsList, selectedDateMillis) {
        if (selectedDateMillis == null) false
        else {
            val key = calDayKey(selectedDateMillis!!)
            trainingsList.any { item -> calDayKey(item.training.date) == key && !item.training.isSkipped }
        }
    }

    val dayStarts = remember(competitionsList, selectedDateMillis) {
        val day = selectedDateMillis?.let { startOfDay(it) }
        competitionsList.filter { day != null && day in it.performanceDates() }
    }
    var editingStart by remember { mutableStateOf<Competition?>(null) }
    editingStart?.let { start ->
        EditCompetitionDialog(start, viewModel) { editingStart = null }
    }
    val filteredTrainings = remember(trainingsList, selectedDateMillis) {
        if (selectedDateMillis == null) {
            trainingsList
        } else {
            val key = calDayKey(selectedDateMillis!!)
            // в течение дня — по времени: утренняя тренировка выше вечерней
            trainingsList.filter { item -> calDayKey(item.training.date) == key }.sortedBy { it.training.date }
        }
    }

    val recordCount = filteredTrainings.size + dayStarts.size
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val deletionHost = remember { SnackbarHostState() }
    fun offerUndo(message: String, delete: () -> Unit) {
        scope.launch {
            val result = deletionHost.showSnackbar(message, "Отменить", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.Dismissed) delete()
        }
    }
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    AppScreenScaffold(
        modifier = modifier,
        title = "Тренировки",
        snackbarHost = { SnackbarHost(deletionHost) },
        onHelp = rememberHelp(HelpTopic.TRAININGS),
        avatarUri = athleteProfile?.avatarUriString,
        onOpenProfile = onOpenProfile,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddTrainingDialog = true },
                expanded = fabExpanded,
                icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                text = { Text(text = "Тренировка") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { inner ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(inner, extraBottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(modifier = Modifier.coachTarget("trainings.calendar")) {
                CompactTrainingCalendarWidget(
                    currentMonth = calendarMonth,
                    onMonthChange = { newMonth -> calendarMonth = newMonth },
                    selectedDateMillis = selectedDateMillis,
                    onDateSelected = { selectedDateMillis = it },
                    trainingsList = trainingsList,
                    competitionsList = competitionsList,
                    periods = trainingPeriods,
                    onMoveDay = { from, to -> pendingMove = from to to }
                )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Подготовительные периоды",
                        subtitle = "Выделяются цветом на календаре",
                        actionLabel = "Добавить",
                        onAction = {
                            editingPeriod = null
                            showPeriodDialog = true
                        }
                    )
                    if (trainingPeriods.isNotEmpty()) {
                        val todayStart = remember { startOfDay(System.currentTimeMillis()) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            trainingPeriods.sortedByDescending { it.startDate }.forEach { period ->
                                PeriodCard(
                                    period = period,
                                    todayStart = todayStart,
                                    // открыть период в календаре: месяц начала, выбран первый день
                                    onShow = {
                                        calendarMonth = Calendar.getInstance().apply { timeInMillis = period.startDate }
                                        selectedDateMillis = period.startDate
                                        scope.launch { listState.animateScrollToItem(0) }
                                    },
                                    onEdit = {
                                        editingPeriod = period
                                        showPeriodDialog = true
                                    },
                                    onDelete = {
                                        confirm.delete("период", "Период «${period.name}» будет удалён. Тренировки не изменятся.") {
                                            viewModel.deleteTrainingPeriod(period)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(
                        title = if (selectedDateMillis != null) formatDayTitle(selectedDateMillis!!) else "Все тренировки",
                        subtitle = if (recordCount == 0) "Записей нет"
                        else "${recordCount} ${pluralRu(recordCount, "запись", "записи", "записей")}",
                        actionLabel = if (selectedDateMillis != null) "Показать все" else null,
                        onAction = { selectedDateMillis = null }
                    )
                    val dayPeriods = remember(selectedDateMillis, trainingPeriods) {
                        selectedDateMillis?.let { PeriodRules.containing(it, trainingPeriods) } ?: emptyList()
                    }
                    if (dayPeriods.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayPeriods.forEach { p ->
                                val c = parseHexColor(p.colorHex)
                                StatusPill(text = p.name, contentColor = c, containerColor = c.copy(alpha = 0.16f), icon = Icons.Default.DateRange)
                            }
                        }
                    }
                    if (selectedDateMillis != null && dayStarts.isEmpty()) {
                        AssistChip(
                            onClick = {
                                if (activeTrainingsOnSelectedDay) {
                                    warningMessage = "В этот день уже есть тренировка! Для отметки пропуска сначала удалите существующую тренировку."
                                } else {
                                    showMarkSkippedDialog = true
                                }
                            },
                            label = { Text(text = "Отметить пропуск") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = null,
                                    modifier = Modifier.size(AssistChipDefaults.IconSize)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }

            items(dayStarts, key = { "competition-" + it.id }) { start ->
                val day = selectedDateMillis?.let { startOfDay(it) }
                val stages = buildList {
                    if (start.hasQualification && start.qualificationDate?.let { startOfDay(it) } == day) {
                        add(listOfNotNull("Квалификация", start.qualificationTime).joinToString(" · "))
                    }
                    if (start.hasQualification && start.qualifiedForFinal && start.finalDate?.let { startOfDay(it) } == day) {
                        add(listOfNotNull("Финал", start.finalTime).joinToString(" · "))
                    }
                    if (isEmpty()) add(listOfNotNull("Выступление", start.eventTime).joinToString(" · "))
                }
                AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().clickable { editingStart = start }.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(listOfNotNull("Соревнование", start.levelLabel()).joinToString(" · "),
                            style = MaterialTheme.typography.labelLarge)
                        Text(start.name, style = MaterialTheme.typography.titleMedium)
                        if (start.status == CompetitionStatus.SKIPPED) Text("Старт пропущен")
                        else stages.forEach { Text(it) }
                        listOfNotNull(start.city, start.streetAndNumber).filter { it.isNotBlank() }
                            .joinToString(", ").takeIf { it.isNotBlank() }?.let { Text(it) }
                        TextButton(onClick = { editingStart = start }) { Text("Изменить соревнование") }
                    }
                }
            }
            if (filteredTrainings.isNotEmpty()) {
                items(filteredTrainings, key = { it.training.id }) { trainingItem ->
                    TrainingSessionCard(
                        trainingItem = trainingItem,
                        explicitlySkipped = viewModel.savedTraining(trainingItem.training.id)?.training?.isSkipped == true,
                        exercisesList = exercisesList,
                        onEditClick = {
                            val saved = viewModel.savedTraining(trainingItem.training.id) ?: trainingItem
                            if (saved.training.isSkipped && saved.exerciseResults.isEmpty()) {
                                editingSkippedTrainingItem = saved
                            } else {
                                editingTrainingItem = saved
                            }
                        },
                        onDeleteClick = { trainingToDelete = trainingItem },
                        onMoveDate = { moveSession = trainingItem },
                        onMoveExercise = { result, delta -> viewModel.moveSessionExercise(trainingItem.training.id, result.id, delta) },
                        onMark = { completed, skipped -> viewModel.markTraining(trainingItem.training.id, completed, skipped) },
                        onDeleteExercise = { exerciseToRemove = trainingItem to it },
                        onEditExercise = { exerciseToEdit = it },
                        onOpenExercise = { openedExercise = it }
                    )
                }
            } else if (dayStarts.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.EventAvailable,
                        title = "В этот день ничего нет",
                        message = "Запишите тренировку или отметьте пропуск.",
                        actionLabel = "Добавить тренировку",
                        onAction = { showAddTrainingDialog = true }
                    )
                }
            }
        }
    }

    if (showPeriodDialog) {
        PeriodEditorDialog(
            initial = editingPeriod,
            existingPeriods = trainingPeriods,
            onDismiss = { showPeriodDialog = false },
            onSave = { name, start, end, color ->
                val save = {
                    viewModel.saveTrainingPeriod(editingPeriod?.id, name, start, end, color) { ok ->
                        if (ok) showPeriodDialog = false
                        else warningMessage = "Период с такой датой начала уже есть. Выберите другую дату начала."
                    }
                }
                val editing = editingPeriod
                if (editing != null) confirm.save("Период «${editing.name}»") { save() } else save()
            }
        )
    }

    if (trainingToDelete != null) {
        val target = trainingToDelete!!
        AlertDialog(
            onDismissRequest = { trainingToDelete = null },
            title = { Text(text = if (target.training.isSkipped && target.exerciseResults.isEmpty()) "Удалить отметку о пропуске?" else "Удалить тренировку?", fontWeight = FontWeight.Bold) },
            text = { Text(text = "Будет удалена запись за ${formatDate(target.training.date)}. Вместе с ней удалятся все результаты. Упражнений: ${target.exerciseResults.size}.") },
            confirmButton = {
                Button(
                    onClick = {
                        offerUndo("Запись будет удалена через несколько секунд") {
                            viewModel.deleteIfUnchanged(target)
                        }
                        trainingToDelete = null
                    },
                    colors = destructiveButtonColors()
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { trainingToDelete = null }) { Text("Отмена") }
            }
        )
    }

    exerciseToRemove?.let { (item, res) ->
        val isLast = item.exerciseResults.size <= 1
        val exName = res.exerciseName.ifBlank { exercisesList.find { it.id == res.exerciseId }?.name ?: "Упражнение" }
        AlertDialog(
            onDismissRequest = { exerciseToRemove = null },
            title = { Text("Удалить упражнение?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isLast) "«$exName» — последнее упражнение, поэтому вся тренировка за ${formatDate(item.training.date)} будет удалена."
                    else "«$exName» будет убрано из тренировки за ${formatDate(item.training.date)}. Рекорды пересчитаются автоматически."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        offerUndo(if (isLast) "Будет удалена вся тренировка" else "Будет удалено упражнение") {
                            viewModel.deleteIfUnchanged(item, res)
                        }
                        exerciseToRemove = null
                    },
                    colors = destructiveButtonColors()
                ) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { exerciseToRemove = null }) { Text("Отмена") } }
        )
    }

    exerciseToEdit?.let { result ->
        EditExerciseResultDialog(
            result = result,
            exercisesList = exercisesList,
            inventoryItems = inventoryItems,
            inventoryActions = viewModel.inventoryActions,
            onDismiss = { exerciseToEdit = null },
            onSave = { input ->
                viewModel.updateExerciseResultEntry(result, input)
                exerciseToEdit = null
            }
        )
    }

    if (warningMessage != null) {
        AlertDialog(
            onDismissRequest = { warningMessage = null },
            title = { Text(text = "Внимание", fontWeight = FontWeight.Bold) },
            text = { Text(text = warningMessage!!) },
            confirmButton = {
                TextButton(onClick = { warningMessage = null }) {
                    Text("Понятно")
                }
            }
        )
    }

    moveSession?.let { row ->
        AppDatePickerDialog(initialMillis = row.training.date, onDismiss = { moveSession = null }, onConfirm = { day ->
            if (row.blocksMove(day, System.currentTimeMillis())) {
                warningMessage = "У занятия есть результаты. Выберите время в прошлом или создайте новый план."
            } else {
                viewModel.changeSessionDay(row.training.id, day)
                selectedDateMillis = day
            }
            moveSession = null
        })
    }
    pendingMove?.let { (from, to) ->
        val fmt = remember { SimpleDateFormat("d MMMM", Locale("ru")) }
        val moving = trainingsList.filter { startOfDay(it.training.date) == startOfDay(from) }
        val targetBusy = trainingsList.any { startOfDay(it.training.date) == startOfDay(to) }
        AlertDialog(
            onDismissRequest = { pendingMove = null },
            title = { Text("Перенести на ${fmt.format(Date(to))}?") },
            text = {
                Text(
                    "Записи за ${fmt.format(Date(from))} (${moving.size} ${pluralRu(moving.size, "запись", "записи", "записей")}) " +
                        "переедут на ${fmt.format(Date(to))}. Результаты сохранятся, рекорды пересчитаются по новой дате." +
                        if (targetBusy) " В этот день уже есть записи — они останутся рядом." else ""
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (moving.any { it.blocksMove(to, System.currentTimeMillis()) }) {
                        warningMessage = "В этом дне уже записаны результаты. Перенос на будущее отменён."
                    } else {
                        viewModel.moveTrainingDay(from, to)
                        selectedDateMillis = to
                    }
                    pendingMove = null
                }) { Text("Перенести") }
            },
            dismissButton = { TextButton(onClick = { pendingMove = null }) { Text("Отмена") } }
        )
    }

    openedExercise?.let { result ->
        val key = result.recordKey()
        ExerciseResultDetailsDialog(
            result = result,
            record = records.find { it.key == key },
            onDismiss = { openedExercise = null },
            onOpenHistory = {
                openedExercise = null
                openedRecordKey = key
            },
            onSaveNotes = { notes ->
                viewModel.saveExerciseAttemptNotes(result, notes)
                openedExercise = result.copy(attemptNotesJson = com.example.diarytripeljump.data.AttemptNotes.encode(notes))
            }
        )
    }

    openedRecordKey?.let { key ->
        records.find { it.key == key }?.let { record ->
            RecordDetailScreen(
                competitions = competitionsList,
                record = record,
                goal = goals.firstOrNull { it.recordKey == key },
                onDismiss = { openedRecordKey = null }
            )
        }
    }

    // New Training Dialog
    if (showAddTrainingDialog) {
        AddTrainingDialog(
            viewModel = viewModel,
            history = trainingsList,
            exercisesList = exercisesList,
            initialDate = selectedDateMillis ?: System.currentTimeMillis(),
            existingInputs = emptyList(),
            dialogTitle = "Новая тренировка",
            onDismiss = { showAddTrainingDialog = false },
            onConfirm = { date, exerciseInputs, notes, durationMinutes, completed, ratings, name ->
                viewModel.addTrainingSession(
                    completed = completed,
                    customName = name,
                    ratings = ratings,
                    date = date,
                    trainingType = TrainingType.STRENGTH,
                    intensity = 8,
                    durationMinutes = durationMinutes,
                    notes = notes,
                    exerciseInputs = exerciseInputs
                )
                showAddTrainingDialog = false
            },
            onSaveExercise = { cfg ->
                viewModel.saveExerciseToDatabase(cfg)
            },
            onUpdateExercise = { exercise, cfg ->
                viewModel.updateExercise(exercise, cfg)
            },
            inventoryItems = inventoryItems,
            inventoryActions = viewModel.inventoryActions,
            complexes = complexes,
            onSaveComplex = { id, name, description, ids -> viewModel.saveComplex(id, name, description, ids) },
            onDeleteExercise = { viewModel.deleteExerciseFromCatalog(it) },
            suggestedStarts = { day -> TrainingStartTime.suggest(trainingsList.map { it.training }, day) }
        )
    }

    // Edit Existing Training Dialog
    if (editingTrainingItem != null) {
        val session = editingTrainingItem!!.training
        val existingInputs = remember(editingTrainingItem) {
            editingTrainingItem!!.exerciseResults.inSessionOrder().map { exRes ->
                val exName = if (exRes.exerciseName.isNotBlank()) exRes.exerciseName
                             else exercisesList.find { it.id == exRes.exerciseId }?.name ?: "Упражнение"
                exRes.toEditorInput().copy(exerciseName = exName, sourceResultId = exRes.id)
            }
        }

        AddTrainingDialog(
            viewModel = viewModel,
            history = trainingsList,
            exercisesList = exercisesList,
            initialDate = session.date,
            keepInitialTime = true,
            existingInputs = existingInputs,
            initialCompleted = session.completed,
            initialNotes = session.notes.orEmpty(),
            initialName = session.customName.orEmpty(),
            initialDurationMinutes = session.durationMinutes?.takeIf { it > 0 || session.completed == true },
            dialogTitle = "Тренировка",
            allowExerciseReorder = true,
            onDismiss = { editingTrainingItem = null },
            onConfirm = { date, exerciseInputs, notes, durationMinutes, completed, ratings, name ->
                viewModel.updateTrainingSessionWithExercises(
                    completed = completed,
                    customName = name,
                    ratings = ratings,
                    sessionId = session.id,
                    date = date,
                    exerciseInputs = exerciseInputs,
                    notes = notes,
                    durationMinutes = durationMinutes
                )
                editingTrainingItem = null
            },
            onSaveExercise = { cfg ->
                viewModel.saveExerciseToDatabase(cfg)
            },
            onUpdateExercise = { exercise, cfg ->
                viewModel.updateExercise(exercise, cfg)
            },
            inventoryItems = inventoryItems,
            inventoryActions = viewModel.inventoryActions,
            complexes = complexes,
            onSaveComplex = { id, name, description, ids -> viewModel.saveComplex(id, name, description, ids) },
            onDeleteExercise = { viewModel.deleteExerciseFromCatalog(it) },
            // у сохранённой тренировки её собственное начало не считается «привычным» само для себя
            suggestedStarts = { day -> TrainingStartTime.suggest(trainingsList.map { it.training }.filter { it.id != session.id }, day) }
        )
    }

    if (showMarkSkippedDialog) {
        MarkSkippedDayDialog(
            initialDate = selectedDateMillis ?: System.currentTimeMillis(),
            initialReason = "",
            onDismiss = { showMarkSkippedDialog = false },
            onConfirm = { date, reason ->
                viewModel.addSkippedDaySession(date, reason)
                showMarkSkippedDialog = false
            }
        )
    }

    if (editingSkippedTrainingItem != null) {
        val session = editingSkippedTrainingItem!!.training
        MarkSkippedDayDialog(
            initialDate = session.date,
            initialReason = session.skipReason ?: "",
            onDismiss = { editingSkippedTrainingItem = null },
            onConfirm = { date, reason ->
                confirm.save("Отметка о пропуске") {
                    viewModel.changeSessionDay(session.id, date, reason)
                    editingSkippedTrainingItem = null
                }
            }
        )
    }
}

/** Строка упражнения в карточке тренировки, посчитанная заранее. */
private class ExerciseRowUi(
    val result: ExerciseResult,
    val name: String,
    val title: String,
    val detailLines: List<String>
)

private fun exerciseRowUi(exRes: ExerciseResult, exercisesList: List<Exercise>): ExerciseRowUi {
    val exName = if (exRes.exerciseName.isNotBlank()) exRes.exerciseName
    else exercisesList.find { it.id == exRes.exerciseId }?.name ?: "Упражнение"
    val attempts = exRes.setResultsJson?.split(",")?.map { it.trim().toDoubleOrNull() ?: 0.0 }.orEmpty()
    val repsPlan = SetResults.repsBySet(exRes.sets, exRes.reps, exRes.repsPerSetJson)
    val triple = com.example.diarytripeljump.data.TripleJump.isExercise(exName)
    // у тройного в строке попытки и результат, и разбег
    val runUpLines = if (triple) com.example.diarytripeljump.data.AttemptLines.exercise(exRes).map { it.label.substringAfter(": ", "") }
        else exRes.runUpJson?.let { RunUp.decode(it) }?.map { RunUp.describe(it) }
    return ExerciseRowUi(
        result = exRes,
        name = exName,
        title = RecordsEngine.exerciseTitle(
            exName, exRes.isSingleLeg, exRes.legSide, exRes.inSpikes,
            exRes.inventoryName, exRes.inventoryUnit, exRes.inventoryValue, exRes.resultUnit, exRes.titleLayout
        ),
        detailLines = if (runUpLines != null) {
            runUpLines.mapIndexed { i, line -> "Попытка ${i + 1}: $line" }.ifEmpty { listOf("Попытки не заполнены") }
        } else buildList {
            when (exRes.strengthMode) {
                StrengthMode.VOLUME -> add(exRes.volumeKg()?.let { "Объём · " + formatRecordValue(it, ResultUnit.KG) }
                    ?: "Объём · не все повторения заполнены")
                StrengthMode.MAXIMUM -> add("На максимум")
                null -> Unit
            }
            if (repsPlan.isNotEmpty()) add("Подходы: ${SetResults.label(repsPlan, exRes.isTimed)}")
            if (exRes.resultUnit != ResultUnit.NONE) {
                val lines = SetResults.cardLines(attempts, repsPlan, { formatRecordValue(it, exRes.resultUnit) }, exRes.isTimed)
                addAll(lines.ifEmpty { listOfNotNull(exRes.result.takeIf { it > 0 }?.let { formatRecordValue(it, exRes.resultUnit) }) })
            }
        }
    )
}

/** Ключ рекорда, к которому относится упражнение из тренировки. */
private fun ExerciseResult.recordKey(): String = RecordsEngine.exerciseRecordKey(
    exerciseName.trim(), isSingleLeg, legSide, resultUnit, inSpikes,
    RecordsEngine.recordInventory(inventoryName, inventoryUnit, inventoryValue, resultUnit)
)

private fun ExerciseResult.toEditorInput(): ExerciseResultInput {
    val (primary, secondary) = extractPrimarySecondaryValues(this)
    val loaded = RecordsEngine.isLoadedImplement(inventoryUnit, resultUnit)
    return ExerciseResultInput(
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        result = result,
        unit = resultUnit,
        primaryValue = primary,
        secondaryValue = secondary,
        sets = sets,
        reps = reps,
        setResults = setResultsJson?.split(",")?.mapNotNull { it.toDoubleOrNull() }.orEmpty(),
        isSingleLeg = isSingleLeg,
        legSide = legSide,
        inventoryName = inventoryName,
        inventoryUnit = inventoryUnit,
        inventoryValue = inventoryValue.takeUnless { loaded },
        inSpikes = inSpikes,
        runUp = runUpJson?.let(RunUp::decode),
        titleLayout = titleLayout,
        repsPerSet = SetResults.parseReps(repsPerSetJson),
        isTimed = isTimed,
        notes = notes,
        strengthMode = strengthMode,
        attemptNotes = attemptNotesJson
    )
}

/** Редактирование одного упражнения из карточки тренировки, без открытия формы всей тренировки. */
@Composable
private fun EditExerciseResultDialog(
    result: ExerciseResult,
    exercisesList: List<Exercise>,
    inventoryItems: List<InventoryItem>,
    inventoryActions: InventoryActions,
    onDismiss: () -> Unit,
    onSave: (ExerciseResultInput) -> Unit
) {
    var input by remember(result.id) { mutableStateOf(result.toEditorInput()) }
    var showExerciseBuilder by remember { mutableStateOf(false) }
    val catalogExercise = exercisesList.firstOrNull { it.id == result.exerciseId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Изменить упражнение", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExerciseResultEditorCard(
                    input = input,
                    categoryName = input.category ?: catalogExercise?.categoryName,
                    onUpdate = { input = it },
                    onRemove = {},
                    modifier = Modifier.fillMaxWidth(),
                    showRemoveAction = false,
                    onEditExercise = { showExerciseBuilder = true }
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(input) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showExerciseBuilder) {
        ExerciseEditorDialog(
            initial = catalogExercise,
            initialConfig = input.toConfig(input.category ?: catalogExercise?.categoryName ?: ExerciseKinds.OTHER),
            inventoryItems = inventoryItems,
            inventoryActions = inventoryActions,
            onDismiss = { showExerciseBuilder = false },
            onConfirm = { config ->
                input = input.withConfig(config)
                showExerciseBuilder = false
            }
        )
    }
}

/** Подробности упражнения из сохранённой тренировки: все подходы, лучший результат и сравнение с рекордом. */
@Composable
private fun ExerciseResultDetailsDialog(
    result: ExerciseResult,
    record: RecordSummary?,
    onDismiss: () -> Unit,
    onOpenHistory: () -> Unit,
    onSaveNotes: (Map<String, String>) -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val attemptLines = remember(result) { com.example.diarytripeljump.data.AttemptLines.exercise(result) }
    var editingNotes by remember { mutableStateOf(false) }
    val title = RecordsEngine.exerciseTitle(
        result.exerciseName, result.isSingleLeg, result.legSide, result.inSpikes,
        result.inventoryName, result.inventoryUnit, result.inventoryValue, result.resultUnit, result.titleLayout
    )
    val attempts = result.setResultsJson?.split(",")?.mapNotNull { it.trim().toDoubleOrNull() }.orEmpty()
    val lowerBetter = RecordsEngine.isLowerBetter(result.exerciseName, result.resultUnit)
    val filled = attempts.filter { it > 0 } + listOfNotNull(result.result.takeIf { it > 0 })
    val best = if (lowerBetter) filled.minOrNull() else filled.maxOrNull()
    val plan = SetResults.repsBySet(result.sets, result.reps, result.repsPerSetJson)
    val lines = SetResults.setLines(attempts, plan, { formatRecordValue(it, result.resultUnit) }, result.isTimed)
    val runUp = result.runUpJson?.let { RunUp.decode(it) }.orEmpty()
    val isAttemptExercise = com.example.diarytripeljump.data.TripleJump.isExercise(result.exerciseName) ||
        RunUp.isExercise(result.exerciseName) || runUp.isNotEmpty()
    val noteTarget = when {
        isAttemptExercise -> "попыткам"
        plan.isNotEmpty() -> "подходам"
        else -> "повторениям"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_DETAILS) { Text(text = styledTitle(title, result.exerciseName), style = MaterialTheme.typography.titleLarge) } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("ru")).format(Date(result.date)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                if (best != null) {
                    Column(verticalArrangement = CardTextSpacing) {
                        Text(text = "Лучший результат", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        Text(text = formatRecordValue(best, result.resultUnit), style = NumberLarge, color = cs.onSurface)
                    }
                }
                if (com.example.diarytripeljump.data.TripleJump.isExercise(result.exerciseName)) {
                    attemptLines.forEach { line ->
                        Text(text = line.label.replace("Попытка ", "").replaceFirst(":", "."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    }
                } else if (runUp.isNotEmpty()) {
                    runUp.forEachIndexed { i, attempt ->
                        Text(text = "${i + 1}. ${RunUp.describe(attempt)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    }
                } else {
                    lines.forEach { line ->
                        Text(text = line, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    }
                }
                if (record != null) {
                    HorizontalDivider(color = cs.outlineVariant)
                    Text(
                        text = if (best != null && best == record.best) "Это рекорд упражнения"
                        else "Рекорд упражнения: ${formatRecordValue(record.best, record.unit)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = cs.primary
                    )
                }
                if (!result.notes.isNullOrBlank()) {
                    Text(text = result.notes, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                AttemptNotesList(attemptLines)
                if (attemptLines.isNotEmpty()) {
                    TextButton(onClick = { editingNotes = true }, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Комментарии к $noteTarget")
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Закрыть") } },
        dismissButton = if (record != null) {
            { TextButton(onClick = onOpenHistory) { Text("История упражнения") } }
        } else null
    )
    if (editingNotes) {
        AttemptNotesDialog(
            title = "Комментарии к $noteTarget",
            lines = attemptLines,
            onDismiss = { editingNotes = false },
            onSave = { notes -> editingNotes = false; onSaveNotes(notes) }
        )
    }
}

/** Статус открывает действия с занятием, время — перенос, карандаш — редактор. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainingSessionCard(
    trainingItem: TrainingWithExercises,
    explicitlySkipped: Boolean,
    exercisesList: List<Exercise>,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMoveDate: () -> Unit,
    onMoveExercise: (ExerciseResult, Int) -> Unit,
    onMark: (Boolean?, Boolean) -> Unit,
    onDeleteExercise: (ExerciseResult) -> Unit = {},
    onEditExercise: (ExerciseResult) -> Unit = {},
    /** Нажатие на упражнение открывает его подробности. */
    onOpenExercise: (ExerciseResult) -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val session = trainingItem.training
    val isSkipped = session.isSkipped
    val accent = when {
        isSkipped -> cs.error
        session.completed == true -> cs.tertiary
        session.completed == false -> cs.onSurfaceVariant
        else -> cs.primary
    }
    val exerciseCount = trainingItem.exerciseResults.size

    var isExpanded by rememberSaveable(session.id) { mutableStateOf(false) }
    var statusOpen by remember(session.id) { mutableStateOf(false) }
    val phase = when {
        isSkipped -> TrainingPhase.MISSED
        session.completed == true -> TrainingPhase.DONE
        session.completed == false -> TrainingPhase.PLANNED
        else -> TrainingPhase.ACTIVE
    }
    val canFinish = phase == TrainingPhase.ACTIVE && (session.durationMinutes ?: 0) <= 0
    // названия, лучшие результаты и подписи считаются один раз, а не при каждом появлении карточки на экране
    val rowsUi = remember(trainingItem.exerciseResults, exercisesList) {
        trainingItem.exerciseResults.inSessionOrder().map { exerciseRowUi(it, exercisesList) }
    }
    val exercisesToRender = if (isExpanded) rowsUi else emptyList()
    // «10:00–11:30 (1 ч 30 мин)» или только начало, если окончание не указано
    val timeText = remember(session.date, session.durationMinutes) { trainingTimeRange(session.date, session.durationMinutes) }

    AppCard(
        containerColor = if (isSkipped) cs.errorContainer.copy(alpha = 0.25f) else cs.surface
    ) {
        Column(
            modifier = Modifier
                .animateContentSize()
                .padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 12.dp)
        ) {
            val title = session.customName?.takeIf { it.isNotBlank() }
                ?: rowsUi.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                ?: if (isSkipped) "Пропуск тренировки" else "Тренировка"
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(title, modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = "Изменить тренировку", onClick = onEditClick)
                    .padding(top = 10.dp, bottom = 6.dp, end = 8.dp),
                    style = MaterialTheme.typography.titleMedium, color = cs.onSurface,
                    maxLines = if (isExpanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, "Изменить тренировку", tint = cs.primary, modifier = Modifier.size(22.dp))
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(Modifier.clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = "Перенести тренировку", onClick = onMoveDate)
                    .heightIn(min = 48.dp).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.DateRange, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp))
                    Text(timeText, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                Box {
                    Row(Modifier.clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Действия с тренировкой") { statusOpen = true }
                        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.background(accent.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(phase.label, style = MaterialTheme.typography.labelMedium, color = accent)
                            Icon(Icons.Default.ExpandMore, null, tint = accent, modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = statusOpen, onDismissRequest = { statusOpen = false }) {
                        DropdownMenuItem(text = { Text("Перенести") }, onClick = { statusOpen = false; onMoveDate() })
                        if (!isSkipped) DropdownMenuItem(text = { Text("Отметить пропуск") },
                            onClick = { statusOpen = false; onMark(false, true) })
                        if (explicitlySkipped) DropdownMenuItem(text = { Text("Снять пропуск") },
                            onClick = { statusOpen = false; onMark(false, false) })
                        DropdownMenuItem(text = { Text("Удалить тренировку", color = cs.error) },
                            onClick = { statusOpen = false; onDeleteClick() })
                    }
                }
            }
            if (canFinish) {
                FilledTonalButton(onClick = { onMark(true, false) }, modifier = Modifier.fillMaxWidth().padding(end = 12.dp)) {
                    Text("Завершить")
                }
            }
            if (isSkipped && !session.skipReason.isNullOrBlank()) {
                Text("Причина: " + session.skipReason, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            if (!isSkipped && !session.notes.isNullOrBlank()) {
                NoteLine(text = session.notes, modifier = Modifier.padding(end = 12.dp, top = 6.dp))
            }

            if (trainingItem.exerciseResults.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(end = 12.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = cs.outlineVariant)

                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                        .clickable { isExpanded = !isExpanded }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isExpanded) "Свернуть упражнения" else "Показать упражнения",
                            Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        Text(exerciseCount.toString(),
                            Modifier.background(cs.surfaceContainerHigh, CircleShape).padding(horizontal = 9.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    }
                    if (isExpanded) ExerciseColorLegend(editor = false)
                    PositionGroup {
                        exercisesToRender.forEachIndexed { index, row ->
                            val result = row.result
                            key(result.id) {
                                val category = exercisesList.firstOrNull { it.id == result.exerciseId }?.categoryName
                                val color = exerciseCategoryColor(category, cs.primary)
                                val shape = RoundedCornerShape(16.dp)
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .positionTarget(index)
                                        .clip(shape)
                                        .background(color.copy(alpha = 0.12f).compositeOver(cs.surfaceContainerLow))
                                        .border(1.dp, color.copy(alpha = 0.45f), shape)
                                        .clickable(onClickLabel = "Подробности упражнения") { onOpenExercise(result) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PositionHandle(
                                            index = index,
                                            count = exerciseCount,
                                            color = color,
                                            label = row.title,
                                            onMove = { target -> onMoveExercise(result, target - index) }
                                        )
                                        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = CardTextSpacing) {
                                            Text(styledTitle(row.title, row.name), style = MaterialTheme.typography.titleSmall)
                                            if (!category.isNullOrBlank()) {
                                                Text(ExerciseKinds.shortLabels(category), style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant)
                                            }
                                        }
                                    }
                                    if (row.detailLines.isNotEmpty()) {
                                        Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            row.detailLines.take(3).forEach { line ->
                                                Text(line, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                    if (!result.notes.isNullOrBlank()) NoteLine(text = result.notes, maxLines = 2)
                                    ExerciseActions(
                                        actionLabel = if (row.detailLines.size > 3) "Все результаты" else "Подробнее",
                                        onAction = { onOpenExercise(result) },
                                        onEdit = { onEditExercise(result) },
                                        onRemove = { onDeleteExercise(result) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Dialog: Add/Edit Training with Explicit Separated Exercise Cards & Confirmation Popups
/** Наибольшая длина заметки: заметка — пара строк, а не дневник целиком. */
private const val NOTES_MAX = 500

/** Тренировка дольше 8 часов — скорее ошибка ввода. */
private const val MAX_TRAINING_MINUTES = 8 * 60

/** Заметка в карточке тренировки: значок и текст курсивом. */
@Composable
private fun NoteLine(text: String, modifier: Modifier = Modifier, maxLines: Int = 3) {
    val cs = MaterialTheme.colorScheme
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        Icon(
            Icons.AutoMirrored.Filled.Notes,
            contentDescription = "Заметка",
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(16.dp).padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            color = cs.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTrainingDialog(
    viewModel: DiaryViewModel,
    exercisesList: List<Exercise>,
    initialDate: Long,
    /** true — сохранённая тренировка со своим временем; у новой подставляется текущее время. */
    keepInitialTime: Boolean = false,
    existingInputs: List<ExerciseResultInput> = emptyList(),
    /** Заметка к тренировке в целом. */
    initialCompleted: Boolean? = false,
    initialNotes: String = "",
    initialName: String = "",
    /** Длительность сохранённой тренировки; null — окончание не указано. */
    initialDurationMinutes: Int? = null,
    dialogTitle: String = "Новая тренировка",
    history: List<TrainingWithExercises> = emptyList(),
    allowExerciseReorder: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (
        date: Long,
        exerciseInputs: List<ExerciseResultInput>,
        notes: String,
        durationMinutes: Int?,
        completed: Boolean?,
        ratings: List<DailyWellbeing>,
        name: String
    ) -> Unit,
    onSaveExercise: (ExerciseConfig) -> Unit,
    onUpdateExercise: (Exercise, ExerciseConfig) -> Unit = { _, _ -> },
    inventoryItems: List<InventoryItem> = emptyList(),
    inventoryActions: InventoryActions = InventoryActions(),
    complexes: List<ComplexUi> = emptyList(),
    onSaveComplex: (id: Long?, name: String, description: String?, exerciseIds: List<Long>) -> Unit = { _, _, _, _ -> },
    onDeleteExercise: (Exercise) -> Unit = {},
    /** Привычное время начала для выбранного дня (минуты от полуночи), лучшее — первым; см. [TrainingStartTime]. */
    suggestedStarts: (day: Long) -> List<Int> = { emptyList() }
) {
    val confirm = LocalConfirm.current
    // дату и время можно поменять и у новой, и у сохранённой тренировки; за день тренировок может быть несколько.
    // Новой тренировке предлагается привычное время начала, а пока тренировок нет — текущее время.
    val wellbeingDraft = remember { WellbeingDraft() }
    var trainingDate by remember {
        mutableLongStateOf(
            if (keepInitialTime) initialDate
            else startOfDay(initialDate) + (suggestedStarts(initialDate).firstOrNull()?.let { it * 60_000L }
                ?: (System.currentTimeMillis() - startOfDay(System.currentTimeMillis())))
        )
    }
    val previousByVariant = remember(history, trainingDate, initialDate, keepInitialTime) {
        history.filter { !it.training.isSkipped && it.training.completed == true &&
            it.training.date < minOf(trainingDate, System.currentTimeMillis()) &&
            !(keepInitialTime && it.training.date == initialDate) }
            .sortedBy { it.training.date }
            .flatMap { it.exerciseResults.sortedBy { result -> result.id } }
            .associateBy { Triple(it.toEditorInput().variantKey(), it.resultUnit, it.strengthMode) }
    }
    val startOptions = remember(startOfDay(trainingDate)) { suggestedStarts(trainingDate) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    // окончание хранится длительностью: при переносе начала тренировка сдвигается целиком
    var durationMinutes by remember { mutableStateOf(initialDurationMinutes) }
    var pickingEnd by remember { mutableStateOf(false) }
    var endError by remember { mutableStateOf<String?>(null) }
    var editingComplex by remember { mutableStateOf<ComplexUi?>(null) }
    // правка упражнения прямо в тренировке: индекс выполнения и параметры, ожидающие выбора «заменить / создать»
    var variantEditIndex by remember { mutableStateOf<Int?>(null) }
    var pendingVariant by remember { mutableStateOf<Pair<Int, ExerciseConfig>?>(null) }
    var showCreateComplexModal by remember { mutableStateOf(false) }
    var exerciseToDeleteFromCatalog by remember { mutableStateOf<Exercise?>(null) }
    var pickerKind by remember { mutableIntStateOf(0) }
    var showCreateExerciseModal by remember { mutableStateOf(false) }
    var showExercisePicker by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<Exercise?>(null) }

    var addedExerciseInputs by remember { mutableStateOf(existingInputs) }
    // Сохраняем старую ручную отметку только при неизменном расписании.
    val completed = initialCompleted == true && initialDate == trainingDate && durationMinutes == initialDurationMinutes
    var trainingName by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var namesOpen by remember { mutableStateOf(false) }
    val savedNames = remember(history) {
        history.sortedByDescending { it.training.date }.mapNotNull { it.training.customName?.trim()?.takeIf(String::isNotEmpty) }
            .distinctBy { it.lowercase() }
    }
    var trainingNotes by remember { mutableStateOf(initialNotes) }
    // Deletion & Save Confirmation States
    var itemToDeleteIndex by remember { mutableStateOf<Int?>(null) }
    var showSaveConfirmDialog by remember { mutableStateOf(false) }

    val hasResults = addedExerciseInputs.any { input ->
        input.result > 0 || input.setResults.any { it > 0 } || input.runUp.orEmpty().any { !it.isEmpty }
    }
    val dateError = if (hasResults && trainingDate / 60_000L > System.currentTimeMillis() / 60_000L)
        "Для занятия с результатами выберите уже наступившее время." else null

    FullscreenWindow(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_TRAINING) {
            Text(text = dialogTitle, style = MaterialTheme.typography.titleLarge)
        } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.fillMaxWidth().coachTarget("training.name")) {
                    OutlinedTextField(
                        value = trainingName,
                        onValueChange = { trainingName = it.replace('\n', ' ') },
                        modifier = Modifier.fillMaxWidth(), maxLines = 3,
                        label = { Text("Название тренировки") },
                        supportingText = if (trainingName.isBlank()) {
                            { Text(addedExerciseInputs.firstOrNull()?.title()?.let { "Автоматически · " + it }
                                ?: "Можно оставить пустым. Подставится первое упражнение.") }
                        } else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        trailingIcon = {
                            if (savedNames.isNotEmpty()) IconButton(onClick = { namesOpen = true }) {
                                Icon(Icons.Default.ExpandMore, "Выбрать прежнее название")
                            }
                        }
                    )
                    DropdownMenu(expanded = namesOpen, onDismissRequest = { namesOpen = false },
                        modifier = Modifier.heightIn(max = 320.dp)) {
                        DropdownMenuItem(text = { Text("По первому упражнению") },
                            onClick = { trainingName = ""; namesOpen = false })
                        savedNames.forEach { name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { trainingName = name; namesOpen = false })
                        }
                    }
                }
                Column(modifier = Modifier.coachTarget("training.date"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(label = "Дата тренировки", millis = trainingDate, onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth())
                    if (durationMinutes == null) {
                        Text("Без времени окончания нажмите «Завершить» в карточке занятия.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TimeField(label = "Начало", millis = trainingDate, onClick = { pickingTime = true }, modifier = Modifier.weight(1f))
                        TimeField(
                            label = "Окончание",
                            millis = durationMinutes?.let { trainingDate + it * 60_000L },
                            onClick = { pickingEnd = true },
                            modifier = Modifier.weight(1f)
                        )
                        if (durationMinutes != null) {
                            IconButton(onClick = { durationMinutes = null; endError = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Не указывать окончание")
                            }
                        }
                    }
                    // привычное время начала: нажатие подставляет его, окончание сдвигается вместе с началом
                    if (startOptions.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.coachTarget("training.usualStart"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Обычно:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val current = TrainingStartTime.minuteOfDay(trainingDate)
                            startOptions.forEach { minute ->
                                ToggleChip(
                                    label = TrainingStartTime.label(minute),
                                    selected = current == minute,
                                    onClick = { trainingDate = startOfDay(trainingDate) + minute * 60_000L }
                                )
                            }
                        }
                    }
                    durationMinutes?.let {
                        Text(
                            text = "Длительность: ${formatTrainingDuration(it)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (dateError != null) {
                    Text(text = dateError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                endError?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                WellbeingFields(viewModel, listOf(startOfDay(trainingDate)), wellbeingDraft)
                ExpandableTextField(
                    value = trainingNotes,
                    onValueChange = { trainingNotes = it.take(NOTES_MAX) },
                    label = { Text("Заметка к тренировке") },
                    placeholder = { Text("Самочувствие, погода, задачи на тренировку") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 1,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().coachTarget("training.notes")
                )

                FilledTonalButton(
                    onClick = { showExercisePicker = true },
                    modifier = Modifier.fillMaxWidth().coachTarget("training.add"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Добавить упражнение")
                }

                if (addedExerciseInputs.isNotEmpty()) {
                    Text(
                        text = "В тренировке · ${addedExerciseInputs.size}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ExerciseColorLegend(editor = true)
                    PositionGroup {
                        addedExerciseInputs.forEachIndexed { index, input ->
                            key(input.sourceResultId ?: input.variantKey()) {
                                val currentIndex by rememberUpdatedState(index)
                                val reorderLatest by rememberUpdatedState<(Int, Int) -> Unit> { from, to ->
                                    val reordered = addedExerciseInputs.toMutableList()
                                    if (from in reordered.indices && to in reordered.indices && from != to) {
                                        reordered.add(to, reordered.removeAt(from))
                                        addedExerciseInputs = reordered
                                    }
                                }
                                ExerciseResultEditorCard(
                                    input = input,
                                    number = index + 1,
                                    categoryName = input.category ?: exercisesList.firstOrNull { it.id == input.exerciseId }?.categoryName,
                                    previous = previousByVariant[Triple(input.variantKey(), input.unit, input.strengthMode)],
                                    exerciseCount = addedExerciseInputs.size,
                                    onMove = { target -> reorderLatest(currentIndex, target) },
                                    allowReorder = allowExerciseReorder && addedExerciseInputs.size > 1,
                                    startCollapsed = keepInitialTime,
                                    modifier = Modifier.positionTarget(index),
                                    onUpdate = { updated ->
                                        addedExerciseInputs = addedExerciseInputs.mapIndexed { i, item ->
                                            if (i == currentIndex) updated else item
                                        }
                                    },
                                    onRemove = { itemToDeleteIndex = currentIndex },
                                    onEditExercise = { variantEditIndex = currentIndex }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }

                Button(
                    enabled = dateError == null,
                    onClick = {
                        if (addedExerciseInputs.isNotEmpty()) {
                            showSaveConfirmDialog = true
                        } else {
                            onConfirm(trainingDate, addedExerciseInputs, trainingNotes, durationMinutes, if (trainingDate > System.currentTimeMillis()) false else completed, wellbeingDraft.forDates(listOf(startOfDay(trainingDate))), trainingName)
                        }
                    }
                ) {
                    Text("Сохранить")
                }
            }
        }
    )

    if (showExercisePicker) {
        ExercisePickerScreen(
            title = "Упражнения",
            doneLabel = if (addedExerciseInputs.isEmpty()) "Готово" else "Готово · ${addedExerciseInputs.size}",
            helpTopic = HelpTopic.F_PICKER,
            onDismiss = { showExercisePicker = false }
        ) {
            CatalogExercisePicker(
                onCategoryChange = { pickerKind = it },
                initialFilter = pickerKind,
                // варианты тройного и разбег выбираются в своём разделе ниже, в общем списке их нет
                exercises = exercisesList.filterNot { com.example.diarytripeljump.data.TripleJump.isExercise(it.name) || RunUp.isExercise(it.name) },
                isSelected = { ex -> addedExerciseInputs.any { it.variantKey() == ex.variantKey() } },
                onToggle = { ex ->
                    val exKey = ex.variantKey()
                    addedExerciseInputs = if (addedExerciseInputs.any { it.variantKey() == exKey }) {
                        addedExerciseInputs.filter { it.variantKey() != exKey }
                    } else addedExerciseInputs + ex.toInput()
                },
                onEdit = { editingExercise = it },
                onDelete = { exerciseToDeleteFromCatalog = it }
            )

            // Тройной прыжок — отдельная категория: в попытке и результат, и попадание в брусок.
            // Здесь же разбег без прыжка: только попадание в брусок и перенос отметки
            Text(
                text = "Тройной прыжок и разбег",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.coachTarget("picker.triple"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                com.example.diarytripeljump.data.TripleJump.variants.forEach { v ->
                    val input = v.toInput()
                    val key = input.variantKey()
                    ToggleChip(
                        label = v.label,
                        selected = addedExerciseInputs.any { it.variantKey() == key },
                        onClick = {
                            addedExerciseInputs = if (addedExerciseInputs.any { it.variantKey() == key }) addedExerciseInputs.filter { it.variantKey() != key }
                            else addedExerciseInputs + input
                        }
                    )
                }
                val runUpAdded = addedExerciseInputs.any { RunUp.isExercise(it.exerciseName) }
                ToggleChip(
                    label = "${RunUp.NAME} без прыжка",
                    selected = runUpAdded,
                    onClick = {
                        addedExerciseInputs = if (runUpAdded) addedExerciseInputs.filterNot { RunUp.isExercise(it.exerciseName) }
                        else addedExerciseInputs + ExerciseResultInput(
                            exerciseId = 0, exerciseName = RunUp.NAME, result = 0.0, unit = ResultUnit.CM, runUp = emptyList()
                        )
                    }
                )
            }

            // Комплексы: нажатие добавляет в тренировку все упражнения комплекса
            Text(
                text = "Комплексы",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            run {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = { showCreateComplexModal = true },
                        label = { Text("Новый комплекс") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize)
                            )
                        }
                    )
                    complexes.filter { it.exercises.isNotEmpty() }.forEach { c ->
                        val allAdded = c.exercises.all { ex -> addedExerciseInputs.any { it.variantKey() == ex.variantKey() } }
                        AssistChip(
                            onClick = {
                                val toAdd = c.exercises
                                    .filter { ex -> addedExerciseInputs.none { it.variantKey() == ex.variantKey() } }
                                    .map { it.toInput() }
                                addedExerciseInputs = addedExerciseInputs + toAdd
                            },
                            label = { Text("${c.complex.name} · ${c.exercises.size}") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (allAdded) Icons.Default.Check else Icons.Default.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(AssistChipDefaults.IconSize)
                                )
                            },
                            // карандаш на чипе — изменить состав и порядок комплекса
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Изменить комплекс",
                                    modifier = Modifier
                                        .size(AssistChipDefaults.IconSize)
                                        .clickable { editingComplex = c }
                                )
                            }
                        )
                    }
                }
            }

            // Создание упражнения — в конструкторе
            FilledTonalButton(
                onClick = { showCreateExerciseModal = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Создать упражнение")
            }
        }
    }

    exerciseToDeleteFromCatalog?.let { target ->
        DeleteExerciseDialog(
            name = target.name,
            onDismiss = { exerciseToDeleteFromCatalog = null },
            onConfirm = {
                onDeleteExercise(target)
                exerciseToDeleteFromCatalog = null
            }
        )
    }

    // Delete Confirmation Popup Dialog
    if (itemToDeleteIndex != null) {
        val targetItem = addedExerciseInputs.getOrNull(itemToDeleteIndex!!)
        AlertDialog(
            onDismissRequest = { itemToDeleteIndex = null },
            title = { Text(text = "Удаление упражнения", fontWeight = FontWeight.Bold) },
            text = { Text(text = "Вы действительно хотите удалить упражнение '${targetItem?.exerciseName ?: ""}' из этой тренировки?") },
            confirmButton = {
                Button(
                    onClick = {
                        addedExerciseInputs = addedExerciseInputs.filterIndexed { i, _ -> i != itemToDeleteIndex }
                        itemToDeleteIndex = null
                    },
                    colors = destructiveButtonColors()
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDeleteIndex = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    // Save Confirmation Popup Dialog
    if (showSaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSaveConfirmDialog = false },
            title = { Text(text = "Сохранение тренировки", fontWeight = FontWeight.Bold) },
            text = { Text(text = "Сохранить тренировку с ${addedExerciseInputs.size} упражнениями?") },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveConfirmDialog = false
                        onConfirm(trainingDate, addedExerciseInputs, trainingNotes, durationMinutes, if (trainingDate > System.currentTimeMillis()) false else completed, wellbeingDraft.forDates(listOf(startOfDay(trainingDate))), trainingName)
                    }
                ) {
                    Text("Да, сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveConfirmDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    // Создание и правка комплекса прямо из окна тренировки
    if (showCreateComplexModal || editingComplex != null) {
        val target = editingComplex
        ComplexEditorDialog(
            initial = target,
            allExercises = exercisesList.distinctBy { it.variantKey() },
            onDismiss = { showCreateComplexModal = false; editingComplex = null },
            onSave = { name, description, ids ->
                onSaveComplex(target?.complex?.id, name, description, ids)
                showCreateComplexModal = false
                editingComplex = null
            }
        )
    }

    if (pickingDate) {
        AppDatePickerDialog(
            initialMillis = trainingDate,
            onDismiss = { pickingDate = false },
            onConfirm = {
                // выбранный день, время остаётся прежним
                trainingDate = startOfDay(it) + (trainingDate - startOfDay(trainingDate))
                pickingDate = false
            }
        )
    }

    if (pickingTime) {
        AppTimePickerDialog(
            initialMillis = trainingDate,
            onDismiss = { pickingTime = false },
            onConfirm = { hour, minute ->
                trainingDate = startOfDay(trainingDate) + (hour * 60L + minute) * 60_000L
                pickingTime = false
            }
        )
    }

    if (pickingEnd) {
        AppTimePickerDialog(
            // по умолчанию предлагается полтора часа после начала
            initialMillis = trainingDate + (durationMinutes ?: 90) * 60_000L,
            onDismiss = { pickingEnd = false },
            onConfirm = { hour, minute ->
                val startMinutes = ((trainingDate - startOfDay(trainingDate)) / 60_000L).toInt()
                val minutes = hour * 60 + minute - startMinutes
                when {
                    minutes <= 0 -> endError = "Окончание должно быть позже начала"
                    minutes > MAX_TRAINING_MINUTES -> endError = "Тренировка не может длиться больше 8 часов"
                    else -> { durationMinutes = minutes; endError = null }
                }
                pickingEnd = false
            }
        )
    }

    // Правка упражнения прямо в тренировке: конструктор с параметрами этого выполнения
    variantEditIndex?.let { index ->
        val input = addedExerciseInputs.getOrNull(index)
        if (input == null) {
            variantEditIndex = null
        } else {
            val catalogEx = exercisesList.firstOrNull { it.id == input.exerciseId }
                ?: exercisesList.firstOrNull { it.variantKey() == input.variantKey() }
            ExerciseEditorDialog(
                initial = null,
                initialConfig = input.toConfig(input.category ?: catalogEx?.categoryName ?: ExerciseKinds.OTHER),
                inventoryItems = inventoryItems,
                inventoryActions = inventoryActions,
                onDismiss = { variantEditIndex = null },
                onConfirm = { cfg ->
                    variantEditIndex = null
                    // ничего, что отличает упражнение, не поменялось — просто обновить параметры
                    if (cfg.variantKey() == input.variantKey() && cfg.name.trim() == input.exerciseName.trim()) {
                        addedExerciseInputs = addedExerciseInputs.mapIndexed { i, item -> if (i == index) item.withConfig(cfg) else item }
                    } else {
                        pendingVariant = index to cfg
                    }
                }
            )
        }
    }

    // Изменённое упражнение: заменить старое в справочнике или сохранить как новое
    pendingVariant?.let { (index, cfg) ->
        val input = addedExerciseInputs.getOrNull(index)
        if (input == null) {
            pendingVariant = null
        } else {
            val oldKey = input.variantKey()
            val catalogEx = exercisesList.firstOrNull { it.id == input.exerciseId }
                ?: exercisesList.firstOrNull { it.variantKey() == oldKey }
            val newExists = exercisesList.any { it.variantKey() == cfg.variantKey() }
            ExerciseChangedDialog(
                oldTitle = input.title(),
                newTitle = cfg.title(),
                newExists = newExists,
                onDismiss = { pendingVariant = null },
                onCreate = {
                    if (!newExists) onSaveExercise(cfg)
                    addedExerciseInputs = addedExerciseInputs.mapIndexed { i, item ->
                        if (i == index) item.withConfig(cfg, exerciseId = 0) else item
                    }
                    pendingVariant = null
                },
                onReplace = {
                    if (catalogEx != null) onUpdateExercise(catalogEx, cfg) else onSaveExercise(cfg)
                    // в этой тренировке меняются все выполнения прежнего варианта
                    addedExerciseInputs = addedExerciseInputs.map { item ->
                        if (item.variantKey() == oldKey) item.withConfig(cfg) else item
                    }
                    pendingVariant = null
                }
            )
        }
    }

    // Sub-Dialog: Новое упражнение
    if (showCreateExerciseModal) {
        ExerciseEditorDialog(
            initialCategory = EXERCISE_CATEGORIES.getOrNull(pickerKind - 1),
            initial = null,
            inventoryItems = inventoryItems,
            inventoryActions = inventoryActions,
            onDismiss = { showCreateExerciseModal = false },
            onConfirm = { cfg ->
                onSaveExercise(cfg)
                addedExerciseInputs = addedExerciseInputs + cfg.toInput()
                showCreateExerciseModal = false
            }
        )
    }

    // Sub-Dialog: Редактировать упражнение
    if (editingExercise != null) {
        val target = editingExercise!!
        ExerciseEditorDialog(
            initial = target,
            inventoryItems = inventoryItems,
            inventoryActions = inventoryActions,
            onDismiss = { editingExercise = null },
            onConfirm = { cfg ->
                confirm.save("Упражнение «${target.name}»") {
                    onUpdateExercise(target, cfg)
                    // Уже добавленные в эту тренировку выполнения этого упражнения получают новые параметры
                    val targetKey = target.variantKey()
                    addedExerciseInputs = addedExerciseInputs.map { item ->
                        if (item.variantKey() == targetKey) item.withConfig(cfg) else item
                    }
                    editingExercise = null
                }
            }
        )
    }
}

// Карточка упражнения в форме тренировки: параметры (нога, инвентарь) берутся из справочника
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseResultEditorCard(
    input: ExerciseResultInput,
    onUpdate: (ExerciseResultInput) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    allowReorder: Boolean = false,
    startCollapsed: Boolean = false,
    showRemoveAction: Boolean = true,
    number: Int? = null,
    categoryName: String? = null,
    previous: ExerciseResult? = null,
    exerciseCount: Int = 1,
    onMove: (Int) -> Unit = {},
    /** Открыть конструктор: поменять снаряд, шиповки, ногу или название этого упражнения. */
    onEditExercise: () -> Unit = {}
) {
    var confirmPreviousPlan by remember { mutableStateOf(false) }
    var showPerSetDialog by remember { mutableStateOf(false) }
    var showRunUpDialog by remember { mutableStateOf(false) }
    var expanded by remember(input.exerciseId, input.exerciseName) { mutableStateOf(!startCollapsed) }
    val isTriple = com.example.diarytripeljump.data.TripleJump.isExercise(input.exerciseName)

    var setsStr by remember(input.exerciseName) { mutableStateOf(input.sets?.toString() ?: "") }
    var repsStr by remember(input.exerciseName) { mutableStateOf(input.reps?.toString() ?: "") }
    // в подходах может быть разное число повторений
    var variedReps by remember(input.exerciseName) { mutableStateOf(input.repsPerSet != null) }
    val perSetReps = remember(input.exerciseName) {
        mutableStateListOf<String>().apply { addAll(input.repsPerSet.orEmpty().map { it.toString() }) }
    }

    fun syncPerSetReps() {
        val sets = (setsStr.toIntOrNull() ?: 1).coerceAtLeast(1)
        while (perSetReps.size < sets) perSetReps.add(repsStr)
        while (perSetReps.size > sets) perSetReps.removeAt(perSetReps.lastIndex)
    }

    fun repsPlan(): List<Int> {
        val sets = (setsStr.toIntOrNull() ?: 1).coerceAtLeast(1)
        val common = (repsStr.toIntOrNull() ?: 10).coerceAtLeast(1)
        return List(sets) { i -> if (variedReps) (perSetReps.getOrNull(i)?.toIntOrNull() ?: 1).coerceAtLeast(1) else common }
    }

    /** Сколько результатов вводится в подходе: при работе на время — один на подход. */
    fun resultPlan(): List<Int> = repsPlan().let { plan -> if (input.isTimed) List(plan.size) { 1 } else plan }

    val cs = MaterialTheme.colorScheme

    // Итоговое значение упражнения (для рекордов) — лучший результат среди подходов
    fun calculateAndEmit(newSetResults: List<Double> = input.setResults, timed: Boolean = input.isTimed) {
        val setsVal = setsStr.filter { it.isDigit() }.toIntOrNull()
        val repsVal = repsStr.filter { it.isDigit() }.toIntOrNull()

        val lowerBetter = RecordsEngine.isLowerBetter(input.exerciseName, input.unit)
        val positives = newSetResults.filter { it > 0 }
        val best = when {
            positives.isEmpty() -> 0.0
            lowerBetter -> positives.min()
            else -> positives.max()
        }

        onUpdate(
            input.copy(
                result = best, sets = setsVal, reps = repsVal, setResults = newSetResults,
                repsPerSet = if (variedReps) repsPlan() else null, isTimed = timed,
                strengthMode = input.strengthMode.takeUnless { timed }
            )
        )
    }

    /** Переключение повторения / секунды: уже введённые результаты сохраняются. */
    fun setTimed(timed: Boolean) {
        if (timed == input.isTimed) return
        val plan = repsPlan()
        calculateAndEmit(
            if (timed) SetResults.toPerSet(input.setResults, plan) else SetResults.toPerRep(input.setResults, plan),
            timed
        )
    }

    val exerciseTitle = input.styledTitle()
    val hasAttempts = isTriple || input.runUp != null
    val hasResults = hasAttempts || input.unit != ResultUnit.NONE

    val categoryColor = exerciseCategoryColor(categoryName, cs.primary)
    AppCard(modifier = modifier, containerColor = categoryColor.copy(alpha = 0.13f).compositeOver(cs.surfaceContainerLow),
        border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.55f))) {
        Column(
            modifier = Modifier.animateContentSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (number != null) {
                        if (allowReorder) {
                            PositionHandle(index = number - 1, count = exerciseCount,
                                onMove = onMove, color = categoryColor, label = exerciseTitle.text)
                        } else ExerciseNumber(number, categoryColor)
                    }
                    Column(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = if (hasResults) "Ввести результаты" else "Показать или скрыть параметры") {
                                when {
                                    hasAttempts -> showRunUpDialog = true
                                    hasResults -> showPerSetDialog = true
                                    else -> expanded = !expanded
                                }
                            }
                            .padding(vertical = 8.dp)
                            .semantics {
                                if (allowReorder) {
                                    contentDescription = exerciseTitle.text + ". Для перемещения удерживайте карточку или нажмите на номер"
                                }
                            }
                    ) {
                        Text(exerciseTitle, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                        if (!categoryName.isNullOrBlank()) {
                            Text(ExerciseKinds.shortLabels(categoryName), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
                ExerciseActions(
                    actionLabel = if (expanded) "Свернуть" else "Параметры",
                    onAction = { expanded = !expanded },
                    expanded = expanded,
                    onEdit = onEditExercise,
                    onRemove = if (showRemoveAction) onRemove else null
                )
            }

            if (expanded && input.unit == ResultUnit.KG && !input.isTimed) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Цель работы с весом", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StrengthMode.entries.forEach { mode ->
                            ToggleChip(mode.label, input.strengthMode == mode, {
                                onUpdate(input.copy(strengthMode = mode.takeUnless { it == input.strengthMode }))
                            })
                        }
                    }
                    when (input.strengthMode) {
                        StrengthMode.VOLUME -> Text("Объём — сумма весов всех повторений. Заполните каждый подход.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        StrengthMode.MAXIMUM -> Text("Учитывается самый большой поднятый вес.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        null -> Unit
                    }
                }
            }
            if (expanded && previous != null) {
                val plan = SetResults.repsBySet(previous.sets, previous.reps, previous.repsPerSetJson)
                val label = listOfNotNull(
                    "В прошлый раз · " + formatDate(previous.date),
                    plan.takeIf { it.isNotEmpty() }?.let { SetResults.label(it, previous.isTimed) },
                    previous.result.takeIf { it > 0 && previous.resultUnit != ResultUnit.NONE }
                        ?.let { formatRecordValue(it, previous.resultUnit) }
                ).joinToString(" · ")
                if (plan.isNotEmpty() && !isTriple && input.runUp == null) {
                    TextButton(onClick = { confirmPreviousPlan = true }) { Text(label) }
                } else {
                    Text(label, style = MaterialTheme.typography.bodySmall)
                }
                if (confirmPreviousPlan) {
                    AlertDialog(
                        onDismissRequest = { confirmPreviousPlan = false },
                        title = { Text("Подставить прошлые подходы?") },
                        text = {
                            val scheme = SetResults.label(plan, previous.isTimed)
                            Text(if (input.setResults.isEmpty()) "Схема подходов будет заменена на $scheme."
                            else "Схема подходов будет заменена на $scheme. Введённые значения сохранятся в прежнем порядке, но могут распределиться по подходам иначе.")
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val differentReps = plan.distinct().size > 1
                                setsStr = plan.size.toString()
                                repsStr = plan.first().toString()
                                variedReps = differentReps
                                perSetReps.clear()
                                if (differentReps) perSetReps.addAll(plan.map { it.toString() })
                                onUpdate(input.copy(sets = plan.size, reps = plan.first(),
                                    repsPerSet = plan.takeIf { differentReps }, isTimed = previous.isTimed))
                                confirmPreviousPlan = false
                            }) { Text("Подставить") }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmPreviousPlan = false }) { Text("Отмена") }
                        }
                    )
                }
            }
            if (!expanded) {
                val plan = SetResults.repsBySet(input.sets, input.reps, input.repsPerSet?.joinToString(","))
                val summary = when {
                    plan.isNotEmpty() -> "Подходы и повторения: ${SetResults.label(plan, input.isTimed)}"
                    input.runUp != null -> "Разбег: ${input.runUp.size} ${pluralRu(input.runUp.size, "попытка", "попытки", "попыток")}"
                    else -> "Подходы и повторения не указаны"
                }
                Text(listOfNotNull(input.strengthMode?.label, summary).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Раскрыть параметры") { expanded = true }
                        .padding(vertical = 6.dp))
            } else {
            if (isTriple) {
                val count = maxOf(input.runUp.orEmpty().size, input.setResults.size)
                (0 until count).forEach { i ->
                    val value = input.setResults.getOrNull(i)
                    val run = input.runUp?.getOrNull(i)?.takeIf { !it.isEmpty }?.let { RunUp.describe(it) }
                    Text(
                        text = "${i + 1}. " + listOfNotNull(
                            when { value == null -> null; value > 0 -> formatRecordValue(value, ResultUnit.M); else -> "незачёт" }, run
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { showRunUpDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(imageVector = Icons.Default.FormatListNumbered, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = if (count == 0) "Ввести попытки" else "Изменить попытки")
                }
            } else if (input.runUp != null) {
                input.runUp.forEachIndexed { i, attempt ->
                    Text(
                        text = "${i + 1}. ${RunUp.describe(attempt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { showRunUpDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(imageVector = Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = if (input.runUp.isEmpty()) "Ввести попытки разбега" else "Изменить попытки разбега")
                }
            } else {
            Row(
                modifier = Modifier.fillMaxWidth().coachTarget("card.sets"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = setsStr,
                    onValueChange = {
                        setsStr = it.filter { char -> char.isDigit() }
                        if (variedReps) syncPerSetReps()
                        calculateAndEmit()
                    },
                    label = { Text("Подходов") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                if (!variedReps) {
                    OutlinedTextField(
                        value = repsStr,
                        onValueChange = {
                            repsStr = it.filter { char -> char.isDigit() }
                            calculateAndEmit()
                        },
                        label = { Text(if (input.isTimed) "Секунд" else "Повторений") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            if (input.unit == ResultUnit.NONE) {
                Text(
                    text = "Без числового результата. При необходимости укажите подходы и повторения.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ToggleChip(label = "Повторения", selected = !input.isTimed, onClick = { setTimed(false) })
                ToggleChip(label = "Секунды", selected = input.isTimed, onClick = { setTimed(true) })
                ToggleChip(
                    label = "Разные в подходах",
                    selected = variedReps,
                    onClick = {
                        variedReps = !variedReps
                        if (variedReps) syncPerSetReps()
                        calculateAndEmit()
                    }
                )
            }
            if (variedReps) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    perSetReps.indices.forEach { i ->
                        OutlinedTextField(
                            value = perSetReps[i],
                            onValueChange = { v ->
                                perSetReps[i] = v.filter { char -> char.isDigit() }
                                calculateAndEmit()
                            },
                            label = { Text("Подход ${i + 1}") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(104.dp)
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showPerSetDialog = true },
                modifier = Modifier.fillMaxWidth().coachTarget("card.results")
            ) {
                Icon(imageVector = Icons.Default.FormatListNumbered, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (input.setResults.any { it > 0 }) "Результаты: заполнено ${input.setResults.count { it > 0 }} из ${resultPlan().sum()}"
                    else "Ввести результаты подходов"
                )
            }
            }
            }

            // Заметка к упражнению: поле появляется по нажатию, чтобы не перегружать карточку
            var notesOpen by remember(input.exerciseName) { mutableStateOf(!input.notes.isNullOrBlank()) }
            if (notesOpen) {
                ExpandableTextField(
                    value = input.notes.orEmpty(),
                    onValueChange = { onUpdate(input.copy(notes = it.take(NOTES_MAX))) },
                    label = { Text("Заметка к упражнению") },
                    placeholder = { Text("Техника, ощущения, что поправить") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 4,
                    trailingIcon = {
                        IconButton(onClick = {
                            notesOpen = false
                            onUpdate(input.copy(notes = null))
                        }) { Icon(Icons.Default.Close, contentDescription = "Убрать заметку") }
                    },
                    modifier = Modifier.fillMaxWidth().coachTarget("card.notes")
                )
            } else {
                TextButton(
                    onClick = { notesOpen = true },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.coachTarget("card.notes")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Добавить заметку")
                }
            }
            }
        }
    }

    if (showRunUpDialog) {
        if (isTriple) {
            RunUpResultsDialog(
                exerciseName = input.title(),
                initial = input.runUp.orEmpty(),
                initialResults = input.setResults,
                withResult = true,
                onDismiss = { showRunUpDialog = false },
                onConfirm = { _ -> },
                onConfirmResults = { attempts, results ->
                    onUpdate(
                        input.copy(
                            runUp = attempts, setResults = results, result = results.filter { it > 0 }.maxOrNull() ?: 0.0,
                            sets = results.size.takeIf { it > 0 }, reps = 1
                        )
                    )
                    showRunUpDialog = false
                }
            )
        } else {
            RunUpResultsDialog(
                exerciseName = input.title(),
                initial = input.runUp.orEmpty(),
                onDismiss = { showRunUpDialog = false },
                onConfirm = { attempts ->
                    onUpdate(input.copy(result = 0.0, runUp = attempts))
                    showRunUpDialog = false
                }
            )
        }
    }

    if (showPerSetDialog) {
        PerSetResultsModalDialog(
            exerciseName = input.title(),
            repsBySet = resultPlan(),
            planLabel = SetResults.label(repsPlan(), input.isTimed),
            unit = input.unit,
            isTimed = input.isTimed,
            initialResults = input.setResults,
            onDismiss = { showPerSetDialog = false },
            onConfirm = { newResults ->
                if (input.strengthMode == StrengthMode.VOLUME) {
                    val plan = repsPlan()
                    setsStr = plan.size.toString()
                    if (!variedReps) repsStr = plan.first().toString()
                }
                calculateAndEmit(newResults)
                showPerSetDialog = false
            }
        )
    }
}

/** Список упражнений справочника с фильтром по виду: общий для тренировки и рекордов. */
@Composable
fun CatalogExercisePicker(
    exercises: List<Exercise>,
    isSelected: (Exercise) -> Boolean,
    onToggle: (Exercise) -> Unit,
    onEdit: (Exercise) -> Unit,
    onDelete: (Exercise) -> Unit,
    initialFilter: Int = 0,
    onCategoryChange: (Int) -> Unit = {}
) {
    var selectedCategoryFilter by remember { mutableIntStateOf(initialFilter) }
    var showAllExercisesInList by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val filteredExercises = remember(exercises, selectedCategoryFilter, query) {
        val list = exercises.distinctBy { it.variantKey() }
            .filter { query.isBlank() || it.title().contains(query.trim(), ignoreCase = true) }
        val kind = ExerciseKinds.options.getOrNull(selectedCategoryFilter - 1)
        if (kind == null) list else list.filter { ExerciseKinds.matches(it.categoryName, kind) }
    }
    val exercisesToShow = if (showAllExercisesInList || query.isNotBlank()) filteredExercises else filteredExercises.take(8)

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Поиск упражнения") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().coachTarget("picker.search")
    )

    // Фильтр справочника по виду: короткие подписи, обычный размер шрифта
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("Все", "Беговые", "Техника", "Силовые", "Прыжковые", "ОФП").forEachIndexed { index, label ->
            FilterChip(
                selected = selectedCategoryFilter == index,
                onClick = { selectedCategoryFilter = index; onCategoryChange(index) },
                label = { Text(label) }
            )
        }
    }

    Text(
        text = "Упражнения",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    if (filteredExercises.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            exercisesToShow.forEach { ex ->
                val selected = isSelected(ex)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(ex) },
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                            // снаряд, шиповки, нога — прямо в названии упражнения
                            Text(
                                text = ex.styledTitle(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Выбрано",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onEdit(ex) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Редактировать упражнение",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { onDelete(ex) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Удалить упражнение",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (query.isBlank() && filteredExercises.size > 8) {
                TextButton(
                    onClick = { showAllExercisesInList = !showAllExercisesInList },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(text = if (showAllExercisesInList) "Свернуть" else "Показать все · ${filteredExercises.size}")
                }
            }
        }
    }
}

/** Отдельный экран выбора упражнения: не перегружает окно тренировки или рекорда. */
@Composable
fun ExercisePickerScreen(
    title: String,
    doneLabel: String,
    onDismiss: () -> Unit,
    /** Подсказки по этому экрану выбора; null — без кнопки «?». */
    helpTopic: HelpTopic? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                    // заголовок в одну строку: при крупном шрифте телефона он сокращается, а не переносится по буквам
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (helpTopic != null) HelpIconButton(onClick = rememberHelp(helpTopic), id = "picker.help")
                    Button(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 8.dp).coachTarget("picker.done")
                    ) { Text(doneLabel, maxLines = 1, softWrap = false) }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

/** Упражнение изменилось в форме: заменить его в справочнике или создать новое. */
@Composable
fun ExerciseChangedDialog(
    oldTitle: String,
    newTitle: String,
    newExists: Boolean,
    onDismiss: () -> Unit,
    onCreate: () -> Unit,
    onReplace: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Упражнение изменилось") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Было: $oldTitle", style = MaterialTheme.typography.bodyMedium)
                Text("Стало: $newTitle", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Заменить — старое упражнение в справочнике получит новые параметры. " +
                        "Создать новое — старое останется, здесь будет новое. " +
                        "Прошлые тренировки и их рекорды не меняются в обоих случаях.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { Button(onClick = onCreate) { Text(if (newExists) "Взять существующее" else "Создать новое") } },
        dismissButton = { TextButton(onClick = onReplace) { Text("Заменить") } }
    )
}

// Dialog: Mark Skipped Day
@Composable
fun MarkSkippedDayDialog(
    initialDate: Long,
    initialReason: String = "",
    onDismiss: () -> Unit,
    onConfirm: (date: Long, reason: String) -> Unit
) {
    var selectedReasonOption by remember {
        mutableStateOf(
            when {
                initialReason.contains("Отдых", ignoreCase = true) -> "🌴 Отдых"
                initialReason.contains("Заболел", ignoreCase = true) -> "🤒 Заболел"
                initialReason.contains("Травм", ignoreCase = true) -> "🩹 Травмировался"
                initialReason.isNotBlank() -> "✏️ Другая причина"
                else -> "🌴 Отдых"
            }
        )
    }

    var customReasonText by remember {
        mutableStateOf(
            if (selectedReasonOption == "✏️ Другая причина") initialReason else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_SKIP) { Text(text = "Пропуск Тренировочного Дня", fontWeight = FontWeight.Bold) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Укажите причину пропуска:", style = MaterialTheme.typography.labelMedium)

                listOf("🌴 Отдых", "🤒 Заболел", "🩹 Травмировался", "✏️ Другая причина").forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedReasonOption = option }
                            .padding(vertical = 6.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedReasonOption == option,
                            onClick = { selectedReasonOption = option }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = option, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }

                if (selectedReasonOption == "✏️ Другая причина") {
                    ExpandableTextField(
                        value = customReasonText,
                        onValueChange = { customReasonText = it },
                        label = { Text("Укажите причину пропуска") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 4
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalReason = if (selectedReasonOption == "✏️ Другая причина") {
                        if (customReasonText.isNotBlank()) customReasonText else "Другая причина"
                    } else {
                        selectedReasonOption
                    }
                    onConfirm(initialDate, finalReason)
                }
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

fun getInferredUnitForExercise(exerciseName: String, fallbackUnit: ResultUnit = ResultUnit.KG): ResultUnit {
    val nameLower = exerciseName.lowercase()
    return when {
        nameLower.contains("30 м") || nameLower.contains("60 м") || nameLower.contains("100 м") || nameLower.contains("150 м") || nameLower.contains("200 м") || nameLower.contains("бег") || nameLower.contains("спринт") || nameLower.contains("секунд") || nameLower.contains("сек") -> ResultUnit.SECONDS
        nameLower.contains("присед") || nameLower.contains("штанг") || nameLower.contains("жим") || nameLower.contains("тяга") || nameLower.contains("рывок") || nameLower.contains("взятие") || nameLower.contains("гантел") || nameLower.contains("силов") || nameLower.contains("выпад") -> ResultUnit.KG
        nameLower.contains("прыжок") || nameLower.contains("тройной") || nameLower.contains("скачок") || nameLower.contains("шаг") || nameLower.contains("длину") -> ResultUnit.M
        nameLower.contains("барьер") || nameLower.contains("тумб") || nameLower.contains("высоту") -> ResultUnit.CM
        else -> fallbackUnit
    }
}

/** Значение попытки без единицы: 100, 11.97, 3.85. */
private fun plainAttempt(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.getDefault(), "%.2f", v).trimEnd('0').trimEnd(',', '.')

fun formatSetResultsBreakdown(res: ExerciseResult): String {
    if (res.setResultsJson.isNullOrBlank()) return ""
    val list = res.setResultsJson.split(",").mapNotNull { it.toDoubleOrNull() }.filter { it > 0 }
    if (list.isEmpty()) return ""

    val formattedValues = list.map { valNum ->
        when (res.resultUnit) {
            ResultUnit.SECONDS -> String.format(Locale.getDefault(), "%.2f сек", valNum)
            ResultUnit.M -> String.format(Locale.getDefault(), "%.2f м", valNum)
            ResultUnit.CM -> "${valNum.toInt()} см"
            ResultUnit.KG -> "${valNum.toInt()} кг"
            ResultUnit.REPS -> "${valNum.toInt()} повторений"
            ResultUnit.NONE -> ""
        }
    }

    return "(${formattedValues.joinToString(", ")})"
}

fun formatPairedResult(res: ExerciseResult): String {
    if (res.result <= 0) return ""
    return when (res.resultUnit) {
        ResultUnit.SECONDS -> {
            val totalMs = (res.result * 1000).toInt()
            val sec = totalMs / 1000
            val ms = totalMs % 1000
            if (ms > 0) "$sec сек $ms мс" else "$sec сек"
        }
        ResultUnit.KG -> {
            val totalG = (res.result * 1000).toInt()
            val kg = totalG / 1000
            val g = totalG % 1000
            if (g > 0) "$kg кг $g г" else "$kg кг"
        }
        ResultUnit.M -> {
            val totalCm = (res.result * 100).toInt()
            val m = totalCm / 100
            val cm = totalCm % 100
            if (cm > 0) "$m м $cm см" else "$m м"
        }
        ResultUnit.CM -> "${res.result.toInt()} см"
        ResultUnit.REPS -> "${res.result.toInt()} повторений"
        ResultUnit.NONE -> ""
    }
}

fun extractPrimarySecondaryValues(res: ExerciseResult): Pair<Int?, Int?> {
    if (res.result <= 0) return null to null
    return when (res.resultUnit) {
        ResultUnit.SECONDS -> {
            val totalMs = (res.result * 1000).toInt()
            (totalMs / 1000) to (totalMs % 1000)
        }
        ResultUnit.KG -> {
            val totalG = (res.result * 1000).toInt()
            (totalG / 1000) to (totalG % 1000)
        }
        ResultUnit.M -> {
            val totalCm = (res.result * 100).toInt()
            (totalCm / 100) to (totalCm % 100)
        }
        else -> res.result.toInt() to null
    }
}

fun getUnitTitle(unit: ResultUnit): String {
    return when (unit) {
        ResultUnit.KG -> "кг"
        ResultUnit.CM -> "см"
        ResultUnit.M -> "м"
        ResultUnit.REPS -> "повторений"
        ResultUnit.SECONDS -> "сек"
        ResultUnit.NONE -> "без измерения"
    }
}

fun getTrainingTypeColor(type: TrainingType): Color {
    return when (type) {
        TrainingType.STRENGTH -> Color(0xFF1E4D3B)
        TrainingType.TECHNICAL -> Color(0xFFE05A2B)
        TrainingType.JUMP -> Color(0xFFF57F17)
        TrainingType.CONDITIONING -> Color(0xFF6B4EFF)
        TrainingType.RECOVERY -> Color(0xFF00A884)
        TrainingType.TECHNICAL_STRENGTH -> Color(0xFFD84315)
        TrainingType.TECHNICAL_RECOVERY -> Color(0xFF00838F)
        TrainingType.STRENGTH_CONDITIONING -> Color(0xFF283593)
        TrainingType.HYBRID -> Color(0xFF8E24AA)
    }
}

fun getTrainingTypeIcon(type: TrainingType): ImageVector {
    return when (type) {
        TrainingType.STRENGTH -> Icons.Default.FitnessCenter
        TrainingType.TECHNICAL -> Icons.AutoMirrored.Filled.DirectionsRun
        TrainingType.JUMP -> Icons.Default.Height
        TrainingType.CONDITIONING -> Icons.Default.Speed
        TrainingType.RECOVERY -> Icons.Default.SelfImprovement
        TrainingType.TECHNICAL_STRENGTH -> Icons.Default.FitnessCenter
        TrainingType.TECHNICAL_RECOVERY -> Icons.AutoMirrored.Filled.DirectionsRun
        TrainingType.STRENGTH_CONDITIONING -> Icons.Default.Speed
        TrainingType.HYBRID -> Icons.Default.AutoAwesome
    }
}

fun getTrainingTypeTitle(type: TrainingType): String {
    return when (type) {
        TrainingType.STRENGTH -> "Силовая"
        TrainingType.TECHNICAL -> "Техническая"
        TrainingType.JUMP -> "Прыжковая"
        TrainingType.CONDITIONING -> "ОФП"
        TrainingType.RECOVERY -> "Восстановление"
        TrainingType.TECHNICAL_STRENGTH -> "Технико-силовая"
        TrainingType.TECHNICAL_RECOVERY -> "Технико-восстановительная"
        TrainingType.STRENGTH_CONDITIONING -> "Силово-ОФП"
        TrainingType.HYBRID -> "Смешанная"
    }
}

private fun formatDate(timestamp: Long): String {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = timestamp
    val day = calendar[Calendar.DAY_OF_MONTH]
    val month = when (calendar[Calendar.MONTH]) {
        Calendar.JANUARY -> "Янв"
        Calendar.FEBRUARY -> "Фев"
        Calendar.MARCH -> "Мар"
        Calendar.APRIL -> "Апр"
        Calendar.MAY -> "Май"
        Calendar.JUNE -> "Июн"
        Calendar.JULY -> "Июл"
        Calendar.AUGUST -> "Авг"
        Calendar.SEPTEMBER -> "Сен"
        Calendar.OCTOBER -> "Окт"
        Calendar.NOVEMBER -> "Ноя"
        Calendar.DECEMBER -> "Дек"
        else -> ""
    }
    return "$day $month"
}

/** Цвет относится к виду упражнения, а не к результату или статусу выполнения. */
internal fun exerciseCategoryColor(category: String?, fallback: Color): Color {
    val value = ExerciseKinds.split(category).firstOrNull()?.lowercase().orEmpty()
    return when {
        "бег" in value -> Color(0xFF4F83CC)
        "техник" in value || "тройн" in value -> Color(0xFF9B72D2)
        "силов" in value -> Color(0xFFE07950)
        "прыжк" in value -> Color(0xFF53A986)
        "офп" in value -> Color(0xFFC49B45)
        else -> fallback
    }
}

@Composable
private fun ExerciseActions(
    actionLabel: String,
    onAction: () -> Unit,
    onEdit: () -> Unit,
    onRemove: (() -> Unit)?,
    expanded: Boolean? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(actionLabel, modifier = Modifier.weight(1f, fill = false))
                if (expanded != null) {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Default.Edit, "Изменить упражнение", tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.DeleteOutline, "Убрать упражнение из тренировки",
                    tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ExerciseNumber(number: Int, color: Color) {
    Surface(shape = CircleShape, color = color.copy(alpha = 0.22f)) {
        Text(number.toString(), modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}


@Composable
private fun ExerciseColorLegend(editor: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val colors = listOf("Беговые", "Техника тройного прыжка", "Силовые", "Прыжковые", "ОФП", "Без стандартного вида")
    TextButton(onClick = { expanded = !expanded }) {
        Text(if (expanded) "Скрыть подсказки" else "Цвета и действия")
    }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Цвет рамки и номера обозначает первый выбранный вид. В фильтрах упражнение доступно по каждому из его видов.", style = MaterialTheme.typography.bodySmall)
            colors.forEach { name ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(exerciseCategoryColor(name, MaterialTheme.colorScheme.primary)))
                    Text(name, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Удерживайте карточку и перетащите её или нажмите номер для выбора места.",
                style = MaterialTheme.typography.bodySmall)
            Text(if (editor)
                "Нажмите название для ввода результатов или настройки подходов. «Параметры» раскрывают карточку."
            else "Нажмите на карточку для просмотра результатов. Карандаш открывает редактор, корзина убирает упражнение после подтверждения.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
