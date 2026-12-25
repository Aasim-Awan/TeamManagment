package com.teamfund.manager.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.teamfund.manager.core.datastore.UserPreferencesRepository
import com.teamfund.manager.core.util.PayAccount
import com.teamfund.manager.data.backup.BackupException
import com.teamfund.manager.data.backup.BackupManager
import com.teamfund.manager.data.local.database.TeamFundDatabase
import com.teamfund.manager.data.repository.TeamFundRepositoryImpl
import com.teamfund.manager.domain.model.Contribution
import com.teamfund.manager.domain.model.Expense
import com.teamfund.manager.domain.model.ExpenseCategory
import com.teamfund.manager.domain.model.ExpenseShare
import com.teamfund.manager.domain.model.Fine
import com.teamfund.manager.domain.model.FineReason
import com.teamfund.manager.domain.model.Match
import com.teamfund.manager.domain.model.Season
import com.teamfund.manager.domain.model.Settlement
import com.teamfund.manager.domain.model.Team
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupManagerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    // Its own settings file: the app's store is shared by every test in the process.
    private val preferences = UserPreferencesRepository(PreferenceDataStoreFactory.create { File(context.filesDir, "backup-test.preferences_pb") })
    private lateinit var db: TeamFundDatabase
    private lateinit var repository: TeamFundRepositoryImpl
    private lateinit var backups: BackupManager
    private val file get() = File(context.filesDir, "test-backup.zip")
    private var teamId = 0L

    @Before fun setUp() = runBlocking {
        db = TeamFundDatabase.open(context, context.getDatabasePath("backup-test.db").apply { parentFile!!.mkdirs() }.path)
        repository = TeamFundRepositoryImpl(db)
        backups = BackupManager(context, db, preferences)
        preferences.replace(emptyMap())
        // A deleted team first, so ids do not simply start at 1.
        repository.createTeamWithPlayers(Team(name = "Old"), listOf("Nobody"))
        repository.clearAllData()
        teamId = repository.createTeamWithPlayers(Team(name = "Kings ⚡ \"XI\"", currencyCode = "PKR"), listOf("Asif", "Bilal"))
        val (asif, bilal) = repository.getAllPlayersFlow(teamId).first().map { it.id }
        repository.saveSeason(Season(teamId = teamId, name = "Winter", startDate = 1, isActive = true))
        repository.saveMatchWithRoster(Match(teamId = teamId, opponentName = "Riverside", date = 5), emptyList())
        repository.saveExpenseWithShares(
            Expense(teamId = teamId, title = "Ground", category = ExpenseCategory.GROUND, amountMinorUnits = 2000, date = 10),
            listOf(ExpenseShare(playerId = asif, shareAmountMinorUnits = 1000), ExpenseShare(playerId = bilal, shareAmountMinorUnits = 1000))
        )
        repository.addContribution(Contribution(teamId = teamId, playerId = bilal, amountMinorUnits = 700, date = 11))
        repository.addSettlement(Settlement(teamId = teamId, date = 12, fromPlayerId = asif, amountMinorUnits = 300))
        repository.addFine(Fine(teamId = teamId, playerId = asif, amountMinorUnits = 50, reason = FineReason.LATE, date = 13))
        preferences.setActiveTeamId(teamId)
        preferences.setThemeMode("DARK")
        preferences.setPayAccount(teamId, PayAccount("JazzCash", "0300 0000000", "Adam"))
    }

    @After fun tearDown() = db.close()

    /** Every row of every table, so nothing can go missing unnoticed. */
    private fun dump(): Map<String, List<String>> = db.openHelper.readableDatabase.let { sql ->
        val tables = sql.query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata','room_master_table')")
            .use { c -> List(c.count) { c.moveToNext(); c.getString(0) } }
        tables.associateWith { t ->
            sql.query("SELECT * FROM `$t` ORDER BY 1").use { c ->
                List(c.count) { c.moveToNext(); (0 until c.columnCount).joinToString("|") { i -> c.getColumnName(i) + "=" + c.getString(i) } }
            }
        }
    }

    private fun repack(records: ((ByteArray) -> ByteArray?)? = null, details: ((String) -> String)? = null): File {
        val changed = File(context.filesDir, "changed.zip")
        ZipFile(file).use { zip ->
            ZipOutputStream(changed.outputStream()).use { out ->
                zip.entries().asSequence().forEach { entry ->
                    var bytes: ByteArray? = zip.getInputStream(entry).readBytes()
                    if (entry.name == "records.db" && records != null) bytes = records(bytes!!)
                    if (entry.name == "backup.json" && details != null) bytes = details(String(bytes!!)).toByteArray()
                    if (bytes != null) { out.putNextEntry(ZipEntry(entry.name)); out.write(bytes) }
                }
            }
        }
        return changed
    }

    private fun assertRefused(bad: File, message: String) {
        val before = dump()
        val error = assertThrows(BackupException::class.java) { runBlocking { backups.open { bad.inputStream() } } }
        assertEquals(message, error.message)
        assertThrows(BackupException::class.java) { runBlocking { backups.restoreOpened() } }
        assertEquals(before, dump())
    }

    @Test fun backup_restoresEveryRecordAndSetting_afterEverythingIsDeleted() = runBlocking {
        val before = dump()
        assertTrue(before.values.count { it.isNotEmpty() } >= 8)
        backups.create(file, createdAt = 1234)
        repository.clearAllData()
        preferences.replace(emptyMap())

        val info = backups.open { file.inputStream() }
        assertEquals(listOf("Kings ⚡ \"XI\""), info.teams)
        assertEquals(listOf(1234L, 2L, 4L), listOf(info.createdAt, info.players.toLong(), info.entries.toLong()))
        backups.restoreOpened()

        assertEquals(before, dump())
        assertEquals(teamId, preferences.activeTeamIdFlow.first())
        assertEquals("DARK", preferences.themeModeFlow.first())
        assertEquals("0300 0000000", preferences.payAccountFlow(teamId).first()?.number)
        assertEquals(1234L, preferences.lastBackupFlow.first())
        assertFalse("nothing was here to keep", backups.beforeRestore.exists())
    }

    @Test fun restore_canBeTakenBack() = runBlocking {
        backups.create(file)
        repository.createTeamWithPlayers(Team(name = "Second"), listOf("Cara"))
        val withSecondTeam = dump()
        backups.open { file.inputStream() }
        backups.restoreOpened()
        assertEquals(1, repository.getAllTeamsFlow().first().size)

        backups.open { backups.beforeRestore.inputStream() }
        backups.restoreOpened()
        assertEquals(withSecondTeam, dump())
    }

    @Test fun badFiles_areRefused_andChangeNothing() = runBlocking {
        backups.create(file)
        assertRefused(File(context.filesDir, "note.txt").apply { writeText("hello") }, BackupManager.NOT_A_BACKUP)
        assertRefused(File(context.filesDir, "cut.zip").apply { writeBytes(file.readBytes().let { it.copyOf(it.size / 2) }) }, BackupManager.NOT_A_BACKUP)
        assertRefused(repack(records = { null }), BackupManager.NOT_A_BACKUP)
        assertRefused(repack(records = { it.copyOf(it.size / 3) }), BackupManager.NOT_A_BACKUP)
        assertRefused(repack(records = { bytes -> bytes.also { it.fill(0x5A, 100, it.size) } }), BackupManager.NOT_A_BACKUP)
        assertRefused(repack(details = { it.replace("TeamFund", "Other") }), BackupManager.NOT_A_BACKUP)
        assertRefused(repack(records = { bytes -> bytes.also { it[63] = 99 } }), BackupManager.TOO_NEW)
        assertRefused(repack(details = { it.replace("\"format\":1", "\"format\":2") }), BackupManager.TOO_NEW)
    }

    @Test fun backupFromAnOlderVersion_isUpgraded() = runBlocking {
        val old = File(context.filesDir, "v9.db").apply { delete() }
        val schema = org.json.JSONObject(File("schemas/com.teamfund.manager.data.local.database.TeamFundDatabase/9.json").readText()).getJSONObject("database")
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(old, null).use { sql ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                fun run(create: String) = sql.execSQL(create.replace("\${TABLE_NAME}", entity.getString("tableName")))
                run(entity.getString("createSql"))
                entity.optJSONArray("indices")?.let { for (j in 0 until it.length()) run(it.getJSONObject(j).getString("createSql")) }
            }
            sql.execSQL("INSERT INTO teams (id,name,sport,currencyCode,createdAt,updatedAt,isActive) VALUES (7,'From v9','CRICKET','PKR',0,0,1)")
            sql.version = 9
        }
        backups.create(file)
        val zip = repack(records = { old.readBytes() }, details = { """{"app":"TeamFund","format":1,"createdAt":1,"counts":{"teams":1},"settings":{}}""" })
        assertEquals(listOf("From v9"), backups.open { zip.inputStream() }.teams)
        backups.restoreOpened()
        assertEquals(7L, repository.getAllTeamsFlow().first().single().id)
    }

    @Test fun restore_withoutRoomForTheSafetyCopy_changesNothing() = runBlocking {
        backups.create(file)
        backups.open { file.inputStream() }
        // A folder in its place makes the copy fail, as a full phone would.
        File(backups.beforeRestore, "x").mkdirs()
        val before = dump()
        assertThrows(BackupException::class.java) { runBlocking { backups.restoreOpened() } }
        assertEquals(before, dump())
        assertEquals("DARK", preferences.themeModeFlow.first())
    }

    @Test fun restore_thatFailsHalfway_keepsRecordsAndSettings() = runBlocking {
        backups.create(file)
        backups.open { file.inputStream() }
        // Stops the copy after the first tables are already replaced.
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER stop BEFORE INSERT ON fines BEGIN SELECT RAISE(ABORT, 'stop'); END")
        val before = dump()
        assertThrows(BackupException::class.java) { runBlocking { backups.restoreOpened() } }
        assertEquals(before, dump())
        assertEquals("0300 0000000", preferences.payAccountFlow(teamId).first()?.number)
        assertEquals("DARK", preferences.themeModeFlow.first())
    }
}
