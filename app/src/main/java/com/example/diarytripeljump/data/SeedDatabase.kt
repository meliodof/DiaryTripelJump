package com.example.diarytripeljump.data

import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Random

/**
 * Версия набора демо-данных. Если демо-база заполнена прежней версией, она создаётся заново.
 * 6 — два сопоставимых отрезка с разными изменениями упражнений, разбега и результатов старта.
 * 5 — год самочувствия, замеров и серий разбега, примеры для «Коррекции».
 * 4 — расписание стартов, серии разбега, самочувствие и режимы силовых упражнений.
 * 2 — год данных с заложенными закономерностями: рост тройного, связь приседа с прыжком (см. [DemoSignals]).
 */
const val DEMO_SEED_VERSION = 6

/** Что из демо-набора найдено в дневнике пользователя (остатки старой автозагрузки). */
data class DemoLeftovers(
    val trainings: Int,
    val competitions: Int,
    val periods: Int,
    val complexes: Int,
    val exercises: Int,
    val goals: Int,
    val profile: Boolean
) {
    val isEmpty: Boolean get() = trainings + competitions + periods + complexes + exercises + goals == 0 && !profile

    fun describe(): String = buildList {
        if (trainings > 0) add("тренировок: $trainings")
        if (competitions > 0) add("стартов: $competitions")
        if (periods > 0) add("периодов: $periods")
        if (complexes > 0) add("комплексов: $complexes")
        if (exercises > 0) add("упражнений в каталоге: $exercises")
        if (goals > 0) add("целей: $goals")
        if (profile) add("профиль «Алексей Морозов»")
    }.joinToString(", ")
}

/**
 * Демо-данные: профиль спортсмена, справочник упражнений, комплексы, тренировки,
 * старты, рекорды, цели, замеры веса и подготовительные периоды за последний год (считая от сегодняшнего дня).
 *
 * Заполняют только отдельную демо-базу ([TripleJumpDatabase.DEMO_DATABASE_NAME]). Старые версии приложения
 * заливали этот набор прямо в дневник пользователя — [scanLeftovers] и [removeLeftovers] находят и убирают его.
 */
class SeedDatabase(private val repository: TripleJumpRepository) {

    /** Заполняет демо-базу при первом открытии (и после очистки). */
    suspend fun seedIfEmpty() {
        val empty = repository.getAllTrainingsWithExercises().first().isEmpty() &&
            repository.getAllCompetitions().first().isEmpty()
        if (empty) {
            seedDemoData()
        } else {
            // демо-база, созданная прежней версией: профиль переименовываем, чтобы его не путали с настоящим
            val p = repository.getProfile().first()
            if (p != null && isOldDemoProfile(p)) repository.insertProfile(p.copy(firstName = DEMO_FIRST, lastName = DEMO_LAST, nickname = DEMO_NICK))
        }
    }

    // --- Поиск и удаление демо-записей в дневнике пользователя ---

    private fun isSeedTime(millis: Long, hour: Int): Boolean {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        return c[Calendar.HOUR_OF_DAY] == hour && c[Calendar.MINUTE] == 0 && c[Calendar.SECOND] == 0 && c[Calendar.MILLISECOND] == 0
    }

    private fun isOldDemoProfile(p: AthleteProfile) = p.lastName == "Морозов" && p.nickname == "Лёха"

    /**
     * Запись считается демо, только если совпадают все признаки автозагрузки: точное время (10:00:00.000 для тренировок,
     * 12:00:00.000 для стартов), названия из демо-набора. Тренировку, в которую пользователь добавил своё упражнение, не трогаем.
     */
    private suspend fun findLeftovers(): Triple<List<TrainingWithExercises>, List<Competition>, DemoLeftovers> {
        val seedExercises = EXERCISES.map { it.name }.toSet()
        val seedSkips = SKIPS.values.toSet()
        val trainings = repository.getAllTrainingsWithExercises().first()
        val demoTrainings = trainings.filter { t ->
            isSeedTime(t.training.date, 10) && (t.training.notes ?: "").let { n -> n.isEmpty() || n.startsWith("Пропуск: ") } &&
                if (t.training.isSkipped) t.training.skipReason in seedSkips
                else t.exerciseResults.isNotEmpty() && t.exerciseResults.all { it.exerciseName in seedExercises }
        }
        val demoCompetitions = repository.getAllCompetitions().first().filter {
            it.name in SEED_MEETS && isSeedTime(it.date, 12) && it.eventTime == "11:00"
        }
        val periods = repository.getAllTrainingPeriods().first().filter { p -> SEED_PERIODS.any { it.first == p.name && it.second == p.colorHex } }
        val complexes = repository.getAllComplexes().first().filter { c -> COMPLEXES.any { it.first == c.complex.name } }

        // упражнения каталога убираем, только если после очистки на них не останется ни одного результата
        val demoIds = demoTrainings.map { it.training.id }.toSet()
        val stillUsed = trainings.filter { it.training.id !in demoIds }.flatMap { t -> t.exerciseResults.map { it.exerciseName } }.toSet()
        val exercises = repository.getAllExercises().first().filter { it.name in seedExercises && it.name !in stillUsed }
        val removedNames = exercises.map { it.name }.toSet()
        val goals = repository.getAllGoals().first().filter { g -> GOALS.any { it.first == g.name } && g.name in removedNames }

        val profile = repository.getProfile().first()?.let { isOldDemoProfile(it) } == true

        return Triple(
            demoTrainings, demoCompetitions,
            DemoLeftovers(demoTrainings.size, demoCompetitions.size, periods.size, complexes.size, exercises.size, goals.size, profile)
        )
    }

