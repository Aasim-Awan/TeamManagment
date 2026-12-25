package com.teamfund.manager.data.backup

import android.content.Context
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.teamfund.manager.core.datastore.UserPreferencesRepository
import com.teamfund.manager.data.local.database.TeamFundDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** What a backup file holds, shown before it replaces anything. */
data class BackupInfo(val createdAt: Long, val teams: List<String>, val players: Int, val entries: Int)

/** [message] is written for the user. */
class BackupException(override val message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Saves every record and setting to one zip file and puts them back. A file is checked completely
 * before the records on the phone are touched, and they change in one transaction or not at all.
 */
class BackupManager(
    private val context: Context,
    private val database: TeamFundDatabase,
    private val preferences: UserPreferencesRepository
) {
    private val work = File(context.cacheDir, "backup")
    private val opened = File(work, "opened.db")
    private var openedSettings: Map<String, String> = emptyMap()
    private var openedInfo: BackupInfo? = null

    /** The records as they were before the last restore. */
    val beforeRestore = File(context.filesDir, "before-restore.zip")

    /** Writes a complete backup to [target] and reads it back to be sure it can be restored. */
    suspend fun create(target: File, createdAt: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val copy = File(work, "new.db")
        val written = File(work, "new.zip")
        try {
            clean(copy)
            work.mkdirs()
            val counts = TeamFundDatabase.open(context, copy.path).use { new ->
                database.withTransaction {
                    val to = new.openHelper.writableDatabase
                    new.runInTransaction { copyRecords(database.openHelper.writableDatabase, to) }
                    counts(to)
                }
            }
            val details = JSONObject()
                .put("app", APP).put("format", FORMAT).put("createdAt", createdAt)
                .put("counts", JSONObject(counts)).put("settings", JSONObject(preferences.export()))
            ZipOutputStream(written.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(DETAILS))
                zip.write(details.toString().toByteArray())
                zip.putNextEntry(ZipEntry(RECORDS))
                copy.inputStream().use { it.copyTo(zip) }
            }
            clean(copy)
            read(written, copy)
            written.copyTo(target, overwrite = true)
        } finally {
            clean(copy)
            written.delete()
        }
    }

    /** Backs up to a place the user chose; [output] opens it. */
    suspend fun writeTo(createdAt: Long, output: () -> OutputStream?) = withContext(Dispatchers.IO) {
        val file = File(work, "share.zip")
        try {
            create(file, createdAt)
            (output() ?: throw IOException("No place to write")).use { to -> file.inputStream().use { it.copyTo(to) } }
        } finally {
            file.delete()
        }
    }

    /** Checks a file and keeps it ready for [restoreOpened]. Nothing on the phone changes yet. */
    suspend fun open(input: () -> InputStream?): BackupInfo = withContext(Dispatchers.IO) {
        val file = File(work, "chosen.zip")
        close()
        try {
            work.mkdirs()
            (input() ?: throw BackupException(NOT_A_BACKUP)).use { from -> file.outputStream().use { copyLimited(from, it) } }
            val (info, settings) = read(file, opened)
            openedSettings = settings
            openedInfo = info
            info
        } catch (e: Exception) {
            close()
            throw if (e is CancellationException || e is BackupException) e else BackupException(NOT_A_BACKUP, e)
        } finally {
            file.delete()
        }
    }

    /** Forgets the opened file. */
    fun close() {
        openedInfo = null
        openedSettings = emptyMap()
        clean(opened)
    }

    /** Replaces everything with the opened file. Leaving the screen does not stop it halfway. */
    suspend fun restoreOpened() = withContext(NonCancellable + Dispatchers.IO) {
        val info = openedInfo ?: throw BackupException(NOT_A_BACKUP)
        val before = preferences.export()
        try {
            if (database.teamDao().getAllTeamsFlow().first().isNotEmpty()) create(beforeRestore) else beforeRestore.delete()
        } catch (e: Exception) {
            throw BackupException(NOT_RESTORED, e)
        }
        // Payment accounts belong to team ids. If the app stops midway they are missing, never on the wrong team.
        preferences.clearPayAccounts()
        try {
            TeamFundDatabase.open(context, opened.path).use { from ->
                database.withTransaction {
                    copyRecords(from.openHelper.writableDatabase, database.openHelper.writableDatabase)
                }
            }
        } catch (e: Exception) {
            preferences.replace(before)
            throw BackupException(NOT_RESTORED, e)
        }
        preferences.replace(openedSettings)
        preferences.setLastBackup(info.createdAt)
        close()
    }

    /** Unpacks [zip] into [records], upgrades it if it is from an older version, and checks that nothing is missing. */
    private fun read(zip: File, records: File): Pair<BackupInfo, Map<String, String>> {
        val details = ZipFile(zip).use { file ->
            val entry = file.getEntry(DETAILS) ?: throw BackupException(NOT_A_BACKUP)
            val json = JSONObject(file.getInputStream(entry).use { String(it.readBytes()) })
            if (json.optString("app") != APP) throw BackupException(NOT_A_BACKUP)
            if (json.getInt("format") > FORMAT) throw BackupException(TOO_NEW)
            file.getInputStream(file.getEntry(RECORDS) ?: throw BackupException(NOT_A_BACKUP)).use { from ->
                records.outputStream().use { copyLimited(from, it) }
            }
            json
        }
        if (databaseVersion(records) > database.openHelper.readableDatabase.version) throw BackupException(TOO_NEW)

        return TeamFundDatabase.open(context, records.path).use { db ->
            val from = db.openHelper.writableDatabase
            val expected = details.getJSONObject("counts")
            val found = counts(from)
            // A damaged database file is replaced by an empty one when it opens; the counts show that.
            if (expected.keys().asSequence().any { expected.getInt(it) != found[it] }) throw BackupException(NOT_A_BACKUP)
            val teams = from.query("SELECT name FROM teams ORDER BY id").use { c -> List(c.count) { c.moveToNext(); c.getString(0) } }
            val settings = details.getJSONObject("settings").let { s -> s.keys().asSequence().associateWith { s.getString(it) } }
            BackupInfo(
                details.getLong("createdAt"), teams, found.getValue("players"),
                listOf("expenses", "contributions", "settlements", "fines").sumOf { found.getValue(it) }
            ) to settings
        }
    }

    /** The version SQLite keeps at byte 60, read before Room opens the file. */
    private fun databaseVersion(file: File): Int = file.inputStream().use { input ->
        val header = ByteArray(64)
        if (java.io.DataInputStream(input).runCatching { readFully(header) }.isFailure ||
            !String(header, 0, 15, Charsets.US_ASCII).startsWith("SQLite format 3")
        ) throw BackupException(NOT_A_BACKUP)
        java.nio.ByteBuffer.wrap(header).getInt(60)
    }

    private fun tables(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')")
            .use { c -> List(c.count) { c.moveToNext(); c.getString(0) } }

    private fun counts(db: SupportSQLiteDatabase): Map<String, Int> =
        tables(db).associateWith { table -> db.query("SELECT COUNT(*) FROM `$table`").use { it.moveToFirst(); it.getInt(0) } }

    /** Replaces every row of [to] with the rows of [from]. Both have the same tables. Call inside a transaction of [to]. */
    private fun copyRecords(from: SupportSQLiteDatabase, to: SupportSQLiteDatabase) {
        // Links between records are checked at the end, so the order of the tables does not matter.
        to.execSQL("PRAGMA defer_foreign_keys = TRUE")
        val tables = tables(to)
        tables.forEach { to.execSQL("DELETE FROM `$it`") }
        tables.forEach { table ->
            from.query("SELECT * FROM `$table`").use { row ->
                val columns = row.columnNames.joinToString { "`$it`" }
                val insert = to.compileStatement("INSERT INTO `$table` ($columns) VALUES (${row.columnNames.joinToString { "?" }})")
                insert.use {
                    while (row.moveToNext()) {
                        insert.clearBindings()
                        for (i in 0 until row.columnCount) when (row.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_NULL -> insert.bindNull(i + 1)
                            android.database.Cursor.FIELD_TYPE_INTEGER -> insert.bindLong(i + 1, row.getLong(i))
                            android.database.Cursor.FIELD_TYPE_FLOAT -> insert.bindDouble(i + 1, row.getDouble(i))
                            android.database.Cursor.FIELD_TYPE_BLOB -> insert.bindBlob(i + 1, row.getBlob(i))
                            else -> insert.bindString(i + 1, row.getString(i))
                        }
                        insert.executeInsert()
                    }
                }
            }
        }
    }

    private fun clean(db: File) {
        listOf("", "-journal", "-wal", "-shm").forEach { File(db.path + it).delete() }
    }

    private fun copyLimited(from: InputStream, to: OutputStream) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = from.read(buffer)
            if (read < 0) return
            total += read
            if (total > MAX_BYTES) throw BackupException(NOT_A_BACKUP)
            to.write(buffer, 0, read)
        }
    }

    private inline fun <R> TeamFundDatabase.use(block: (TeamFundDatabase) -> R): R = try { block(this) } finally { close() }

    companion object {
        // The app's first name. Backup files carry it, so it must never change.
        private const val APP = "TeamFund"
        private const val FORMAT = 1
        private const val DETAILS = "backup.json"
        private const val RECORDS = "records.db"
        private const val MAX_BYTES = 200L * 1024 * 1024
        const val NOT_A_BACKUP = "This file is not a complete SquadTally backup. Your records are unchanged."
        const val NOT_RESTORED = "The backup could not be restored. Your records are unchanged."
        const val TOO_NEW = "This backup is from a newer version of SquadTally. Update the app first."
    }
}
