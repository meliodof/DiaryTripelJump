package com.example.diarytripeljump.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class DiaryPattern(val label: String) {
    NONE("Без узора"), DOTS("Точки"), TRACK("Беговые дорожки"), WAVES("Волны"), GRID("Сетка")
}

/** Настройки приложения, которые должны переживать перезапуск (хранятся в diary_prefs). */
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var hiddenHomeBlocks: Set<String>
        get() = prefs.getStringSet("hidden_home_blocks", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("hidden_home_blocks", value).apply()

    var backgroundPattern: DiaryPattern
        get() = DiaryPattern.entries.find { it.name == prefs.getString("background_pattern", null) } ?: DiaryPattern.NONE
        set(value) = prefs.edit().putString("background_pattern", value.name).apply()

    var isDarkTheme: Boolean
        get() = prefs.getBoolean(KEY_DARK_THEME, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_THEME, value).apply()

    /** Своя расцветка; null — стандартные цвета. */
    var customPalette: CustomPalette?
        get() = CustomPalette.decode(prefs.getString(KEY_PALETTE, null))
        set(value) = prefs.edit().putString(KEY_PALETTE, value?.encode()).apply()

    /** Выбранные показатели и оформление экрана визуализации. */
    var visualization: VisualizationConfig
        get() = VisualizationConfig.decode(prefs.getString(KEY_VISUALIZATION, null))
        set(value) = prefs.edit().putString(KEY_VISUALIZATION, value.encode()).apply()

    /** Обучение пройдено или пропущено: при следующем входе не показывается. */
    var tutorialSeen: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL, false)
        set(value) = prefs.edit().putBoolean(KEY_TUTORIAL, value).apply()

    /** Идёт обучение на демо-дневнике: переживает перезапуск экрана при переключении дневника. */
    var tutorialActive: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_ACTIVE, false)
        set(value) { prefs.edit().putBoolean(KEY_TUTORIAL_ACTIVE, value).commit() }

    var tutorialStep: Int
        get() = prefs.getInt(KEY_TUTORIAL_STEP, 0)
        set(value) = prefs.edit().putInt(KEY_TUTORIAL_STEP, value).apply()

    /** После обучения вернуться к своему дневнику: обучение запускали из него. */
    var tutorialReturnToOwn: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_RETURN, false)
        set(value) { prefs.edit().putBoolean(KEY_TUTORIAL_RETURN, value).commit() }

    /** Удалённые рекорды из тренировок: ключ и значение на момент удаления. */
    var hiddenRecords: Map<String, Double>
        get() = prefs.getString(KEY_HIDDEN, null).orEmpty().split("\u001E").mapNotNull { part ->
            val (key, value) = part.split("\u001F").takeIf { it.size == 2 } ?: return@mapNotNull null
            value.toDoubleOrNull()?.let { key to it }
        }.toMap()
        set(value) = prefs.edit().putString(KEY_HIDDEN, value.entries.joinToString("\u001E") { "${it.key}\u001F${it.value}" }).apply()

    private fun comparisonKey(demo: Boolean) = if (demo) "comparison_metrics_demo" else "comparison_metrics_own"

    // JSON preserves order and allows arbitrary punctuation in exercise identifiers.
    private fun readOrder(key: String): List<String>? {
        val saved = prefs.getString(key, null) ?: return null
        return runCatching {
            val array = org.json.JSONArray(saved)
            List(array.length()) { array.getString(it) }.distinct()
        }.getOrNull()
    }

    private fun saveOrder(key: String, ids: List<String>) {
        prefs.edit().putString(key, org.json.JSONArray(ids).toString()).apply()
    }

    var homeOrder: List<String>
        get() = readOrder("home_order").orEmpty()
        set(value) = saveOrder("home_order", value)

    fun comparisonMetrics(demo: Boolean): List<String>? =
        readOrder(comparisonKey(demo) + "_ordered") ?: prefs.getStringSet(comparisonKey(demo), null)?.sorted()

    fun saveComparisonMetrics(demo: Boolean, ids: List<String>) =
        saveOrder(comparisonKey(demo) + "_ordered", ids)

    private fun controlKey(demo: Boolean) = if (demo) "correction_demo" else "correction_own"

    private fun JSONObject.readPlan() = CorrectionPlan(
        getString("id"), getString("title"), getString("unit"), getBoolean("lower"),
        getDouble("baseline"), getLong("day"), getString("action"),
        optJSONObject("story")?.let {
            CorrectionStory(it.getString("context"), it.getString("hypothesis"),
                it.getString("effect"), it.getString("check"),
                it.optLong("seriesRowId").takeIf { id -> id > 0 },
                it.optLong("competitionId").takeIf { id -> id > 0 },
                IssueKind.entries.find { kind -> kind.name == it.optString("kind") })
        })

    private fun CorrectionPlan.toJson() = JSONObject()
        .put("id", id).put("title", title).put("unit", unit)
        .put("lower", lower).put("baseline", baseline).put("day", day).put("action", action)
        .put("story", story?.let {
            JSONObject().put("context", it.context).put("hypothesis", it.hypothesis)
                .put("effect", it.effect).put("check", it.check)
                .put("seriesRowId", it.seriesRowId).put("competitionId", it.competitionId)
                .put("kind", it.kind?.name)
        })

    internal fun correctionPlan(demo: Boolean): CorrectionPlan? {
        val saved = prefs.getString(controlKey(demo), null) ?: return null
        return runCatching { JSONObject(saved).readPlan() }.getOrNull()
    }

    internal fun saveCorrectionPlan(demo: Boolean, plan: CorrectionPlan?) {
        prefs.edit().putString(controlKey(demo), plan?.toJson()?.toString()).apply()
    }

    internal fun correctionIssues(demo: Boolean): Map<String, CorrectionIssue> {
        val saved = prefs.getString(controlKey(demo) + "_issues", null) ?: return emptyMap()
        val items = runCatching { JSONArray(saved) }.getOrNull() ?: return emptyMap()
        return buildMap {
            for (i in 0 until items.length()) {
                val json = items.optJSONObject(i) ?: continue
                val issue = runCatching {
                    val plan = json.getJSONObject("plan").readPlan()
                    CorrectionIssue(json.getString("title"), plan,
                        json.getLong("firstSeen"),
                        IssuePriority.entries.find { it.name == json.optString("priority") } ?: IssuePriority.NORMAL,
                        json.optBoolean("favorite"), json.optLong("closedOn").takeIf { !json.isNull("closedOn") },
                        json.optBoolean("reopened"),
                        json.optJSONArray("facts")?.let { facts ->
                            (0 until facts.length()).mapNotNull { index ->
                                val pair = facts.optJSONArray(index) ?: return@mapNotNull null
                                pair.optString(0) to pair.optString(1)
                            }
                        }.orEmpty())
                }.getOrNull() ?: continue
                put(issue.key, issue)
            }
        }
    }

    internal fun saveCorrectionIssues(demo: Boolean, issues: Collection<CorrectionIssue>) {
        val entries = JSONArray()
        for (issue in issues) {
            entries.put(JSONObject().put("title", issue.title).put("plan", issue.plan.toJson())
                .put("firstSeen", issue.firstSeen)
                .put("priority", issue.priority.name).put("favorite", issue.favorite)
                .put("closedOn", issue.closedOn).put("reopened", issue.reopened)
                .put("facts", JSONArray().apply {
                    issue.facts.forEach { (label, value) -> put(JSONArray().put(label).put(value)) }
                }))
        }
        prefs.edit().putString(controlKey(demo) + "_issues", entries.toString()).apply()
    }

    internal fun clearDemoCorrection() {
        prefs.edit().remove(controlKey(true)).remove(controlKey(true) + "_issues").apply()
    }

    private fun bestKey(demo: Boolean) = if (demo) "known_best_demo" else "known_best_own"

    fun readKnownBest(demo: Boolean): Map<String, Double> {
        val saved = prefs.getString(bestKey(demo), null) ?: return emptyMap()
        return runCatching {
            val json = org.json.JSONObject(saved)
            json.keys().asSequence().associateWith { json.getDouble(it) }
        }.getOrDefault(emptyMap())
    }

    fun writeKnownBest(demo: Boolean, best: Map<String, Double>) {
        prefs.edit().putString(bestKey(demo), org.json.JSONObject(best).toString()).apply()
    }

    /** Версия набора демо-данных, которым заполнена демо-база; при новой версии база создаётся заново. */
    var demoSeedVersion: Int
        get() = prefs.getInt(KEY_DEMO_SEED, 0)
        set(value) = prefs.edit().putInt(KEY_DEMO_SEED, value).apply()

    /** true — открыт демо-дневник (отдельная база), false — дневник пользователя. */
    var useDemoData: Boolean
        get() = prefs.getBoolean(KEY_DEMO, false)
        // commit, а не apply: сразу после записи процесс может быть перезапущен (восстановление копии)
        set(value) { prefs.edit().putBoolean(KEY_DEMO, value).commit() }

    companion object {
        const val FILE_NAME = "diary_prefs"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_DEMO = "use_demo_data"
        private const val KEY_PALETTE = "custom_palette"
        private const val KEY_VISUALIZATION = "visualization"
        private const val KEY_TUTORIAL = "tutorial_seen"
        private const val KEY_TUTORIAL_ACTIVE = "tutorial_active"
        private const val KEY_TUTORIAL_STEP = "tutorial_step"
        private const val KEY_TUTORIAL_RETURN = "tutorial_return"
        private const val KEY_HIDDEN = "hidden_records"
        private const val KEY_DEMO_SEED = "demo_seed_version"
    }
}
