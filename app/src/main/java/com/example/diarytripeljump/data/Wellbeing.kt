package com.example.diarytripeljump.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_wellbeing")
data class DailyWellbeing(
    @PrimaryKey val day: Long,
    val physical: Int?,
    val mental: Int?,
    val note: String? = null
)

@Dao
interface WellbeingDao {
    @Query("SELECT * FROM daily_wellbeing ORDER BY day DESC")
    fun observe(): Flow<List<DailyWellbeing>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entry: DailyWellbeing)

    @Query("DELETE FROM daily_wellbeing WHERE day = :day")
    suspend fun remove(day: Long)

    @Query("DELETE FROM daily_wellbeing")
    suspend fun clear()
}

fun wellbeingSeries(entries: List<DailyWellbeing>): List<AnalyticsSeries> {
    fun series(id: String, title: String, score: (DailyWellbeing) -> Int?): AnalyticsSeries? {
        val samples = entries.mapNotNull { row ->
            score(row)?.let { SeriesSample(row.day, listOf(it.toDouble())) }
        }.sortedBy { it.date }
        return if (samples.isEmpty()) null else AnalyticsSeries(id, title, "из 5", SeriesGroup.WELLBEING, false, samples)
    }
    return listOfNotNull(
        series("wellbeing:physical", "Физическое состояние") { it.physical },
        series("wellbeing:mental", "Психологическое состояние") { it.mental }
    )
}
