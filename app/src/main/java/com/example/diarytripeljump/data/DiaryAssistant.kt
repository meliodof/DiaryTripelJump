package com.example.diarytripeljump.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** О чём вопрос: классы своей модели (research/assistant/dataset.py). */
enum class AssistantIntent(val key: String, val label: String) {
    FORECAST("FORECAST", "прогноз"),
    WEEK("WEEK", "итоги периода"),
    EXERCISE("EXERCISE", "упражнение"),
    RECORDS("RECORDS", "рекорды"),
    LINKS("LINKS", "что влияет на результат"),
    READY("READY", "готовность к старту"),
    LOAD("LOAD", "нагрузка"),
    HEALTH("HEALTH", "самочувствие по заметкам"),
    NEXT_START("NEXT_START", "ближайшие старты"),
    GOALS("GOALS", "цели"),
    ADVICE("ADVICE", "советы"),
    RUNUP("RUNUP", "разбег"),
    HELP("HELP", "помощь"),
    OTHER("OTHER", "не о дневнике");

    companion object {
        fun of(key: String): AssistantIntent? = entries.firstOrNull { it.key == key }
    }
}

/** Всё, по чему помощник отвечает: только данные дневника. [series] — показатели, как на графиках. */
data class AssistantInput(
    val records: List<RecordSummary>,
    val trainings: List<TrainingWithExercises>,
    val competitions: List<Competition>,
    val goals: List<ExerciseGoal>,
    val series: List<AnalyticsSeries> = emptyList(),
    val now: Long = System.currentTimeMillis()
)

/** Сообщение в чате помощника: вопрос пользователя или ответ. */
data class AssistantMessage(val id: Long, val fromUser: Boolean, val text: String, val answer: AssistantAnswer? = null)

/** Ответ: текст, как понят вопрос и с какой уверенностью, куда можно перейти. */
data class AssistantAnswer(
    val text: String,
    val intent: AssistantIntent?,
    val confidence: Double,
    val route: String? = null,
    val routeLabel: String? = null
)

/**
 * Помощник «Спросить дневник». Тип вопроса определяет своя модель (логистическая регрессия на буквенных
 * n-граммах, обучена на собственных примерах), ответ собирается только из данных дневника и аналитики подготовки
 * к старту ([PrepAnalysis]). Прогнозов и правил-советов нет: на вопросы о прогнозе, связях и готовности помощник
 * отвечает фактами — чем подготовка отличалась перед лучшим стартом. Генеративной модели нет — числа не выдумываются.
 */
object DiaryAssistant {
    private const val DAY = 86_400_000L
    private const val ROUTE_PREP = "analytics/preparation"
    private val model: LinearTextModel? by lazy { LinearTextModel.fromResource("/ai/intent_model.txt") }

    val examples = listOf(
        "Как я готовился к последнему старту?", "Итоги недели", "Как мой присед?", "Чем отличалась подготовка к лучшему старту?",
        "Готов ли я к старту?", "Не перегружаюсь ли я?", "Что в заметках?", "Как дела с целью?"
    )

    /** Тип вопроса и уверенность; ниже порога модели — null («не понял»). */
    fun classify(question: String): Pair<AssistantIntent?, Double> {
        val m = model ?: return null to 0.0
        val p = m.predict(question)
        val best = p.indices.maxBy { p[it] }
        val intent = AssistantIntent.of(m.classes[best])
        return (if (p[best] < m.threshold) null else intent) to p[best]
    }

