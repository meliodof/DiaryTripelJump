package com.example.diarytripeljump

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.diarytripeljump.data.TripleJumpDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Проверяет, что миграции сохраняют данные и дают схему, совпадающую с экспортированной в app/schemas. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        TripleJumpDatabase::class.java
    )

    @Test
    fun migrate28To29_keepsCompetitionAndAddsOptionalSchedule() {
        helper.createDatabase(dbName, 28).apply {
            execSQL("INSERT INTO competitions (id, name, date, eventTime, hasQualification, didNotQualifyForFinal, eventType, status, qualifiedForFinal, attemptsJson) VALUES (1, 'Первенство', 1000, '14:30', 0, 0, 'Тройной прыжок', 'COMPLETED', 1, '14.20')")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 29, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT name, date, eventTime, attemptsJson, periodStartDate, periodEndDate, qualificationDate, qualificationTime, finalDate, finalTime FROM competitions WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Первенство", c.getString(0))
            assertEquals(1000L, c.getLong(1))
            assertEquals("14:30", c.getString(2))
            assertEquals("14.20", c.getString(3))
            for (column in 4..9) assertTrue(c.isNull(column))
        }
        db.execSQL("UPDATE competitions SET periodStartDate=1000, periodEndDate=3000, qualificationDate=1000, qualificationTime='09:00', finalDate=2000, finalTime='16:00' WHERE id=1")
        db.query("SELECT qualificationTime, finalDate FROM competitions WHERE id=1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("09:00", c.getString(0))
            assertEquals(2000L, c.getLong(1))
        }
        db.close()
    }

    @Test
    fun migrate15To16_keepsExerciseResults() {
        helper.createDatabase(dbName, 15).apply {
            execSQL("INSERT INTO training_sessions (id, date, trainingType, isSkipped) VALUES (1, 1000, 'HYBRID', 0)")
            execSQL(
                "INSERT INTO exercise_results (id, exerciseId, exerciseName, trainingSessionId, date, result, resultUnit, stage, isSingleLeg) " +
                    "VALUES (1, 1, 'Присед', 1, 1000, 120.0, 'KG', 'MAIN', 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 16, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT result, inSpikes FROM exercise_results WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(120.0, c.getDouble(0), 1e-9)
            assertEquals(0, c.getInt(1))
        }
    }

    @Test
    fun migrate16To17_keepsExercisesAndProfile() {
        helper.createDatabase(dbName, 16).apply {
            execSQL(
                "INSERT INTO exercises (id, name, categoryColorHex, defaultUnit, isSingleLeg, isFavorite) " +
                    "VALUES (1, 'Присед', '#1E4D3B', 'KG', 0, 1)"
            )
            execSQL("INSERT INTO athlete_profile (id, firstName) VALUES (1, 'Иван')")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 17, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT name, isFavorite, inSpikes FROM exercises WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Присед", c.getString(0))
            assertEquals(1, c.getInt(1))
            assertEquals(0, c.getInt(2))
        }
        db.query("SELECT firstName, gender FROM athlete_profile WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Иван", c.getString(0))
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun migrate27To28_tripleJumpBecomesCategory() {
        helper.createDatabase(dbName, 27).apply {
            execSQL("INSERT INTO exercises (id, name, categoryColorHex, defaultUnit, isSingleLeg, isFavorite, inSpikes) VALUES (1, 'Тройной прыжок с 6 шагов', '#1E4D3B', 'M', 0, 0, 1)")
            execSQL("INSERT INTO exercises (id, name, categoryColorHex, defaultUnit, isSingleLeg, isFavorite, inSpikes) VALUES (2, 'Тройной прыжок с полного разбега', '#1E4D3B', 'M', 0, 0, 1)")
            execSQL("INSERT INTO exercises (id, name, categoryColorHex, defaultUnit, isSingleLeg, isFavorite, inSpikes) VALUES (3, 'Присед', '#1E4D3B', 'KG', 0, 0, 0)")
            execSQL("INSERT INTO exercise_complexes (id, name, createdAt) VALUES (1, 'Техника', 0)")
            execSQL("INSERT INTO complex_exercises (id, complexId, exerciseId, position) VALUES (1, 1, 1, 0)")
            execSQL("INSERT INTO training_sessions (id, date, trainingType, isSkipped) VALUES (1, 1000, 'JUMP', 0)")
            execSQL(
                "INSERT INTO exercise_results (id, exerciseId, exerciseName, trainingSessionId, date, result, resultUnit, stage, isSingleLeg, inSpikes, isTimed) " +
                    "VALUES (1, 2, 'Тройной прыжок с полного разбега', 1, 1000, 14.5, 'M', 'MAIN', 0, 1, 0)"
            )
            execSQL(
                "INSERT INTO exercise_goals (recordKey, name, displayName, unit, targetValue, lowerIsBetter, createdAt) " +
                    "VALUES ('ex|тройной прыжок с полного разбега|BOTH|M|spikes', 'Тройной прыжок с полного разбега', 'Тройной прыжок с полного разбега', 'M', 15.0, 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 28, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        // старые упражнения удалены из каталога, присед на месте; комплекс получил вариант «с короткого в шиповках»
        db.query("SELECT name, inSpikes FROM exercises ORDER BY id").use { c ->
            val rows = mutableListOf<Pair<String, Int>>()
            while (c.moveToNext()) rows += c.getString(0) to c.getInt(1)
            assertEquals(listOf("Присед" to 0, "Тройной с короткого разбега" to 1), rows)
        }
        db.query("SELECT e.name FROM complex_exercises ce JOIN exercises e ON e.id = ce.exerciseId").use { c ->
            c.moveToFirst(); assertEquals("Тройной с короткого разбега", c.getString(0))
        }
        // результат остался в той же тренировке с тем же значением
        db.query("SELECT exerciseName, trainingSessionId, result, inSpikes FROM exercise_results WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Тройной с полного разбега", c.getString(0))
            assertEquals(1L, c.getLong(1))
            assertEquals(14.5, c.getDouble(2), 1e-9)
            assertEquals(0, c.getInt(3))
        }
        db.query("SELECT recordKey, name FROM exercise_goals").use { c ->
            c.moveToFirst()
            assertEquals("ex|тройной с полного разбега|BOTH|M", c.getString(0))
            assertEquals("Тройной с полного разбега", c.getString(1))
        }
    }

    @Test
    fun migrate24To25_clearsPlaceholderDuration() {
        helper.createDatabase(dbName, 24).apply {
            // заглушка 60 минут из старых версий и настоящая длительность из демо-данных
            execSQL("INSERT INTO training_sessions (id, date, trainingType, durationMinutes, isSkipped) VALUES (1, 1000, 'STRENGTH', 60, 0)")
            execSQL("INSERT INTO training_sessions (id, date, trainingType, durationMinutes, isSkipped) VALUES (2, 2000, 'STRENGTH', 90, 0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 25, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT durationMinutes FROM training_sessions ORDER BY id").use { c ->
            c.moveToFirst()
            assertTrue(c.isNull(0))
            c.moveToNext()
            assertEquals(90, c.getInt(0))
        }
    }

    @Test
    fun migrate23To24_profileBecomesFirstMeasurement() {
        helper.createDatabase(dbName, 23).apply {
            execSQL("INSERT INTO athlete_profile (id, firstName, lastName, height, weight) VALUES (1, 'Антон', 'Ларин', 187.0, 77.0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 24, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT heightCm, weightKg FROM body_measurements").use { c ->
            c.moveToFirst()
            assertEquals(187.0, c.getDouble(0), 1e-9)
            assertEquals(77.0, c.getDouble(1), 1e-9)
        }
    }

    @Test
    fun migrate22To23_keepsInventoryAndResults() {
        helper.createDatabase(dbName, 22).apply {
            execSQL("INSERT INTO inventory_items (id, name, unit) VALUES (1, 'Барьер', 'CM')")
            execSQL("INSERT INTO training_sessions (id, date, trainingType, isSkipped) VALUES (1, 1000, 'HYBRID', 0)")
            execSQL(
                "INSERT INTO exercise_results (id, exerciseId, exerciseName, trainingSessionId, date, result, resultUnit, stage, isSingleLeg, inSpikes) " +
                    "VALUES (1, 1, 'Присед', 1, 1000, 120.0, 'KG', 'MAIN', 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 23, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT name, unit FROM inventory_items WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Барьер", c.getString(0))
            assertEquals("CM", c.getString(1))
        }
        db.query("SELECT result, isTimed FROM exercise_results WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(120.0, c.getDouble(0), 1e-9)
            assertEquals(0, c.getInt(1))
        }
    }

    @Test
    fun migrate21To22_keepsExerciseResults() {
        helper.createDatabase(dbName, 21).apply {
            execSQL("INSERT INTO training_sessions (id, date, trainingType, isSkipped) VALUES (1, 1000, 'HYBRID', 0)")
            execSQL(
                "INSERT INTO exercise_results (id, exerciseId, exerciseName, trainingSessionId, date, result, resultUnit, stage, isSingleLeg, inSpikes) " +
                    "VALUES (1, 1, 'Присед', 1, 1000, 120.0, 'KG', 'MAIN', 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 22, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT result, repsPerSetJson FROM exercise_results WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals(120.0, c.getDouble(0), 1e-9)
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun migrate20To21_keepsExercises() {
        helper.createDatabase(dbName, 20).apply {
            execSQL(
                "INSERT INTO exercises (id, name, categoryColorHex, defaultUnit, isSingleLeg, isFavorite, inSpikes) " +
                    "VALUES (1, 'Метание', '#1E4D3B', 'M', 0, 0, 1)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 21, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT name, inSpikes, titleLayout FROM exercises WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Метание", c.getString(0))
            assertEquals(1, c.getInt(1))
            assertTrue(c.isNull(2))
        }
    }

    @Test
    fun migrate19To20_oldCompetitionsCountAsReachedFinal() {
        helper.createDatabase(dbName, 19).apply {
            execSQL(
                "INSERT INTO competitions (id, name, date, hasQualification, didNotQualifyForFinal, eventType, status) " +
                    "VALUES (1, 'Первенство', 1000, 1, 0, 'Тройной прыжок', 'UPCOMING')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 20, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT name, qualifiedForFinal, qualificationAttemptsJson FROM competitions WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Первенство", c.getString(0))
            assertEquals(1, c.getInt(1))
            assertTrue(c.isNull(2))
        }
    }

    @Test
    fun migrate18To19_keepsCompetitionsAndResetsRunUpCategory() {
        helper.createDatabase(dbName, 18).apply {
            execSQL(
                "INSERT INTO exercises (id, name, categoryName, categoryColorHex, defaultUnit, isSingleLeg, isFavorite, inSpikes) " +
                    "VALUES (1, 'По разбегу', 'Упражнение на разбег', '#1E4D3B', 'CM', 0, 0, 0)"
            )
            execSQL(
                "INSERT INTO competitions (id, name, date, hasQualification, didNotQualifyForFinal, eventType, status) " +
                    "VALUES (1, 'Первенство', 1000, 0, 0, 'Тройной прыжок', 'UPCOMING')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 19, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT categoryName FROM exercises WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Прыжковое упражнение", c.getString(0))
        }
        db.query("SELECT name, runUpJson FROM competitions WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Первенство", c.getString(0))
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun migrate17To18_keepsProfileAndRecordOverrides() {
        helper.createDatabase(dbName, 17).apply {
            execSQL("INSERT INTO athlete_profile (id, firstName) VALUES (1, 'Иван')")
            execSQL(
                "INSERT INTO record_overrides (recordKey, baseBest, value, date, isIndoor) " +
                    "VALUES ('ex|присед|BOTH|KG', 100.0, 102.5, 1000, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 18, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT firstName, sportRank, leadingLeg FROM athlete_profile WHERE id = 1").use { c ->
            c.moveToFirst()
            assertEquals("Иван", c.getString(0))
            assertTrue(c.isNull(1))
            assertTrue(c.isNull(2))
        }
        db.query("SELECT value, eventName FROM record_overrides").use { c ->
            c.moveToFirst()
            assertEquals(102.5, c.getDouble(0), 1e-9)
            assertTrue(c.isNull(1))
        }
    }

    @Test fun migrate30To31PreservesKindOrderAndCorrectsHurdleDrill() {
        helper.createDatabase(dbName, 30).apply {
            execSQL("""INSERT INTO exercises
                (id, name, categoryName, categoryColorHex, defaultUnit, isSingleLeg, isFavorite, inSpikes)
                VALUES (1, 'Прыжки через барьеры через шаг', 'Силовое упражнение', '#112233', 'M', 0, 0, 0),
                       (2, 'Прыжки', 'Виды: Силовое упражнение · Прыжковое упражнение', '#112233', 'M', 0, 1, 0)""")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 31, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("SELECT kind FROM exercise_kinds ORDER BY exerciseId, position").use { cursor ->
            val kinds = mutableListOf<String>()
            while (cursor.moveToNext()) kinds.add(cursor.getString(0))
            assertEquals(listOf("Прыжковое упражнение", "Упражнение на технику тройного прыжка",
                "Силовое упражнение", "Прыжковое упражнение"), kinds)
        }
        db.close()
    }

    @Test fun migrate33To34PreservesUnclassifiedWork() {
        helper.createDatabase(dbName, 33).apply {
            execSQL("INSERT INTO training_sessions(id,date,trainingType,isSkipped) VALUES (1,100,'STRENGTH',0)")
            execSQL("""INSERT INTO exercise_results
                (exerciseId,exerciseName,trainingSessionId,date,result,resultUnit,stage,isSingleLeg,inSpikes,isTimed)
                VALUES (1,'Рывок',1,100,60,'KG','MAIN',0,0,0)""")
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 34, true, *TripleJumpDatabase.ALL_MIGRATIONS)
        db.query("""SELECT t.customName, r.strengthMode, r.result FROM training_sessions t
            JOIN exercise_results r ON t.id = r.trainingSessionId""").use {
            assertTrue(it.moveToFirst())
            assertTrue(it.isNull(0))
            assertTrue(it.isNull(1))
            assertEquals(60.0, it.getDouble(2), 1e-9)
        }
        db.close()
    }
}
