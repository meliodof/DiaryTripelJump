package com.example.diarytripeljump.data

/** Сравниваем полные снимки. После исправления ошибочного рекорда порог тоже снижается. */
internal class RecordTracker(
    private var previous: Map<String, Double>,
    private val persist: (Map<String, Double>) -> Unit
) {
    private var initialized = false

    fun observe(records: List<RecordSummary>): RecordSummary? {
        if (!initialized && records.isEmpty()) return null
        val improved = if (initialized) RecordInsights.newRecord(previous, records) else null
        initialized = true
        val current = records.filterNot { it.isAnti }.associate { it.key to it.best }
        if (current != previous) {
            persist(current)
            previous = current
        }
        return improved
    }
}