    fun answer(question: String, input: AssistantInput): AssistantAnswer {
        val q = question.trim().take(500)
        if (q.isEmpty()) return AssistantAnswer(help(), AssistantIntent.HELP, 1.0)
        val (intent, conf) = classify(q)
        if (model == null) return AssistantAnswer("Модель помощника не загрузилась. Анализ подготовки — в разделе «Подготовка к старту».", null, 0.0)
        val text = when (intent) {
            null -> "Не уверен, что понял вопрос. " + help()
            AssistantIntent.FORECAST -> lastPreparation(input)
            AssistantIntent.WEEK -> period(q, input)
            AssistantIntent.EXERCISE -> exercise(q, input)
            AssistantIntent.RECORDS -> records(input)
            AssistantIntent.LINKS -> links(input)
            AssistantIntent.READY -> ready(input)
            AssistantIntent.LOAD -> load(input)
            AssistantIntent.HEALTH -> health(input)
            AssistantIntent.NEXT_START -> nextStarts(input)
            AssistantIntent.GOALS -> goals(input)
            AssistantIntent.ADVICE -> advice(input)
            AssistantIntent.RUNUP -> runUp(input)
            AssistantIntent.HELP -> help()
            AssistantIntent.OTHER -> "Я отвечаю только на вопросы о вашем дневнике и подготовке. " + help()
        }
        val (route, label) = when (intent) {
            AssistantIntent.RECORDS, AssistantIntent.EXERCISE, AssistantIntent.GOALS -> "records" to "Открыть рекорды"
            AssistantIntent.NEXT_START -> "competitions" to "Открыть старты"
            AssistantIntent.FORECAST, AssistantIntent.LINKS, AssistantIntent.READY, AssistantIntent.ADVICE -> ROUTE_PREP to "Открыть подготовку к старту"
            AssistantIntent.RUNUP -> "analytics/runup" to "Открыть попадания на разбеге"
            AssistantIntent.WEEK, AssistantIntent.LOAD, AssistantIntent.HEALTH -> "trainings" to "Открыть тренировки"
            else -> null to null
        }
        return AssistantAnswer(text, intent, conf, route, label)
    }

    // ---------------------------------------------------------------- ответы

    private fun help() = "Я отвечаю по данным вашего дневника. Можно спросить, например: " +
        examples.joinToString(", ") { "«$it»" } + "."

    /** Подготовка к последнему старту: результат, нагрузка и изменения показателей. */
    private fun lastPreparation(input: AssistantInput): String {
        val starts = PrepAnalysis.starts(input.competitions, input.now)
        val last = starts.firstOrNull()
            ?: return "Прогноз результата дневник не строит. Когда появится старт с результатом, я расскажу, что было в подготовке к нему."
        val p = PrepAnalysis.build(last, PrepAnalysis.DEFAULT_WEEKS, input.trainings, input.competitions, input.series)
        val sb = StringBuilder("Прогноз результата дневник не строит — смотрим на факты. ")
        sb.append("Последний старт «${last.competition.name}» (${date(last.competition.date)}): ${formatNumber(last.result)} м. ")
        sb.append("За ${p.weeks} недель до него — ${p.trainings} ${plural(p.trainings, "тренировка", "тренировки", "тренировок")}, объём ${p.volume} повторений")
        if (p.runUpAttempts > 0) sb.append(", разбег: попал ${p.runUpHits}, заступ ${p.runUpFouls}, недоступ ${p.runUpShorts}")
        sb.append(". ")
        val grew = p.metrics.filter { it.improved == true }.take(3)
        val fell = p.metrics.filter { it.improved == false }.take(2)
        if (grew.isNotEmpty()) sb.append("Выросли: ").append(grew.joinToString { "${it.title.lowercase()} (${formatNumber(it.start)} → ${formatNumber(it.end)} ${it.unit})" }).append(". ")
        if (fell.isNotEmpty()) sb.append("Снизились: ").append(fell.joinToString { "${it.title.lowercase()} (${formatNumber(it.start)} → ${formatNumber(it.end)} ${it.unit})" }).append(".")
        return sb.toString().trim()
    }

