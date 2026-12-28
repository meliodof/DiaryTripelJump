package com.example.diarytripeljump.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

internal const val START_REALIZATION = "start:realization"

internal data class CorrectionSteps(val problem: String, val cause: String, val action: String)

internal data class CorrectionAdvice(
    val title: String,
    val context: String,
    val facts: List<Pair<String, String>>,
    val hypothesis: String,
    val effect: String,
    val action: String,
    val check: String,
    val target: CorrectionPlan,
    val seriesRowId: Long? = null,
    val competitionId: Long? = null,
    val kind: IssueKind = target.issueKind()
) {
    val steps get() = CorrectionSteps(problem = effect, cause = hypothesis, action = action)
    val control = target.copy(action = action,
        story = CorrectionStory(context, hypothesis, effect, check, seriesRowId, competitionId, kind))
}

private fun dayText(date: Long) = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(date))
private fun decimal(number: Double) = String.format(Locale("ru"), "%.1f", number)
private fun feet(number: Double) = String.format(Locale("ru"), "%.2f ст.", number)

internal data class BoardSeries(val day: Long, val name: String, val shots: List<RunUpShot>, val rowId: Long) {
    val view = RunUpTarget.build(shots, RunUpScope.All, day)
    fun valueFor(id: String): Double? {
        if (shots.size < RunUpTarget.MIN_FOR_ADVICE) return null
        val stats = view?.stability() ?: return null
        return when (id) {
            "series:foul:" + name -> stats.foulPercent
            "series:distance:" + name -> stats.meanDistance
            "series:spread:" + name -> stats.spread
            else -> null
        }
    }
}

/** Перенос указан рядом с попыткой. Пограничную попытку в новую серию не включаем. */
internal fun lastBoardSeries(name: String, row: ExerciseResult): BoardSeries {
    val attempts = RunUp.decode(row.runUpJson)
    val shots = attempts.drop(attempts.lastMarkStart()).mapNotNull { mark ->
        mark.boardFeet?.takeIf { it.isFinite() }?.let { RunUpShot(row.date, it, false) }
    }
    return BoardSeries(row.date, name, shots, row.id)
}

private fun BoardSeries.advice(today: Long): CorrectionAdvice? {
    val board = view ?: return null
    if (shots.size < RunUpTarget.MIN_FOR_ADVICE) return null
    val stats = board.stability()
    val spread = stats.spread ?: return null
    val frequent = board.fouls * 3 >= shots.size
    val short = board.shorts * 2 > shots.size && board.median <= -RunUpTarget.TOLERANCE
    if (!frequent && !short && spread < 0.5) return null
    val shift = when {
        board.median >= RunUpTarget.TOLERANCE -> 0.5
        board.median <= -RunUpTarget.TOLERANCE -> -0.5
        else -> 0.0
    }
    val preview = shots.previewMark(shift)
    val distance = shots.map { abs(it.feet - shift) }.average()
    val stable = spread <= 0.25 && shift != 0.0 && distance < stats.meanDistance
    val moveBack = stable && shift > 0 && preview.fouls < board.fouls && frequent
    val moveCloser = stable && shift < 0 && short && preview.fouls == 0
    val facts = buildList {
        add("Заступы" to (board.fouls.toString() + " из " + shots.size))
        if (board.shorts > 0) add("Недоступы" to (board.shorts.toString() + " из " + shots.size))
        add("Медиана" to when {
            board.median > 0 -> feet(board.median) + " за линией"
            board.median < 0 -> feet(-board.median) + " до линии"
            else -> "На линии"
        })
        add("Разброс" to feet(spread))
        if (moveBack || moveCloser) {
            add("Расчёт при сдвиге на ½ стопы" to ("Заступы " + board.fouls + " → " + preview.fouls +
                ", недоступы " + board.shorts + " → " + preview.shorts))
        }
    }
    val key = when {
        moveBack -> "foul"
        moveCloser -> "distance"
        else -> "spread"
    }
    val measure = when (key) {
        "foul" -> "Доля заступов"
        "distance" -> "Расстояние до линии"
        else -> "Разброс"
    }
    val id = "series:" + key + ":" + name
    val plan = CorrectionPlan(id, measure + " · " + name, if (moveBack) "%" else "ст.", true,
        valueFor(id) ?: return null, today, "")
    return CorrectionAdvice(
        title = when {
            moveBack -> "Повторяющиеся заступы"
            moveCloser -> "Повторяющиеся недоступы"
            else -> "Нестабильное попадание"
        },
        context = name + " · " + dayText(day),
        facts = facts,
        hypothesis = when {
            moveBack -> "Начало разбега может быть слишком близко к бруску. Разброс всего ${feet(spread)}"
            moveCloser -> "Начало разбега может быть слишком далеко от бруска. Разброс всего ${feet(spread)}"
            spread > 0.25 -> "Ритм последних шагов может меняться от попытки к попытке."
            else -> "По одним попаданиям нельзя отличить ошибку отметки от изменения ритма шагов."
        },
        effect = when {
            moveBack -> "Заступов — ${board.fouls} из ${shots.size}. Обычно стопа за линией на ${feet(board.median)}"
            moveCloser -> "Недоступов — ${board.shorts} из ${shots.size}. Обычно до линии остаётся ${feet(-board.median)}"
            else -> "Разброс — ${feet(spread)}\nЗаступов — ${board.fouls}, недоступов — ${board.shorts} из ${shots.size}."
        },
        action = when {
            moveBack -> "Повторите серию с прежней отметки. Нажмите «Показать разбег» и проверьте, что изменилось бы, если отнести её на ½ стопы при том же ритме."
            moveCloser -> "Повторите серию с прежней отметки. Нажмите «Показать разбег» и проверьте, что изменилось бы, если поднести её на ½ стопы при том же ритме."
            else -> "Запишите четыре разбега с одной отметки. Сравните последние шаги на видео сбоку."
        },
        check = when {
            moveBack -> "Проверьте, повторяется ли смещение в новых сериях. Сравните долю заступов и расстояние до линии."
            moveCloser -> "Проверьте, уменьшилось ли среднее расстояние до линии без новых заступов."
            else -> "Сравните разброс и долю заступов в сериях с одной отметки."
        },
        target = plan,
        seriesRowId = rowId
    )
}

