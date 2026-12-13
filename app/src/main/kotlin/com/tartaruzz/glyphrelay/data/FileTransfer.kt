package com.tartaruzz.glyphrelay.data

import android.content.ContentResolver
import android.net.Uri
import com.tartaruzz.glyphrelay.domain.BadFile
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Merge
import com.tartaruzz.glyphrelay.domain.TransferFile
import com.tartaruzz.glyphrelay.domain.merge
import com.tartaruzz.glyphrelay.domain.restored
import com.tartaruzz.glyphrelay.domain.toCsv
import com.tartaruzz.glyphrelay.domain.toFile
import com.tartaruzz.glyphrelay.domain.toText
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ExportFormat(val extension: String, val mime: String) {
    JSON("json", "application/json"), CSV("csv", "text/csv"), TXT("txt", "text/plain"),
    SEALED("glyphrelay", "application/octet-stream"),
}

internal enum class ImportMode { SKIP, REPLACE, RESTORE }

internal sealed interface TransferState {
    data object Idle : TransferState
    data object Working : TransferState
    /** Encoded and waiting until the user has picked a place. */
    class Save(val name: String, val mime: String, val bytes: ByteArray) : TransferState {
        /** Keeps a rotation from opening the file picker twice. */
        var asked = false
    }
    class AskPassword(val bytes: ByteArray, val wrong: Boolean) : TransferState
    data class Preview(val file: TransferFile) : TransferState
    data class Done(val result: TransferResult, val line: Int? = null) : TransferState
}

internal enum class TransferResult { EXPORTED, EXPORT_FAILED, IMPORTED, IMPORT_FAILED, UNREADABLE, BAD_FILE, NEWER_FILE, TOO_LARGE }

private const val MAX_BYTES = 5_000_000

/** One import or export at a time. It lives in the application, so rotating the phone does not interrupt it. */
internal class FileTransfer(
    private val scope: CoroutineScope,
    private val library: LibraryStore,
    private val settings: SettingsStore,
) {
    private val current = MutableStateFlow<TransferState>(TransferState.Idle)
    val state = current.asStateFlow()

    fun close() {
        current.value = TransferState.Idle
    }

    fun export(name: String, ids: Set<String>?, format: ExportFormat, noGroup: String) = work {
        val file = library.load().toFile(ids)
        val text = when (format) {
            ExportFormat.CSV -> file.toCsv()
            ExportFormat.TXT -> file.toText(noGroup)
            else -> file.toJson()
        }
        TransferState.Save("$name.${format.extension}", format.mime, text.toByteArray())
    }

    /** An empty password makes a readable JSON file. */
    fun backup(name: String, password: String) = work {
        val plain = library.load().toFile(settings = settings.state.value.forBackup()).toJson().toByteArray()
        val format = if (password.isEmpty()) ExportFormat.JSON else ExportFormat.SEALED
        TransferState.Save(
            "$name.${format.extension}", format.mime, if (password.isEmpty()) plain else PasswordFile.seal(plain, password),
        )
    }

    fun write(resolver: ContentResolver, target: Uri?) {
        val save = current.value as? TransferState.Save
        if (target == null) return close()
        work {
            // Without content Android closed the app while the file picker was open.
            val bytes = save?.bytes ?: return@work TransferState.Done(TransferResult.EXPORT_FAILED)
            val written = attempt { resolver.openOutputStream(target, "wt")?.use { it.write(bytes) } }
            TransferState.Done(if (written == null) TransferResult.EXPORT_FAILED else TransferResult.EXPORTED)
        }
    }

    fun read(resolver: ContentResolver, source: Uri?) {
        if (source == null) return
        work {
            val bytes = attempt { resolver.openInputStream(source)?.use { it.readAtMost(MAX_BYTES + 1) } }
            when {
                bytes == null -> TransferState.Done(TransferResult.UNREADABLE)
                bytes.size > MAX_BYTES -> TransferState.Done(TransferResult.TOO_LARGE)
                PasswordFile.isSealed(bytes) -> TransferState.AskPassword(bytes, wrong = false)
                else -> parse(bytes)
            }
        }
    }

    fun unlock(sealed: ByteArray, password: String) = work {
        PasswordFile.open(sealed, password)?.let(::parse) ?: TransferState.AskPassword(sealed, wrong = true)
    }

    suspend fun preview(file: TransferFile, mode: ImportMode): Merge = withContext(Dispatchers.Default) {
        library.load().apply(file, mode)
    }

    /** Saves everything in one database transaction, so a failure leaves the old rules in place. */
    fun import(file: TransferFile, mode: ImportMode) = work {
        attempt { library.update { it.apply(file, mode).library } }
            ?: return@work TransferState.Done(TransferResult.IMPORT_FAILED)
        if (mode == ImportMode.RESTORE) file.settings?.let { map -> settings.update { it.restoredFrom(map) } }
        TransferState.Done(TransferResult.IMPORTED)
    }

    private fun Library.apply(file: TransferFile, mode: ImportMode): Merge {
        val newId = { UUID.randomUUID().toString() }
        val now = System.currentTimeMillis()
        return if (mode == ImportMode.RESTORE) file.restored(now, newId)
        else merge(file, mode == ImportMode.REPLACE, now, newId)
    }

    private fun parse(bytes: ByteArray): TransferState = try {
        TransferState.Preview(readTransfer(bytes))
    } catch (bad: BadFile) {
        TransferState.Done(TransferResult.BAD_FILE, bad.line)
    } catch (_: NewerFile) {
        TransferState.Done(TransferResult.NEWER_FILE)
    }

    private fun work(block: suspend () -> TransferState) {
        current.value = TransferState.Working
        scope.launch { current.value = withContext(Dispatchers.IO) { block() } }
    }
}

/** File providers are other apps and may throw anything. Null means it did not work. */
private inline fun <T> attempt(block: () -> T): T? = try {
    block()
} catch (_: Exception) {
    null
}

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (count < 0) break
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}