    /** Отличия подготовки [a] от подготовки к лучшему старту: что было перед лучшим результатом. */
    private fun differences(a: Preparation, best: Preparation, limit: Int = 3): String {
        val d = PrepAnalysis.compare(a, best).take(limit)
        return if (d.isEmpty()) "Заметных отличий от подготовки к лучшему старту «${best.start.competition.name}» нет."
        else "По сравнению с подготовкой к лучшему старту «${best.start.competition.name}» (${formatNumber(best.start.result)} м): " +
            d.joinToString(" ") { it.text }
    }
    private fun period(q: String, input: AssistantInput): String {
        val n = TextFeatures.normalize(q)
        val days = when {
            "месяц" in n -> 30
            Regex("(2|две|двух) недел").containsMatchIn(n) -> 14
            else -> 7
        }
        val to = input.now + 1
        val from = input.now - days * DAY
        val inRange = input.trainings.filter { it.training.date in from until to }
        val done = inRange.filter { it.training.phaseAt(input.now) == TrainingPhase.DONE }
        val skipped = inRange.count { countsAsSkip(it) }
        val minutes = done.sumOf { it.training.durationMinutes ?: 0 }
        val volume = PrepAnalysis.volume(input.trainings, from, to)
        val prevVolume = PrepAnalysis.volume(input.trainings, from - days * DAY, from)
        val starts = input.competitions.filter { it.date in from until to && it.status != CompetitionStatus.SKIPPED && it.status != CompetitionStatus.CANCELLED }
        val fresh = freshRecords(input, from)
        val what = if (days == 7) "За неделю" else "За $days дней"
        if (done.isEmpty() && starts.isEmpty()) return "$what тренировок и стартов в дневнике нет" + (if (skipped > 0) ", пропусков — $skipped." else ".")
        val parts = mutableListOf("$what ${done.size} ${plural(done.size, "тренировка", "тренировки", "тренировок")}")
        if (minutes > 0) parts[0] += " (${formatTrainingDuration(minutes)})"
        if (skipped > 0) parts += "пропусков — $skipped"
        if (volume > 0) {
            val change = if (prevVolume > 0) ((volume.toDouble() / prevVolume - 1) * 100).roundToInt() else null
            parts += "объём $volume повторений" + (change?.let { if (abs(it) < 10) ", как и раньше" else if (it > 0) ", на $it % больше, чем в прошлый период" else ", на ${-it} % меньше, чем в прошлый период" } ?: "")
        }
        if (starts.isNotEmpty()) parts += "старты: " + starts.joinToString { it.name }
        val text = StringBuilder(parts.joinToString("; ") + ".")
        if (fresh.isNotEmpty()) text.append(" Новые рекорды: ").append(fresh.take(3).joinToString { "${it.displayName} — ${formatRecordValue(it.best, it.unit)}" }).append(".")
        val tags = noteTags(input, from)
        if (tags.isNotEmpty()) text.append(" В заметках: ").append(tags.entries.joinToString { "${it.key.label} (${it.value.size})" }).append(".")
        return text.toString()
    }

    private fun exercise(q: String, input: AssistantInput): String {
        val rec = findRecord(q, input.records)
            ?: return "Не нашёл такое упражнение среди ваших результатов. Есть, например: " +
                input.records.filter { !it.isAnti }.sortedByDescending { it.points.size }.take(5).joinToString { it.displayName } + "."
        val pts = rec.points.sortedBy { it.date }
        val last = pts.lastOrNull()
        val sb = StringBuilder("${rec.displayName}: лучший результат ${formatRecordValue(rec.best, rec.unit)} (${date(rec.bestDate)})")
        if (last != null) sb.append(", последний — ${formatRecordValue(last.value, rec.unit)} (${date(last.date)})")
        sb.append(".")
        val recent = pts.filter { it.date >= input.now - 28 * DAY }.map { it.value }
        val before = pts.filter { it.date in (input.now - 56 * DAY) until (input.now - 28 * DAY) }.map { it.value }
        if (recent.isNotEmpty() && before.isNotEmpty()) {
            val a = if (rec.lowerIsBetter) recent.min() else recent.max()
            val b = if (rec.lowerIsBetter) before.min() else before.max()
            val diff = a - b
            val better = if (rec.lowerIsBetter) diff < 0 else diff > 0
            sb.append(
                when {
                    abs(diff) < 1e-9 || abs(diff) / abs(b) < 0.005 -> " За последние 4 недели — на том же уровне, что и в предыдущие 4."
                    better -> " За последние 4 недели лучше, чем в предыдущие 4, на ${formatRecordValue(abs(diff), rec.unit)}."
                    else -> " За последние 4 недели хуже, чем в предыдущие 4, на ${formatRecordValue(abs(diff), rec.unit)}."
                }
            )
        } else if (recent.isEmpty()) {
            sb.append(" За последние 4 недели результатов нет.")
        }

        return sb.toString()
    }