private fun CorrectionSignal.fact(): Pair<String, String> {
    val unit = plan.unit
    fun number(value: Double) = when (unit) {
        "из 5", "%" -> decimal(value)
        "ст." -> String.format(Locale("ru"), "%.2f", value)
        else -> preparationValue(value, unit)
    }
    val from = previous?.let { number(it) + " → " }.orEmpty()
    return plan.title to (from + number(plan.baseline) + " " + unit)
}

private fun CorrectionSignal.effect(): String {
    val before = previous
    if (before != null && (isSprint() || isJump())) {
        val change = preparationValue(abs(plan.baseline - before), plan.unit)
        val direction = if (isSprint()) "медленнее" else "короче"
        return "${plan.title} — $direction на $change ${plan.unit}"
    }
    val (name, values) = fact()
    return "$name — $values"
}

private fun CorrectionSignal.gained(): Boolean {
    val before = previous ?: return false
    val change = if (plan.lower) before - plan.baseline else plan.baseline - before
    return before > 0 && change * 100 / before >= PrepAnalysis.NOTABLE_PERCENT
}

private fun CorrectionSignal.isExercise() = plan.id.startsWith("rec:") || plan.id.startsWith(StrengthMode.MAXIMUM.prefix)
private fun CorrectionSignal.isSprint() = plan.unit == "сек" && plan.lower
private fun CorrectionSignal.isJump() = plan.unit in listOf("м", "см") &&
    ExerciseKinds.JUMP in ExerciseKinds.suggest(plan.title)

// Мелкие колебания длительности и объёма сами по себе не повод менять нагрузку.
private fun loadGrew(before: Double, after: Double) = before > 0 && after >= before * 1.10 - 1e-9

private fun loadFacts(
    sessions: CorrectionLoad, loads: Map<String, Pair<Double, Double>>
): List<Pair<String, String>> = buildList {
    if (sessions.minutes != null) {
        val (a, b) = sessions.minutes
        if (loadGrew(a.toDouble(), b.toDouble())) add("Время тренировок" to
            (a.toString() + " → " + b + " мин (+" + decimal((b - a) * 100.0 / a) + " %)"))
    } else if (sessions.earlier > 0 && sessions.recent > sessions.earlier) {
        add("Занятия" to (sessions.earlier.toString() + " → " + sessions.recent))
    }
    val a = loads.values.sumOf { it.first }
    val b = loads.values.sumOf { it.second }
    if (loadGrew(a, b)) add("Тоннаж общих упражнений" to
        (formatNumber(a) + " → " + formatNumber(b) + " кг (+" + decimal((b - a) * 100 / a) + " %)"))
}

