package com.example.diarytripeljump

import com.example.diarytripeljump.presentation.ExerciseResultInput
import com.example.diarytripeljump.presentation.TrainingResultWriter

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.diarytripeljump.data.DiaryBackup
import com.example.diarytripeljump.data.TripleJumpDatabase
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.example.diarytripeljump.data.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiaryStorageTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun opensVersion29WithRoomAndKeepsTraining() {
        val file = File.createTempFile("migration-", ".db", context.cacheDir)
        try {
            val path = "${TripleJumpDatabase::class.java.name}/29.json"
            val schema = instrumentation.context.assets.open(path).bufferedReader().use {
                JSONObject(it.readText()).getJSONObject("database")
            }
            SQLiteDatabase.openOrCreateDatabase(file, null).use { sqlite ->
                val entities = schema.getJSONArray("entities")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    val table = entity.getString("tableName")
                    fun create(sql: String) = sqlite.execSQL(sql.replace("\${TABLE_NAME}", table))
                    create(entity.getString("createSql"))
                    val indexes = entity.optJSONArray("indices")
                    for (position in 0 until (indexes?.length() ?: 0)) {
                        create(checkNotNull(indexes).getJSONObject(position).getString("createSql"))
                    }
                }
                val setup = schema.getJSONArray("setupQueries")
                for (index in 0 until setup.length()) sqlite.execSQL(setup.getString(index))
                sqlite.execSQL("INSERT INTO training_sessions (id,date,trainingType,isSkipped,notes) VALUES (1,1000,'HYBRID',0,'before migration')")
                sqlite.version = 29
            }
            withDatabase(file) { room ->
                val sqlite = room.openHelper.writableDatabase
                assertEquals(TripleJumpDatabase.CURRENT_VERSION, sqlite.version)
                sqlite.query("SELECT notes, completed FROM training_sessions WHERE id=1").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("before migration", cursor.getString(0))
                    assertTrue(cursor.isNull(1))
                }
                sqlite.query("SELECT sessionPosition FROM exercise_results").close()
            }
        } finally {
            SQLiteDatabase.deleteDatabase(file)
        }
    }

    @Test
    fun restoresBackupAndDropsLaterControlRecord() = runBlocking {
        val directory = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "backup-").toFile()
        val file = File(directory, TripleJumpDatabase.DATABASE_NAME)
        val copy = File(directory, "backup.db")
        val isolated = object : ContextWrapper(context) {
            override fun getFilesDir() = directory
            override fun getCacheDir() = directory
            override fun getDatabasePath(name: String) = File(directory, name)
        }
        try {
            withDatabase(file) { room ->
                val sqlite = room.openHelper.writableDatabase
                sqlite.execSQL("INSERT INTO training_sessions (id,date,trainingType,isSkipped,notes) VALUES (1,1000,'HYBRID',0,'original')")
                assertTrue(DiaryBackup.export(isolated, room, Uri.fromFile(copy)))
                sqlite.execSQL("INSERT INTO training_sessions (id,date,trainingType,isSkipped,notes) VALUES (2,2000,'HYBRID',0,'control')")
            }
            assertEquals(DiaryBackup.ImportResult.Success, DiaryBackup.import(isolated, Uri.fromFile(copy)))
            DiaryBackup.applyPendingRestore(isolated)
            withDatabase(file) { room ->
                room.openHelper.writableDatabase.query("SELECT notes FROM training_sessions ORDER BY id").use { cursor ->
                    assertEquals(1, cursor.count)
                    assertTrue(cursor.moveToFirst())
                    assertEquals("original", cursor.getString(0))
                }
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    private inline fun withDatabase(file: File, block: (TripleJumpDatabase) -> Unit) {
        val room = Room.databaseBuilder(context, TripleJumpDatabase::class.java, file.absolutePath)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .addMigrations(*TripleJumpDatabase.ALL_MIGRATIONS)
            .build()
        try {
            block(room)
        } finally {
            room.close()
        }
    }

    @Test fun correctionKeepsExplanationAndReadsEarlierControls() {
        val file = "correction-test-" + System.nanoTime()
        val storage = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int) = storage
        }
        try {
            val story = CorrectionStory("Разбег", "Ритм", "Заступы", "Повторить", seriesRowId = 123L)
            val plan = CorrectionPlan("series:foul:test", "Заступы", "%", true, 75.0, 1000L, "Сместить", story)
            val prefs = AppPreferences(isolated)
            prefs.saveCorrectionPlan(false, plan)
            assertEquals(plan, AppPreferences(isolated).correctionPlan(false))
            assertEquals(null, prefs.correctionPlan(true))
            val legacy = plan.copy(story = null)
            prefs.saveCorrectionPlan(true, legacy)
            assertEquals(legacy, AppPreferences(isolated).correctionPlan(true))
            val personal = CorrectionIssue("Заступы", plan.copy(story = story.copy(kind = IssueKind.RUN_UP)),
                priority = IssuePriority.HIGH, favorite = true, facts = listOf("Заступы" to "3 из 4")).close(2000L)
            val demo = personal.reopen().copy(priority = IssuePriority.LOW, favorite = false)
            prefs.saveCorrectionIssues(false, listOf(personal))
            prefs.saveCorrectionIssues(true, listOf(demo))
            val reloaded = AppPreferences(isolated)
            assertEquals(mapOf(personal.key to personal), reloaded.correctionIssues(false))
            assertEquals(mapOf(demo.key to demo), reloaded.correctionIssues(true))
            reloaded.clearDemoCorrection()
            assertTrue(prefs.correctionIssues(true).isEmpty())
            assertNull(prefs.correctionPlan(true))
            assertEquals(personal, prefs.correctionIssues(false)[personal.key])
            assertEquals(plan, prefs.correctionPlan(false))
        } finally {
            context.deleteSharedPreferences(file)
        }
    }

    @Test fun savesMultipleKindsAndPreservesResultIdentity() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, TripleJumpDatabase::class.java).build()
        try {
            val repo = diaryRepository(db)
            val writer = TrainingResultWriter(repo)
            val session = repo.insertTrainingSession(TrainingSession(date = 1000))
            val input = ExerciseResultInput(0, "Прыжки", 5.0, ResultUnit.M,
                category = listOf(ExerciseKinds.JUMP, ExerciseKinds.TECH).joinToString(ExerciseKinds.separator))
            repo.inTransaction { writer.save(session, 1000, listOf(input)) }
            val original = repo.getResultsForTraining(session).first()
            val changed = input.copy(sourceResultId = original.single().id, result = 5.1)
            repo.inTransaction { writer.save(session, 1000, listOf(changed), original) }
            val updated = repo.getResultsForTraining(session).first().single()
            assertEquals(original.single().id, updated.id)
            assertEquals(5.1, updated.result, 0.0001)
            assertEquals(input.category, repo.getAllExercises().first().single().categoryName)
        } finally {
            db.close()
        }
    }

    @Test fun demoHasCompleteTrainingAndCompetitionExamples() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, TripleJumpDatabase::class.java).build()
        try {
            val repo = diaryRepository(db)
            val seed = SeedDatabase(repo)
            // Год с 29 февраля. Границы проверяем по календарю, а не по 30-дневным блокам.
            val today = Calendar.getInstance().apply {
                clear()
                set(2024, Calendar.MARCH, 1)
            }
            seed.seedDemoData(today.timeInMillis)
            val rows = repo.getAllTrainingsWithExercises().first()
            val exercises = rows.flatMap { it.exerciseResults }
            assertTrue(rows.any { it.training.completed == false && !it.training.customName.isNullOrBlank() })
            assertTrue(exercises.any { it.resultUnit == ResultUnit.NONE })
            assertTrue(exercises.any { it.strengthMode == StrengthMode.MAXIMUM })
            val loads = exercises.filter { it.strengthMode == StrengthMode.VOLUME }
            assertTrue(loads.isNotEmpty() && loads.all { it.volumeKg() != null })
            assertEquals(setOf(true, false), exercises.filter { it.exerciseName == TripleJump.SHORT }.map { it.inSpikes }.toSet())
            val ratings = repo.wellbeing().first()
            val lengths = repo.getRunUpMeasurements().first()
            val weights = repo.getBodyMeasurements().first()
            val periods = repo.getAllTrainingPeriods().first()
            val boundaries = (0..12).map { months ->
                (today.clone() as Calendar).apply { add(Calendar.MONTH, -months) }.timeInMillis
            }
            assertEquals(boundaries.last(), startOfDay(weights.minOf { it.date }))
            assertEquals(boundaries.last(), startOfDay(lengths.minOf { it.date }))
            boundaries.zipWithNext().forEach { (end, start) ->
                val month = start until end
                assertTrue(rows.any { it.training.date in month && it.training.completed == true })
                assertTrue(ratings.any { it.day in month })
                assertTrue(weights.any { it.date in month && it.weightKg != null })
                assertTrue(lengths.any { it.date in month && it.lengthFeet != null })
                assertTrue(exercises.any { it.date in month && it.exerciseName == RunUp.NAME &&
                    RunUp.decode(it.runUpJson).size == 6 })
                assertTrue(exercises.any { it.date in month && !it.attemptNotesJson.isNullOrBlank() })
                assertTrue(periods.any { start in it.startDate..it.endDate })
            }
            val meets = repo.getAllCompetitions().first()
            val report = correctionReport(rows, ratings, meets, today.timeInMillis, null)
            checkDemoCorrection(report, exercises)
            val finished = meets.first { it.hasQualification && it.status == CompetitionStatus.COMPLETED }
            assertTrue(finished.performanceDates().size == 2)
            assertEquals(3, RunUp.decode(finished.qualificationRunUpJson).size)
            assertEquals(6, RunUp.decode(finished.runUpJson).size)
            assertTrue(meets.any { it.status == CompetitionStatus.UPCOMING && it.runUpJson == null })
            val shots = runUpShots(emptyList(), listOf(finished))
            assertEquals(2, shots.count { it.feet > 0 })
            assertTrue(shots.any { !it.note.isNullOrBlank() })
            seed.seedIfEmpty()
            assertEquals(rows.size, repo.getAllTrainingsWithExercises().first().size)
            assertEquals(meets.size, repo.getAllCompetitions().first().size)
        } finally {
            db.close()
        }
    }

    /** Проверяем реальные карточки отчёта после чтения из Room, включая единицы и ссылки. */
    private fun checkDemoCorrection(report: CorrectionReport, exercises: List<ExerciseResult>) {
        val advice = report.advice
        assertEquals(advice.size, advice.map { it.target.id }.distinct().size)
        assertTrue(advice.all { it.effect.isNotBlank() && it.hypothesis.isNotBlank() && it.action.isNotBlank() })
        assertEquals(810 to 1125, report.load.minutes)
        assertTrue(advice.any { it.target.id == "wellbeing:physical" && it.target.baseline == 3.0 })

        fun signal(name: String) = report.signals.single {
            it.series.group == SeriesGroup.EXERCISE && it.plan.title.startsWith(name)
        }
        val sprint = signal("Бег 30 м")
        assertEquals(3.82, requireNotNull(sprint.previous), 0.001)
        assertEquals(3.98, sprint.plan.baseline, 0.001)
        val squat = signal("Приседания со штангой")
        assertEquals(160.0, squat.plan.baseline, 0.001)
        assertTrue(advice.single { it.target.id == sprint.plan.id }.facts.any { it.first == squat.plan.title })
        assertTrue(advice.any { it.target.id == signal("Бег 60 м").plan.id })
        assertTrue(signal(TripleJump.FULL).attention)
        assertTrue(!signal(TripleJump.SHORT).attention && !signal("Жим лёжа").attention)

        val snatch = signal("Рывок штанги")
        assertEquals(81.25, requireNotNull(snatch.previous), 0.001)
        assertEquals(75.0, snatch.plan.baseline, 0.001)
        assertTrue(advice.single { it.target.id == snatch.plan.id }.facts.any { it.first == "Тоннаж" })
        val volume = report.volumes.single { it.first.startsWith("Рывок штанги") }
        assertEquals(660.0, requireNotNull(volume.second), 0.001)
        assertEquals(1290.0, requireNotNull(volume.third), 0.001)

        val bySource = advice.filter { it.seriesRowId != null }.associateBy { tip ->
            exercises.single { it.id == tip.seriesRowId }.exerciseName
        }
        assertTrue(bySource.getValue(RunUp.NAME).target.id.startsWith("series:foul:"))
        assertTrue(bySource.getValue(TripleJump.SHORT).target.id.startsWith("series:distance:"))
        assertTrue(bySource.getValue(TripleJump.FULL).target.id.startsWith("series:spread:"))
        val last = requireNotNull(report.lastStart)
        assertEquals(14.42, last.result, 0.001)
        assertEquals(last.competition.id, advice.single { it.target.id == START_REALIZATION }.competitionId)
        assertTrue(requireNotNull(report.review?.realization) < 97.0)
    }
}
