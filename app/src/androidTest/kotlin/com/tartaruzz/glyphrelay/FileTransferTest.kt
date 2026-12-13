package com.tartaruzz.glyphrelay

import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tartaruzz.glyphrelay.data.Accent
import com.tartaruzz.glyphrelay.data.ExportFormat
import com.tartaruzz.glyphrelay.data.FileTransfer
import com.tartaruzz.glyphrelay.data.ImportMode
import com.tartaruzz.glyphrelay.data.NewerFile
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.data.TransferResult
import com.tartaruzz.glyphrelay.data.TransferState
import com.tartaruzz.glyphrelay.data.forBackup
import com.tartaruzz.glyphrelay.data.readTransfer
import com.tartaruzz.glyphrelay.data.restoredFrom
import com.tartaruzz.glyphrelay.data.toJson
import com.tartaruzz.glyphrelay.domain.BadFile
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.save
import com.tartaruzz.glyphrelay.domain.saveGroup
import com.tartaruzz.glyphrelay.domain.toFile
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Replaces the rules of the installed app, so it refuses to run on a real phone. */
@RunWith(AndroidJUnit4::class)
class FileTransferTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as GlyphRelayApplication
    private val transfer = FileTransfer(app.scope, app.library, app.settings)
    private val file = File(app.cacheDir, "transfer-test")
    private val sample = Library().saveGroup("g", "Wérk")
        .save(Rule("mail1", "a \"b\" \\ 😀", id = "1", groupId = "g", apps = setOf("com.a", "com.b"), note = "x\ny"), 5)
        .save(Rule("off", "=1+1", id = "2", enabled = false, keepSpace = true, caseSensitive = true), 6)

    @Before
    fun start() {
        check(Build.HARDWARE == "ranchu") { "Emulator only: this test deletes rules" }
        app.settings.update { Settings(introduced = true, accent = Accent.ROSE) }
        runBlocking { app.library.load(); app.library.update { sample } }
    }

    @After
    fun stop() {
        file.delete()
        runBlocking { app.library.update { Library() } }
        app.settings.update { Settings(introduced = true) }
    }

    private fun done(): TransferState = runBlocking {
        withTimeout(30_000) { transfer.state.first { it != TransferState.Working } }
    }

    private fun save(): ByteArray {
        assertTrue(done() is TransferState.Save)
        transfer.write(app.contentResolver, Uri.fromFile(file))
        assertEquals(TransferState.Done(TransferResult.EXPORTED), done())
        return file.readBytes()
    }

    private fun open(bytes: ByteArray): TransferState {
        file.writeBytes(bytes)
        transfer.read(app.contentResolver, Uri.fromFile(file))
        return done()
    }

    private fun contents() = app.library.state.value!!.toFile().let { all ->
        all.copy(rules = all.rules.map { it.copy(rule = it.rule.copy(id = "", groupId = null)) })
    }

    @Test
    fun backupWithPasswordBringsEverythingBack() {
        val before = contents()
        transfer.backup("b", "password")
        val sealed = save()
        assertFalse(String(sealed, Charsets.ISO_8859_1).contains("mail1"))
        runBlocking { app.library.update { Library().save(Rule("other", "x", id = "9"), 1) } }
        app.settings.update { it.copy(accent = Accent.TEAL, appLock = true) }

        val asked = open(sealed) as TransferState.AskPassword
        transfer.unlock(asked.bytes, "wrong password")
        assertTrue((done() as TransferState.AskPassword).wrong)
        assertEquals(1, app.library.state.value!!.rules.size)
        transfer.unlock(asked.bytes, "password")
        transfer.import((done() as TransferState.Preview).file, ImportMode.RESTORE)
        assertEquals(TransferState.Done(TransferResult.IMPORTED), done())
        assertEquals(before, contents())
        assertEquals(Accent.ROSE, app.settings.state.value.accent)
        // The lock belongs to this phone and never comes from a file.
        assertTrue(app.settings.state.value.appLock)
    }

    @Test
    fun everyExportFormatReadsBackOrIsRefused() {
        for (format in listOf(ExportFormat.JSON, ExportFormat.CSV)) {
            transfer.export("x", setOf("1"), format, "None")
            val read = open(save()) as TransferState.Preview
            assertEquals("a \"b\" \\ 😀", read.file.rules.single().rule.replacement)
            assertEquals("Wérk", read.file.rules.single().group)
            assertEquals(setOf("com.a", "com.b"), read.file.rules.single().rule.apps)
        }
        transfer.export("x", null, ExportFormat.TXT, "None")
        assertEquals(TransferState.Done(TransferResult.BAD_FILE, 1), open(save()))
    }

    @Test
    fun hostileFilesChangeNothing() {
        val before = contents()
        val valid = sample.toFile(settings = Settings().forBackup()).toJson()
        val bad = listOf(
            "", "{", "{}", "[]", "{\"format\":\"glyphrelay\",\"version\":1}", "{\"a\":" + "[".repeat(200_000),
            valid.replace("com.a", "../../etc"), valid.dropLast(20), "\u0000\u0001",
        )
        for (text in bad) {
            val result = open(text.toByteArray())
            assertEquals(text.take(40), TransferResult.BAD_FILE, (result as TransferState.Done).result)
        }
        assertThrows(BadFile::class.java) { readTransfer(byteArrayOf('{'.code.toByte(), -1, -2)) }
        assertThrows(NewerFile::class.java) { readTransfer(valid.replace("\"version\": 1", "\"version\": 2").toByteArray()) }
        assertEquals(TransferState.Done(TransferResult.TOO_LARGE), open(ByteArray(5_000_001)))
        transfer.read(app.contentResolver, Uri.parse("content://nowhere/file"))
        assertEquals(TransferState.Done(TransferResult.UNREADABLE), done())
        assertEquals(before, contents())
    }

    @Test
    fun unknownSettingsFallBackToTheCurrentOnes() {
        val current = Settings(accent = Accent.TEAL, introduced = true, appLock = true)
        val odd = mapOf("accent" to "PINK", "language" to 5, "enabled" to "yes", "app_lock" to false, "keep_space" to true)
        assertEquals(current.copy(keepSpace = true), current.restoredFrom(odd))
        assertEquals(current, Settings().restoredFrom(current.forBackup()).copy(introduced = true, appLock = true))
    }
}
