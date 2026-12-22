package com.seguimiento.clases

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seguimiento.clases.data.backup.AutoBackupManager
import com.seguimiento.clases.data.backup.BackupManager
import com.seguimiento.clases.data.local.AppDatabase
import com.seguimiento.clases.data.local.entity.ClassLogEntity
import com.seguimiento.clases.data.local.entity.ScheduleSessionEntity
import com.seguimiento.clases.data.local.entity.SubjectEntity
import com.seguimiento.clases.data.repository.ClassRepository
import com.seguimiento.clases.ui.screens.today.TodayViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** Casos en los que se perdían datos hasta la 1.2.1. */
@RunWith(AndroidJUnit4::class)
class DataSafetyTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var database: AppDatabase
    private lateinit var backupManager: BackupManager
    private lateinit var autoBackup: AutoBackupManager
    private lateinit var repository: ClassRepository
    private lateinit var file: File

    private val log = ClassLogEntity(id = 1, subjectId = 1, date = "2026-10-19", content = "Tema 1", isCompleted = true)

    @Before
    fun setUp() = runBlocking<Unit> {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        backupManager = BackupManager(context, database)
        autoBackup = AutoBackupManager(context, database, backupManager)
        repository = ClassRepository(database, backupManager, context, autoBackup)
        file = File(context.cacheDir, "data_safety_test.json")
        database.subjectDao().insertSubject(SubjectEntity(id = 1, code = "DI", displayOrder = 1))
        database.classLogDao().upsertLog(log)
        deleteSafetyCopies()
    }

    @After
    fun tearDown() {
        deleteSafetyCopies()
        file.delete()
        database.close()
    }

    @Test
    fun filesThatAreNotACopyAreRejectedWithoutTouchingTheData() = runBlocking {
        val notCopies = listOf(
            "{}",
            "[]",
            """{"app":"Libreta","version":1,"habitos":[{"id":1}]}""",
            """{"version":1,"subjects":[{"id":5,"code":"X"}]}""",
            """{"app":"SeguimientoClases","version":1,"subjects":[]}"""
        )
        notCopies.forEach { content ->
            file.writeText(content)
            assertTrue(content, repository.importBackup(Uri.fromFile(file)).isFailure)
            assertEquals(listOf(log), database.classLogDao().getAllLogs())
            assertEquals(1, database.subjectDao().getAllSubjects().first().size)
        }
        assertTrue(autoBackup.listCopies(AutoBackupManager.SAFETY_PREFIX).isEmpty())
    }

    @Test
    fun restoringKeepsACopyOfTheReplacedData() = runBlocking {
        backupManager.exportBackup(Uri.fromFile(file)).getOrThrow()
        database.classLogDao().upsertLog(log.copy(content = "Tema 2, posterior a la copia"))

        val summary = repository.importBackup(Uri.fromFile(file)).getOrThrow()

        assertNotNull(summary.safetyCopy)
        assertEquals("Tema 1", database.classLogDao().getAllLogs().single().content)
        val (id, name) = autoBackup.listCopies(AutoBackupManager.SAFETY_PREFIX).single()
        assertEquals(summary.safetyCopy, name)
        val safetyUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
        backupManager.importBackup(safetyUri).getOrThrow()
        assertEquals("Tema 2, posterior a la copia", database.classLogDao().getAllLogs().single().content)
    }

    @Test
    fun ifTheSafetyCopyFailsNothingIsReplaced() = runBlocking {
        backupManager.exportBackup(Uri.fromFile(file)).getOrThrow()
        database.classLogDao().upsertLog(log.copy(content = "Tema 2"))

        val result = backupManager.importBackup(Uri.fromFile(file)) { error("sin espacio") }

        assertTrue(result.isFailure)
        assertEquals("Tema 2", database.classLogDao().getAllLogs().single().content)
    }

    @Test
    fun exportingOverALongerFileLeavesAValidCopy() = runBlocking {
        val uri = context.contentResolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "aulix_test_${System.nanoTime()}.json")
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/")
            }
        )!!
        try {
            context.contentResolver.openOutputStream(uri)!!.use { it.write("x".repeat(20_000).toByteArray()) }
            backupManager.exportBackup(uri).getOrThrow()
            assertEquals(1, backupManager.importBackup(uri).getOrThrow().classLogs)
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }

    @Test
    fun changingTheDateKeepsTheCompletedMark() = runBlocking {
        repository.saveLogFromDialog(1, "2026-10-20", "Tema 1", log)

        val moved = database.classLogDao().getAllLogs().single()
        assertEquals("2026-10-20", moved.date)
        assertEquals("Tema 1", moved.content)
        assertTrue(moved.isCompleted)
    }

    @Test
    fun savingAndMarkingAtTheSameTimeKeepsTheMark() = runBlocking {
        repeat(300) { i ->
            val date = LocalDate.of(2027, 1, 1).plusDays(i.toLong()).toString()
            coroutineScope {
                launch(Dispatchers.IO) { repository.saveClassLog(1, date, "texto") }
                launch(Dispatchers.IO) { repository.toggleLogCompleted(1, date, "texto") }
            }
            assertTrue(date, database.classLogDao().getLogForSubjectAndDateOnce(1, date)!!.isCompleted)
        }
    }

    @Test
    fun archivedSubjectsDisappearFromTodayAndComeBack() = runBlocking<Unit> {
        database.subjectDao().insertSubject(SubjectEntity(id = 2, code = "SI", displayOrder = 2))
        (1..5).forEach { day ->
            database.scheduleDao().insertSession(ScheduleSessionEntity(dayOfWeek = day, subjectId = 1, orderIndex = 0, startHour = 1, endHour = 1))
            database.scheduleDao().insertSession(ScheduleSessionEntity(dayOfWeek = day, subjectId = 2, orderIndex = 1, startHour = 2, endHour = 2))
        }
        val viewModel = TodayViewModel(repository)
        suspend fun waitForCodes(vararg codes: String) = withTimeout(5_000) {
            viewModel.uiState.first { state -> state.sessions.map { it.session.subject.code } == codes.toList() }
        }

        waitForCodes("DI", "SI")
        repository.setSubjectArchived(1, true)
        waitForCodes("SI")
        repository.setSubjectArchived(1, false)
        waitForCodes("DI", "SI")
    }

    @Test
    fun withoutDataNoSafetyCopyIsCreated() = runBlocking {
        database.classLogDao().deleteAllLogs()
        database.subjectDao().deleteAllSubjects()
        assertNull(autoBackup.createSafetyCopy())
        assertFalse(autoBackup.listCopies(AutoBackupManager.SAFETY_PREFIX).isNotEmpty())
    }

    private fun deleteSafetyCopies() {
        autoBackup.listCopies(AutoBackupManager.SAFETY_PREFIX).forEach { (id, _) ->
            context.contentResolver.delete(ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id), null, null)
        }
    }
}