    suspend fun scanLeftovers(): DemoLeftovers = findLeftovers().third

    /** Удаляет найденные демо-записи одной транзакцией; аватар профиля сохраняется. */
    suspend fun removeLeftovers(): DemoLeftovers = repository.inTransaction {
        val (trainings, competitions, summary) = findLeftovers()
        trainings.forEach { repository.deleteTrainingSession(it.training) }
        competitions.forEach { repository.deleteCompetition(it) } // результаты стартов удаляются каскадом
        repository.getAllTrainingPeriods().first()
            .filter { p -> SEED_PERIODS.any { it.first == p.name && it.second == p.colorHex } }
            .forEach { repository.deleteTrainingPeriod(it) }
        repository.getAllComplexes().first()
            .filter { c -> COMPLEXES.any { it.first == c.complex.name } }
            .forEach { repository.deleteComplex(it.complex) }
        val stillUsed = repository.getAllTrainingsWithExercises().first().flatMap { t -> t.exerciseResults.map { it.exerciseName } }.toSet()
        val seedExercises = EXERCISES.map { it.name }.toSet()
        val removed = repository.getAllExercises().first().filter { it.name in seedExercises && it.name !in stillUsed }.map { it.name }.toSet()
        removed.forEach { repository.deleteExercisesByName(it) }
        repository.getAllGoals().first().filter { g -> GOALS.any { it.first == g.name } && g.name in removed }
            .forEach { repository.deleteGoal(it.recordKey) }
        repository.getProfile().first()?.takeIf { isOldDemoProfile(it) }?.let {
            repository.insertProfile(AthleteProfile(id = 1, avatarUriString = it.avatarUriString))
        }
        summary
    }

    private class ExDef(
        val name: String,
        val category: String,
        val unit: ResultUnit,
        val base: Double,
        val gain: Double,
        val sets: Int,
        val reps: Int,
        val legSide: String? = null,
        val invName: String? = null,
        val invUnit: ResultUnit? = null,
        val invValue: Double? = null
    )

    /** Последние занятия привязаны к дате заполнения, а не к дням недели.
     * В results указаны лучшие попытки или рабочий вес одного повторения для объёма. */
    private data class ExampleDay(
        val type: TrainingType,
        val title: String,
        val minutes: Int,
        val physical: Int,
        val results: Map<String, Double>,
        val mode: StrengthMode? = null,
        val note: String? = null
    )