/** Берём именно этап лучшего результата. X в протоколе не определяет положение стопы. */
internal fun Competition.boardAtBestStage(today: Long): Pair<CompetitionAttempt, List<Double>>? {
    val best = datedAttempts(today).maxByOrNull { it.value } ?: return null
    val marks = RunUp.decode(if (best.qualification) qualificationRunUpJson else runUpJson)
    return best to marks.mapNotNull { it.boardFeet?.takeIf { value -> value.isFinite() } }
}

private fun startAdvice(
    start: StartWithResult, review: JumpReview, ratings: List<DailyWellbeing>,
    sessions: List<TrainingWithExercises>, today: Long
): CorrectionAdvice? {
    val reference = review.potential ?: return null
    val percent = review.realization ?: return null
    if (review.days < 2 || percent > 100.0 - PrepAnalysis.NOTABLE_PERCENT) return null
    val competition = start.competition
    val (attempt, feet) = competition.boardAtBestStage(today) ?: return null
    val fouls = feet.count { it > 0 }
    val short = feet.count { it <= -RunUpTarget.TOLERANCE }
    val day = startOfDay(start.resultDate)
    val before = minOf(day, competition.performanceDates().minOrNull() ?: day)
    val mood = ratings.firstOrNull { it.day == day }?.mental?.takeIf { it in 1..5 }
    val priorMood = ratings.filter { it.day in offsetDate(before, -30) until before }
        .mapNotNull { it.mental?.takeIf { score -> score in 1..5 }?.toDouble() }
        .takeIf { it.size >= 3 }?.correctionMedian()
    fun week(end: Long) = sessions.filter {
        it.training.date in offsetDate(end, -7) until end && it.training.phaseAt(end - 1) == TrainingPhase.DONE
    }
    val previous = week(offsetDate(before, -7))
    val last = week(before)
    val facts = buildList {
        add("Ориентир до старта" to metres(reference))
        add("Результат" to metres(start.result))
        add("Разница" to ("−" + metres(reference - start.result)))
        add("Реализация" to (decimal(percent) + " %"))
        if (feet.isNotEmpty()) add("Заступы / отметки" to (fouls.toString() + " из " + feet.size))
        if (short > 0) add("Недоступ от ¼ стопы" to (short.toString() + " из " + feet.size))
        if (mood != null && priorMood != null) add("Настроение до старта и в день выступления" to
            (decimal(priorMood) + " → " + mood + " из 5"))
        if (previous.isNotEmpty() && last.isNotEmpty()) add("Занятия за предпоследнюю и последнюю недели" to
            (previous.size.toString() + " → " + last.size))
    }
    val frequentFouls = feet.size >= 3 && fouls * 3 >= feet.size
    val frequentShorts = feet.size >= 3 && short * 2 > feet.size
    val lowMood = mood != null && priorMood != null && mood <= priorMood - 1
    val moreSessions = previous.isNotEmpty() && last.size > previous.size
    val (why, action) = when {
        frequentFouls ->
            "Заступы ($fouls из ${feet.size}) могли ограничить число зачётных попыток." to
                "Сравните на видео последние шаги при заступе и при точном попадании. Отметьте различия в дневнике."
        frequentShorts ->
            "Недоступы от ¼ стопы ($short из ${feet.size}) могли сократить зачётную дальность." to
                "Снимите сбоку три разбега в соревновательном ритме. Сравните постановку стопы с удачным прыжком на тренировке."
        lowMood ->
            "Настроение в день выступления ниже обычного ($mood из 5). По оценке нельзя определить, повлияло ли это на прыжок." to
                "Сравните заметки о разминке и ожидании на двух стартах. В следующий раз отметьте настроение перед первой попыткой."
        moreSessions ->
            "Число занятий за неделю выросло с ${previous.size} до ${last.size}. Перед стартом могло не хватить отдыха." to
                "Сравните с тренером последние семь дней перед этим и удачным стартом. Проверьте интервал от тяжёлой тренировки до выступления."
        else -> "По доступным записям причину разницы определить нельзя." to
            "Сравните видео двух лучших прыжков на тренировке и на старте. Проверьте последние три шага и переход к шагу."
    }
    // При нескольких сигналах меняем за один раз только одно условие.
    val additional = when {
        (frequentFouls || frequentShorts) && lowMood ->
            "Настроение в день старта ниже обычного ($mood из 5). Связь с результатом пока неясна."
        (frequentFouls || frequentShorts || lowMood) && moreSessions ->
            "Число занятий за неделю выросло с ${previous.size} до ${last.size}. Могло не хватить отдыха."
        else -> null
    }
    val stage = if (!competition.hasQualification) "" else if (attempt.qualification) " · Квалификация" else " · Финал"
    return CorrectionAdvice(
        title = "Реализация на старте",
        context = competition.name + stage + " · " + dayText(day),
        facts = facts,
        hypothesis = listOfNotNull(why, additional).joinToString("\n"),
        effect = "На старте ${metres(start.result)}. Это на ${metres(reference - start.result)} меньше тренировочного ориентира ${metres(reference)}.",
        action = action,
        check = "Сравните реализацию на следующем старте с ${decimal(percent)} %. Ориентир — среднее трёх лучших прыжков с полного разбега за 30 дней до выступления.",
        target = CorrectionPlan(START_REALIZATION, "Реализация на старте", "%", false, percent, today, ""),
        competitionId = competition.id
    )
}

