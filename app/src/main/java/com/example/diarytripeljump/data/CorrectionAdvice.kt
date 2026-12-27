package com.example.diarytripeljump.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

internal const val START_REALIZATION = "start:realization"

internal data class CorrectionAdvice(
    val title: String,
    val context: String,
    val facts: List<Pair<String, String>>,
    val hypothesis: String,
    val action: String,
    val check: String,
    val target: CorrectionPlan
) {
    val control get() = target.copy(action = action + "\n\n" + check)
}

private fun dayText(date: Long) = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(date))
private fun decimal(number: Double) = String.format(Locale("ru"), "%.1f", number)
private fun feet(number: Double) = String.format(Locale("ru"), "%.2f ст.", number)

internal data class BoardSeries(val day: Long, val name: String, val shots: List<RunUpShot>) {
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
    val moved = attempts.indexOfLast { (it.moveFeet ?: 0.0) != 0.0 || (it.moveCm ?: 0.0) != 0.0 }
    val shots = attempts.drop(moved + 1).mapNotNull { mark ->
        mark.boardFeet?.takeIf { it.isFinite() }?.let { RunUpShot(row.date, it, false) }
    }
    return BoardSeries(row.date, name, shots)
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
            add("При том же ритме" to ("Заступы " + board.fouls + " → " + preview.fouls +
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
        if (moveBack || moveCloser) "Проверить отметку разбега" else "Стабилизировать последние шаги",
        name + " · " + dayText(day), facts,
        when {
            moveBack -> "Стопа регулярно оказывается за линией при небольшом разбросе. Начало разбега может быть слишком близко к бруску."
            moveCloser -> "Стопа стабильно не доходит до линии. Возможно, исходная отметка слишком далеко от бруска."
            spread > 0.25 -> "Попадания заметно различаются. Причиной может быть переменный ритм последних шагов. Перенос отметки сам по себе разброс не уменьшит."
            else -> "По этой серии сдвиг на полстопы не даёт явного выигрыша. Проверьте повторяемость старта и ритм перед бруском."
        },
        when {
            moveBack -> "На тренировке попробуйте отнести начало разбега на 0,5 стопы от бруска. Сохраните число шагов и привычный ритм."
            moveCloser -> "На тренировке попробуйте поднести начало разбега на 0,5 стопы к бруску. Если появились заступы, верните прежнюю отметку."
            else -> "Оставьте отметку на месте. Сделайте серию с одинаковым стартом и снимите сбоку последние три шага. Проверьте, не приходится ли тянуться к бруску."
        },
        when {
            moveBack -> "Запишите 4 контрольных разбега. Сравните долю заступов и среднее расстояние до линии. Если недоступы выросли, вернитесь к исходной отметке."
            moveCloser -> "Запишите 4 разбега. Цель — меньшее расстояние до линии без новых заступов."
            else -> "Запишите 4 разбега с одной отметки. Сравните разброс с " + feet(spread) + " и убедитесь, что заступов не стало больше."
        }, plan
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
    sessions: List<TrainingWithExercises>, today: Long, loads: Map<String, Pair<Double, Double>>
): List<Pair<String, String>> = buildList {
    val middle = offsetDate(today, -14)
    val first = offsetDate(today, -29)
    val prior = sessions.filter { it.training.date in first until middle }
    val recent = sessions.filter { it.training.date >= middle }
    if (prior.isNotEmpty() && recent.isNotEmpty()) {
        if ((prior + recent).all { (it.training.durationMinutes ?: 0) > 0 }) {
            val a = prior.sumOf { it.training.durationMinutes ?: 0 }
            val b = recent.sumOf { it.training.durationMinutes ?: 0 }
            if (loadGrew(a.toDouble(), b.toDouble())) add("Время тренировок" to (a.toString() + " → " + b + " мин (+" + decimal((b - a) * 100.0 / a) + " %)"))
        } else if (recent.size > prior.size) {
            add("Занятия" to (prior.size.toString() + " → " + recent.size))
        }
    }
    val a = loads.values.sumOf { it.first }
    val b = loads.values.sumOf { it.second }
    if (loadGrew(a, b)) add("Тоннаж общих упражнений" to
        (formatNumber(a) + " → " + formatNumber(b) + " кг (+" + decimal((b - a) * 100 / a) + " %)"))
}

private fun startAdvice(
    start: StartWithResult, review: JumpReview, ratings: List<DailyWellbeing>,
    sessions: List<TrainingWithExercises>, today: Long
): CorrectionAdvice? {
    val reference = review.potential ?: return null
    val percent = review.realization ?: return null
    if (review.days < 2 || percent > 100.0 - PrepAnalysis.NOTABLE_PERCENT) return null
    val competition = start.competition
    val attempt = competition.datedAttempts(today).maxByOrNull { it.value } ?: return null
    val marks = RunUp.decode(if (attempt.qualification) competition.qualificationRunUpJson else competition.runUpJson)
    val feet = marks.mapNotNull { it.boardFeet?.takeIf { value -> value.isFinite() } }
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
    val (why, action) = when {
        feet.size >= 3 && fouls * 3 >= feet.size ->
            "Заступы оставили меньше зачётных попыток. Возможно, на соревновательной скорости меняется ритм разбега." to
                "Смоделируйте первые три попытки старта с обычными паузами. Запишите каждое попадание. Сравните разбег первой зачётной попытки и заступа."
        feet.size >= 3 && short * 2 > feet.size ->
            "На большинстве попыток осталось расстояние до линии. Возможна потеря части результата на отталкивании." to
                "Повторите три разбега в соревновательном ритме. Снимите последние шаги сбоку и сравните место постановки стопы с тренировочными попытками."
        mood != null && priorMood != null && mood <= priorMood - 1 ->
            "В день выступления оценка настроения была ниже обычной. Стоит проверить, как ожидание старта влияет на привычный ритм." to
                "На следующем контроле повторите соревновательную разминку, время ожидания и три попытки. Отметьте настроение перед первой попыткой."
        previous.isNotEmpty() && last.size > previous.size ->
            "В последнюю неделю занятий было больше. Возможно, перед выступлением не хватило времени на восстановление." to
                "С тренером сравните последние семь дней с подготовкой к удачному старту. Проверьте, где стояла последняя тяжёлая тренировка и сколько было отдыха."
        else -> "По одной разнице нельзя определить причину. Возможны отличия в разбеге, условиях или выполнении перехода от скачка к шагу." to
            "Сравните видео лучшего тренировочного и соревновательного прыжка. Проверьте попадание на брусок, последние три шага и переход от скачка к шагу."
    }
    val stage = if (!competition.hasQualification) "" else if (attempt.qualification) " · Квалификация" else " · Финал"
    return CorrectionAdvice("Реализация на старте", competition.name + stage + " · " + dayText(day),
        facts, why, action, "На следующем старте сравните реализацию с " + decimal(percent) +
            " %. Новый ориентир рассчитаем по тренировкам перед тем стартом.",
        CorrectionPlan(START_REALIZATION, "Реализация на старте", "%", false, percent, today, ""))
}

private fun exerciseAdvice(
    signal: CorrectionSignal, matchingLoad: Pair<Double, Double>?, period: String
): CorrectionAdvice {
    val plan = signal.plan
    val goal = preparationValue(requireNotNull(signal.previous), plan.unit) + " " + plan.unit
    val heavier = matchingLoad != null && loadGrew(matchingLoad.first, matchingLoad.second)
    val facts = buildList {
        add(signal.fact())
        if (matchingLoad != null) add("Тоннаж" to (formatNumber(matchingLoad.first) + " → " +
            formatNumber(matchingLoad.second) + " кг"))
    }
    val (why, action) = when {
        heavier -> "При росте объёма максимум снизился. Возможно, к тяжёлым подходам накопилась усталость." to
            "Обсудите с тренером сокращение одного объёмного подхода. Не добавляйте попытки на максимум вне плана. Сравните результат на следующей плановой проверке."
        signal.isSprint() -> "Время могло вырасти из-за неполного восстановления или смены способа замера." to
            "После обычного отдыха повторите тот же отрезок с одинаковым стартом, покрытием и хронометражем. Запишите две попытки с полным восстановлением."
        signal.isJump() -> "Мог измениться ритм отталкивания или качество выполнения на фоне усталости." to
            "После обычной разминки повторите три попытки в одинаковых условиях. Снимите сбоку опорную фазу и сравните с удачной попыткой."
        plan.unit == "кг" -> "На максимум влияют порядок упражнений и отдых перед подходом." to
            "На следующей плановой проверке сохраните порядок упражнений, амплитуду и паузы между подходами. Отдельно запишите вес лучшего подхода."
        else -> "Возможно, изменились условия выполнения или степень утомления к началу упражнения." to
            "На следующем занятии повторите упражнение в том же месте тренировки после привычной разминки. Запишите условия и лучший результат."
    }
    return CorrectionAdvice(plan.title, period, facts, why, action,
        "За три контрольных дня сравните медиану лучших результатов с первым отрезком. Ориентир — $goal.", plan)
}

internal fun correctionAdvice(
    signals: List<CorrectionSignal>, boardSeries: List<BoardSeries>, loads: Map<String, Pair<Double, Double>>,
    completed: List<TrainingWithExercises>, sessions: List<TrainingWithExercises>,
    start: StartWithResult?, review: JumpReview?,
    ratings: List<DailyWellbeing>, today: Long
): List<CorrectionAdvice> = buildList<CorrectionAdvice> {
    val first = offsetDate(today, -29)
    val period = dayText(first) + " — " + dayText(today) + " · первые и последние 15 дней"
    val declining = signals.filter { it.attention && it.previous != null && it.isExercise() }
    val state = signals.filter { it.attention && it.plan.id.startsWith("wellbeing:") }
    val load = loadFacts(completed, today, loads)
    val recovery = state.minByOrNull { it.plan.baseline }
    val gain = signals.firstOrNull { it.plan.id.startsWith(StrengthMode.MAXIMUM.prefix) && it.gained() }
    val transfer = declining.filter { it.isSprint() || it.isJump() }
    val speedTarget = transfer.firstOrNull { it.isSprint() } ?: transfer.firstOrNull()
    val checkRecovery = recovery != null || (load.isNotEmpty() && declining.size >= 2)
    if (checkRecovery) {
        val target = recovery ?: declining.firstOrNull { it != speedTarget } ?: declining.first()
        val facts = state.map { it.fact() } + load + declining.take(2).map { it.fact() }
        val why = when {
            load.isNotEmpty() -> "При возросшей нагрузке может не хватать отдыха между занятиями. Проверьте, как распределены тяжёлые дни."
            declining.isNotEmpty() -> "Оценки состояния и результаты упражнений дают повод проверить восстановление между тяжёлыми занятиями."
            else -> "Изменение самочувствия может быть связано со сном, стрессом или усталостью. По одной шкале источник определить нельзя."
        }
        add(CorrectionAdvice("Восстановление", period, facts, why,
            if (load.isEmpty() && declining.isEmpty())
                "Запишите продолжительность сна и ощущения после разминки. Если состояние остаётся низким, обсудите с тренером облегчение ближайшей тренировки."
            else "До следующей интенсивной работы обсудите с тренером замену тяжёлого блока на лёгкую техническую работу или дополнительный день отдыха.",
            if (recovery != null) "В следующие три дня с записями отмечайте состояние в одно и то же время. Проверьте, выросла ли оценка по шкале «" + target.plan.title + "»."
            else "После отдыха повторите контрольное упражнение «" + target.plan.title + "» в тех же условиях. Сравните три дня с исходным уровнем.",
            target.plan))
    }
    val recent = offsetDate(today, -14)
    boardSeries.filter { it.day >= recent }.groupBy { it.name }.values
        .map { it.last() }.sortedByDescending { it.day }.forEach { series ->
            val tip = series.advice(today)
            if (tip != null) add(tip)
            else {
                val alerts = signals.filter { it.attention && (it.plan.id == "foul:" + series.name ||
                    it.plan.id == "spread:" + series.name) }
                if (alerts.isNotEmpty()) add(CorrectionAdvice("Перепроверить разбег · " + series.name,
                    period, alerts.map { it.fact() },
                    "Есть отклонения по дням, но последняя серия не подтверждает устойчивый сдвиг отметки. На разброс могли повлиять изменения старта.",
                    "Оставьте отметку на месте. Запишите четыре разбега подряд с одинаковой длиной и привычным ритмом.",
                    "Сравните долю заступов и разброс. Не переносите отметку по среднему нескольких разных серий.",
                    alerts.first().plan))
            }
        }
    if (gain != null && speedTarget != null) {
        val target = speedTarget
        val goal = preparationValue(requireNotNull(target.previous), target.plan.unit) + " " + target.plan.unit
        val additional = signals.firstOrNull { other ->
            other != target && (if (target.isSprint()) other.isJump() else other.isSprint()) &&
                other.previous?.let { if (other.plan.lower) other.plan.baseline > it else other.plan.baseline < it } == true
        }
        add(CorrectionAdvice(if (target.isSprint()) "Сила растёт, скорость снизилась" else "Сила растёт, прыжок стал короче", period,
            listOfNotNull(gain.fact(), target.fact(), additional?.fact()),
            "Рост максимума пока не отразился на взрывной работе. Возможны усталость после силовой тренировки или недостаток скоростной работы.",
            if (checkRecovery) "Сначала проверьте восстановление. После отдыха выполните контрольное упражнение до силового блока и сравните с обычным порядком. Не увеличивайте нагрузку."
            else "По согласованию с тренером выполните контрольное упражнение до тяжёлой силовой работы. Сохраните объём и полностью отдыхайте между попытками.",
            "Повторите «" + target.plan.title + "» после отдыха. Ориентир для трёх контрольных дней — $goal.", target.plan))
    }
    if (start != null && review != null) startAdvice(start, review, ratings, sessions, today)?.let { add(it) }
    val covered = map { it.target.id }.toSet()
    declining.filter { it.plan.id !in covered }.forEach {
        add(exerciseAdvice(it, loads[it.plan.id.baseExerciseId()], period))
    }
}
