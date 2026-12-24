package com.example.diarytripeljump.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "athlete_profile")
data class AthleteProfile(
    @PrimaryKey val id: Int = 1,
    val firstName: String? = null,
    val lastName: String? = null,
    val nickname: String? = null,
    val avatarUriString: String? = null,
    val greetingPreference: String? = "NAME",
    val specialization: String? = "Тройной прыжок",
    val birthDate: Long? = null,
    val height: Double? = null,
    val weight: Double? = null,
    /** Рекорд в тройном на официальных соревнованиях, в том числе показанный до начала ведения дневника. */
    val customPbMeters: Double? = null,
    val notes: String? = null,
    /** "MALE" / "FEMALE" / null — нужен для возрастной группы взрослых (мужчины / женщины). */
    val gender: String? = null,
    /** Не используется: разряд определяется автоматически (см. [SportRanks.best]). Колонки остались в схеме версии 18. */
    val sportRank: String? = null,
    val sportRankDate: Long? = null,
    /** Ведущая нога: "LEFT" / "RIGHT" / null. */
    val leadingLeg: String? = null,
    /** Дата рекорда из профиля; null — дата неизвестна, рекорд считается показанным до начала дневника. */
    val customPbDate: Long? = null
)

@Entity(tableName = "competitions")
data class Competition(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val country: String? = "Россия",
    val city: String? = "Москва",
    val streetAndNumber: String? = null,
    val location: String? = null,
    val address: String? = null,
    val date: Long = System.currentTimeMillis(),
    val eventTime: String? = null,
    val hasQualification: Boolean = false,
    val qualificationStandard: String? = null,
    val didNotQualifyForFinal: Boolean = false,
    val placement: String? = null,
    val attemptsJson: String? = null,
    val eventType: String = "Тройной прыжок",
    val status: CompetitionStatus = CompetitionStatus.UPCOMING,
    val skipReason: String? = null,
    val notes: String? = null,
    /** Точность разбега по попыткам, формат [RunUp.encodeAll]: номер попытки сохраняется. */
    val runUpJson: String? = null,
    /** Попытки квалификации в том же формате, что [attemptsJson]. */
    val qualificationAttemptsJson: String? = null,
    val qualificationRunUpJson: String? = null,
    /** false — квалификация не пройдена, в финале спортсмен не выступал. */
    val qualifiedForFinal: Boolean = true,
    /** Комментарии к попыткам финала и квалификации, формат [AttemptNotes]. */
    val attemptNotesJson: String? = null,
    /** Общий период проведения; null у старых записей — однодневный старт [date]. */
    val periodStartDate: Long? = null,
    val periodEndDate: Long? = null,
    /** Личное расписание по этапам; date/eventTime остаются датой и временем основного выступления. */
    val qualificationDate: Long? = null,
    val qualificationTime: String? = null,
    val finalDate: Long? = null,
    val finalTime: String? = null,
    /** null — определять уровень по текущему названию. */
    val levelOverride: String? = null
)

enum class CompetitionStatus { ONGOING, UPCOMING, COMPLETED, SKIPPED, CANCELLED }