private fun exerciseAdvice(
    signal: CorrectionSignal, matchingLoad: Pair<Double, Double>?, period: String
): CorrectionAdvice {
    val plan = signal.plan
    val before = preparationValue(requireNotNull(signal.previous), plan.unit)
    val goal = "$before ${plan.unit}"
    val heavier = matchingLoad != null && loadGrew(matchingLoad.first, matchingLoad.second)
    val facts = buildList {
        add(signal.fact())
        if (matchingLoad != null) add("Тоннаж" to (formatNumber(matchingLoad.first) + " → " +
            formatNumber(matchingLoad.second) + " кг"))
    }
    val (why, action) = when {
        heavier -> "Тоннаж вырос. К тяжёлым подходам могла накопиться усталость." to
            "Сравните, сколько работы было до тяжёлого подхода в оба дня. В плановый день запишите порядок подходов и паузы."
        signal.isSprint() -> "На время могли повлиять неполный отдых или смена хронометража." to
            "Повторите два отрезка с полным отдыхом. Сохраните старт, покрытие и способ замера."
        signal.isJump() -> "Могли отличаться условия отталкивания. По одной дальности причину не определить." to
            "После привычной разминки сделайте три прыжка. Снимите отталкивание сбоку и сравните с удачной попыткой."
        plan.unit == "кг" -> "Перед тяжёлым подходом могло не хватить отдыха." to
            "На плановой проверке сохраните порядок упражнений и паузы. Запишите вес лучшего подхода."
        else -> "Могли измениться условия или степень усталости к началу упражнения." to
            "Повторите упражнение после привычной разминки на том же этапе тренировки. Запишите условия и результат."
    }
    val change = when {
        signal.isSprint() -> "Время выросло"
        signal.isJump() -> "Дальность снизилась"
        plan.unit == "кг" -> "Максимум снизился"
        else -> "Результат снизился"
    }
    return CorrectionAdvice(
        title = plan.title, context = period, facts = facts, hypothesis = why,
        effect = "$change с $before до ${preparationValue(plan.baseline, plan.unit)} ${plan.unit}.",
        action = action,
        check = "Сравните медиану лучших результатов за три дня с прежним уровнем — $goal.",
        target = plan
    )
}