    private fun records(input: AssistantInput): String {
        val (comp, train) = RecordInsights.mainJumpSplit(input.records)
        val sb = StringBuilder()
        val main = listOfNotNull(comp, train).maxByOrNull { it.best }
        if (main != null) sb.append("Рекорд в тройном — ${formatRecordValue(main.best, main.unit)} (${date(main.bestDate)}). ")
        val fresh = freshRecords(input, input.now - 30 * DAY)
        if (fresh.isEmpty()) {
            val latest = input.records.filter { !it.isAnti }.maxByOrNull { it.bestDate }
            sb.append("За месяц новых рекордов нет")
            if (latest != null) sb.append("; последний — ${latest.displayName}, ${formatRecordValue(latest.best, latest.unit)} (${date(latest.bestDate)})")
            sb.append(".")
        } else {
            sb.append("За месяц ${fresh.size} ${plural(fresh.size, "новый рекорд", "новых рекорда", "новых рекордов")}: ")
            sb.append(fresh.take(5).joinToString { "${it.displayName} — ${formatRecordValue(it.best, it.unit)}" }).append(".")
        }
        return sb.toString().ifBlank { "Рекордов в дневнике пока нет." }
    }

    private fun links(input: AssistantInput): String {
        val starts = PrepAnalysis.starts(input.competitions, input.now)
        if (starts.size < 2) return "Чтобы увидеть, что связано с результатом, нужно хотя бы два старта с результатом: я сравню подготовку к ним."
        val last = starts.first()
        val best = starts.maxBy { it.result }
        val other = if (best.competition.id == last.competition.id) PrepAnalysis.bestOther(starts, best)!! else last
        val pb = PrepAnalysis.build(best, PrepAnalysis.DEFAULT_WEEKS, input.trainings, input.competitions, input.series)
        val po = PrepAnalysis.build(other, PrepAnalysis.DEFAULT_WEEKS, input.trainings, input.competitions, input.series)
        return differences(po, pb, 4) + " Совпадение не доказывает причину — это повод обсудить с тренером."
    }

    private fun ready(input: AssistantInput): String {
        val next = upcoming(input).firstOrNull() ?: return "Ближайших стартов в календаре нет. Добавьте старт — тогда сравню текущую подготовку с подготовкой к лучшему старту."
        val days = daysTo(next.date, input.now)
        val sb = StringBuilder("До старта «${next.name}» ${if (days == 0) "— сегодня" else "$days ${plural(days, "день", "дня", "дней")}"}. ")
        val best = PrepAnalysis.starts(input.competitions, input.now).maxByOrNull { it.result }
            ?: return sb.append("Прошедших стартов с результатом нет — сравнить текущую подготовку пока не с чем.").toString()
        // текущая подготовка — последние недели до сегодняшнего дня
        val current = PrepAnalysis.build(StartWithResult(next.copy(date = input.now), 0.0), PrepAnalysis.DEFAULT_WEEKS, input.trainings, input.competitions, input.series)
        val pb = PrepAnalysis.build(best, PrepAnalysis.DEFAULT_WEEKS, input.trainings, input.competitions, input.series)
        sb.append("За ${current.weeks} недель — ${current.trainings} ${plural(current.trainings, "тренировка", "тренировки", "тренировок")}. ")
        sb.append(differences(current, pb))
        return sb.toString().trim()
    }
    private fun load(input: AssistantInput): String {
        val now = input.now
        val week = PrepAnalysis.volume(input.trainings, now - 7 * DAY, now + 1)
        val before = (1..3).map { w -> PrepAnalysis.volume(input.trainings, now - (w + 1) * 7 * DAY, now - w * 7 * DAY) }
        val minutesWeek = input.trainings.filter { it.training.phaseAt(now) == TrainingPhase.DONE && it.training.date in (now - 7 * DAY)..now }.sumOf { it.training.durationMinutes ?: 0 }
        val minutesMonth = input.trainings.filter { it.training.phaseAt(now) == TrainingPhase.DONE && it.training.date in (now - 28 * DAY)..now }.sumOf { it.training.durationMinutes ?: 0 } / 4.0
        val sb = StringBuilder()
        if (week == 0 && minutesWeek == 0) sb.append("За неделю тренировок с объёмом нет. ")
        else {
            sb.append("За неделю $week повторений")
            if (before.any { it > 0 }) sb.append(" (в среднем раньше ${before.average().roundToInt()})")
            if (minutesWeek > 0) {
                sb.append(", время тренировок ${formatTrainingDuration(minutesWeek)}")
                if (minutesMonth > 0) sb.append(" при среднем ${formatTrainingDuration(minutesMonth.roundToInt())} в неделю за месяц")
            }
            sb.append(". ")
            val ratio = if (minutesMonth > 0) minutesWeek / minutesMonth else if (before.average() > 0) week / before.average() else 1.0
            sb.append(
                when {
                    ratio >= 1.5 -> "Нагрузка в полтора раза выше обычной. "
                    ratio <= 0.6 -> "Нагрузка заметно ниже обычной. "
                    else -> "Нагрузка в обычных пределах. "
                }
            )
        }

        return sb.toString().trim()
    }

