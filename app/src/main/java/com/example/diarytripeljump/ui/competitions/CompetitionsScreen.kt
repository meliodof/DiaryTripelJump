package com.example.diarytripeljump.ui.competitions

import com.example.diarytripeljump.ui.components.CardTextSpacing
import com.example.diarytripeljump.presentation.DiaryViewModel
import com.example.diarytripeljump.presentation.QualificationInput
import com.example.diarytripeljump.ui.help.FormHelpRow
import com.example.diarytripeljump.ui.help.rememberHelp
import com.example.diarytripeljump.ui.shared.AttemptNotesDialog
import com.example.diarytripeljump.ui.shared.AttemptNotesList
import com.example.diarytripeljump.ui.shared.WellbeingDraft
import com.example.diarytripeljump.ui.shared.WellbeingFields
import com.example.diarytripeljump.ui.training.RunUpResultsDialog

import com.example.diarytripeljump.data.HelpTopic
import com.example.diarytripeljump.data.RunUp
import com.example.diarytripeljump.data.RunUpAttempt

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.example.diarytripeljump.data.DailyWellbeing
import com.example.diarytripeljump.data.CompetitionLevel
import com.example.diarytripeljump.data.levelLabel
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.Competition
import com.example.diarytripeljump.data.CompetitionStatus
import com.example.diarytripeljump.data.AttemptLines
import com.example.diarytripeljump.data.RankMark
import com.example.diarytripeljump.data.SportRanks
import java.util.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.example.diarytripeljump.data.CompetitionPhase
import com.example.diarytripeljump.data.startOfDay
import com.example.diarytripeljump.data.competitionScheduleError
import com.example.diarytripeljump.data.phase
import com.example.diarytripeljump.ui.components.*
import com.example.diarytripeljump.ui.theme.NumberLarge
import com.example.diarytripeljump.ui.theme.extraColors

