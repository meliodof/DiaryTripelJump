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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import com.example.diarytripeljump.data.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
            seed.seedDemoData()
            val rows = repo.getAllTrainingsWithExercises().first()
            val exercises = rows.flatMap { it.exerciseResults }
            assertTrue(rows.any { it.training.completed == false && !it.training.customName.isNullOrBlank() })
            assertTrue(exercises.any { it.resultUnit == ResultUnit.NONE })
            assertTrue(exercises.any { it.strengthMode == StrengthMode.MAXIMUM })
            val loads = exercises.filter { it.strengthMode == StrengthMode.VOLUME }
            assertTrue(loads.isNotEmpty() && loads.all { it.volumeKg() != null })
            assertEquals(setOf(true, false), exercises.filter { it.exerciseName == TripleJump.SHORT }.map { it.inSpikes }.toSet())
            assertTrue(repo.wellbeing().first().isNotEmpty())
            assertTrue(repo.getRunUpMeasurements().first().isNotEmpty())
            val meets = repo.getAllCompetitions().first()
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
}