    private fun health(input: AssistantInput): String {
        val from = input.now - 14 * DAY
        val notes = notesSince(input, from)
        if (notes.isEmpty()) return "За две недели заметок к тренировкам нет. Записывайте самочувствие — я подскажу, если появятся тревожные сигналы."
        if (!NoteTagger.available) return "Модель разбора заметок не загрузилась."
        val tagged = notes.map { it to NoteTagger.tags(it.second) }
        val counts = NoteTag.entries.associateWith { t -> tagged.filter { t in it.second } }.filterValues { it.isNotEmpty() }
        val sb = StringBuilder("За две недели ${notes.size} ${plural(notes.size, "заметка", "заметки", "заметок")}. ")
        if (counts.isEmpty()) sb.append("Ни боли, ни усталости, ни плохого сна в них не видно.")
        else {
            sb.append("В них: ").append(counts.entries.joinToString { "${it.key.label} — ${it.value.size}" }).append(". ")
            (counts[NoteTag.PAIN] ?: counts[NoteTag.ILLNESS])?.firstOrNull()?.first?.let { (d, text) ->
                sb.append("Например, ${date(d)}: «${text.take(60)}». ")
            }
            if (NoteTag.PAIN in counts || NoteTag.ILLNESS in counts) {
                sb.append("Стоит снизить прыжковую нагрузку; если боль или недомогание не проходят — к врачу. Это подсказка по заметкам, а не медицинская рекомендация.")
            } else if (NoteTag.FATIGUE in counts || NoteTag.SLEEP in counts) {
                sb.append("Усталость и плохой сон — повод добавить восстановление.")
            }
        }
        return sb.toString().trim()
    }

    private fun nextStarts(input: AssistantInput): String {
        val list = upcoming(input).take(3)
        if (list.isEmpty()) return "Ближайших стартов в календаре нет."
        val sb = StringBuilder("Ближайшие старты: ")
        sb.append(list.joinToString { c ->
            val d = daysTo(c.date, input.now)
            "«${c.name}» — ${date(c.date)}" + (c.city?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: "") +
                if (d == 0) " (сегодня)" else " (через $d ${plural(d, "день", "дня", "дней")})"
        }).append(".")
        return sb.toString()
    }

    private fun goals(input: AssistantInput): String {
        if (input.goals.isEmpty()) return "Целей пока нет. Цель ставится на карточке рекорда — тогда я покажу, сколько осталось."
        return input.goals.joinToString(" ") { g ->
            val rec = input.records.firstOrNull { it.key == g.recordKey }
            val now = rec?.let { formatRecordValue(it.best, it.unit) } ?: "нет результатов"
            val reached = rec != null && (if (rec.lowerIsBetter) rec.best <= g.targetValue else rec.best >= g.targetValue)
            val left = rec?.takeIf { !reached }?.let { formatRecordValue(abs(g.targetValue - it.best), it.unit) }
            "${g.displayName}: цель ${formatRecordValue(g.targetValue, g.unit)}" + (g.deadline?.let { " к ${date(it)}" } ?: "") +
                ", сейчас $now. " + when {
                    reached -> "Цель уже достигнута!"
                    left != null -> "Осталось $left."
                    else -> ""
                }
        }.trim()
    }

    private fun advice(input: AssistantInput): String {
        val starts = PrepAnalysis.starts(input.competitions, input.now)
        if (starts.size < 2) return "Советов по правилам в дневнике нет: выводы строятся из сравнения подготовок, а для этого нужно хотя бы два старта с результатом."
        return "Советов по правилам в дневнике нет — вместо них факты. " + links(input)
    }