@Composable
fun CompetitionsScreen(
    modifier: Modifier = Modifier,
    viewModel: DiaryViewModel,
    requestedStart: Long? = null,
    onStartOpened: () -> Unit = {},
    onOpenProfile: () -> Unit = {}
) {
    val confirm = LocalConfirm.current
    val competitionsList by viewModel.allCompetitions.collectAsState()
    val athleteProfile by viewModel.athleteProfile.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCompetition by remember { mutableStateOf<Competition?>(null) }
    var itemToDelete by remember { mutableStateOf<Competition?>(null) }
    var skippingCompetition by remember { mutableStateOf<Competition?>(null) }
    var notesFor by remember { mutableStateOf<Competition?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // Раздел определяется по дате и обновляется автоматически (в полночь)
    val todayStart = rememberTodayStart()
    val upcomingList = remember(competitionsList, todayStart) {
        competitionsList.filter { it.phase(todayStart) == CompetitionPhase.UPCOMING }.sortedBy { it.periodStartDate ?: it.date }
    }
    val currentList = remember(competitionsList, todayStart) {
        competitionsList.filter { it.phase(todayStart) == CompetitionPhase.CURRENT }.sortedBy { it.date }
    }
    val pastList = remember(competitionsList, todayStart) {
        competitionsList.filter { it.phase(todayStart) == CompetitionPhase.PAST }.sortedByDescending { it.date }
    }
    // на каких стартах выполнена разрядная норма — подсказка тренеру, который оформляет разряд
    val rankMarks = remember(competitionsList, athleteProfile, todayStart) {
        SportRanks.marks(competitionsList, athleteProfile?.gender, athleteProfile?.birthDate, System.currentTimeMillis())
    }

    val listState = rememberLazyListState()
    LaunchedEffect(requestedStart, competitionsList, todayStart) {
        val id = requestedStart ?: return@LaunchedEffect
        val event = competitionsList.find { it.id == id } ?: return@LaunchedEffect
        val tabs = listOf(upcomingList, currentList, pastList)
        selectedTab = tabs.indexOfFirst { rows -> rows.any { it.id == id } }.coerceAtLeast(0)
        listState.requestScrollToItem(1 + tabs[selectedTab].indexOfFirst { it.id == id })
        editingCompetition = event
        onStartOpened()
    }
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    val tabMotion = com.example.diarytripeljump.ui.components.rememberTabMotion(selectedTab)
    AppScreenScaffold(
        modifier = modifier,
        title = "Старты",
        onHelp = rememberHelp(HelpTopic.STARTS),
        avatarUri = athleteProfile?.avatarUriString,
        onOpenProfile = onOpenProfile,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                expanded = fabExpanded,
                icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                text = { Text(text = "Старт") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { inner ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(inner, extraBottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedControl(
                    modifier = Modifier.coachTarget("starts.tabs"),
                    options = listOf(
                        "Предстоящие (${upcomingList.size})",
                        "Текущие (${currentList.size})",
                        "Прошедшие (${pastList.size})"
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            val shown = when (selectedTab) {
                0 -> upcomingList
                1 -> currentList
                else -> pastList
            }

            if (shown.isNotEmpty()) {
                items(shown, key = { it.id }) { competition ->
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                        CompetitionCardItem(
                            competition = competition,
                            rankMark = rankMarks[competition.id],
                            onNotesClick = { notesFor = competition },
                            onEditClick = { editingCompetition = competition },
                            onDeleteClick = { itemToDelete = competition },
                            onSkipClick = { skippingCompetition = competition }
                        )
                    }
                }
            } else {
                item {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().then(tabMotion)) {
                        when (selectedTab) {
                            0 -> EmptyState(
                                icon = Icons.Default.EmojiEvents,
                                title = "Нет предстоящих стартов",
                                message = "Добавьте соревнование, и оно появится здесь с обратным отсчётом.",
                                actionLabel = "Добавить старт",
                                onAction = { showAddDialog = true }
                            )
                            1 -> EmptyState(
                                icon = Icons.Default.EventAvailable,
                                title = "Сегодня стартов нет",
                                message = "В день соревнования оно автоматически появится в этом разделе."
                            )
                            else -> EmptyState(
                                icon = Icons.Default.Flag,
                                title = "Пока нет прошедших стартов",
                                message = "На следующий день после старта соревнование переедет сюда."
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog: Add Competition
    if (showAddDialog) {
        AddOrEditCompetitionDialog(
            viewModel = viewModel,
            competitionToEdit = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, country, city, streetAndNumber, eventTime, hasQual, qualStandard, didNotQual, placement, attemptsJson, date, runUpJson, qualification, periodStart, periodEnd, qualificationDate, qualificationTime, finalDate, finalTime, levelOverride, ratings ->
                viewModel.addCompetition(
                    ratings = ratings,
                    name = name,
                    country = country,
                    city = city,
                    streetAndNumber = streetAndNumber,
                    eventTime = eventTime,
                    hasQualification = hasQual,
                    qualificationStandard = qualStandard,
                    didNotQualifyForFinal = didNotQual,
                    placement = placement,
                    attemptsJson = attemptsJson,
                    date = date,
                    eventType = "Тройной прыжок",
                    runUpJson = runUpJson,
                    qualification = qualification,
                    periodStartDate = periodStart,
                    periodEndDate = periodEnd,
                    qualificationDate = qualificationDate,
                    qualificationTime = qualificationTime,
                    finalDate = finalDate,
                    finalTime = finalTime,
                    levelOverride = levelOverride
                )
                showAddDialog = false
            }
        )
    }

    // Modal Dialog: Edit Competition
    editingCompetition?.let { competition ->
        EditCompetitionDialog(competition, viewModel) { editingCompetition = null }
    }

    // Комментарии к попыткам старта
    notesFor?.let { c ->
        AttemptNotesDialog(
            title = "Комментарии к попыткам",
            lines = AttemptLines.competition(c),
            onDismiss = { notesFor = null },
            onSave = { notes -> viewModel.saveCompetitionAttemptNotes(c, notes); notesFor = null }
        )
    }

    // Modal Dialog: Skip Competition
    if (skippingCompetition != null) {
        SkipCompetitionReasonDialog(
            competition = skippingCompetition!!,
            onDismiss = { skippingCompetition = null },
            onConfirm = { reason ->
                val skippedComp = skippingCompetition!!.copy(
                    status = CompetitionStatus.SKIPPED,
                    skipReason = reason
                )
                confirm.ask("Отметить пропуск?", "Старт «${skippedComp.name}» будет отмечен как пропущенный.", "Отметить", false) {
                    viewModel.updateCompetition(skippedComp)
                    skippingCompetition = null
                }
            }
        )
    }

    // Modal Dialog: Delete Competition Confirmation
    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Удаление соревнования", fontWeight = FontWeight.Bold) },
            text = { Text("Вы действительно хотите удалить соревнование '${itemToDelete?.name}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCompetition(itemToDelete!!)
                        itemToDelete = null
                    },
                    colors = destructiveButtonColors()
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

private val ShortMonthsUpper = listOf("ЯНВ", "ФЕВ", "МАР", "АПР", "МАЙ", "ИЮН", "ИЮЛ", "АВГ", "СЕН", "ОКТ", "НОЯ", "ДЕК")

private fun compDaysUntil(timestamp: Long): Int {
    fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val diff = startOfDay(timestamp) - startOfDay(System.currentTimeMillis())
    return Math.round(diff / 86_400_000.0).toInt()
}

/** Карточка старта в стиле «билета»: слева плашка с датой, справа название, статусы и детали. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompetitionCardItem(
    competition: Competition,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSkipClick: () -> Unit,
    rankMark: RankMark? = null,
    onNotesClick: (() -> Unit)? = null
) {
    val attemptLines = remember(competition) { AttemptLines.competition(competition) }
    val cs = MaterialTheme.colorScheme
    val extra = MaterialTheme.extraColors
    val isSkipped = competition.status == CompetitionStatus.SKIPPED
    val periodStart = competition.periodStartDate ?: competition.date
    val periodEnd = competition.periodEndDate ?: competition.date
    val currentPhase = competition.phase(startOfDay(System.currentTimeMillis()))
    val days = compDaysUntil(periodStart)
    val isToday = currentPhase == CompetitionPhase.CURRENT && startOfDay(periodStart) == startOfDay(System.currentTimeMillis()) && !isSkipped
    val isOngoing = currentPhase == CompetitionPhase.CURRENT && !isToday && !isSkipped
    val isFuture = currentPhase == CompetitionPhase.UPCOMING && !isSkipped

    val badgeContainer = when {
        isSkipped -> cs.errorContainer
        isToday || isOngoing -> cs.primary
        isFuture -> cs.tertiaryContainer
        else -> cs.surfaceContainerHigh
    }
    val badgeContent = when {
        isSkipped -> cs.onErrorContainer
        isToday || isOngoing -> cs.onPrimary
        isFuture -> cs.onTertiaryContainer
        else -> cs.onSurfaceVariant
    }

    val cal = remember(periodStart) { Calendar.getInstance().apply { timeInMillis = periodStart } }
    val monthLabel = ShortMonthsUpper[cal.get(Calendar.MONTH)]
    val dayLabel = cal.get(Calendar.DAY_OF_MONTH).toString()
    val fullAddr = competition.address ?: competition.location

    AppCard(
        onClick = onEditClick,
        containerColor = if (isSkipped) cs.errorContainer.copy(alpha = 0.2f) else cs.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Плашка с датой
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(badgeContainer)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeContent.copy(alpha = 0.85f)
                )
                Text(
                    text = dayLabel,
                    style = NumberLarge,
                    color = badgeContent
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = competition.name,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        // Название читается полностью и переносится на необходимое число строк.
                    )
                    OverflowMenu(
                        modifier = Modifier.offset(y = (-8).dp),
                        actions = buildList {
                            add(MenuAction("Редактировать", Icons.Default.Edit, onClick = onEditClick))
                            if (onNotesClick != null && attemptLines.isNotEmpty()) {
                                add(MenuAction("Комментарии к попыткам", Icons.Default.ChatBubbleOutline, onClick = onNotesClick))
                            }
                            if (!isSkipped) add(MenuAction("Пропустить старт", Icons.Default.Block, onClick = onSkipClick))
                            add(MenuAction("Удалить", Icons.Default.DeleteOutline, destructive = true, onClick = onDeleteClick))
                        }
                    )
                }

                // Статусы переносятся на следующую строку на узком экране.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    competition.levelLabel()?.let { StatusPill(it, cs.onSecondaryContainer, cs.secondaryContainer) }
                    when {
                        isSkipped -> StatusPill("Пропущено", cs.onErrorContainer, cs.errorContainer, icon = Icons.Default.Block)
                        isToday -> StatusPill("Сегодня", cs.onPrimary, cs.primary)
                        isOngoing -> StatusPill("Идёт", cs.onPrimary, cs.primary)
                        isFuture -> StatusPill(
                            "Через $days ${pluralRu(days, "день", "дня", "дней")}",
                            cs.onTertiaryContainer,
                            cs.tertiaryContainer
                        )
                        else -> StatusPill("Завершён", cs.onSurfaceVariant, cs.surfaceContainerHigh)
                    }
                    if (!competition.placement.isNullOrBlank()) {
                        StatusPill(
                            text = competition.placement,
                            contentColor = extra.onGoldContainer,
                            containerColor = extra.goldContainer,
                            icon = Icons.Default.EmojiEvents
                        )
                    }
                    if (competition.hasQualification) {
                        StatusPill(
                            text = if (competition.qualifiedForFinal) "Квалификация" else "Не вышел в финал",
                            contentColor = cs.onSecondaryContainer,
                            containerColor = cs.secondaryContainer
                        )
                    }
                }

                if (rankMark != null) {
                    StatusPill(
                        text = "Норма ${rankMark.rank.shortName} · ${String.format(Locale.getDefault(), "%.2f", rankMark.result)} м" +
                            if (rankMark.first) " · впервые" else "",
                        contentColor = if (rankMark.first) cs.onPrimary else cs.onPrimaryContainer,
                        containerColor = if (rankMark.first) cs.primary else cs.primaryContainer,
                        icon = Icons.Default.MilitaryTech
                    )
                }

                if (isSkipped && !competition.skipReason.isNullOrBlank()) {
                    Text(
                        text = "Причина: ${competition.skipReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.error
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!fullAddr.isNullOrBlank()) {
                        CompetitionInfoRow(icon = Icons.Default.Place, text = fullAddr)
                    }
                    if (startOfDay(periodStart) != startOfDay(periodEnd)) {
                        CompetitionInfoRow(icon = Icons.Default.DateRange, text = "Период: ${formatDate(periodStart)} — ${formatDate(periodEnd)}")
                    }
                    if (competition.hasQualification && competition.qualificationDate != null) {
                        CompetitionInfoRow(
                            icon = Icons.Default.Schedule,
                            text = "Квалификация: ${formatDate(competition.qualificationDate)}" +
                                (competition.qualificationTime?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                        )
                    }
                    if (competition.finalDate != null) {
                        CompetitionInfoRow(
                            icon = Icons.Default.Schedule,
                            text = (if (competition.hasQualification) "Финал" else "Выступление") + ": ${formatDate(competition.finalDate)}" +
                                (competition.finalTime?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                        )
                    }
                    if (competition.qualificationDate == null && competition.finalDate == null && !competition.eventTime.isNullOrBlank()) {
                        CompetitionInfoRow(icon = Icons.Default.Schedule, text = "Время вида: ${competition.eventTime}")
                    }
                    if (competition.hasQualification && !competition.qualificationStandard.isNullOrBlank()) {
                        CompetitionInfoRow(icon = Icons.Default.CheckCircleOutline, text = "Норматив: ${competition.qualificationStandard}")
                    }
                    if (competition.hasQualification && !competition.qualificationAttemptsJson.isNullOrBlank()) {
                        CompetitionInfoRow(icon = Icons.Default.Timer, text = "Квалификация: ${competition.qualificationAttemptsJson}")
                    }
                }

                if (!competition.attemptsJson.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Попытки: ${competition.attemptsJson}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = cs.onSurface
                            )
                        }
                    }
                }

                val qualificationRunUpLines = runUpSummary(RunUp.decode(competition.qualificationRunUpJson))
                if (qualificationRunUpLines.isNotEmpty()) {
                    Text(
                        text = "Разбег в квалификации:\n" + qualificationRunUpLines.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }

                val runUpLines = runUpSummary(RunUp.decode(competition.runUpJson))
                if (runUpLines.isNotEmpty()) {
                    Text(
                        text = "Разбег:\n" + runUpLines.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
                if (onNotesClick != null && attemptLines.isNotEmpty()) {
                    TextButton(onClick = onNotesClick, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Комментарии к попыткам")
                    }
                }
                AttemptNotesList(attemptLines, modifier = Modifier.padding(end = 12.dp))
            }
        }
    }
}

/** Заполненные попытки с их настоящими номерами. */
private fun runUpSummary(attempts: List<RunUpAttempt>): List<String> =
    attempts.mapIndexedNotNull { i, a -> if (a.isEmpty) null else "${i + 1}. ${RunUp.describe(a)}" }

@Composable
private fun CompetitionInfoRow(icon: ImageVector, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(end = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Dialog Form: Add or Edit Competition in Styled Card
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditCompetitionDialog(
    viewModel: DiaryViewModel,
    competitionToEdit: Competition?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        country: String,
        city: String,
        streetAndNumber: String,
        eventTime: String,
        hasQualification: Boolean,
        qualificationStandard: String,
        didNotQualifyForFinal: Boolean,
        placement: String,
        attemptsJson: String,
        date: Long,
        runUpJson: String?,
        qualification: QualificationInput,
        periodStart: Long,
        periodEnd: Long,
        qualificationDate: Long?,
        qualificationTime: String?,
        finalDate: Long?,
        finalTime: String?,
        levelOverride: String?,
        ratings: List<DailyWellbeing>
    ) -> Unit
) {
    var levelOverride by remember { mutableStateOf(competitionToEdit?.levelOverride) }
    var levelMenu by remember { mutableStateOf(false) }
    var nameText by remember { mutableStateOf(competitionToEdit?.name ?: "") }

    // Country Fixed to Россия
    val selectedCountry = "Россия"

    // Expanded Russian Cities List + Custom City Entry
    val citiesList = listOf(
        "Москва", "Санкт-Петербург", "Казань", "Сочи", "Екатеринбург",
        "Краснодар", "Новосибирск", "Нижний Новгород", "Челябинск",
        "Самара", "Уфа", "Ростов-на-Дону", "Омск", "Воронеж", "Пермь", "Волгоград",
        "Другой город..."
    )
    var selectedCity by remember { mutableStateOf(competitionToEdit?.city ?: "Москва") }
    var isCustomCity by remember { mutableStateOf(competitionToEdit?.city != null && !citiesList.contains(competitionToEdit.city)) }
    var customCityText by remember { mutableStateOf(if (isCustomCity) competitionToEdit?.city ?: "" else "") }
    var expandedCityDropdown by remember { mutableStateOf(false) }

    // Street & Number Combined Field
    var streetAndNumberText by remember { mutableStateOf(competitionToEdit?.streetAndNumber ?: "") }

    val legacyDate = startOfDay(competitionToEdit?.date ?: System.currentTimeMillis())
    var periodStartMillis by remember { mutableLongStateOf(competitionToEdit?.periodStartDate ?: legacyDate) }
    var periodEndMillis by remember { mutableLongStateOf(competitionToEdit?.periodEndDate ?: legacyDate) }
    var qualificationDateMillis by remember { mutableLongStateOf(competitionToEdit?.qualificationDate ?: legacyDate) }
    var finalDateMillis by remember { mutableLongStateOf(competitionToEdit?.finalDate ?: legacyDate) }
    val legacyQualificationOnly = competitionToEdit?.let { it.hasQualification && !it.qualifiedForFinal } == true
    var qualificationTimeText by remember {
        mutableStateOf(competitionToEdit?.qualificationTime ?: competitionToEdit?.eventTime
            ?.takeIf { legacyQualificationOnly }.orEmpty())
    }
    var finalTimeText by remember {
        mutableStateOf(competitionToEdit?.finalTime ?: competitionToEdit?.eventTime
            ?.takeIf { !legacyQualificationOnly }.orEmpty())
    }
    var datePickerTarget by remember { mutableStateOf<CompetitionDateTarget?>(null) }
    var scheduleError by remember { mutableStateOf<String?>(null) }

    var hasQual by remember { mutableStateOf(competitionToEdit?.hasQualification ?: false) }
    var qualStandardText by remember { mutableStateOf(competitionToEdit?.qualificationStandard ?: "") }

    var didNotMakeTop8 by remember { mutableStateOf(competitionToEdit?.didNotQualifyForFinal ?: false) }
    var placementText by remember { mutableStateOf(competitionToEdit?.placement ?: "") }

    // Шесть попыток финала. При редактировании подставляются сохранённые — раньше они терялись при повторном сохранении
    val savedAttempts = remember(competitionToEdit) {
        competitionToEdit?.attemptsJson?.split(",")?.map { it.trim() } ?: emptyList()
    }
    val finalAttemptsDistList = remember(competitionToEdit) {
        mutableStateListOf<String>().apply {
            repeat(6) { i -> add(savedAttempts.getOrNull(i)?.takeIf { it.toDoubleOrNull() != null } ?: "") }
        }
    }
    val finalAttemptsFoulList = remember(competitionToEdit) {
        mutableStateListOf<Boolean>().apply {
            repeat(6) { i -> add(savedAttempts.getOrNull(i)?.let { it.equals("X", true) || it.equals("Х", true) } == true) }
        }
    }

    var runUpAttempts by remember { mutableStateOf(RunUp.decode(competitionToEdit?.runUpJson)) }
    var showRunUpDialog by remember { mutableStateOf(false) }

    // Квалификация: три попытки, разбег в них и выход в финал
    val savedQualification = remember(competitionToEdit) {
        competitionToEdit?.qualificationAttemptsJson?.split(",")?.map { it.trim() } ?: emptyList()
    }
    val qualDistList = remember(competitionToEdit) {
        mutableStateListOf<String>().apply {
            repeat(3) { i -> add(savedQualification.getOrNull(i)?.takeIf { it.toDoubleOrNull() != null } ?: "") }
        }
    }
    val qualFoulList = remember(competitionToEdit) {
        mutableStateListOf<Boolean>().apply {
            repeat(3) { i -> add(savedQualification.getOrNull(i)?.let { it.equals("X", true) || it.equals("Х", true) } == true) }
        }
    }
    var qualified by remember { mutableStateOf(competitionToEdit?.qualifiedForFinal ?: true) }
    var qualRunUpAttempts by remember { mutableStateOf(RunUp.decode(competitionToEdit?.qualificationRunUpJson)) }
    var showQualRunUpDialog by remember { mutableStateOf(false) }
    val showFinal = !hasQual || qualified
    val wellbeingDraft = remember { WellbeingDraft() }
    val eventDays = listOfNotNull(qualificationDateMillis.takeIf { hasQual }, finalDateMillis.takeIf { showFinal })
        .map { com.example.diarytripeljump.data.startOfDay(it) }.distinct()

    var showNameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_COMPETITION) {
            Text(
                text = if (competitionToEdit != null) "Соревнование" else "Новое соревнование",
                style = MaterialTheme.typography.titleLarge
            )
        } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpandableTextField(
                    value = nameText,
                    onValueChange = {
                        nameText = it
                        if (it.isNotBlank()) showNameError = false
                    },
                    label = { Text("Название") },
                    placeholder = { Text("Например, первенство города") },
                    isError = showNameError && nameText.isBlank(),
                    supportingText = if (showNameError && nameText.isBlank()) {
                        { Text("Введите название") }
                    } else null,
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Box {
                    val auto = CompetitionLevel.infer(nameText) ?: "не определён"
                    OutlinedButton(onClick = { levelMenu = true }, modifier = Modifier.fillMaxWidth().coachTarget("comp.level")) {
                        Text("Уровень · " + (levelOverride ?: "Авто ($auto)"))
                    }
                    DropdownMenu(expanded = levelMenu, onDismissRequest = { levelMenu = false }) {
                        DropdownMenuItem(text = { Text("По названию · $auto") },
                            onClick = { levelOverride = null; levelMenu = false })
                        CompetitionLevel.choices.forEach { level ->
                            DropdownMenuItem(text = { Text(level) },
                                onClick = { levelOverride = level; levelMenu = false })
                        }
                    }
                }

                FormSectionTitle("Где и когда")

                ExposedDropdownMenuBox(
                    expanded = expandedCityDropdown,
                    onExpandedChange = { expandedCityDropdown = !expandedCityDropdown }
                ) {
                    OutlinedTextField(
                        value = if (isCustomCity) "Другой город" else selectedCity,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Город") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCityDropdown) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expandedCityDropdown,
                        onDismissRequest = { expandedCityDropdown = false }
                    ) {
                        citiesList.forEach { cityItem ->
                            DropdownMenuItem(
                                text = { Text(cityItem) },
                                onClick = {
                                    if (cityItem == "Другой город...") {
                                        isCustomCity = true
                                    } else {
                                        isCustomCity = false
                                        selectedCity = cityItem
                                    }
                                    expandedCityDropdown = false
                                }
                            )
                        }
                    }
                }

                if (isCustomCity) {
                    ExpandableTextField(
                        value = customCityText,
                        onValueChange = { customCityText = it },
                        label = { Text("Название города") },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ExpandableTextField(
                    value = streetAndNumberText,
                    onValueChange = { streetAndNumberText = it },
                    label = { Text("Место проведения") },
                    placeholder = { Text("Стадион или адрес") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                FormSectionTitle("Период проведения")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(
                        label = "Начало",
                        millis = periodStartMillis,
                        onClick = { datePickerTarget = CompetitionDateTarget.PERIOD_START },
                        modifier = Modifier.weight(1f)
                    )
                    DateField(
                        label = "Окончание",
                        millis = periodEndMillis,
                        onClick = { datePickerTarget = CompetitionDateTarget.PERIOD_END },
                        modifier = Modifier.weight(1f)
                    )
                }
                FormSwitchRow(
                    title = "Есть квалификация",
                    subtitle = "Можно указать расписание обоих этапов",
                    checked = hasQual,
                    onChange = { hasQual = it }
                )
                FormSectionTitle("Ваше расписание")
                if (hasQual) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField(
                            label = "Квалификация",
                            millis = qualificationDateMillis,
                            onClick = { datePickerTarget = CompetitionDateTarget.QUALIFICATION },
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompetitionTimeField(
                            value = qualificationTimeText,
                            onValueChange = { qualificationTimeText = it; scheduleError = null }
                        )
                    }
                }
                if (showFinal) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField(
                            label = if (hasQual) "Финал" else "Выступление",
                            millis = finalDateMillis,
                            onClick = { datePickerTarget = CompetitionDateTarget.FINAL },
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompetitionTimeField(
                            value = finalTimeText,
                            onValueChange = { finalTimeText = it; scheduleError = null }
                        )
                    }
                }
                if (scheduleError != null) {
                    Text(scheduleError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                WellbeingFields(viewModel, eventDays, wellbeingDraft)
                FormSectionTitle("Результат")

                ExpandableTextField(
                    value = placementText,
                    onValueChange = { placementText = it },
                    label = { Text("Место") },
                    placeholder = { Text("Например, 3") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (hasQual) {
                    OutlinedTextField(
                        value = qualStandardText,
                        onValueChange = { qualStandardText = it },
                        label = { Text("Норматив") },
                        placeholder = { Text("15.20") },
                        suffix = { Text("м") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Попытки квалификации", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (i in 0 until 3) {
                        AttemptRow(
                            number = i + 1,
                            distance = qualDistList[i],
                            foul = qualFoulList[i],
                            onDistance = { qualDistList[i] = it },
                            onFoul = { qualFoulList[i] = it }
                        )
                    }
                    val standard = qualStandardText.replace(',', '.').toDoubleOrNull()
                    val bestQualification = (0 until 3).filterNot { qualFoulList[it] }.mapNotNull { qualDistList[it].toDoubleOrNull() }.maxOrNull()
                    if (standard != null && bestQualification != null) {
                        Text(
                            text = if (bestQualification >= standard) "Норматив выполнен" else "Норматив не выполнен",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FormSwitchRow(
                        title = "Вышел в финал",
                        subtitle = "Можно выйти и без норматива: по числу участников",
                        checked = qualified,
                        onChange = { qualified = it }
                    )
                    runUpSummary(qualRunUpAttempts).forEach { line ->
                        Text(text = line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { showQualRunUpDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (qualRunUpAttempts.all { it.isEmpty }) "Указать разбег в квалификации" else "Изменить разбег в квалификации")
                    }
                }

                if (showFinal) {
                Text("Попытки 1–3", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (i in 0 until 3) {
                    AttemptRow(
                        number = i + 1,
                        distance = finalAttemptsDistList[i],
                        foul = finalAttemptsFoulList[i],
                        onDistance = { finalAttemptsDistList[i] = it },
                        onFoul = { finalAttemptsFoulList[i] = it }
                    )
                }

                FormSwitchRow(
                    title = "Не вошёл в ТОП-8",
                    subtitle = "Попытки 4–6 недоступны",
                    checked = didNotMakeTop8,
                    onChange = { didNotMakeTop8 = it }
                )
                if (!didNotMakeTop8) {
                    Text("Попытки 4–6", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (i in 3 until 6) {
                        AttemptRow(
                            number = i + 1,
                            distance = finalAttemptsDistList[i],
                            foul = finalAttemptsFoulList[i],
                            onDistance = { finalAttemptsDistList[i] = it },
                            onFoul = { finalAttemptsFoulList[i] = it }
                        )
                    }
                }

                FormSectionTitle("Разбег")
                runUpSummary(runUpAttempts).forEach { line ->
                    Text(text = line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { showRunUpDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (runUpAttempts.all { it.isEmpty }) "Указать разбег по попыткам" else "Изменить разбег по попыткам")
                }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scheduleError = competitionScheduleError(
                        periodStartMillis, periodEndMillis,
                        qualificationDateMillis.takeIf { hasQual }, qualificationTimeText,
                        finalDateMillis.takeIf { showFinal }, finalTimeText
                    )
                    if (nameText.isNotBlank() && scheduleError == null) {
                        val finalCityName = if (isCustomCity) customCityText.ifBlank { "Москва" } else selectedCity

                        val finalAttemptsStr = if (!showFinal) "" else (0 until 6).joinToString(", ") { i ->
                            if (i >= 3 && didNotMakeTop8) "-"
                            else if (finalAttemptsFoulList[i]) "X"
                            else finalAttemptsDistList[i].ifBlank { "-" }
                        }
                        val qualificationStr = (0 until 3).joinToString(", ") { i ->
                            if (qualFoulList[i]) "X" else qualDistList[i].ifBlank { "-" }
                        }
                        val qualification = if (!hasQual) QualificationInput() else QualificationInput(
                            attemptsJson = qualificationStr,
                            runUpJson = qualRunUpAttempts.takeIf { list -> list.any { !it.isEmpty } }?.let { RunUp.encodeAll(it) },
                            qualified = qualified
                        )

                        onConfirm(
                            nameText.trim(),
                            selectedCountry,
                            finalCityName,
                            streetAndNumberText,
                            (if (showFinal) finalTimeText else qualificationTimeText).trim(),
                            hasQual,
                            qualStandardText,
                            didNotMakeTop8,
                            placementText,
                            finalAttemptsStr,
                            if (showFinal) finalDateMillis else qualificationDateMillis,
                            runUpAttempts.takeIf { list -> showFinal && list.any { !it.isEmpty } }?.let { RunUp.encodeAll(it) },
                            qualification,
                            periodStartMillis,
                            periodEndMillis,
                            qualificationDateMillis.takeIf { hasQual },
                            qualificationTimeText.trim().takeIf { hasQual && it.isNotBlank() },
                            finalDateMillis.takeIf { showFinal },
                            finalTimeText.trim().takeIf { showFinal && it.isNotBlank() },
                            levelOverride, wellbeingDraft.forDates(eventDays)
                        )
                    } else if (nameText.isBlank()) {
                        showNameError = true
                    }
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showQualRunUpDialog) {
        RunUpResultsDialog(
            exerciseName = "Квалификация",
            initial = qualRunUpAttempts,
            fixedCount = 3,
            onDismiss = { showQualRunUpDialog = false },
            onConfirm = {
                qualRunUpAttempts = it
                showQualRunUpDialog = false
            }
        )
    }

    if (showRunUpDialog) {
        RunUpResultsDialog(
            exerciseName = nameText.ifBlank { "Попытки старта" },
            initial = runUpAttempts,
            fixedCount = if (didNotMakeTop8) 3 else 6,
            onDismiss = { showRunUpDialog = false },
            onConfirm = {
                runUpAttempts = it
                showRunUpDialog = false
            }
        )
    }

    datePickerTarget?.let { target ->
        val initial = when (target) {
            CompetitionDateTarget.PERIOD_START -> periodStartMillis
            CompetitionDateTarget.PERIOD_END -> periodEndMillis
            CompetitionDateTarget.QUALIFICATION -> qualificationDateMillis
            CompetitionDateTarget.FINAL -> finalDateMillis
        }
        AppDatePickerDialog(
            initialMillis = initial,
            minMillis = if (target == CompetitionDateTarget.PERIOD_START) null else periodStartMillis,
            maxMillis = if (target == CompetitionDateTarget.QUALIFICATION || target == CompetitionDateTarget.FINAL) periodEndMillis else null,
            onDismiss = { datePickerTarget = null },
            onConfirm = { date ->
                when (target) {
                    CompetitionDateTarget.PERIOD_START -> {
                        periodStartMillis = date
                        if (periodEndMillis < date) periodEndMillis = date
                        qualificationDateMillis = qualificationDateMillis.coerceIn(periodStartMillis, periodEndMillis)
                        finalDateMillis = finalDateMillis.coerceIn(periodStartMillis, periodEndMillis)
                    }
                    CompetitionDateTarget.PERIOD_END -> {
                        periodEndMillis = date
                        qualificationDateMillis = qualificationDateMillis.coerceIn(periodStartMillis, periodEndMillis)
                        finalDateMillis = finalDateMillis.coerceIn(periodStartMillis, periodEndMillis)
                    }
                    CompetitionDateTarget.QUALIFICATION -> qualificationDateMillis = date
                    CompetitionDateTarget.FINAL -> finalDateMillis = date
                }
                scheduleError = null
                datePickerTarget = null
            }
        )
    }
}

private enum class CompetitionDateTarget { PERIOD_START, PERIOD_END, QUALIFICATION, FINAL }

@Composable
private fun CompetitionTimeField(value: String, onValueChange: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val timeMillis = remember(value) {
        if (Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]").matches(value)) {
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, value.substringBefore(':').toInt())
                set(Calendar.MINUTE, value.substringAfter(':').toInt())
            }.timeInMillis
        } else null
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TimeField(
            label = "Время выступления (необязательно)",
            millis = timeMillis,
            onClick = { picking = true },
            modifier = Modifier.weight(1f)
        )
        if (value.isNotBlank()) {
            IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Default.Close, contentDescription = "Убрать время выступления")
            }
        }
    }
    if (picking) {
        AppTimePickerDialog(
            initialMillis = timeMillis ?: System.currentTimeMillis(),
            onDismiss = { picking = false },
            onConfirm = { hour, minute ->
                onValueChange(String.format(Locale.ROOT, "%02d:%02d", hour, minute))
                picking = false
            }
        )
    }
}

@Composable
private fun FormSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun FormSwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = CardTextSpacing) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Попытка: номер в кружке, дальность в метрах и отметка «Заступ» (поле дальности при этом отключается). */
@Composable
private fun AttemptRow(
    number: Int,
    distance: String,
    foul: Boolean,
    onDistance: (String) -> Unit,
    onFoul: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (foul) cs.errorContainer else cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = if (foul) cs.onErrorContainer else cs.onSurfaceVariant)
        }
        OutlinedTextField(
            value = if (foul) "" else distance,
            onValueChange = { v -> onDistance(v.replace(',', '.').filter { it.isDigit() || it == '.' }) },
            enabled = !foul,
            placeholder = { Text(if (foul) "заступ" else "—") },
            suffix = { Text("м") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = foul,
            onClick = { onFoul(!foul) },
            label = { Text("Заступ") },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = cs.errorContainer,
                selectedLabelColor = cs.onErrorContainer
            )
        )
    }
}

// Dialog: Skip Competition Reason Input
@Composable
fun SkipCompetitionReasonDialog(
    competition: Competition,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    var reasonText by remember { mutableStateOf(competition.skipReason ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_SKIP_START) { Text(text = "Пропуск соревнования", fontWeight = FontWeight.Bold) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Укажите причину пропуска соревнования '${competition.name}':", style = MaterialTheme.typography.bodySmall)
                ExpandableTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text("Причина пропуска") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(reasonText.ifBlank { "Пропуск по решению атлета" })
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
    return "$day $month ${calendar[Calendar.YEAR]}"
}


@Composable
internal fun EditCompetitionDialog(competition: Competition, viewModel: DiaryViewModel, dismiss: () -> Unit) {
    val confirm = LocalConfirm.current
    AddOrEditCompetitionDialog(
        viewModel = viewModel,
        competitionToEdit = competition,
        onDismiss = { dismiss() },
        onConfirm = { name, country, city, streetAndNumber, eventTime, hasQual, qualStandard, didNotQual, placement, attemptsJson, date, runUpJson, qualification, periodStart, periodEnd, qualificationDate, qualificationTime, finalDate, finalTime, levelOverride, ratings ->
            val fullAddr = listOfNotNull(country, city, streetAndNumber).joinToString(", ")
            val updated = competition.copy(
                name = name,
                country = country,
                city = city,
                streetAndNumber = streetAndNumber,
                location = fullAddr,
                address = fullAddr,
                eventTime = eventTime,
                hasQualification = hasQual,
                qualificationStandard = qualStandard,
                didNotQualifyForFinal = didNotQual,
                placement = placement,
                attemptsJson = attemptsJson,
                date = date,
                runUpJson = runUpJson,
                qualificationAttemptsJson = qualification.attemptsJson,
                qualificationRunUpJson = qualification.runUpJson,
                qualifiedForFinal = qualification.qualified,
                periodStartDate = periodStart,
                periodEndDate = periodEnd,
                qualificationDate = qualificationDate,
                qualificationTime = qualificationTime,
                finalDate = finalDate,
                finalTime = finalTime,
                levelOverride = levelOverride
            )
            confirm.save("Соревнование «${updated.name}»") {
                viewModel.updateCompetition(updated, ratings)
                dismiss()
            }
        }
    )
}