    private companion object {
        const val DAY = 86_400_000L

        const val C_RUN = "Беговое упражнение"
        const val C_STR = "Силовое упражнение"
        const val C_JUMP = "Прыжковое упражнение"
        const val C_GPP = "Упражнение ОФП"

        val EXERCISES = listOf(
            ExDef("Приседания со штангой", C_STR, ResultUnit.KG, 130.0, 20.0, 4, 5),
            ExDef("Тяга становая", C_STR, ResultUnit.KG, 150.0, 25.0, 3, 5),
            ExDef("Рывок штанги", C_STR, ResultUnit.KG, 70.0, 12.0, 4, 3),
            ExDef("Жим лёжа", C_STR, ResultUnit.KG, 90.0, 12.0, 4, 5),
            ExDef("Выпады со штангой", C_STR, ResultUnit.KG, 60.0, 15.0, 3, 4),
            ExDef("Бег 30 м", C_RUN, ResultUnit.SECONDS, 3.98, -0.16, 3, 3),
            ExDef("Бег 60 м с хода", C_RUN, ResultUnit.SECONDS, 6.62, -0.25, 3, 2),
            ExDef(TripleJump.SHORT, TripleJump.CATEGORY, ResultUnit.M, 13.10, 0.80, 4, 4),
            ExDef(TripleJump.FULL, TripleJump.CATEGORY, ResultUnit.M, 14.60, 0.65, 3, 4),
            ExDef("Многоскоки (5 прыжков)", C_JUMP, ResultUnit.M, 15.40, 1.20, 4, 4),
            ExDef("Прыжки на одной ноге", C_JUMP, ResultUnit.M, 11.00, 1.00, 3, 4, legSide = "LEFT"),
            ExDef("Прыжки через барьеры", C_JUMP, ResultUnit.CM, 80.0, 10.0, 4, 5, invName = "Барьер", invUnit = ResultUnit.CM, invValue = 91.0),
            ExDef("Выпрыгивания на тумбу", C_JUMP, ResultUnit.CM, 90.0, 12.0, 4, 4, invName = "Тумба", invUnit = ResultUnit.CM, invValue = 80.0),
            ExDef("Подтягивания", C_GPP, ResultUnit.REPS, 12.0, 4.0, 3, 3),
            ExDef("Бросок ядра назад", C_GPP, ResultUnit.M, 14.50, 1.70, 4, 4, invName = "Ядро", invUnit = ResultUnit.KG, invValue = 7.26)
        )

        val FAVORITES = setOf("Приседания со штангой", "Бег 30 м", "Прыжки через барьеры")

        /**
         * Цели со сроком (упражнение, значение, дней до срока): тяга по тренду успевает к сроку, хотя ещё не достигнута,
         * бег 30 м — не успевает.
         */
        val GOALS = listOf(
            Triple("Тяга становая", 182.0, 120),
            Triple("Бег 30 м", 3.78, 30)
        )

        val COMPLEXES = listOf(
            Triple("Силовой блок ног", "База для силовых дней", listOf("Приседания со штангой", "Тяга становая", "Рывок штанги")),
            Triple("Прыжковая техника", "Прыжки и разбег для технических дней", listOf(TripleJump.SHORT, "Многоскоки (5 прыжков)", "Прыжки через барьеры")),
            Triple("Скорость и ОФП", "Короткие ускорения и общая подготовка", listOf("Бег 30 м", "Бег 60 м с хода", "Подтягивания", "Бросок ядра назад"))
        )

        /** День недели → упражнения этого дня. */
        val WEEK_PLAN = mapOf(
            Calendar.MONDAY to listOf("Приседания со штангой", "Тяга становая", "Рывок штанги"),
            Calendar.TUESDAY to listOf(TripleJump.SHORT, "Многоскоки (5 прыжков)", "Прыжки через барьеры"),
            Calendar.THURSDAY to listOf("Бег 30 м", "Бег 60 м с хода", "Подтягивания", "Бросок ядра назад"),
            Calendar.FRIDAY to listOf("Жим лёжа", "Выпады со штангой", "Выпрыгивания на тумбу", "Прыжки на одной ноге"),
            Calendar.SATURDAY to listOf(TripleJump.FULL, "Многоскоки (5 прыжков)")
        )

        private fun full(minutes: Int, state: Int, jump: Double, bounds: Double) = ExampleDay(
            TrainingType.JUMP, "Полный разбег", minutes, state,
            mapOf(TripleJump.FULL to jump, "Многоскоки (5 прыжков)" to bounds)
        )

        private fun shortRun(minutes: Int, state: Int, jump: Double) = ExampleDay(
            TrainingType.TECHNICAL, "Техника с короткого разбега", minutes, state,
            mapOf(TripleJump.SHORT to jump, "Прыжки через барьеры" to 90.0)
        )

        private fun speed(minutes: Int, state: Int, sprint: Double, flying: Double, squat: Double,
                          squatFirst: Boolean = false): ExampleDay {
            val runs = mapOf("Бег 30 м" to sprint, "Бег 60 м с хода" to flying)
            val lift = mapOf("Приседания со штангой" to squat)
            return ExampleDay(TrainingType.CONDITIONING, "Скорость и сила", minutes, state,
                if (squatFirst) lift + runs else runs + lift, StrengthMode.MAXIMUM,
                if (squatFirst) "Ускорения после приседаний. На втором отрезке ноги тяжёлые."
                else "Сначала ускорения, затем приседания.")
        }

        private fun strength(minutes: Int, state: Int, snatch: Double, press: Double) = ExampleDay(
            TrainingType.STRENGTH, "Контроль силовых", minutes, state,
            mapOf("Рывок штанги" to snatch, "Жим лёжа" to press), StrengthMode.MAXIMUM
        )

        private fun volume(minutes: Int, state: Int, snatch: Double) = ExampleDay(
            TrainingType.STRENGTH, "Силовая работа на объём", minutes, state,
            mapOf("Рывок штанги" to snatch, "Выпады со штангой" to 52.5), StrengthMode.VOLUME
        )

        // В каждом отрезке есть минимум два разных дня для каждого сравниваемого максимума.
        // Дни 22 и 21 отведены под квалификацию и финал. Советы вычисляются обычным алгоритмом.
        val RECENT = mapOf(
            29 to full(90, 4, 15.28, 16.62),
            27 to speed(85, 5, 3.81, 6.41, 150.0),
            26 to strength(80, 4, 82.5, 100.0),
            25 to shortRun(70, 4, 13.83),
            24 to full(65, 5, 15.24, 16.54),
            19 to speed(90, 4, 3.83, 6.39, 152.5),
            18 to strength(85, 4, 80.0, 102.5),
            17 to shortRun(75, 4, 13.79),
            16 to volume(80, 4, 55.0),
            15 to full(90, 4, 15.18, 16.48),
            13 to speed(105, 3, 3.96, 6.64, 157.5, squatFirst = true),
            12 to strength(95, 3, 77.5, 102.5),
            11 to shortRun(90, 3, 13.85),
            9 to full(110, 2, 14.66, 15.92),
            8 to volume(95, 3, 52.5),
            7 to speed(110, 3, 4.01, 6.71, 160.0, squatFirst = true),
            5 to strength(100, 3, 72.5, 100.0),
            4 to shortRun(90, 3, 13.81),
            3 to volume(105, 2, 55.0),
            2 to full(120, 2, 14.52, 15.77),
            1 to speed(105, 3, 3.98, 6.68, 160.0, squatFirst = true)
        )
        val RECENT_SKIPS = mapOf(28 to "Учёба", 14 to "Отдых", 6 to "Болезнь")

        // Причины пропусков из старой автозагрузки. Нужны только для findLeftovers.
        val SKIPS = mapOf(3 to "Болезнь", 4 to "Болезнь", 17 to "Работа", 26 to "Отдых", 38 to "Погода", 49 to "Отдых", 60 to "Учёба")

        val SEED_MEETS = setOf(
            "Чемпионат Москвы", "Кубок России", "Первенство ЦФО", "Всероссийские соревнования",
            "Зимнее первенство области", "Открытый чемпионат города", "Мемориал прыгунов"
        )

        /** Старты демо-года: сколько дней назад (минус — впереди) и где. */
        val MEETS = listOf(
            Triple("Зимнее первенство области", "Тула", 330),
            Triple("Открытый чемпионат города", "Москва", 260),
            Triple("Мемориал прыгунов", "Рязань", 190),
            Triple("Чемпионат Москвы", "Москва", 120),
            Triple("Кубок России", "Казань", 63),
            Triple("Первенство ЦФО", "Воронеж", 21),
            Triple("Всероссийские соревнования", "Екатеринбург", -21)
        )

        val SEED_PERIODS = listOf(
            "Общая подготовка" to "#2E7D6B",
            "Специальная подготовка" to "#2B5CA8",
            "Скоростно-силовой блок" to "#C79100",
            "Предсоревновательный" to "#B8471F"
        )

        // Демо-профиль заметно отличается от настоящего, чтобы режимы не путали
        const val DEMO_FIRST = "Демо"
        const val DEMO_LAST = "Спортсмен"
        const val DEMO_NICK = "demo"
    }

