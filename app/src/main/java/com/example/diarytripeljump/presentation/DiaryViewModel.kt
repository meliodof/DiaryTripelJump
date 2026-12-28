package com.example.diarytripeljump.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.diarytripeljump.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.*

data class ExerciseResultInput(
    val exerciseId: Long,
    val exerciseName: String,
    val result: Double,
    val unit: ResultUnit,
    val primaryValue: Int? = null,
    val secondaryValue: Int? = null,
    val sets: Int? = null,
    val reps: Int? = null,
    val setResults: List<Double> = emptyList(),
    val isSingleLeg: Boolean = false,
    val legSide: String? = null,
    val inventoryName: String? = null,
    val inventoryUnit: ResultUnit? = null,
    val inventoryValue: Double? = null,
    /** Выполнялось в шиповках — рекорд ведётся отдельно. */
    val inSpikes: Boolean = false,
    /** Упражнение по разбегу: заступы и перенос отметки вместо обычных результатов; null — обычное упражнение. */
    val runUp: List<RunUpAttempt>? = null,
    /** Положение свойств в названии, см. [TitleGrammar.compose]. */
    val titleLayout: String? = null,
    /** Повторения по подходам, если их было разное число; null — во всех подходах по [reps]. */
    val repsPerSet: List<Int>? = null,
    /** Подход измеряется в секундах: [reps] и [repsPerSet] — секунды, результат один на подход. */
    val isTimed: Boolean = false,
    /** Заметка к упражнению в этой тренировке: самочувствие, техника, условия. */
    val notes: String? = null,
    /** Комментарии к отдельным подходам и попыткам, формат [AttemptNotes]; при правке тренировки переносятся. */
    val attemptNotes: String? = null,
    val category: String? = null,
    val strengthMode: StrengthMode? = null,
    val sourceResultId: Long? = null
)

internal fun ExerciseResultInput.catalogCategory(): String =
    category ?: if (TripleJump.isExercise(exerciseName)) TripleJump.CATEGORY
    else ExerciseKinds.suggest(exerciseName, inventoryName).joinToString(ExerciseKinds.separator).ifBlank { ExerciseKinds.OTHER }

/** Результат старта в тройном прыжке для главного экрана. */
data class StartResultUi(
    val competition: Competition,
    val best: Double,
    val placement: String?,
    val attemptsText: String?,
    val isPersonalBest: Boolean,
    val resultDate: Long = competition.date
)

/** Квалификация старта: попытки, разбег в них и вышел ли спортсмен в финал. */
data class QualificationInput(
    val attemptsJson: String? = null,
    val runUpJson: String? = null,
    val qualified: Boolean = true
)

/** Данные для записи, добавляемой на вкладке «Рекорды». */
data class NewRecordInput(
    val eventName: String,
    val result: Double,
    val unit: ResultUnit,
    val isIndoor: Boolean,
    val recordLevel: String,
    val category: String,
    val isCompetition: Boolean,
    val weather: String?,
    val notes: String?,
    val isSingleLeg: Boolean = false,
    val legSide: String? = null,
    val inventoryName: String? = null,
    val inventoryUnit: ResultUnit? = null,
    val inventoryValue: Double? = null,
    val inSpikes: Boolean = false,
    /** Когда установлен рекорд. */
    val date: Long = System.currentTimeMillis()
)

/** Комплекс вместе с развёрнутым списком упражнений (в порядке выполнения). */
data class ComplexUi(
    val complex: ExerciseComplex,
    val exercises: List<Exercise>
)

/**
 * Одна ViewModel обслуживает все вкладки, поэтому потоки держатся «горячими» всё время жизни экрана:
 * при переключении вкладок данные уже готовы — без повторных запросов к БД, пересчёта рекордов
 * и кадра с пустым списком (так было с WhileSubscribed(5000) при возврате на вкладку через 5+ секунд).
 */
private val AppSharing = SharingStarted.Eagerly