internal fun correctionAdvice(
    signals: List<CorrectionSignal>, recentSeries: List<BoardSeries>, loads: Map<String, Pair<Double, Double>>,
    completed: CorrectionLoad, sessions: List<TrainingWithExercises>,
    start: StartWithResult?, review: JumpReview?,
    ratings: List<DailyWellbeing>, today: Long
): List<CorrectionAdvice> = buildList<CorrectionAdvice> {
    val first = offsetDate(today, -29)
    val period = dayText(first) + " — " + dayText(today)
    val declining = signals.filter { it.attention && it.previous != null && it.isExercise() }
    val state = signals.filter { it.attention && it.plan.id.startsWith("wellbeing:") }
    val load = loadFacts(completed, loads)
    val recovery = state.minByOrNull { it.plan.baseline }
    val gain = signals.firstOrNull { it.plan.id.startsWith(StrengthMode.MAXIMUM.prefix) && it.gained() }
    val transfer = declining.filter { it.isSprint() || it.isJump() }
    val speedTarget = transfer.firstOrNull { it.isSprint() } ?: transfer.firstOrNull()
    val checkRecovery = recovery != null || (load.isNotEmpty() && declining.size >= 2)
    val covered = mutableSetOf<String>()
    if (checkRecovery) {
        val target = recovery ?: declining.firstOrNull { it != speedTarget } ?: declining.first()
        val related = declining.filterNot { gain != null && it == speedTarget }
            .sortedByDescending { it == target }.take(if (recovery == null) 2 else 1)
        val symptoms = state.sortedByDescending { it == target } + related
        val why = when {
            load.isNotEmpty() -> {
                val (label, values) = load.first()
                "$label — $values. Между занятиями могло не хватить отдыха."
            }
            target.plan.id == "wellbeing:mental" -> "На настроение могли повлиять и нагрузка, и события вне тренировок. В записях недостаточно данных, чтобы их различить."
            else -> "Возможно, между занятиями было меньше времени на отдых. Одних оценок для вывода недостаточно."
        }
        add(CorrectionAdvice(
            title = "Восстановление",
            kind = IssueKind.RECOVERY,
            context = period,
            facts = load + symptoms.map { it.fact() },
            hypothesis = why,
            effect = symptoms.joinToString("\n") { it.effect() },
            action = when {
                load.isEmpty() && declining.isEmpty() ->
                    "Запишите, сколько спали и как чувствуете себя после разминки. Сравните оценки после дня отдыха."
                else -> "Сравните паузы между занятиями в эти периоды. На следующей тренировке запишите самочувствие до разминки и результат после неё."
            },
            check = if (recovery != null) "В следующие три дня с записями отмечайте состояние в одно время. Сравните оценки по шкале «${target.plan.title}»."
                else "Повторите «${target.plan.title}» в одинаковых условиях в три разных дня.",
            target = target.plan
        ))
        covered.addAll(related.map { it.plan.id })
    }
    recentSeries.forEach { series ->
        val tip = series.advice(today)
        if (tip != null) add(tip)
        else {
            val alerts = signals.filter { it.attention && (it.plan.id == "foul:" + series.name ||
                it.plan.id == "spread:" + series.name) }
            if (alerts.isNotEmpty()) add(CorrectionAdvice(
                title = "Повторяемость разбега",
                context = series.name + " · " + period,
                facts = alerts.map { it.fact() },
                hypothesis = "При разных стартовых отметках или разном ритме попадания могут отличаться. Последней серии недостаточно для переноса отметки.",
                effect = alerts.joinToString("\n") { it.effect() },
                action = "Оставьте отметку на месте. Запишите четыре разбега подряд с одинакового старта.",
                check = "Сравните долю заступов и разброс за следующие три дня с записями.",
                target = alerts.first().plan
            ))
        }
    }
    if (gain != null && speedTarget != null) {
        val target = speedTarget
        val goal = preparationValue(requireNotNull(target.previous), target.plan.unit) + " " + target.plan.unit
        val additional = signals.firstOrNull { other ->
            other != target && other.plan.id !in covered &&
                (if (target.isSprint()) other.isJump() else other.isSprint()) &&
                other.previous?.let { if (other.plan.lower) other.plan.baseline > it else other.plan.baseline < it } == true
        }
        val effects = listOfNotNull(target, additional)
        add(CorrectionAdvice(
            title = if (target.isSprint()) "Сила и скорость" else "Сила и прыжок",
            kind = IssueKind.TRANSFER,
            context = period,
            facts = listOf(gain.fact()) + effects.map { it.fact() },
            hypothesis = "${gain.plan.title} — ${gain.fact().second}. На результат могли повлиять порядок упражнений и паузы. По этим цифрам связь неясна.",
            effect = effects.joinToString("\n") { it.effect() },
            action = "Сравните дни, когда выполняли «${target.plan.title}» до и после силовой работы. В следующий раз отметьте порядок упражнений и отдых между попытками.",
            check = "Сравните три дня с прежним результатом. Ориентир — $goal.",
            target = target.plan
        ))
        covered.addAll(effects.map { it.plan.id })
    }
    if (start != null && review != null) startAdvice(start, review, ratings, sessions, today)?.let { add(it) }
    declining.filter { it.plan.id !in covered }.forEach {
        add(exerciseAdvice(it, loads[it.plan.id.baseExerciseId()], period))
    }
}