    private fun runUp(input: AssistantInput): String {
        val from = input.now - 30 * DAY
        val shots = runUpShots(input.trainings, input.competitions).filter { it.date in from..input.now }
        if (shots.isEmpty()) return "За 30 дней попыток с отметкой разбега нет. Отмечайте попадание в брусок в упражнении «По разбегу», в тройном или на старте."
        val hits = shots.count { it.feet == 0.0 }; val fouls = shots.count { it.feet > 0 }; val shorts = shots.count { it.feet < 0 }
        val median = shots.map { it.feet }.sorted().let { s -> if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2 }
        val typical = when {
            median > 0 -> "обычно заступ на ${formatNumber(median)} ст."
            median < 0 -> "обычно недоступ ${formatNumber(-median)} ст."
            else -> "обычно в брусок"
        }
        return "За 30 дней ${shots.size} ${plural(shots.size, "попытка", "попытки", "попыток")} с отметкой: попал $hits, заступ $fouls, недоступ $shorts; $typical"
    }
    // ---------------------------------------------------------------- вспомогательное

    /** Упражнение, о котором спрашивают: совпадение слов вопроса с названием по началу слова (5 букв) и числам. */
    fun findRecord(question: String, records: List<RecordSummary>): RecordSummary? {
        val stop = setOf("как", "мой", "моя", "мои", "что", "мне", "мой", "какой", "какая", "прогресс", "рекорд",
            "результат", "растет", "покажи", "динамика", "лучший", "последний", "упражнении", "упражнение", "было", "дела")
        val qWords = TextFeatures.words(question).filter { it !in stop && (it.length >= 3 || it.any(Char::isDigit)) }
        if (qWords.isEmpty()) return null
        fun stem(w: String) = if (w.any(Char::isDigit)) w else w.take(5)
        val qStems = qWords.map(::stem).toSet()
        return records.filter { !it.isAnti }
            .map { r -> r to TextFeatures.words(r.displayName).map(::stem).toSet().intersect(qStems).size }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<RecordSummary, Int>> { it.second }.thenBy { it.first.points.size })
            ?.first
    }

    private fun freshRecords(input: AssistantInput, from: Long) =
        input.records.filter { !it.isAnti && it.bestDate >= from && it.bestDate <= input.now && it.history.size > 1 }.sortedByDescending { it.bestDate }

    private fun upcoming(input: AssistantInput) = input.competitions
        .filter { startOfDay(it.date) >= startOfDay(input.now) && it.status != CompetitionStatus.SKIPPED && it.status != CompetitionStatus.CANCELLED && it.status != CompetitionStatus.COMPLETED }
        .sortedBy { it.date }

    /** Заметки тренировок и упражнений с даты [from]: дата и текст. */
    private fun notesSince(input: AssistantInput, from: Long): List<Pair<Long, String>> =
        input.trainings.filter { it.training.date in from..input.now }.flatMap { t ->
            (listOfNotNull(t.training.notes) + t.exerciseResults.mapNotNull { it.notes })
                .filter { it.isNotBlank() }.map { t.training.date to it }
        }.sortedByDescending { it.first }

    private fun noteTags(input: AssistantInput, from: Long): Map<NoteTag, List<Pair<Long, String>>> {
        if (!NoteTagger.available) return emptyMap()
        val notes = notesSince(input, from)
        return NoteTag.entries.filter { it != NoteTag.TECHNIQUE }
            .associateWith { t -> notes.filter { t in NoteTagger.tags(it.second) } }
            .filterValues { it.isNotEmpty() }
    }

    private fun daysTo(date: Long, now: Long) = ((startOfDay(date) - startOfDay(now)) / DAY).toInt()

    private fun date(millis: Long) = SimpleDateFormat("d MMMM", Locale("ru")).format(Date(millis))

    fun plural(n: Int, one: String, few: String, many: String): String {
        val m10 = n % 10
        val m100 = n % 100
        return when {
            m10 == 1 && m100 != 11 -> one
            m10 in 2..4 && m100 !in 12..14 -> few
            else -> many
        }
    }
}