class DiaryViewModel(
    private val repository: TripleJumpRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _homeOrder = MutableStateFlow(preferences.homeOrder)
    val homeOrder = _homeOrder.asStateFlow()

    fun setHomeOrder(order: List<String>) {
        preferences.homeOrder = order
        _homeOrder.value = order
    }

    private val _hiddenHomeBlocks = MutableStateFlow(preferences.hiddenHomeBlocks)
    val hiddenHomeBlocks = _hiddenHomeBlocks.asStateFlow()

    fun toggleHomeBlock(key: String) {
        val hidden = _hiddenHomeBlocks.value
        val updated = if (key in hidden) hidden - key else hidden + key
        preferences.hiddenHomeBlocks = updated
        _hiddenHomeBlocks.value = updated
    }

    private val _uiState = MutableStateFlow(DiaryUiState())
    val uiState: StateFlow<DiaryUiState> = _uiState.asStateFlow()

    private val _backgroundPattern = MutableStateFlow(preferences.backgroundPattern)
    val backgroundPattern = _backgroundPattern.asStateFlow()

    fun selectBackground(pattern: DiaryPattern) {
        preferences.backgroundPattern = pattern
        _backgroundPattern.value = pattern
    }

    private val _isDarkTheme = MutableStateFlow(preferences.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _customPalette = MutableStateFlow(preferences.customPalette)
    val customPalette: StateFlow<CustomPalette?> = _customPalette.asStateFlow()

    private val athleteProfileRows = repository.getProfile().shareIn(viewModelScope, AppSharing, replay = 1)
    val athleteProfile: StateFlow<AthleteProfile?> = athleteProfileRows
        .stateIn(viewModelScope, AppSharing, null)

    private val allCompetitionsRows = repository.getAllCompetitions().shareIn(viewModelScope, AppSharing, replay = 1)
    val allCompetitions: StateFlow<List<Competition>> = allCompetitionsRows
        .stateIn(viewModelScope, AppSharing, emptyList())

    private val resultWriter = TrainingResultWriter(repository)
    private val timeline = TrainingTimeline(repository, viewModelScope)
    fun savedTraining(id: Long) = timeline.original(id)
    val allTrainingsWithExercises = timeline.sessions

    private val allExercisesRows = repository.getAllExercises().shareIn(viewModelScope, AppSharing, replay = 1)
    val allExercises: StateFlow<List<Exercise>> = allExercisesRows
        .stateIn(viewModelScope, AppSharing, emptyList())

    private val rawTripleJumpResultsRows = repository.getAllResults().shareIn(viewModelScope, AppSharing, replay = 1)
    val rawTripleJumpResults: StateFlow<List<TripleJumpResult>> = rawTripleJumpResultsRows
        .stateIn(viewModelScope, AppSharing, emptyList())

    private val allExerciseResultsRows = timeline.results
    private val allExerciseResults: StateFlow<List<ExerciseResult>> = allExerciseResultsRows
        .stateIn(viewModelScope, AppSharing, emptyList())

    /** Инвентарь пользователя (название + единица измерения: см или кг). */
    val inventoryItems: StateFlow<List<InventoryItem>> = repository.getAllInventory()
        .stateIn(viewModelScope, AppSharing, emptyList())

    /**
     * Рекорды вычисляются из результатов тренировок и ручных записей — новый результат
     * автоматически создаёт или обновляет рекорд, а удаление тренировки откатывает его.
     */
    private val recordOverrides = repository.getAllRecordOverrides()

    /** Подготовительные периоды, отображаемые на календаре тренировок. */
    val trainingPeriods: StateFlow<List<TrainingPeriod>> = repository.getAllTrainingPeriods()
        .stateIn(viewModelScope, AppSharing, emptyList())

    /** Комплексы упражнений; удалённые упражнения из состава просто исчезают (каскад в БД). */
    val complexes: StateFlow<List<ComplexUi>> = combine(repository.getAllComplexes(), allExercises) { list, exercises ->
        val byId = exercises.associateBy { it.id }
        list.map { item ->
            ComplexUi(
                complex = item.complex,
                exercises = item.items.sortedBy { it.position }.mapNotNull { byId[it.exerciseId] }
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, AppSharing, emptyList())

    // Тяжёлые вычисления — в фоновом потоке, чтобы не задерживать отрисовку при переключении вкладок
    private val allRecords: StateFlow<List<RecordSummary>> =
        combine(rawTripleJumpResultsRows, combine(allExerciseResultsRows, allExercisesRows) { results, catalog ->
            results to catalog.associate { it.id to it.categoryName }
        }, recordOverrides, allCompetitionsRows, athleteProfileRows) { tj, ex, ov, comps, profile ->
            val today = startOfDay(System.currentTimeMillis())
            val starts = comps.flatMap { it.datedAttempts(today) }
                .map { it.value to it.date }.distinct()
            // рекорд из профиля — официальный старт, часто показанный до начала дневника: он тоже рекорд
            RecordsEngine.build(tj, ex.first, ov, starts, profile?.customPbMeters?.let { it to profile?.customPbDate }, ex.second)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, AppSharing, emptyList())

    private val demoDiary = preferences.useDemoData
    private val _correctionPlan = MutableStateFlow(preferences.correctionPlan(demoDiary))
    internal val correctionPlan = _correctionPlan.asStateFlow()

    private val _issueHistory = MutableStateFlow(preferences.correctionIssues(demoDiary))
    internal val issueHistory = _issueHistory.asStateFlow()

    internal fun setCorrectionPlan(plan: CorrectionPlan?) {
        // Взять закрытый показатель на контроль можно и со вкладки «Показатели».
        if (plan != null) {
            val old = _issueHistory.value[plan.issueKey]
            if (old?.closedOn != null) updateIssue(old.reopen())
        }
        preferences.saveCorrectionPlan(demoDiary, plan)
        _correctionPlan.value = plan
    }

    internal fun observeIssues(advice: List<CorrectionAdvice>) {
        val history = _issueHistory.value
        val rows = correctionIssues(advice, _correctionPlan.value, history)
        saveIssues(history + rows.associate { it.issue.key to it.issue })
    }

    internal fun updateIssue(issue: CorrectionIssue) {
        if (issue.closedOn != null && _correctionPlan.value?.issueKey == issue.key) setCorrectionPlan(null)
        saveIssues(_issueHistory.value + (issue.key to issue))
    }

    private fun saveIssues(history: Map<String, CorrectionIssue>) {
        if (_issueHistory.value == history) return
        preferences.saveCorrectionIssues(demoDiary, history.values)
        _issueHistory.value = history
    }

    internal fun onDemoReset() {
        if (!demoDiary) return
        _correctionPlan.value = null
        _issueHistory.value = emptyMap()
    }

    private val _comparisonMetrics = MutableStateFlow(preferences.comparisonMetrics(demoDiary))
    val comparisonMetrics = _comparisonMetrics.asStateFlow()

    fun selectComparisonMetrics(ids: List<String>) {
        val order = ids.distinct()
        preferences.saveComparisonMetrics(demoDiary, order)
        _comparisonMetrics.value = order
    }

    private val recordTracker = RecordTracker(preferences.readKnownBest(demoDiary)) {
        preferences.writeKnownBest(demoDiary, it)
    }
    fun detectPersonalBest(records: List<RecordSummary>) = recordTracker.observe(records)

    private val _hiddenRecords = MutableStateFlow(preferences.hiddenRecords)

    /** Рекорды без удалённых; удалённый появится снова, если его улучшить. */
    val records: StateFlow<List<RecordSummary>> = combine(allRecords, _hiddenRecords) { list, hidden ->
        list.filter { RecordInsights.isVisible(it, hidden) }
    }.stateIn(viewModelScope, AppSharing, emptyList())

    val hiddenRecordsCount: StateFlow<Int> = combine(allRecords, _hiddenRecords) { list, hidden ->
        list.count { !RecordInsights.isVisible(it, hidden) }
    }.stateIn(viewModelScope, AppSharing, 0)

    /** Рекорд из тренировок удаляется из списка; сами тренировки не меняются. */
    fun hideRecord(record: RecordSummary) {
        val changed = _hiddenRecords.value + (record.key to record.best)
        preferences.hiddenRecords = changed
        _hiddenRecords.value = changed
    }

    fun unhideRecords() {
        preferences.hiddenRecords = emptyMap()
        _hiddenRecords.value = emptyMap()
    }

    // --- Обучение на демо-дневнике ---
    val tutorialSeen: Boolean get() = preferences.tutorialSeen
    val tutorialActive: Boolean get() = preferences.tutorialActive
    val tutorialStep: Int get() = preferences.tutorialStep

    /** Начать обучение; true — сначала нужно открыть демо-дневник. */
    fun beginTutorial(isDemo: Boolean): Boolean {
        preferences.tutorialStep = 0
        preferences.tutorialReturnToOwn = !isDemo
        preferences.tutorialActive = true
        return !isDemo
    }

    fun saveTutorialStep(step: Int) {
        preferences.tutorialStep = step
    }

    /** Обучение пройдено или пропущено; true — нужно вернуться к своему дневнику. */
    fun finishTutorial(): Boolean {
        val back = preferences.tutorialReturnToOwn
        preferences.tutorialSeen = true
        preferences.tutorialActive = false
        preferences.tutorialReturnToOwn = false
        return back
    }

    fun skipTutorial() {
        preferences.tutorialSeen = true
    }

    /** Цели по результатам; ключ совпадает с ключом рекорда. */
    val goals: StateFlow<List<ExerciseGoal>> = repository.getAllGoals()
        .stateIn(viewModelScope, AppSharing, emptyList())

    /** Разряд определяется сам по лучшим результатам в тройном прыжке на соревнованиях и по рекорду из профиля. */
    val autoRank: StateFlow<AutoRank?> = combine(athleteProfile, allCompetitions, rawTripleJumpResults) { profile, comps, results ->
        val today = startOfDay(System.currentTimeMillis())
        val samples = buildList<Pair<Double, Long>> {
            comps.flatMap { it.datedAttempts(today) }.forEach { add(it.value to it.date) }
            results.filter {
                it.isCompetition && !it.isAntiRecord && it.resultUnit == ResultUnit.M && !it.isSingleLeg &&
                    it.eventName.contains("тройной", ignoreCase = true)
            }.forEach { add(it.result to it.date) }
            // с датой рекорда возрастная группа считается на день старта, а не на сегодня
            profile?.customPbMeters?.takeIf { it > 0 }?.let { add(it to (profile?.customPbDate ?: System.currentTimeMillis())) }
        }
        SportRanks.best(samples, profile?.gender, profile?.birthDate)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, AppSharing, null)

    /** История размера разбега: ручные замеры и все переносы отметки из тренировок и стартов. */
    val runUpHistory: StateFlow<List<RunUpHistoryEntry>> =
        combine(repository.getRunUpMeasurements(), allExerciseResults, allCompetitions) { measurements, exercises, comps ->
            val moves = exercises.mapNotNull { r ->
                r.runUpJson?.let { RunUp.moveOf(r.date, RunUp.decode(it), "Тренировка") }
            } + comps.filter { it.status != CompetitionStatus.SKIPPED && it.status != CompetitionStatus.CANCELLED }.mapNotNull { c ->
                RunUp.moveOf(c.date, RunUp.decode(c.qualificationRunUpJson) + RunUp.decode(c.runUpJson), c.name)
            }
            RunUpLength.build(measurements, moves)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, AppSharing, emptyList())

    fun saveRunUpLength(lengthCm: Double?, lengthFeet: Double?) {
        if (lengthCm == null && lengthFeet == null) return
        viewModelScope.launch {
            repository.insertRunUpMeasurement(
                RunUpMeasurement(date = System.currentTimeMillis(), lengthCm = lengthCm, lengthFeet = lengthFeet)
            )
        }
    }

    /** Избранные упражнения каталога — именно они показываются на главном экране. */
    val favoriteExercises: StateFlow<List<Exercise>> = allExercises
        .map { list -> list.filter { it.isFavorite }.distinctBy { it.variantKey() }.sortedBy { it.title().lowercase() } }
        .stateIn(viewModelScope, AppSharing, emptyList())

    /** Результаты стартов в тройном прыжке (новые сверху) для главного экрана. */
    val tripleJumpStartResults: StateFlow<List<StartResultUi>> =
        combine(allCompetitions, rawTripleJumpResults, athleteProfile) { comps, results, profile ->
            val today = startOfDay(System.currentTimeMillis())
            val rows = comps
                .filter { it.status != CompetitionStatus.SKIPPED && it.status != CompetitionStatus.CANCELLED }
                .filter { TripleJump.isClassicCompetitionEvent(it.eventType) }
                .mapNotNull { c ->
                    val attempts = c.datedAttempts(today).map { it.value to it.date }
                    val linked = results.filter { it.competitionId == c.id && it.isCompetition && !it.isAntiRecord &&
                        it.resultUnit == ResultUnit.M && TripleJump.isClassicCompetitionEvent(it.eventName) &&
                        it.result > 0 && startOfDay(it.date) <= today }.map { it.result to it.date }
                    val best = (attempts + linked).maxByOrNull { it.first } ?: return@mapNotNull null
                    StartResultUi(c, best.first, c.placement, c.attemptsJson, false, best.second)
                }
                .sortedByDescending { it.resultDate }
            // старт ниже рекорда из профиля (показанного до дневника) — не личный рекорд
            val overall = (rows.map { it.best } + listOfNotNull(profile?.customPbMeters?.takeIf { it > 0 })).maxOrNull()
            rows.map { it.copy(isPersonalBest = overall != null && it.best >= overall) }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, AppSharing, emptyList())

    val wellbeing = repository.wellbeing().stateIn(viewModelScope, AppSharing, emptyList())

    private suspend fun persistRatings(ratings: List<DailyWellbeing>) {
        val today = startOfDay(System.currentTimeMillis())
        ratings.forEach { entry ->
            require(entry.day <= today && listOfNotNull(entry.physical, entry.mental).all { it in 1..5 })
            if (entry.physical == null && entry.mental == null && entry.note.isNullOrBlank()) {
                repository.removeWellbeing(entry.day)
            } else repository.saveWellbeing(entry)
        }
    }

    val bodyMeasurements: StateFlow<List<BodyMeasurement>> = repository.getBodyMeasurements()
        .stateIn(viewModelScope, AppSharing, emptyList())

    /** Все показатели, которые можно вывести на график в аналитике. */
    val analyticsSeries: StateFlow<List<AnalyticsSeries>> =
        combine(allExerciseResults, rawTripleJumpResults, allCompetitions, bodyMeasurements, runUpHistory) { exercises, manual, comps, body, runUp ->
            val today = startOfDay(System.currentTimeMillis())
            // все попытки прошедших стартов, включая квалификацию
            val starts = comps.flatMap { c ->
                c.datedAttempts(today).groupBy { it.date }.map { (date, attempts) ->
                    SeriesSample(date, attempts.map { it.value })
                }
            }
            ChartData.buildSeries(exercises, manual, starts, body, runUp)
        }.combine(allTrainingsWithExercises) { existing, trainings ->
            existing + trainingChartSeries(trainings, System.currentTimeMillis())
        }.combine(wellbeing) { existing, entries ->
            existing + wellbeingSeries(entries)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, AppSharing, emptyList())

    /**
     * Данные виджета на рабочий стол: ближайший старт и рекорды. Пауза отсекает пустые значения при запуске,
     * пока база ещё не прочитана, — иначе виджет на мгновение показал бы «стартов нет».
     */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val widgetSnapshot: Flow<WidgetSnapshot> =
        combine(records, allCompetitionsRows) { r, c -> WidgetSnapshot.of(r, c, System.currentTimeMillis()) }
            .debounce(1_500)
            .distinctUntilChanged()

    private val _visualization = MutableStateFlow(preferences.visualization)
    val visualization: StateFlow<VisualizationConfig> = _visualization.asStateFlow()

    fun saveVisualization(config: VisualizationConfig) {
        // один показатель на графике — один раз: повторный ключ в списке роняет экран
        val clean = config.copy(charts = config.charts.map { c -> c.copy(series = c.series.distinctBy { it.id }) })
        preferences.visualization = clean
        _visualization.value = clean
    }

    /** Изменение от текущих настроек, а не от их копии на экране: быстрые нажатия не теряются и не дублируются. */
    fun updateVisualization(change: (VisualizationConfig) -> VisualizationConfig) {
        saveVisualization(change(_visualization.value))
    }
    /** Новый замер; в профиль попадает самый поздний. */
    fun addBodyMeasurement(kind: BodyKind, value: Double, date: Long) {
        if (EntryRules.resultError(value, kind.resultUnit) != null) return
        viewModelScope.launch {
            repository.inTransaction {
                repository.insertBodyMeasurement(
                    BodyMeasurement(
                        date = date,
                        weightKg = value.takeIf { kind == BodyKind.WEIGHT },
                        heightCm = value.takeIf { kind == BodyKind.HEIGHT }
                    )
                )
                syncProfileBody()
            }
        }
    }

    fun deleteBodyMeasurement(measurement: BodyMeasurement) {
        viewModelScope.launch {
            repository.inTransaction {
                repository.deleteBodyMeasurement(measurement)
                syncProfileBody()
            }
        }
    }

    /** Вес и рост в профиле — последние замеры; без замеров остаются прежние значения. */
    private suspend fun syncProfileBody() {
        val all = repository.getBodyMeasurements().first()
        val current = repository.getProfile().first() ?: AthleteProfile()
        repository.insertProfile(
            current.copy(
                id = 1,
                weight = all.filter { it.weightKg != null }.maxByOrNull { it.date }?.weightKg ?: current.weight,
                height = all.filter { it.heightCm != null }.maxByOrNull { it.date }?.heightCm ?: current.height
            )
        )
    }

    init {
        loadData()
    }

    // --- Остатки демо-данных в дневнике пользователя (старые версии заливали их при первом запуске) ---
    private val demoSeed = SeedDatabase(repository)
    private val _demoLeftovers = MutableStateFlow<DemoLeftovers?>(null)
    val demoLeftovers: StateFlow<DemoLeftovers?> = _demoLeftovers.asStateFlow()

    fun scanDemoLeftovers() {
        viewModelScope.launch { _demoLeftovers.value = demoSeed.scanLeftovers().takeIf { !it.isEmpty } }
    }

    fun removeDemoLeftovers(onDone: (DemoLeftovers) -> Unit = {}) {
        viewModelScope.launch {
            val removed = demoSeed.removeLeftovers()
            _demoLeftovers.value = null
            onDone(removed)
        }
    }

    /** Тема сохраняется и остаётся выбранной после перезапуска. */
    fun toggleTheme() {
        val dark = !_isDarkTheme.value
        preferences.isDarkTheme = dark
        _isDarkTheme.value = dark
    }

    /** Своя расцветка сохраняется; null возвращает стандартные цвета. */
    fun setCustomPalette(palette: CustomPalette?) {
        preferences.customPalette = palette
        _customPalette.value = palette
    }

    fun updateAthleteProfile(
        firstName: String,
        lastName: String,
        nickname: String,
        avatarUriString: String?,
        greetingPreference: String,
        birthDate: Long?,
        height: Double?,
        weight: Double?,
        customPbMeters: Double?,
        gender: String?,
        leadingLeg: String?,
        customPbDate: Long? = null
    ) {
        viewModelScope.launch {
            val current = repository.getProfile().first() ?: AthleteProfile()
            repository.insertProfile(
                current.copy(
                    id = 1,
                    gender = gender,
                    firstName = firstName,
                    lastName = lastName,
                    nickname = nickname,
                    avatarUriString = avatarUriString ?: current.avatarUriString,
                    greetingPreference = greetingPreference,
                    birthDate = birthDate,
                    height = height,
                    weight = weight,
                    customPbMeters = customPbMeters,
                    customPbDate = customPbDate.takeIf { customPbMeters != null },
                    leadingLeg = leadingLeg
                )
            )
            // изменение в профиле тоже попадает в историю замеров
            val now = System.currentTimeMillis()
            if (weight != null && weight != current.weight) repository.insertBodyMeasurement(BodyMeasurement(date = now, weightKg = weight))
            if (height != null && height != current.height) repository.insertBodyMeasurement(BodyMeasurement(date = now, heightCm = height))
        }
    }

    fun updateAthleteProfileAvatar(uriString: String) {
        viewModelScope.launch {
            val current = repository.getProfile().first() ?: AthleteProfile()
            repository.insertProfile(current.copy(avatarUriString = uriString))
        }
    }

    private fun loadData() {
        // Статистика сезона обновляется автоматически при любом изменении тренировок, стартов и рекордов
        viewModelScope.launch {
            combine(allTrainingsWithExercises, allCompetitions, records) { trainings, competitions, recs ->
                val cal = Calendar.getInstance()
                val year = cal[Calendar.YEAR]
                fun yearOf(millis: Long): Int = Calendar.getInstance().apply { timeInMillis = millis }[Calendar.YEAR]

                val trainingCount = trainings.count { it.training.completed == true && yearOf(it.training.date) == year }
                val competitionCount = competitions.count {
                    it.status != CompetitionStatus.SKIPPED && it.status != CompetitionStatus.CANCELLED && yearOf(it.date) == year
                }
                // только тройной (не пятерной, длина и другие упражнения в метрах): лучший за год на стартах,
                // а если стартов в этом году не было — на тренировках
                val (compJump, trainJump) = RecordInsights.mainJumpSplit(recs)
                fun bestOfYear(r: RecordSummary?) = r?.points?.filter { yearOf(it.date) == year }?.maxOfOrNull { it.value }
                val bestJump = bestOfYear(compJump) ?: bestOfYear(trainJump) ?: 0.0

                SeasonStats(
                    year = year,
                    totalCompetitions = competitionCount,
                    totalTrainings = trainingCount,
                    personalRecords = recs.count { !it.isAnti },
                    seasonalRecords = 0,
                    bestTripleJump = bestJump,
                    averageTripleJump = 0.0
                )
            }.flowOn(Dispatchers.Default).collect { stats ->
                _uiState.update { it.copy(seasonStats = stats) }
            }
        }
    }

    // --- Training periods ---
    /**
     * Сохраняет период. Возвращает в [onResult] false, если уже есть другой период с той же датой начала:
     * вложенность, общий конец или начало в день окончания другого периода допустимы.
     */
    fun saveTrainingPeriod(
        id: Long?, name: String, start: Long, end: Long, colorHex: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val from = startOfDay(minOf(start, end))
            val to = startOfDay(maxOf(start, end))
            val all = repository.getAllTrainingPeriods().first()
            if (PeriodRules.findStartConflict(all, from, id) != null) {
                onResult(false)
                return@launch
            }
            val period = TrainingPeriod(id = id ?: 0, name = name.trim(), startDate = from, endDate = to, colorHex = colorHex)
            if (id == null) repository.insertTrainingPeriod(period) else repository.updateTrainingPeriod(period)
            onResult(true)
        }
    }

    fun deleteTrainingPeriod(period: TrainingPeriod) {
        viewModelScope.launch { repository.deleteTrainingPeriod(period) }
    }

    // --- Manual record edits ---
    /**
     * Полная правка рекорда. Запись, внесённая вручную, меняется сама; рекорд из тренировок вычисляется,
     * поэтому для него хранится правка, которая действует, пока рекорд не обновится новым результатом.
     */
    fun updateRecord(record: RecordSummary, input: NewRecordInput) {
        if (EntryRules.resultError(input.result, input.unit) != null) return
        viewModelScope.launch {
            val hasInventory = !input.inventoryName.isNullOrBlank()
            val weather = if (input.isIndoor) null else input.weather?.takeIf { it.isNotBlank() }
            val notes = input.notes?.takeIf { it.isNotBlank() }
            val legSide = if (input.isSingleLeg) input.legSide else null
            val inventoryName = if (hasInventory) input.inventoryName else null
            val inventoryUnit = if (hasInventory) input.inventoryUnit else null
            val inventoryValue = input.storedInventoryValue()
            val id = record.deletableResultId
            if (id != null) {
                val row = repository.getAllResults().first().find { it.id == id } ?: return@launch
                repository.updateTripleJumpResult(
                    row.copy(
                        eventName = input.eventName.trim(),
                        result = input.result,
                        resultUnit = input.unit,
                        date = input.date,
                        isIndoor = input.isIndoor,
                        recordLevel = input.recordLevel,
                        exerciseCategory = input.category,
                        isCompetition = input.isCompetition,
                        weatherConditions = weather,
                        notes = notes,
                        isSingleLeg = input.isSingleLeg,
                        legSide = legSide,
                        inventoryName = inventoryName,
                        inventoryUnit = inventoryUnit,
                        inventoryValue = inventoryValue,
                        inSpikes = input.inSpikes
                    )
                )
            } else {
                repository.upsertRecordOverride(
                    RecordOverride(
                        recordKey = record.key,
                        baseBest = record.autoBest,
                        value = input.result,
                        date = input.date,
                        isIndoor = input.isIndoor,
                        weather = weather,
                        notes = notes,
                        eventName = input.eventName.trim(),
                        category = input.category,
                        unit = input.unit,
                        recordLevel = input.recordLevel,
                        isCompetition = input.isCompetition,
                        isSingleLeg = input.isSingleLeg,
                        legSide = legSide,
                        inSpikes = input.inSpikes,
                        inventoryName = inventoryName,
                        inventoryUnit = inventoryUnit,
                        inventoryValue = inventoryValue
                    )
                )
            }
        }
    }

    fun clearRecordOverride(key: String) {
        viewModelScope.launch { repository.deleteRecordOverride(key) }
    }

    // --- Goals ---
    fun saveGoal(
        recordKey: String, name: String, displayName: String, unit: ResultUnit,
        target: Double, lowerIsBetter: Boolean, deadline: Long?
    ) {
        if (target <= 0.0) return
        viewModelScope.launch {
            val old = repository.getAllGoals().first().firstOrNull { it.recordKey == recordKey }
            repository.upsertGoal(
                ExerciseGoal(
                    recordKey = recordKey, name = name, displayName = displayName, unit = unit,
                    targetValue = target, lowerIsBetter = lowerIsBetter, deadline = deadline,
                    createdAt = old?.createdAt ?: System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteGoal(recordKey: String) {
        viewModelScope.launch { repository.deleteGoal(recordKey) }
    }

    // --- Favorites ---
    /** Избранное — для конкретного варианта упражнения (и его возможных дубликатов в справочнике). */
    fun setExerciseFavorite(exercise: Exercise, favorite: Boolean) {
        viewModelScope.launch {
            val key = exercise.variantKey()
            repository.getAllExercises().first().filter { it.variantKey() == key }
                .forEach { repository.updateExercise(it.copy(isFavorite = favorite)) }
        }
    }

    // --- Complexes ---
    fun saveComplex(id: Long?, name: String, description: String?, exerciseIds: List<Long>) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.inTransaction {
                val complexId = if (id == null) {
                    repository.insertComplex(ExerciseComplex(name = clean, description = description?.takeIf { it.isNotBlank() }))
                } else {
                    val old = repository.getAllComplexes().first().firstOrNull { it.complex.id == id }?.complex ?: return@inTransaction
                    repository.updateComplex(old.copy(name = clean, description = description?.takeIf { it.isNotBlank() }))
                    repository.deleteComplexItems(id)
                    id
                }
                repository.insertComplexItems(
                    exerciseIds.distinct().mapIndexed { i, exId -> ComplexExercise(complexId = complexId, exerciseId = exId, position = i) }
                )
            }
        }
    }

    fun deleteComplex(complex: ExerciseComplex) {
        viewModelScope.launch { repository.deleteComplex(complex) }
    }

    /**
     * Удаляет вариант упражнения из справочника (и его дубликаты); другие варианты с тем же названием остаются.
     * Результаты в тренировках и рекорды сохраняются.
     */
    fun deleteExerciseFromCatalog(exercise: Exercise) {
        viewModelScope.launch {
            val key = exercise.variantKey()
            repository.getAllExercises().first().filter { it.variantKey() == key }.forEach { repository.deleteExercise(it) }
        }
    }

    /** Комментарии ко всем попыткам упражнения сразу (окно «Комментарии к попыткам»). */
    fun saveExerciseAttemptNotes(result: ExerciseResult, notes: Map<String, String>) {
        viewModelScope.launch { repository.updateExerciseResult(result.copy(attemptNotesJson = AttemptNotes.encode(notes))) }
    }

    /** Комментарии ко всем попыткам старта сразу: финал и квалификация. */
    fun saveCompetitionAttemptNotes(competition: Competition, notes: Map<String, String>) {
        viewModelScope.launch { repository.updateCompetition(competition.copy(attemptNotesJson = AttemptNotes.encode(notes))) }
    }

    /** Один комментарий к попытке — например, с экрана попаданий на разбеге; пустой текст удаляет комментарий. */
    fun saveAttemptNote(ref: AttemptRef, text: String) {
        viewModelScope.launch {
            if (ref.competition) {
                allCompetitions.value.firstOrNull { it.id == ref.ownerId }?.let { c ->
                    repository.updateCompetition(c.copy(attemptNotesJson = AttemptNotes.with(c.attemptNotesJson, ref.key, text)))
                }
            } else {
                allExerciseResults.value.firstOrNull { it.id == ref.ownerId }?.let { r ->
                    repository.updateExerciseResult(r.copy(attemptNotesJson = AttemptNotes.with(r.attemptNotesJson, ref.key, text)))
                }
            }
        }
    }

    /** Обновляет только одно выполнение упражнения в тренировке, не пересоздавая остальные записи. */
    fun updateExerciseResultEntry(existing: ExerciseResult, input: ExerciseResultInput) {
        viewModelScope.launch {
            repository.inTransaction {
                val allExercises = repository.getAllExercises().first()
                val byVariant = allExercises.firstOrNull { it.variantKey() == input.variantKey() }
                if (byVariant != null && input.category != null && input.category != byVariant.categoryName) {
                    repository.updateExercise(byVariant.copy(categoryName = input.category))
                }
                val exerciseId = byVariant?.id ?: run {
                    val created = Exercise(
                        name = input.exerciseName,
                        categoryName = input.catalogCategory(),
                        defaultUnit = input.unit,
                        isSingleLeg = input.isSingleLeg,
                        legSide = input.legSide,
                        inventoryName = input.inventoryName,
                        inventoryUnit = input.inventoryUnit,
                        inventoryValue = input.inventoryValue,
                        inSpikes = input.inSpikes,
                        titleLayout = input.titleLayout
                    )
                    repository.insertExercise(created)
                }
                val hasInventory = !input.inventoryName.isNullOrBlank()
                val loaded = hasInventory && RecordsEngine.isLoadedImplement(input.inventoryUnit, input.unit)
                repository.updateExerciseResult(
                    existing.copy(
                        exerciseId = exerciseId,
                        exerciseName = input.exerciseName,
                        result = input.result,
                        resultUnit = input.unit,
                        sets = input.sets,
                        reps = input.reps,
                        setResultsJson = input.setResults.takeIf { it.isNotEmpty() }?.joinToString(","),
                        isSingleLeg = input.isSingleLeg,
                        legSide = input.legSide,
                        inventoryName = input.inventoryName.takeIf { hasInventory },
                        inventoryUnit = input.inventoryUnit.takeIf { hasInventory },
                        inventoryValue = when {
                            !hasInventory -> null
                            loaded -> input.result.takeIf { it > 0 }
                            else -> input.inventoryValue
                        },
                        inSpikes = input.inSpikes,
                        runUpJson = input.runUp?.let { attempts ->
                            if (TripleJump.isExercise(input.exerciseName)) attempts.takeIf { list -> list.any { !it.isEmpty } }?.let(RunUp::encodeAll)
                            else RunUp.encode(attempts)
                        },
                        titleLayout = input.titleLayout,
                        repsPerSetJson = input.repsPerSet?.joinToString(","),
                        isTimed = input.isTimed,
                        notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
                        strengthMode = input.strengthMode.takeIf { input.unit == ResultUnit.KG && !input.isTimed },
                        attemptNotesJson = input.attemptNotes
                    )
                )
            }
        }
    }

    // --- Inventory ---
    fun addInventory(name: String, unit: ResultUnit?) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val exists = repository.getAllInventory().first().any { it.name.equals(clean, ignoreCase = true) && it.unit == unit }
            if (!exists) repository.insertInventory(InventoryItem(name = clean, unit = unit))
        }
    }

    /** Меняет инвентарь и упражнения справочника с ним. Прошлые тренировки и рекорды не меняются. */
    fun updateInventory(item: InventoryItem, name: String, unit: ResultUnit?) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.inTransaction {
                repository.updateInventory(item.copy(name = clean, unit = unit))
                // в упражнении может быть несколько снарядов: меняется только этот
                // (91 см не становятся 91 кг: значение в другой единице вводится заново)
                repository.getAllExercises().first().forEach { ex ->
                    InventorySet.rename(
                        InventoryFields(ex.inventoryName, ex.inventoryUnit, ex.inventoryValue), item.name, item.unit, clean, unit
                    )?.let { f ->
                        repository.updateExercise(ex.copy(inventoryName = f.name, inventoryUnit = f.unit, inventoryValue = f.value))
                    }
                }
            }
        }
    }

    /** Из списка инвентарь исчезает, упражнения и результаты с ним сохраняются. */
    fun deleteInventory(item: InventoryItem) {
        viewModelScope.launch { repository.deleteInventory(item) }
    }

    val inventoryActions = InventoryActions(add = ::addInventory, update = ::updateInventory, delete = ::deleteInventory)

    /** Повторное добавление варианта расширяет список видов без дубликата упражнения. */
    fun saveExerciseToDatabase(cfg: ExerciseConfig) {
        viewModelScope.launch {
            val key = cfg.variantKey()
            repository.inTransaction {
                val existing = repository.getAllExercises().first().find { it.variantKey() == key }
                if (existing == null) {
                    repository.insertExercise(applyConfig(Exercise(name = cfg.name), cfg))
                } else {
                    val kinds = (ExerciseKinds.split(existing.categoryName) + ExerciseKinds.split(cfg.category))
                        .distinct().filterNot { it == ExerciseKinds.OTHER }
                    val custom = TitleGrammar.manualTitle(cfg.titleLayout)
                    val updated = existing.copy(
                        categoryName = if (kinds.isEmpty()) existing.categoryName else kinds.joinToString(ExerciseKinds.separator),
                        titleLayout = if (custom == null) existing.titleLayout else cfg.titleLayout
                    )
                    if (updated != existing) saveCatalogEdit(existing, updated)
                }
            }
        }
    }

    /** Редактирование упражнения в справочнике: название, категория, единица, нога, шиповки, снаряд. */
    fun updateExercise(exercise: Exercise, cfg: ExerciseConfig) {
        viewModelScope.launch {
            repository.inTransaction {
                saveCatalogEdit(exercise, applyConfig(exercise, cfg))
            }
        }
    }

    private suspend fun saveCatalogEdit(previous: Exercise, updated: Exercise) {
        repository.updateExercise(updated)
        val title = TitleGrammar.manualTitle(updated.titleLayout)
        if (title != TitleGrammar.manualTitle(previous.titleLayout)) {
            repository.getResultsForExercise(previous.id).first().forEach { row ->
                repository.updateExerciseResult(row.copy(titleLayout = TitleGrammar.withTitle(row.titleLayout, title)))
            }
        }
    }

    private fun applyConfig(exercise: Exercise, cfg: ExerciseConfig): Exercise {
        val hasInventory = !cfg.inventoryName.isNullOrBlank()
        return exercise.copy(
            name = cfg.name.trim(),
            categoryName = cfg.category,
            defaultUnit = cfg.unit,
            isSingleLeg = cfg.isSingleLeg,
            legSide = if (cfg.isSingleLeg) cfg.legSide else null,
            inventoryName = if (hasInventory) cfg.inventoryName else null,
            inventoryUnit = if (hasInventory) cfg.inventoryUnit else null,
            // вес нагружаемого снаряда (штанги) не хранится — он равен результату
            inventoryValue = if (hasInventory && !cfg.isLoadedImplement) cfg.inventoryValue else null,
            inSpikes = cfg.inSpikes,
            titleLayout = cfg.titleLayout
        )
    }

    // --- CRUD: Competitions ---
    fun addCompetition(
        name: String,
        country: String? = "Россия",
        city: String? = "Москва",
        streetAndNumber: String? = null,
        location: String? = null,
        address: String? = null,
        eventTime: String? = null,
        hasQualification: Boolean = false,
        qualificationStandard: String? = null,
        didNotQualifyForFinal: Boolean = false,
        placement: String? = null,
        attemptsJson: String? = null,
        date: Long = System.currentTimeMillis(),
        eventType: String = "Тройной прыжок",
        runUpJson: String? = null,
        qualification: QualificationInput = QualificationInput(),
        periodStartDate: Long? = null,
        periodEndDate: Long? = null,
        qualificationDate: Long? = null,
        qualificationTime: String? = null,
        finalDate: Long? = null,
        finalTime: String? = null,
        levelOverride: String? = null,
        ratings: List<DailyWellbeing> = emptyList()
    ) {
        viewModelScope.launch {
            val fullAddr = address ?: listOfNotNull(country, city, streetAndNumber).joinToString(", ")
            repository.inTransaction {
                persistRatings(ratings)
                repository.insertCompetition(
                    Competition(
                        name = name,
                        country = country,
                        city = city,
                        streetAndNumber = streetAndNumber,
                        location = fullAddr,
                        address = fullAddr,
                        eventTime = eventTime,
                        hasQualification = hasQualification,
                        qualificationStandard = qualificationStandard,
                        didNotQualifyForFinal = didNotQualifyForFinal,
                        placement = placement,
                        attemptsJson = attemptsJson,
                        date = date,
                        eventType = eventType,
                        status = CompetitionStatus.UPCOMING,
                        runUpJson = runUpJson,
                        qualificationAttemptsJson = qualification.attemptsJson,
                        qualificationRunUpJson = qualification.runUpJson,
                        qualifiedForFinal = qualification.qualified,
                        periodStartDate = periodStartDate,
                        periodEndDate = periodEndDate,
                        qualificationDate = qualificationDate,
                        qualificationTime = qualificationTime,
                        finalDate = finalDate,
                        finalTime = finalTime,
                        levelOverride = levelOverride
                    )
                )
            }
        }
    }

    fun updateCompetition(competition: Competition, ratings: List<DailyWellbeing> = emptyList()) {
        viewModelScope.launch {
            repository.inTransaction {
                repository.updateCompetition(competition)
                persistRatings(ratings)
            }
        }
    }

    fun deleteCompetition(competition: Competition) {
        viewModelScope.launch {
            repository.deleteCompetition(competition)
        }
    }

    // --- CRUD: Training Sessions ---
    fun markTraining(id: Long, completed: Boolean?, skipped: Boolean) {
        val pressedAt = System.currentTimeMillis()
        viewModelScope.launch {
            repository.inTransaction {
                val session = repository.sessionById(id) ?: return@inTransaction
                if (completed == true && !skipped) {
                    val minutes = session.minutesAtFinish(pressedAt) ?: return@inTransaction
                    repository.updateTrainingSession(session.copy(durationMinutes = minutes, completed = true))
                } else {
                    repository.markTraining(id, completed, skipped)
                }
            }
        }
    }

    fun addTrainingSession(
        date: Long,
        trainingType: TrainingType,
        intensity: Int,
        /** Длительность от начала до окончания; null — время окончания не указано. */
        durationMinutes: Int?,
        notes: String,
        exerciseInputs: List<ExerciseResultInput>,
        hopPhase: Double? = null,
        stepPhase: Double? = null,
        jumpPhase: Double? = null,
        runUpSpeed: Double? = null,
        completed: Boolean? = false,
        customName: String? = null,
        ratings: List<DailyWellbeing> = emptyList()
    ) {
        viewModelScope.launch {
            // Тренировка и её упражнения сохраняются целиком или не сохраняются вовсе
            repository.inTransaction {
                persistRatings(ratings)
                val sessionId = repository.insertTrainingSession(
                    TrainingSession(
                        date = date,
                        trainingType = trainingType,
                        intensity = intensity,
                        durationMinutes = durationMinutes,
                        notes = notes.trim(),
                        customName = customName?.trim()?.ifBlank { null },
                        completed = completed,
                        isSkipped = false
                    )
                )

                resultWriter.save(sessionId, date, exerciseInputs)

                if (hopPhase != null || stepPhase != null || jumpPhase != null) {
                    val totalResult = (hopPhase ?: 0.0) + (stepPhase ?: 0.0) + (jumpPhase ?: 0.0)
                    repository.insertTrainingJumpResult(
                        TrainingJumpResult(
                            trainingSessionId = sessionId,
                            result = totalResult,
                            runUpSpeed = runUpSpeed,
                            hopPhase = hopPhase,
                            stepPhase = stepPhase,
                            jumpPhase = jumpPhase,
                            attemptNumber = 1
                        )
                    )
                }
            }
        }
    }

    /**
     * Обновляет состав и порядок упражнений вместе с тренировкой в одной транзакции:
     * раньше при сбое между шагами упражнения тренировки могли пропасть.
     */
    fun updateTrainingSessionWithExercises(
        sessionId: Long,
        date: Long,
        exerciseInputs: List<ExerciseResultInput>,
        /** Заметка к тренировке; null — не менять. */
        notes: String? = null,
        /** Длительность от начала до окончания; null — время окончания не указано. */
        durationMinutes: Int? = null,
        completed: Boolean?,
        customName: String? = null,
        ratings: List<DailyWellbeing> = emptyList()
    ) {
        viewModelScope.launch {
            repository.inTransaction {
                // [date] — дата и время начала из окна тренировки
                val current = repository.sessionById(sessionId) ?: return@inTransaction
                persistRatings(ratings)
                current.let { s ->
                    val newNotes = notes?.trim() ?: s.notes
                    val name = if (customName == null) s.customName else customName.trim().ifBlank { null }
                    if (name != s.customName || date != s.date || newNotes != s.notes || durationMinutes != s.durationMinutes || completed != s.completed) {
                        repository.updateTrainingSession(s.copy(customName = name, date = date, notes = newNotes, durationMinutes = durationMinutes, completed = completed))
                    }
                }
                val oldResults = repository.getResultsForTraining(sessionId).first()
                resultWriter.save(sessionId, date, exerciseInputs, oldResults)
            }
        }
    }

    /**
     * Перенос всех записей дня (тренировок и пропусков) на другой день — например, перетаскиванием в календаре.
     * Время дня и результаты сохраняются, рекорды пересчитываются по новым датам.
     */
    fun changeSessionDay(id: Long, day: Long, reason: String? = null) {
        viewModelScope.launch {
            repository.inTransaction {
                val row = repository.getAllTrainingsWithExercises().first().firstOrNull { it.training.id == id }
                    ?: return@inTransaction
                if (row.blocksMove(day, System.currentTimeMillis())) return@inTransaction
                val date = keepTimeOfDay(row.training.date, day)
                repository.updateTrainingSession(row.training.copy(date = date,
                    completed = if (date > System.currentTimeMillis()) false else row.training.completed,
                    isSkipped = row.training.isSkipped && (row.exerciseResults.isEmpty() || date <= System.currentTimeMillis()),
                    skipReason = reason ?: row.training.skipReason))
                row.exerciseResults.forEach { repository.updateExerciseResult(it.copy(date = date)) }
            }
        }
    }

    fun moveSessionExercise(sessionId: Long, resultId: Long, delta: Int) {
        viewModelScope.launch {
            repository.inTransaction {
                val ordered = repository.getResultsForTraining(sessionId).first().inSessionOrder().toMutableList()
                val index = ordered.indexOfFirst { it.id == resultId }
                if (index >= 0 && index + delta in ordered.indices) {
                    ordered.add(index + delta, ordered.removeAt(index))
                    ordered.forEachIndexed { position, result ->
                        if (result.sessionPosition != position) repository.updateExerciseResult(result.copy(sessionPosition = position))
                    }
                }
            }
        }
    }

    fun moveTrainingDay(fromDay: Long, toDay: Long) {
        val from = startOfDay(fromDay)
        val to = startOfDay(toDay)
        if (from == to) return
        viewModelScope.launch {
            repository.inTransaction {
                val moving = repository.getAllTrainingsWithExercises().first()
                    .filter { startOfDay(it.training.date) == from }
                if (moving.any { it.blocksMove(to, System.currentTimeMillis()) }) return@inTransaction
                moving.forEach { t ->
                        val moved = keepTimeOfDay(t.training.date, to)
                        repository.updateTrainingSession(t.training.copy(date = moved,
                            completed = if (moved > System.currentTimeMillis()) false else t.training.completed,
                            isSkipped = t.training.isSkipped && (t.exerciseResults.isEmpty() || moved <= System.currentTimeMillis())))
                        t.exerciseResults.forEach { r -> repository.updateExerciseResult(r.copy(date = keepTimeOfDay(r.date, to))) }
                    }
            }
        }
    }

    /** Новая дата [day] с тем же временем суток, что у [original]. */
    private fun keepTimeOfDay(original: Long, day: Long): Long = startOfDay(day) + (original - startOfDay(original))

    fun addSkippedDaySession(
        date: Long,
        skipReason: String
    ) {
        viewModelScope.launch {
            repository.insertTrainingSession(
                TrainingSession(
                    date = date,
                    trainingType = TrainingType.RECOVERY,
                    intensity = 1,
                    durationMinutes = 0,
                    notes = "Пропуск: $skipReason",
                    isSkipped = true,
                    skipReason = skipReason
                )
            )
        }
    }

    /** За время показа кнопки отмены запись могли изменить в редакторе. */
    fun deleteIfUnchanged(snapshot: TrainingWithExercises, exercise: ExerciseResult? = null) {
        val expected = savedTraining(snapshot.training.id) ?: return
        if (expected.exerciseResults != snapshot.exerciseResults ||
            expected.forDiary(System.currentTimeMillis()).training != snapshot.training) return
        viewModelScope.launch {
            repository.inTransaction {
                val current = repository.getTrainingWithExercises(expected.training.id).first()
                    ?: return@inTransaction
                if (current.training != expected.training ||
                    current.exerciseResults.inSessionOrder() != expected.exerciseResults.inSessionOrder()) return@inTransaction
                if (exercise == null || current.exerciseResults.size == 1) {
                    repository.deleteTrainingSession(current.training)
                } else if (exercise in current.exerciseResults) {
                    repository.deleteExerciseResult(exercise)
                }
            }
        }
    }

    // --- CRUD: Triple Jump Results & Records ---
    fun addRecordResult(
        input: NewRecordInput,
        isAntiRecord: Boolean = false,
        date: Long = input.date
    ) {
        if (EntryRules.resultError(input.result, input.unit) != null) return
        viewModelScope.launch {
            val hasInventory = !input.inventoryName.isNullOrBlank()
            repository.insertTripleJumpResult(
                TripleJumpResult(
                    eventName = input.eventName.trim(),
                    result = input.result,
                    resultUnit = input.unit,
                    isIndoor = input.isIndoor,
                    isAntiRecord = isAntiRecord,
                    recordLevel = input.recordLevel,
                    exerciseCategory = input.category,
                    isCompetition = input.isCompetition,
                    weatherConditions = if (input.isIndoor) null else input.weather?.takeIf { it.isNotBlank() },
                    notes = input.notes?.takeIf { it.isNotBlank() },
                    date = date,
                    isSingleLeg = input.isSingleLeg,
                    legSide = if (input.isSingleLeg) input.legSide else null,
                    inventoryName = if (hasInventory) input.inventoryName else null,
                    inventoryUnit = if (hasInventory) input.inventoryUnit else null,
                    inventoryValue = input.storedInventoryValue(),
                    inSpikes = input.inSpikes
                )
            )
        }
    }

    /** Вес штанги равен самому результату — рекорд и вес снаряда не могут расходиться. */
    private fun NewRecordInput.storedInventoryValue(): Double? = when {
        inventoryName.isNullOrBlank() -> null
        RecordsEngine.isLoadedImplement(inventoryUnit, unit) -> result
        else -> inventoryValue
    }

    /** Удаляет ручную запись рекорда по id (раньше искалась только среди 100 последних и старые не удалялись). */
    fun deleteTripleJumpResult(resultId: Long) {
        viewModelScope.launch {
            val target = rawTripleJumpResults.value.find { it.id == resultId }
                ?: repository.getAllResults().first().find { it.id == resultId }
            if (target != null) repository.deleteTripleJumpResult(target)
        }
    }
}

data class DiaryUiState(
    val seasonStats: SeasonStats? = null
)
