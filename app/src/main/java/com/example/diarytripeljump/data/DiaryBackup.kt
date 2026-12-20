package com.example.diarytripeljump.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Ручная резервная копия дневника: файл базы данных целиком.
 *
 * Журнал БД — TRUNCATE, поэтому все данные лежат в одном файле. Копирование выполняется
 * внутри транзакции: пока файл читается, другие записи ждут, и копия получается целостной.
 */
object DiaryBackup {

    sealed interface ImportResult {
        data object Success : ImportResult
        data class Error(val message: String) : ImportResult
    }

    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    fun suggestedFileName(): String {
        val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        return "triple-jump-diary-$date.db"
    }

    /** Сохраняет копию базы в выбранный пользователем файл. */
    suspend fun export(context: Context, database: TripleJumpDatabase, target: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dbFile = context.getDatabasePath(TripleJumpDatabase.DATABASE_NAME)
            database.withTransaction {
                context.contentResolver.openOutputStream(target, "wt")?.use { out ->
                    dbFile.inputStream().use { it.copyTo(out) }
                } ?: error("Не удалось открыть файл для записи")
            }
        }.isSuccess
    }

    private fun pendingFile(context: Context) = File(context.filesDir, "pending_restore.db")

    /**
     * Проверяет файл и откладывает его до следующего запуска: открытую базу Room подменять нельзя,
     * поэтому после успеха приложение перезапускается, а [applyPendingRestore] ставит копию на место.
     */
    suspend fun import(context: Context, source: Uri): ImportResult = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("diary_import_", ".db", context.cacheDir)
        try {
            context.contentResolver.openInputStream(source)?.use { input ->
                temp.outputStream().use { input.copyTo(it) }
            } ?: return@withContext ImportResult.Error("Не удалось прочитать файл")

            validate(temp)?.let { return@withContext ImportResult.Error(it) }

            // Проверяем всю цепочку миграций на отдельной копии до перезапуска.
            val candidate = Room.databaseBuilder(context, TripleJumpDatabase::class.java, temp.absolutePath)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .addMigrations(*TripleJumpDatabase.ALL_MIGRATIONS)
                .build()
            try {
                val db = candidate.openHelper.writableDatabase
                db.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) { "Повреждены связи записей" } }
            } finally {
                candidate.close()
            }
            val pending = pendingFile(context)
            val ready = File.createTempFile("verified_", ".db", context.filesDir)
            try {
                temp.copyTo(ready, overwrite = true)
                android.system.Os.rename(ready.path, pending.path)
            } finally {
                ready.delete()
            }
            ImportResult.Success
        } catch (e: Exception) {
            ImportResult.Error("Ошибка восстановления: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            SQLiteDatabase.deleteDatabase(temp)
        }
    }

    /** Вызывается при старте до открытия базы. Текущая база сохраняется рядом как .bak на случай отката. */
    fun applyPendingRestore(context: Context): Boolean {
        val pending = pendingFile(context)
        if (!pending.exists()) return false
        val dbFile = context.getDatabasePath(TripleJumpDatabase.DATABASE_NAME)
        dbFile.parentFile?.mkdirs()
        if (runCatching { validate(pending) }.getOrElse { "Повреждённая копия" } != null) return false
        val incoming = File(dbFile.path + ".incoming")
        val backup = File(dbFile.path + ".bak")
        val saving = File(dbFile.path + ".bak.tmp")
        try {
            pending.copyTo(incoming, overwrite = true)
            if (dbFile.exists()) {
                // Дать SQLite завершить восстановление журнала до копирования.
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                    it.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
                        check(cursor.moveToFirst() && cursor.getInt(0) == 0)
                    }
                }
                dbFile.copyTo(saving, overwrite = true)
                android.system.Os.rename(saving.path, backup.path)
            }
            for (suffix in listOf("-journal", "-wal", "-shm")) {
                val sidecar = File(dbFile.path + suffix)
                check(!sidecar.exists() || sidecar.delete())
            }
            android.system.Os.rename(incoming.path, dbFile.path)
            pending.delete()
            return true
        } catch (failure: Exception) {
            android.util.Log.e("DiaryBackup", "Не удалось применить копию", failure)
            return false
        } finally {
            incoming.delete()
            saving.delete()
        }
    }

    /** null — файл годится; иначе текст ошибки для пользователя. */
    private fun validate(file: File): String? {
        val header = ByteArray(SQLITE_HEADER.size)
        val read = file.inputStream().use { it.read(header) }
        if (read != header.size || !header.contentEquals(SQLITE_HEADER)) return "Это не файл резервной копии дневника"

        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val valid = db.rawQuery("PRAGMA quick_check", null).use {
                it.moveToFirst() && it.getString(0) == "ok"
            }
            if (!valid) return "Файл базы данных повреждён"
            val version = db.version
            val hasTables = db.rawQuery(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('training_sessions','exercise_results','triple_jump_results')",
                null
            ).use { c -> c.moveToFirst() && c.getInt(0) == 3 }
            when {
                !hasTables -> "В файле нет данных дневника"
                version < TripleJumpDatabase.MIN_MIGRATABLE_VERSION -> "Копия сделана слишком старой версией приложения"
                version > TripleJumpDatabase.CURRENT_VERSION -> "Копия сделана более новой версией приложения — обновите приложение"
                else -> null
            }
        }
    }
}