@Entity(
    tableName = "triple_jump_results",
    foreignKeys = [ForeignKey(
        entity = Competition::class,
        parentColumns = ["id"],
        childColumns = ["competitionId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("competitionId")]
)
data class TripleJumpResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val competitionId: Long? = null,
    val eventName: String = "Тройной прыжок",
    val date: Long = System.currentTimeMillis(),
    val result: Double,
    val resultUnit: ResultUnit = ResultUnit.M,
    val isIndoor: Boolean = false,
    val isAntiRecord: Boolean = false,
    val recordLevel: String = "PB",
    val exerciseCategory: String = "Прыжковые",
    val isCompetition: Boolean = true,
    val weatherConditions: String? = null,
    val notes: String? = null,
    // Рекорд установлен на одной ноге; legSide: "LEFT" / "RIGHT" / null
    val isSingleLeg: Boolean = false,
    val legSide: String? = null,
    // Инвентарь, с которым установлен рекорд / антирекорд
    val inventoryName: String? = null,
    val inventoryUnit: ResultUnit? = null,
    val inventoryValue: Double? = null,
    // Результат показан в шиповках — такой рекорд ведётся отдельно
    val inSpikes: Boolean = false
)

@Entity(
    tableName = "jump_attempts",
    foreignKeys = [ForeignKey(
        entity = TripleJumpResult::class,
        parentColumns = ["id"],
        childColumns = ["tripleJumpResultId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("tripleJumpResultId")]
)
data class JumpAttempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripleJumpResultId: Long,
    val attemptNumber: Int,
    val attemptType: AttemptType,
    val distance: Double?,
    val isFoul: Boolean = false,
    val notes: String? = null
)

enum class AttemptType { QUALIFICATION, FINAL, TRAINING }

@Entity(tableName = "training_sessions")
data class TrainingSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val trainingType: TrainingType = TrainingType.HYBRID,
    val intensity: Int? = null,
    val durationMinutes: Int? = null,
    val notes: String? = null,
    val isSkipped: Boolean = false,
    val skipReason: String? = null,
    val completed: Boolean? = null,
    val customName: String? = null
)

enum class TrainingType {
    STRENGTH,
    TECHNICAL,
    JUMP,
    CONDITIONING,
    RECOVERY,
    TECHNICAL_STRENGTH,
    TECHNICAL_RECOVERY,
    STRENGTH_CONDITIONING,
    HYBRID
}

enum class ExerciseStage { WARMUP, MAIN, COOLDOWN }

@Entity(tableName = "exercise_categories")
data class CustomExerciseCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#1E4D3B"
)

@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryName: String? = null,
    val categoryColorHex: String = "#1E4D3B",
    val defaultUnit: ResultUnit = ResultUnit.KG,
    // Параметры упражнения (редактируются в справочнике упражнений)
    val isSingleLeg: Boolean = false,
    val legSide: String? = null,
    val inventoryName: String? = null,
    val inventoryUnit: ResultUnit? = null,
    val inventoryValue: Double? = null,
    // Избранное: отображается на главном экране
    val isFavorite: Boolean = false,
    // Обычно выполняется в шиповках: значение по умолчанию при добавлении в тренировку
    val inSpikes: Boolean = false,
    // Где в названии стоят нога, снаряд и шиповки, см. [TitleGrammar.compose]; null — автоматически
    val titleLayout: String? = null
)

@Entity(
    tableName = "exercise_results",
    foreignKeys = [
        ForeignKey(
            entity = TrainingSession::class,
            parentColumns = ["id"],
            childColumns = ["trainingSessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("exerciseId"), Index("trainingSessionId"), Index("date")]
)
data class ExerciseResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val exerciseName: String = "",
    val trainingSessionId: Long?,
    val date: Long,
    val result: Double,
    val resultUnit: ResultUnit,
    val sets: Int? = null,
    val reps: Int? = null,
    val setResultsJson: String? = null,
    val stage: ExerciseStage = ExerciseStage.MAIN,
    val hurdleHeightCm: Double? = null,
    val notes: String? = null,
    // Упражнение выполнялось на одной ноге; legSide: "LEFT" / "RIGHT" / null (не указана)
    val isSingleLeg: Boolean = false,
    val legSide: String? = null,
    // Инвентарь, использованный в упражнении (название, единица измерения CM/KG, значение)
    val inventoryName: String? = null,
    val inventoryUnit: ResultUnit? = null,
    val inventoryValue: Double? = null,
    // Упражнение выполнялось в шиповках — рекорды ведутся отдельно от выполнения в обычной обуви
    val inSpikes: Boolean = false,
    // Упражнение по разбегу: попытки в формате [RunUp.encode]; null — обычное упражнение
    val runUpJson: String? = null,
    // Положение свойств в названии, как у упражнения в справочнике
    val titleLayout: String? = null,
    // Повторения по подходам, если их было разное число: «5,5,3»; null — во всех подходах по [reps]
    val repsPerSetJson: String? = null,
    // Подход измеряется временем: в reps и repsPerSetJson тогда секунды, а результат один на подход
    val isTimed: Boolean = false,
    // Комментарии к отдельным подходам (попыткам), формат [AttemptNotes]
    val attemptNotesJson: String? = null,
    val sessionPosition: Int? = null,
    val strengthMode: StrengthMode? = null
)

fun List<ExerciseResult>.inSessionOrder() = sortedWith(compareBy<ExerciseResult> { it.sessionPosition ?: Int.MAX_VALUE }.thenBy { it.id })

/** Цель по результату. Ключ совпадает с ключом рекорда ([RecordSummary.key]), поэтому прогресс считается автоматически. */
@Entity(tableName = "exercise_goals")
data class ExerciseGoal(
    @PrimaryKey val recordKey: String,
    val name: String,
    val displayName: String,
    val unit: ResultUnit,
    val targetValue: Double,
    val lowerIsBetter: Boolean = false,
    val deadline: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Комплекс — именованный набор упражнений, который можно добавить в тренировку одним нажатием. */
@Entity(tableName = "exercise_complexes")
data class ExerciseComplex(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Упражнение внутри комплекса; [position] задаёт порядок выполнения. */
@Entity(
    tableName = "complex_exercises",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseComplex::class,
            parentColumns = ["id"],
            childColumns = ["complexId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("complexId"), Index("exerciseId")]
)
data class ComplexExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val complexId: Long,
    val exerciseId: Long,
    val position: Int
)

/** Подготовительный период, который отображается цветом на календаре тренировок. */
@Entity(tableName = "training_periods")
data class TrainingPeriod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: Long,
    val endDate: Long,
    val colorHex: String
)

/** Ручная правка рекорда, который вычисляется из тренировок. Действует, пока рекорд не обновился. */
@Entity(tableName = "record_overrides")
data class RecordOverride(
    @PrimaryKey val recordKey: String,
    val baseBest: Double,
    val value: Double,
    val date: Long,
    val isIndoor: Boolean,
    val weather: String?,
    val notes: String?,
    // Остальные показатели рекорда; eventName = null — правка старого формата, они не менялись
    val eventName: String? = null,
    val category: String? = null,
    val unit: ResultUnit? = null,
    val recordLevel: String? = null,
    val isCompetition: Boolean? = null,
    val isSingleLeg: Boolean? = null,
    val legSide: String? = null,
    val inSpikes: Boolean? = null,
    val inventoryName: String? = null,
    val inventoryUnit: ResultUnit? = null,
    val inventoryValue: Double? = null
)

/** Ручной замер размера разбега; дальше размер меняется вместе с переносами отметки (см. [RunUpLength]). */
@Entity(tableName = "run_up_measurements")
data class RunUpMeasurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val lengthCm: Double? = null,
    val lengthFeet: Double? = null
)

/** Замер веса или роста: история показывает, как они менялись. */
@Entity(tableName = "body_measurements")
data class BodyMeasurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val heightCm: Double? = null,
    val weightKg: Double? = null
)

/** Инвентарь пользователя: название и единица, в которой он измеряется (см, кг или без единицы). */
@Entity(tableName = "inventory_items")
data class InventoryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unit: ResultUnit? = null
)

enum class ResultUnit { KG, CM, M, REPS, SECONDS, NONE }

@Entity(
    tableName = "training_jump_results",
    foreignKeys = [ForeignKey(
        entity = TrainingSession::class,
        parentColumns = ["id"],
        childColumns = ["trainingSessionId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("trainingSessionId")]
)
data class TrainingJumpResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trainingSessionId: Long,
    val result: Double? = null,
    val runUpSpeed: Double? = null,
    val hopPhase: Double? = null,
    val stepPhase: Double? = null,
    val jumpPhase: Double? = null,
    val windSpeed: Double? = null,
    val windDirection: String? = null,
    val attemptNumber: Int? = null,
    val notes: String? = null
)

@Entity(
    tableName = "preparation_periods",
    foreignKeys = [ForeignKey(
        entity = Competition::class,
        parentColumns = ["id"],
        childColumns = ["competitionId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("competitionId"), Index("startDate"), Index("endDate")]
)
data class PreparationPeriod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val competitionId: Long,
    val startDate: Long,
    val endDate: Long,
    val name: String? = null,
    val notes: String? = null
)

@Entity(
    tableName = "analytics",
    foreignKeys = [
        ForeignKey(
            entity = Competition::class,
            parentColumns = ["id"],
            childColumns = ["competitionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PreparationPeriod::class,
            parentColumns = ["id"],
            childColumns = ["preparationPeriodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("competitionId"), Index("preparationPeriodId")]
)
data class Analytics(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val competitionId: Long,
    val preparationPeriodId: Long,
    val createdAt: Long,
    val notes: String? = null
)

@Entity(
    tableName = "analytics_indicators",
    foreignKeys = [
        ForeignKey(
            entity = Analytics::class,
            parentColumns = ["id"],
            childColumns = ["analyticsId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("analyticsId"), Index("exerciseId")]
)
data class AnalyticsIndicator(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val analyticsId: Long,
    val exerciseId: Long? = null,
    val indicatorName: String,
    val unit: ResultUnit? = null
)

@Entity(
    tableName = "analytics_results",
    foreignKeys = [ForeignKey(
        entity = Analytics::class,
        parentColumns = ["id"],
        childColumns = ["analyticsId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("analyticsId")]
)
data class AnalyticsResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val analyticsId: Long,
    val indicatorName: String,
    val currentValue: Double? = null,
    val previousValue: Double? = null,
    val changePercent: Double? = null,
    val competitionResult: Double? = null,
    val previousCompetitionResult: Double? = null,
    val relationDescription: String,
    val confidence: Double? = null
)

@Entity(
    tableName = "correction_hints",
    foreignKeys = [ForeignKey(
        entity = Analytics::class,
        parentColumns = ["id"],
        childColumns = ["analyticsId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("analyticsId")]
)
data class CorrectionHint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val analyticsId: Long,
    val indicatorName: String,
    val hintText: String,
    val priority: Int = 0
)

@Entity(
    tableName = "control_indicators",
    foreignKeys = [ForeignKey(
        entity = CorrectionHint::class,
        parentColumns = ["id"],
        childColumns = ["hintId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("hintId")]
)
data class ControlIndicator(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hintId: Long,
    val indicatorName: String,
    val isSelected: Boolean = false,
    val comment: String? = null
)

data class SeasonStats(
    val year: Int,
    val totalCompetitions: Int,
    val totalTrainings: Int,
    val personalRecords: Int,
    val seasonalRecords: Int,
    val bestTripleJump: Double?,
    val averageTripleJump: Double?,
    val favoriteExercisesStats: String? = null
)

@Entity(
    tableName = "exercise_kinds",
    primaryKeys = ["exerciseId", "kind"],
    foreignKeys = [ForeignKey(
        entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ExerciseKindLink(val exerciseId: Long, val kind: String, val position: Int)
