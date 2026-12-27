package com.example.diarytripeljump.data.analytics

import com.example.diarytripeljump.data.AnalyticsSeries
import com.example.diarytripeljump.data.ChartPoint
import com.example.diarytripeljump.data.startOfDay
import java.util.TimeZone
import com.example.diarytripeljump.data.PrepAnalysis
import com.example.diarytripeljump.data.SeriesSample
import com.example.diarytripeljump.data.isVolumeSeries

internal data class MetricDetails(
    val entries: List<SeriesSample>,
    val trend: List<Double>,
    val total: Double?,
    val average: Double?,
    val count: Int
)

/** Текущий ряд уже есть на графике. Варианты с разной обувью имеют разные ключи. */
internal fun AnalyticsSeries.jumpOverlayOptions(available: List<AnalyticsSeries>): List<AnalyticsSeries> =
    available.filter { it.id != id && PrepAnalysis.jumpSource(it) != null }.distinctBy { it.id }

internal fun AnalyticsSeries.detailsFor(from: Long, endExclusive: Long): MetricDetails {
    val entries = samples.filter { it.date in from until endExclusive && it.values.isNotEmpty() }.sortedBy { it.date }
    val trend = entries.map { sample ->
        when {
            id.isVolumeSeries() -> sample.values.sum()
            lowerIsBetter -> sample.values.min()
            else -> sample.values.max()
        }
    }
    val count = entries.sumOf { it.values.size }
    val average = when {
        count == 0 -> null
        id.isVolumeSeries() -> trend.average()
        else -> entries.sumOf { it.values.sum() } / count
    }
    return MetricDetails(entries, trend, PrepAnalysis.bestInPeriod(this, from, endExclusive), average, count)
}

/** Одна точка на календарный день. Пропуски остаются промежутками на оси времени. */
internal fun AnalyticsSeries.dailyPoints(from: Long, to: Long, relative: Boolean): List<ChartPoint> {
    val zone = TimeZone.getDefault()
    fun localDay(t: Long) = Math.floorDiv(t + zone.getOffset(t), 86_400_000L)
    return samples.asSequence().filter { it.date in from until to && it.values.isNotEmpty() }
        .groupBy { startOfDay(it.date) }.toSortedMap().map { (date, entries) ->
            val values = entries.flatMap { it.values }
            val value = when {
                id.isVolumeSeries() -> values.sum()
                lowerIsBetter -> values.min()
                else -> values.max()
            }
            ChartPoint(if (relative) localDay(date) - localDay(from) + 1 else date, value, value)
        }
}