    private fun twoStages(back: Int) = back == 63 || back == 21 || back == -21

    private fun round(value: Double, step: Double) = Math.round(value / step) * step

    /**
     * Демо-дневник за год (считая от сегодняшнего дня), построенный так, чтобы в аналитике было что показать:
     * рост тройного к стартам и цели (одна достижима, другая нет), связь приседа и бега 30 м
     * с тройным ([DemoSignals]), замедление спринта, разные серии разбега, рост объёма на фоне снижения
     * максимума в рывке. Повторный вызов на заполненной базе не создаёт дубликатов.
     */
    suspend fun seedDemoData(now: Long = System.currentTimeMillis()) {
        val rnd = Random(2026)
        val stateRandom = Random(2027)
        // Одна опорная дата на весь набор, включая год с 29 февраля.
        val today = Calendar.getInstance().apply { timeInMillis = startOfDay(now) }
        val yearStart = (today.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
        val daysBack = yearStart.getActualMaximum(Calendar.DAY_OF_YEAR) -
            yearStart.get(Calendar.DAY_OF_YEAR) + today.get(Calendar.DAY_OF_YEAR)
        fun dayAt(offsetDays: Int, hour: Int): Long = (today.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, offsetDays)
            set(Calendar.HOUR_OF_DAY, hour)
        }.timeInMillis
        fun weekOf(back: Int) = ((daysBack - back) / 7).coerceIn(0, DemoSignals.WEEKS)

        val meetValues = MEETS.filter { it.third > 0 }.associate { (name, _, back) ->
            name to if (back == 21) 14.42 else round(DemoSignals.meet(weekOf(back)), 0.01)
        }

        repository.inTransaction {
            // --- Профиль спортсмена (чужой заполненный профиль не затираем) ---
            val profile = repository.getProfile().first()
            if (profile == null || profile.firstName.isNullOrBlank()) {
                repository.insertProfile(
                    AthleteProfile(
                        id = 1,
                        firstName = DEMO_FIRST,
                        lastName = DEMO_LAST,
                        nickname = DEMO_NICK,
                        greetingPreference = "NAME",
                        specialization = "Тройной прыжок",
                        birthDate = Calendar.getInstance().apply { clear(); set(2002, Calendar.MARCH, 14) }.timeInMillis,
                        height = 184.0,
                        weight = 74.2,
                        // рекорд в профиле не задаётся: все старты демо есть в дневнике, а рекорд из профиля без даты
                        // считался бы показанным до дневника и перекрыл бы историю рекордов
                        avatarUriString = profile?.avatarUriString
                    )
                )
            }

            // Регулярные замеры и более заметное изменение веса за последний месяц.
            if (repository.getBodyMeasurements().first().isEmpty()) {
                val dates = (daysBack downTo 40 step 14).toList()
                val variation = listOf(0.0, 0.2, -0.1, 0.1)
                val weights = dates.mapIndexed { i, back ->
                    back to round(78.5 - 1.7 * i / dates.lastIndex + variation[i % variation.size], 0.1)
                } + listOf(35 to 76.8, 24 to 76.1, 12 to 75.3, 2 to 74.2)
                weights.forEach { (back, kg) ->
                    repository.insertBodyMeasurement(BodyMeasurement(
                        date = dayAt(-back, 8), heightCm = if (back == daysBack) 184.0 else null, weightKg = kg
                    ))
                }
            }

            // --- Инвентарь ---
            val inv = repository.getAllInventory().first()
            listOf(
                "Барьер" to ResultUnit.CM, "Тумба" to ResultUnit.CM,
                "Штанга" to ResultUnit.KG, "Ядро" to ResultUnit.KG
            ).forEach { (n, u) ->
                if (inv.none { it.name.equals(n, true) && it.unit == u }) repository.insertInventory(InventoryItem(name = n, unit = u))
            }

            // --- Справочник упражнений ---
            val existing = repository.getAllExercises().first()
            val idByName = HashMap<String, Long>()
            existing.filterNot { it.name == TripleJump.SHORT && !it.inSpikes }
                .forEach { idByName[it.name.trim().lowercase()] = it.id }
            EXERCISES.forEach { d ->
                if (!idByName.containsKey(d.name.lowercase())) {
                    idByName[d.name.lowercase()] = repository.insertExercise(
                        Exercise(
                            name = d.name, categoryName = d.category, defaultUnit = d.unit,
                            isSingleLeg = d.legSide != null, legSide = d.legSide,
                            inventoryName = d.invName, inventoryUnit = d.invUnit, inventoryValue = d.invValue,
                            isFavorite = d.name in FAVORITES,
                            inSpikes = d.category == TripleJump.CATEGORY && TripleJump.spikesFor(d.name, true)
                        )
                    )
                }
            }
            val shortPlainId = existing.firstOrNull { it.name == TripleJump.SHORT && !it.inSpikes }?.id
                ?: repository.insertExercise(Exercise(name = TripleJump.SHORT, categoryName = TripleJump.CATEGORY,
                    defaultUnit = ResultUnit.M, inSpikes = false))
            val drillName = "Прыжки через барьеры в шаге через шаг"
            val drillId = idByName[drillName.lowercase()] ?: repository.insertExercise(
                Exercise(name = drillName, defaultUnit = ResultUnit.NONE,
                    categoryName = ExerciseKinds.stored(C_JUMP + ExerciseKinds.separator + ExerciseKinds.TECH)))
            if (repository.getRunUpMeasurements().first().isEmpty()) {
                val lengths = listOf(
                    daysBack to 101.0, 342 to 101.0, 320 to 101.5, 298 to 102.0, 276 to 101.5,
                    254 to 102.0, 232 to 102.5, 210 to 102.5, 188 to 103.0, 166 to 103.5,
                    144 to 103.0, 122 to 104.0, 100 to 104.0, 78 to 104.5, 55 to 105.0,
                    32 to 105.5, 9 to 106.0
                )
                lengths.forEach { (back, length) ->
                    repository.insertRunUpMeasurement(RunUpMeasurement(date = dayAt(-back, 9), lengthFeet = length))
                }
            }
            val runUpId = idByName[RunUp.NAME.lowercase()] ?: repository.insertExercise(
                Exercise(name = RunUp.NAME, categoryName = ExerciseKinds.TECH, defaultUnit = ResultUnit.CM)
            )

            // --- Цели со сроком ---
            val haveGoals = repository.getAllGoals().first().map { it.recordKey }.toSet()
            GOALS.forEach { (exName, target, days) ->
                val d = EXERCISES.first { it.name == exName }
                val key = RecordsEngine.exerciseRecordKey(d.name, d.legSide != null, d.legSide, d.unit)
                if (key !in haveGoals) {
                    repository.upsertGoal(
                        ExerciseGoal(
                            recordKey = key,
                            name = d.name,
                            displayName = d.name + RecordsEngine.legSuffix(d.legSide != null, d.legSide),
                            unit = d.unit,
                            targetValue = target,
                            lowerIsBetter = RecordsEngine.isLowerBetter(d.name, d.unit),
                            deadline = startOfDay(dayAt(days, 0))
                        )
                    )
                }
            }

            // --- Комплексы ---
            val haveComplexes = repository.getAllComplexes().first().map { it.complex.name.lowercase() }.toSet()
            COMPLEXES.forEach { (name, descr, items) ->
                if (name.lowercase() !in haveComplexes) {
                    val id = repository.insertComplex(ExerciseComplex(name = name, description = descr))
                    repository.insertComplexItems(
                        items.mapIndexedNotNull { i, n ->
                            idByName[n.lowercase()]?.let { ComplexExercise(complexId = id, exerciseId = it, position = i) }
                        }
                    )
                }
            }

            // --- Подготовительные периоды года ---
            val periods = repository.getAllTrainingPeriods().first()
            suspend fun addPeriod(name: String, from: Int, to: Int, color: String) {
                val start = startOfDay(dayAt(from, 0))
                if (periods.none { startOfDay(it.startDate) == start }) {
                    repository.insertTrainingPeriod(
                        TrainingPeriod(name = name, startDate = start, endDate = startOfDay(dayAt(to, 0)), colorHex = color)
                    )
                }
            }
            addPeriod("Общая подготовка", -daysBack, -200, "#2E7D6B")
            addPeriod("Специальная подготовка", -199, -41, "#2B5CA8")
            addPeriod("Скоростно-силовой блок", -150, -128, "#C79100")
            addPeriod("Предсоревновательный", -40, 21, "#B8471F")

            // --- Тренировки: ~5 в неделю весь год ---
            val trainings = repository.getAllTrainingsWithExercises().first()
            val busyDays = trainings.map { startOfDay(it.training.date) }.toSet()
            // Завершённые занятия до вчерашнего дня, без дней выступлений.
            val meetDays = MEETS.flatMap { (_, _, back) -> if (twoStages(back)) listOf(back, back + 1) else listOf(back) }
            val planDays = (daysBack downTo 1).filter { back ->
                val weekday = Calendar.getInstance().apply { timeInMillis = dayAt(-back, 10) }.get(Calendar.DAY_OF_WEEK)
                when {
                    back in meetDays -> false
                    back <= 29 -> back in RECENT || back in RECENT_SKIPS
                    else -> weekday in WEEK_PLAN
                }
            }
            val skips = mapOf(20 to "Болезнь", 21 to "Болезнь", 95 to "Работа", 150 to "Отдых", 210 to "Погода")

            planDays.forEachIndexed { idx, back ->
                val date = dayAt(-back, 10)
                if (startOfDay(date) in busyDays) return@forEachIndexed
                val weekday = Calendar.getInstance().apply { timeInMillis = date }.get(Calendar.DAY_OF_WEEK)
                val example = RECENT[back]
                val skip = if (back <= 29) RECENT_SKIPS[back] else skips[idx]
                skip?.let { reason ->
                    repository.insertTrainingSession(
                        TrainingSession(
                            date = date, trainingType = TrainingType.RECOVERY, intensity = 1, durationMinutes = 0,
                            notes = "Пропуск: $reason", isSkipped = true, skipReason = reason
                        )
                    )
                    return@forEachIndexed
                }

                val plan = example?.results?.keys?.toList() ?: WEEK_PLAN.getValue(weekday)
                val week = weekOf(back)
                val progress = (daysBack - back).toDouble() / daysBack
                val type = example?.type ?: when (weekday) {
                    Calendar.MONDAY, Calendar.FRIDAY -> TrainingType.STRENGTH
                    Calendar.TUESDAY -> TrainingType.TECHNICAL
                    Calendar.THURSDAY -> TrainingType.CONDITIONING
                    else -> TrainingType.JUMP
                }
                val duration = example?.minutes ?: (70 + rnd.nextInt(5) * 10)
                val name = example?.title ?: when (weekday) {
                    Calendar.MONDAY -> "Силовая подготовка"
                    Calendar.TUESDAY -> "Техника с короткого разбега"
                    Calendar.THURSDAY -> "Скорость и ОФП"
                    Calendar.SATURDAY -> "Полный разбег"
                    else -> null
                }
                val physical = example?.physical ?: (3 + stateRandom.nextInt(3))
                val mental = if (example != null) 4 else 3 + stateRandom.nextInt(3)
                repository.saveWellbeing(DailyWellbeing(startOfDay(date), physical, mental, example?.note))
                val sessionId = repository.insertTrainingSession(
                    TrainingSession(
                        date = date, trainingType = type, intensity = 6 + rnd.nextInt(4),
                        customName = name, durationMinutes = duration, notes = example?.note.orEmpty(), isSkipped = false, completed = true
                    )
                )

                for ((position, exName) in plan.withIndex()) {
                    val d = EXERCISES.first { it.name == exName }
                    val plain = example == null && d.name == TripleJump.SHORT && week % 2 == 0
                    val exId = if (plain) shortPlainId else idByName.getValue(exName.lowercase())
                    val lowerBetter = d.unit == ResultUnit.SECONDS
                    val step = when (d.unit) {
                        ResultUnit.KG -> 2.5
                        ResultUnit.CM -> 1.0
                        ResultUnit.REPS -> 1.0
                        else -> 0.01
                    }
                    // сигналы для моделей; остальные упражнения — тренд и независимый шум
                    val raw = example?.results?.getValue(exName) ?: when (d.name) {
                        "Приседания со штангой" -> DemoSignals.squat(week)
                        "Бег 30 м" -> DemoSignals.sprint30(week)
                        TripleJump.FULL -> DemoSignals.jump(week)
                        "Бег 60 м с хода" -> d.base + d.gain * progress + rnd.nextGaussian() * 0.03
                        else -> d.base + d.gain * progress + rnd.nextGaussian() * Math.abs(d.gain) * 0.08
                    }
                    val mode = when {
                        d.unit != ResultUnit.KG -> null
                        example != null -> requireNotNull(example.mode)
                        (week + position) % 3 == 0 -> StrengthMode.MAXIMUM
                        else -> StrengthMode.VOLUME
                    }
                    val best = round(when {
                        example != null -> raw
                        mode == StrengthMode.VOLUME -> raw * 0.75
                        plain -> raw - 0.25
                        else -> raw
                    }, step)
                    val sets = if (mode != null) d.sets else d.reps
                    val reps = if (mode == StrengthMode.VOLUME) d.reps else 1
                    // Вторая попытка всегда зачётная. При заступе ниже оставляем ноль.
                    val marks = when {
                        d.category != TripleJump.CATEGORY -> null
                        back <= 14 && d.name == TripleJump.SHORT ->
                            if (back == 4) listOf(-0.5, -0.5, -1.0, -0.5) else listOf(-0.5, -0.5, 0.0, -0.5)
                        back <= 14 ->
                            if (back == 2) listOf(-1.0, 0.0, 0.5, -0.5) else listOf(0.5, -0.5, 0.0, -1.0)
                        example != null -> listOf(-0.5, 0.0, 0.0, 0.0)
                        else -> List(sets) { i ->
                            when (i) {
                                0 -> -0.5
                                1 -> 0.0
                                else -> listOf(-0.5, 0.0, 0.0, 0.5)[rnd.nextInt(4)]
                            }
                        }
                    }?.map { RunUpAttempt(boardFeet = it) }
                    val results = when (mode) {
                        StrengthMode.VOLUME -> List(sets * reps) { best }
                        StrengthMode.MAXIMUM -> List(sets) { best - (sets - 1 - it) * 5.0 }
                        null -> List(sets) { i ->
                            val drop = when {
                                example != null && d.unit == ResultUnit.M -> (4 + rnd.nextInt(18)) / 100.0
                                example != null && lowerBetter -> (2 + rnd.nextInt(9)) / 100.0
                                else -> step * (1 + rnd.nextInt(3))
                            }
                            when {
                                (marks?.get(i)?.boardFeet ?: 0.0) > 0 -> 0.0
                                i == 1 -> best
                                lowerBetter -> round(best + drop, step)
                                else -> round(best - drop, step)
                            }
                        }
                    }
                    repository.insertExerciseResult(
                        ExerciseResult(
                            exerciseId = exId, exerciseName = d.name, trainingSessionId = sessionId, date = date,
                            result = best, resultUnit = d.unit, sets = sets, reps = reps, strengthMode = mode,
                            sessionPosition = position, setResultsJson = results.joinToString(","),
                            isSingleLeg = d.legSide != null, legSide = d.legSide,
                            inventoryName = d.invName, inventoryUnit = d.invUnit, inventoryValue = d.invValue,
                            inSpikes = d.name == TripleJump.SHORT && !plain,
                            runUpJson = marks?.let { RunUp.encodeAll(it) },
                            attemptNotesJson = marks?.let {
                                val note = when {
                                    back <= 14 && d.name == TripleJump.SHORT -> "До линии осталось полстопы"
                                    back <= 14 -> "Проверить длину последних шагов по видео"
                                    week % 4 == 0 -> "Попал в брусок, сохранил ритм"
                                    week % 4 == 1 -> "Последние шаги без подбора"
                                    week % 4 == 2 -> "В шаге потерял скорость"
                                    else -> "Сохранил равновесие после скачка"
                                }
                                AttemptNotes.encode(mapOf(AttemptNotes.exerciseKey(1) to note))
                            }
                        )
                    )
                }
                if (TripleJump.SHORT in plan) {
                    repository.insertExerciseResult(ExerciseResult(
                        exerciseId = drillId, exerciseName = drillName, trainingSessionId = sessionId, date = date,
                        result = 0.0, resultUnit = ResultUnit.NONE, sessionPosition = plan.size,
                        sets = 3, reps = 5, notes = "Держать ритм между барьерами"))
                }

                // Последние серии показывают устойчивый заступ и позволяют проверить сдвиг отметки.
                if (TripleJump.FULL in plan) {
                    val feet = when {
                        back == 2 -> listOf(0.5, 0.5, 0.0, 0.5, 0.5, 0.5)
                        back <= 14 -> listOf(0.5, 0.0, 0.5, 0.5, 0.0, 0.5)
                        example != null -> listOf(0.0, -0.5, 0.0, 0.0, -0.5, 0.0)
                        week % 3 == 0 -> listOf(-0.5, 0.0, -0.5, 0.0, 0.0, 0.5)
                        week % 3 == 1 -> listOf(-1.0, -0.5, 0.0, 0.5, -0.5, 0.0)
                        else -> listOf(0.0, 0.5, 0.0, 0.0, -0.5, 0.0)
                    }
                    val attempts = feet.map { RunUpAttempt(boardFeet = it) }
                    repository.insertExerciseResult(
                        ExerciseResult(
                            exerciseId = runUpId, exerciseName = RunUp.NAME, trainingSessionId = sessionId, date = date,
                            result = 0.0, resultUnit = ResultUnit.CM, sessionPosition = plan.size, runUpJson = RunUp.encode(attempts)
                        )
                    )
                }
            }

            val planned = dayAt(2, 16)
            if (startOfDay(planned) !in busyDays) {
                val id = repository.insertTrainingSession(TrainingSession(date = planned, trainingType = TrainingType.TECHNICAL,
                    customName = "Ритм разбега", completed = false))
                repository.insertExerciseResult(ExerciseResult(exerciseId = drillId, exerciseName = drillName,
                    trainingSessionId = id, date = planned, result = 0.0, resultUnit = ResultUnit.NONE,
                    sets = 3, reps = 4, sessionPosition = 0))
            }

            // --- Старты года: результаты идут за тренировочным трендом, впереди — ближайший старт ---
            val comps = repository.getAllCompetitions().first()
            val results = repository.getAllResults().first()
            var bestSoFar = 0.0
            MEETS.sortedByDescending { it.third }.forEach { (name, city, back) ->
                val date = dayAt(-back, 12)
                if (comps.any { it.name == name && startOfDay(it.date) == startOfDay(date) }) return@forEach
                val addr = "Россия, $city"
                val best = meetValues[name]
                val attempts = best?.let { b ->
                    val others = listOf(0.21, 0.09, -1.0, 0.0, 0.14, 0.05).map { d -> if (d < 0) "X" else String.format(java.util.Locale.US, "%.2f", b - d) }
                    others.joinToString(", ")
                }
                val qualifying = twoStages(back)
                val qualificationDay = if (qualifying) dayAt(-back - 1, 10) else null
                fun marks(vararg feet: Double) = RunUp.encodeAll(feet.map { RunUpAttempt(boardFeet = it) })
                val qualification = best?.takeIf { qualifying }?.let {
                    String.format(java.util.Locale.US, "%.2f, X, %.2f", it - 0.32, it - 0.18)
                }
                if (best != null) {
                    val state = if (back == 21) DailyWellbeing(startOfDay(date), 4, 2, "Долго ждал вызова на финал")
                        else DailyWellbeing(startOfDay(date), 4, 5)
                    repository.saveWellbeing(state)
                    qualificationDay?.let { repository.saveWellbeing(DailyWellbeing(startOfDay(it), 4, 3, "Волнение перед отбором")) }
                }
                val compId = repository.insertCompetition(
                    Competition(
                        name = name, country = "Россия", city = city, location = addr, address = addr,
                        date = date, eventTime = "12:00",
                        periodStartDate = startOfDay(qualificationDay ?: date), periodEndDate = startOfDay(date),
                        hasQualification = qualifying, qualificationDate = qualificationDay,
                        qualificationTime = if (qualifying) "10:00" else null,
                        finalDate = date, finalTime = "12:00",
                        levelOverride = if (name == "Мемориал прыгунов") "Городской" else null,
                        qualificationAttemptsJson = qualification,
                        qualificationRunUpJson = qualification?.let { marks(-0.5, 0.5, 0.0) },
                        runUpJson = best?.let {
                            when (back) {
                                21 -> marks(-0.5, -0.5, 0.5, -0.5, 0.0, -1.0)
                                63 -> marks(0.0, 0.0, 0.5, 0.0, -0.5, 0.0)
                                else -> marks(-0.5, 0.0, 0.5, 0.0, -0.5, 0.0)
                            }
                        },
                        attemptNotesJson = best?.let { AttemptNotes.encode(mapOf(
                            AttemptNotes.finalKey(2) to "Заступил на полстопы",
                            AttemptNotes.finalKey(3) to if (back == 21) "Лучший прыжок, недоступ полстопы" else "Сохранил скорость на последних шагах"
                        )) },
                        attemptsJson = attempts, placement = best?.let { if (back == 21) "6 место" else "${1 + rnd.nextInt(4)} место" },
                        status = if (back > 0) CompetitionStatus.COMPLETED else CompetitionStatus.UPCOMING
                    )
                )
                if (best != null && results.none { it.competitionId != null && it.date == date }) {
                    val level = if (best > bestSoFar) "PB" else "SB"
                    bestSoFar = maxOf(bestSoFar, best)
                    repository.insertTripleJumpResult(
                        TripleJumpResult(
                            competitionId = compId, eventName = "Тройной прыжок", date = date, result = best,
                            resultUnit = ResultUnit.M, isIndoor = back > 300, recordLevel = level,
                            exerciseCategory = "Прыжковые", isCompetition = true, weatherConditions = "Ветер +0.${rnd.nextInt(9)}"
                        )
                    )
                }
            }
        }
    }
}
