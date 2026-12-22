package com.example.diarytripeljump.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TripleJumpRepository(
    private val database: TripleJumpDatabase,
    private val athleteProfileDao: AthleteProfileDao,
    private val competitionDao: CompetitionDao,
    private val tripleJumpResultDao: TripleJumpResultDao,
    private val jumpAttemptDao: JumpAttemptDao,
    private val trainingSessionDao: TrainingSessionDao,
    private val customExerciseCategoryDao: CustomExerciseCategoryDao,
    private val exerciseDao: ExerciseDao,
    private val exerciseResultDao: ExerciseResultDao,
    private val trainingJumpResultDao: TrainingJumpResultDao,
    private val preparationPeriodDao: PreparationPeriodDao,
    private val analyticsDao: AnalyticsDao,
    private val analyticsIndicatorDao: AnalyticsIndicatorDao,
    private val analyticsResultDao: AnalyticsResultDao,
    private val correctionHintDao: CorrectionHintDao,
    private val controlIndicatorDao: ControlIndicatorDao,
    private val inventoryDao: InventoryDao,
    private val trainingPeriodDao: TrainingPeriodDao,
    private val recordOverrideDao: RecordOverrideDao,
    private val exerciseComplexDao: ExerciseComplexDao,
    private val exerciseGoalDao: ExerciseGoalDao,
    private val runUpMeasurementDao: RunUpMeasurementDao,
    private val bodyMeasurementDao: BodyMeasurementDao
) {
    /** Несколько изменений как одно целое: при сбое посередине база остаётся в прежнем состоянии. */
    suspend fun <R> inTransaction(block: suspend () -> R): R = database.withTransaction(block)

    suspend fun clearAllDatabaseData() {
        database.wellbeingDao().clear()
        competitionDao.deleteAllCompetitions()
        tripleJumpResultDao.deleteAllResults()
        trainingSessionDao.deleteAllTrainings()
        exerciseResultDao.deleteAllExerciseResults()
    }

    // Athlete Profile
    fun getProfile(): Flow<AthleteProfile?> = athleteProfileDao.getProfile()
    suspend fun insertProfile(profile: AthleteProfile) = athleteProfileDao.insert(profile)
    suspend fun updateProfile(profile: AthleteProfile) = athleteProfileDao.update(profile)

    // Competitions
    fun getUpcomingCompetitions(): Flow<List<Competition>> = competitionDao.getUpcomingCompetitions()
    fun getCompletedCompetitions(): Flow<List<Competition>> = competitionDao.getCompletedCompetitions()
    fun getAllCompetitions(): Flow<List<Competition>> = competitionDao.getAllCompetitions()
    suspend fun insertCompetition(competition: Competition): Long = competitionDao.insert(competition)
    suspend fun updateCompetition(competition: Competition) = competitionDao.update(competition)
    suspend fun deleteCompetition(competition: Competition) = competitionDao.delete(competition)

    // Triple Jump Results
    fun getAllResults(): Flow<List<TripleJumpResult>> = tripleJumpResultDao.getAllResults()
    fun getRecentResults(limit: Int = 10): Flow<List<TripleJumpResult>> = tripleJumpResultDao.getRecentResults(limit)
    fun getResultsForCompetition(competitionId: Long): Flow<List<TripleJumpResult>> = tripleJumpResultDao.getResultsForCompetition(competitionId)
    fun getPersonalBest(): Flow<TripleJumpResult?> = tripleJumpResultDao.getPersonalBest()
    fun getResultWithAttempts(resultId: Long): Flow<TripleJumpResultWithAttempts?> = tripleJumpResultDao.getResultWithAttempts(resultId)
    suspend fun insertTripleJumpResult(result: TripleJumpResult): Long = tripleJumpResultDao.insert(result)
    suspend fun updateTripleJumpResult(result: TripleJumpResult) = tripleJumpResultDao.update(result)
    suspend fun deleteTripleJumpResult(result: TripleJumpResult) = tripleJumpResultDao.delete(result)

    // Jump Attempts
    fun getAttemptsForResult(resultId: Long): Flow<List<JumpAttempt>> = jumpAttemptDao.getAttemptsForResult(resultId)
    suspend fun insertJumpAttempt(attempt: JumpAttempt): Long = jumpAttemptDao.insert(attempt)
    suspend fun insertJumpAttempts(attempts: List<JumpAttempt>) = jumpAttemptDao.insertAll(attempts)
    suspend fun deleteJumpAttempt(attempt: JumpAttempt) = jumpAttemptDao.delete(attempt)

    // Training Sessions
    fun getAllTrainingsWithExercises(): Flow<List<TrainingWithExercises>> = trainingSessionDao.getAllTrainingsWithExercises()
    fun getTrainingWithExercises(sessionId: Long): Flow<TrainingWithExercises?> = trainingSessionDao.getTrainingWithExercises(sessionId)
    suspend fun getTrainingCountBySeason(seasonStart: Long, seasonEnd: Long): Int = trainingSessionDao.getTrainingCountBySeason(seasonStart, seasonEnd)
    suspend fun sessionById(id: Long) = trainingSessionDao.sessionById(id)
    suspend fun markTraining(id: Long, completed: Boolean?, skipped: Boolean) = trainingSessionDao.mark(id, completed, skipped)
    suspend fun insertTrainingSession(session: TrainingSession): Long = trainingSessionDao.insert(session)
    suspend fun updateTrainingSession(session: TrainingSession) = trainingSessionDao.update(session)
    suspend fun deleteTrainingSession(session: TrainingSession) = trainingSessionDao.delete(session)

    // Custom Exercise Categories
    fun getAllCustomCategories(): Flow<List<CustomExerciseCategory>> = customExerciseCategoryDao.getAllCategories()
    suspend fun insertCustomCategory(category: CustomExerciseCategory): Long = customExerciseCategoryDao.insert(category)
    suspend fun deleteCustomCategory(category: CustomExerciseCategory) = customExerciseCategoryDao.delete(category)

    // Exercises
    fun getAllExercises(): Flow<List<Exercise>> = exerciseDao.catalog().map { rows ->
        rows.map { row ->
            val labels = row.kinds.sortedBy { it.position }.joinToString(ExerciseKinds.separator) { it.kind }
            row.exercise.copy(categoryName = labels.ifBlank { ExerciseKinds.display(row.exercise) })
        }
    }

    private suspend fun saveKinds(id: Long, kinds: List<String>) {
        exerciseDao.clearKinds(id)
        exerciseDao.insertKinds(kinds.mapIndexed { index, kind -> ExerciseKindLink(id, kind, index) })
    }

    suspend fun insertExercise(exercise: Exercise): Long = inTransaction {
        val kinds = ExerciseKinds.split(exercise.categoryName)
        val id = exerciseDao.insert(exercise.copy(categoryName = kinds.firstOrNull()))
        saveKinds(id, kinds)
        id
    }

    suspend fun updateExercise(exercise: Exercise) = inTransaction {
        val kinds = ExerciseKinds.split(exercise.categoryName)
        exerciseDao.update(exercise.copy(categoryName = kinds.firstOrNull()))
        saveKinds(exercise.id, kinds)
    }

    suspend fun deleteExercise(exercise: Exercise) = exerciseDao.delete(exercise)
    suspend fun deleteExercisesByName(name: String) = exerciseDao.deleteByName(name)
    suspend fun setExerciseFavorite(name: String, favorite: Boolean) = exerciseDao.setFavoriteByName(name, favorite)

    // Goals
    fun getRunUpMeasurements(): Flow<List<RunUpMeasurement>> = runUpMeasurementDao.getAll()
    suspend fun insertRunUpMeasurement(measurement: RunUpMeasurement) = runUpMeasurementDao.insert(measurement)

    fun wellbeing() = database.wellbeingDao().observe()
    suspend fun saveWellbeing(entry: DailyWellbeing) = database.wellbeingDao().save(entry)
    suspend fun removeWellbeing(day: Long) = database.wellbeingDao().remove(day)

    fun getBodyMeasurements(): Flow<List<BodyMeasurement>> = bodyMeasurementDao.getAll()
    suspend fun insertBodyMeasurement(measurement: BodyMeasurement): Long = bodyMeasurementDao.insert(measurement)
    suspend fun deleteBodyMeasurement(measurement: BodyMeasurement) = bodyMeasurementDao.delete(measurement)

    fun getAllGoals(): Flow<List<ExerciseGoal>> = exerciseGoalDao.getAll()
    suspend fun upsertGoal(goal: ExerciseGoal) = exerciseGoalDao.upsert(goal)
    suspend fun deleteGoal(key: String) = exerciseGoalDao.deleteByKey(key)

    // Exercise Results
    fun getFavoriteExerciseResults(): Flow<List<ExerciseResultWithExercise>> = exerciseResultDao.getFavoriteExerciseResults()
    fun getStandaloneResults() = exerciseResultDao.getStandaloneResults()
    fun getAllExerciseResults(): Flow<List<ExerciseResult>> = exerciseResultDao.getAllExerciseResults()
    fun getResultsForExercise(exerciseId: Long): Flow<List<ExerciseResult>> = exerciseResultDao.getResultsForExercise(exerciseId)
    fun getResultsForTraining(sessionId: Long): Flow<List<ExerciseResult>> = exerciseResultDao.getResultsForTraining(sessionId)
    fun getPersonalBestForExercise(exerciseId: Long): Flow<ExerciseResult?> = exerciseResultDao.getPersonalBestForExercise(exerciseId)
    suspend fun insertExerciseResult(result: ExerciseResult): Long = exerciseResultDao.insert(result)
    suspend fun updateExerciseResult(result: ExerciseResult) = exerciseResultDao.update(result)
    suspend fun deleteExerciseResult(result: ExerciseResult) = exerciseResultDao.delete(result)

    // Training Jump Results
    fun getJumpResultsForTraining(sessionId: Long): Flow<List<TrainingJumpResult>> = trainingJumpResultDao.getJumpResultsForTraining(sessionId)
    suspend fun insertTrainingJumpResult(result: TrainingJumpResult): Long = trainingJumpResultDao.insert(result)
    suspend fun updateTrainingJumpResult(result: TrainingJumpResult) = trainingJumpResultDao.update(result)
    suspend fun deleteTrainingJumpResult(result: TrainingJumpResult) = trainingJumpResultDao.delete(result)

    // Preparation Periods
    fun getPeriodsForCompetition(competitionId: Long): Flow<List<PreparationPeriod>> = preparationPeriodDao.getPeriodsForCompetition(competitionId)
    suspend fun insertPreparationPeriod(period: PreparationPeriod): Long = preparationPeriodDao.insert(period)
    suspend fun updatePreparationPeriod(period: PreparationPeriod) = preparationPeriodDao.update(period)
    suspend fun deletePreparationPeriod(period: PreparationPeriod) = preparationPeriodDao.delete(period)

    // Analytics
    fun getAnalyticsForCompetition(competitionId: Long): Flow<List<Analytics>> = analyticsDao.getAnalyticsForCompetition(competitionId)
    fun getAnalyticsWithDetails(analyticsId: Long): Flow<AnalyticsWithDetails?> = analyticsDao.getAnalyticsWithDetails(analyticsId)
    suspend fun insertAnalytics(analytics: Analytics): Long = analyticsDao.insert(analytics)
    suspend fun updateAnalytics(analytics: Analytics) = analyticsDao.update(analytics)
    suspend fun deleteAnalytics(analytics: Analytics) = analyticsDao.delete(analytics)

    // Analytics Indicators
    fun getIndicatorsForAnalytics(analyticsId: Long): Flow<List<AnalyticsIndicator>> = analyticsIndicatorDao.getIndicatorsForAnalytics(analyticsId)
    suspend fun insertAnalyticsIndicator(indicator: AnalyticsIndicator): Long = analyticsIndicatorDao.insert(indicator)
    suspend fun updateAnalyticsIndicator(indicator: AnalyticsIndicator) = analyticsIndicatorDao.update(indicator)
    suspend fun deleteAnalyticsIndicator(indicator: AnalyticsIndicator) = analyticsIndicatorDao.delete(indicator)

    // Analytics Results
    fun getResultsForAnalytics(analyticsId: Long): Flow<List<AnalyticsResult>> = analyticsResultDao.getResultsForAnalytics(analyticsId)
    suspend fun insertAnalyticsResult(result: AnalyticsResult): Long = analyticsResultDao.insert(result)
    suspend fun updateAnalyticsResult(result: AnalyticsResult) = analyticsResultDao.update(result)
    suspend fun deleteAnalyticsResult(result: AnalyticsResult) = analyticsResultDao.delete(result)

    // Correction Hints
    fun getHintsForAnalytics(analyticsId: Long): Flow<List<CorrectionHint>> = correctionHintDao.getHintsForAnalytics(analyticsId)
    fun getHintWithControls(hintId: Long): Flow<CorrectionHintWithControls?> = correctionHintDao.getHintWithControls(hintId)
    suspend fun insertCorrectionHint(hint: CorrectionHint): Long = correctionHintDao.insert(hint)
    suspend fun updateCorrectionHint(hint: CorrectionHint) = correctionHintDao.update(hint)
    suspend fun deleteCorrectionHint(hint: CorrectionHint) = correctionHintDao.delete(hint)

    // Control Indicators
    fun getControlsForHint(hintId: Long): Flow<List<ControlIndicator>> = controlIndicatorDao.getControlsForHint(hintId)
    suspend fun insertControlIndicator(control: ControlIndicator): Long = controlIndicatorDao.insert(control)
    suspend fun updateControlIndicator(control: ControlIndicator) = controlIndicatorDao.update(control)
    suspend fun deleteControlIndicator(control: ControlIndicator) = controlIndicatorDao.delete(control)

    // Inventory
    fun getAllInventory(): Flow<List<InventoryItem>> = inventoryDao.getAll()
    suspend fun insertInventory(item: InventoryItem): Long = inventoryDao.insert(item)
    suspend fun updateInventory(item: InventoryItem) = inventoryDao.update(item)
    suspend fun deleteInventory(item: InventoryItem) = inventoryDao.delete(item)

    // Training periods (calendar)
    fun getAllTrainingPeriods(): Flow<List<TrainingPeriod>> = trainingPeriodDao.getAll()
    suspend fun insertTrainingPeriod(period: TrainingPeriod): Long = trainingPeriodDao.insert(period)
    suspend fun updateTrainingPeriod(period: TrainingPeriod) = trainingPeriodDao.update(period)
    suspend fun deleteTrainingPeriod(period: TrainingPeriod) = trainingPeriodDao.delete(period)

    // Manual record corrections
    fun getAllRecordOverrides(): Flow<List<RecordOverride>> = recordOverrideDao.getAll()
    suspend fun upsertRecordOverride(override: RecordOverride) = recordOverrideDao.upsert(override)
    suspend fun deleteRecordOverride(key: String) = recordOverrideDao.deleteByKey(key)

    // Complexes
    fun getAllComplexes(): Flow<List<ComplexWithItems>> = exerciseComplexDao.getAllWithItems()
    suspend fun insertComplex(complex: ExerciseComplex): Long = exerciseComplexDao.insert(complex)
    suspend fun updateComplex(complex: ExerciseComplex) = exerciseComplexDao.update(complex)
    suspend fun deleteComplex(complex: ExerciseComplex) = exerciseComplexDao.delete(complex)
    suspend fun insertComplexItems(items: List<ComplexExercise>) = exerciseComplexDao.insertItems(items)
    suspend fun deleteComplexItems(complexId: Long) = exerciseComplexDao.deleteItems(complexId)
}
