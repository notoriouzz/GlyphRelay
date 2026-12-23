package com.tartaruzz.glyphrelay.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import com.tartaruzz.glyphrelay.domain.Group
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.toSingleLine
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The shortcut that a new installation starts with. After that it is a rule like any other. */
internal const val FIRST_TRIGGER = "mvg"

/** Keeps the library in SQLite and an immutable copy in memory for the service. */
internal class LibraryStore(private val context: Context, name: String = "library.db") {
    private val database = object : SQLiteOpenHelper(context, name, null, 1) {
        override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE groups (id TEXT PRIMARY KEY, name TEXT NOT NULL, position INTEGER NOT NULL)",
            )
            db.execSQL(
                """CREATE TABLE rules (
                    id TEXT PRIMARY KEY, shortcut TEXT NOT NULL, replacement TEXT NOT NULL,
                    group_id TEXT REFERENCES groups(id) ON DELETE SET NULL,
                    enabled INTEGER NOT NULL, case_sensitive INTEGER NOT NULL, keep_space INTEGER NOT NULL,
                    apps TEXT, note TEXT NOT NULL, created_at INTEGER NOT NULL,
                    modified_at INTEGER NOT NULL, position INTEGER NOT NULL)""",
            )
            // Android calls this once, for a new installation. An update or a deleted rule never brings the first rule back.
            db.insertOrThrow("rules", null, (legacyRule() ?: firstRule()).toValues())
        }

        override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit
    }
    private val mutex = Mutex()
    private val current = MutableStateFlow<Library?>(null)

    /** Null until the first load has finished. */
    val state = current.asStateFlow()

    /** True after the rules could not be opened or saved. The app shows it once. */
    val failed = MutableStateFlow(false)

    /** The rules that were deleted last, only in memory, for as long as they can be brought back. */
    val deleted = MutableStateFlow(emptyList<Rule>())

    suspend fun load(): Library = withContext(Dispatchers.IO) {
        mutex.withLock { current.value ?: read().also { current.value = it } }
    }

    /** Saves the changed rows in one transaction. A failure leaves both the database and memory as they were. */
    suspend fun update(change: (Library) -> Library): Library = withContext(Dispatchers.IO) {
        mutex.withLock {
            val old = current.value ?: read()
            val new = change(old)
            if (new != old) write(old, new)
            current.value = new
            new
        }
    }

    /** Null, with [failed] set, when the phone could not open the rules. */
    suspend fun tryLoad(): Library? = orFailed { load() }

    /** Null, with [failed] set, when the phone could not save the change. */
    suspend fun tryUpdate(change: (Library) -> Library): Library? = orFailed { update(change) }

    private inline fun orFailed(block: () -> Library): Library? = try {
        block()
    } catch (_: SQLiteException) {
        failed.value = true
        null
    }

    fun close() = database.close()

    private fun read(): Library = database.readableDatabase.let { db ->
        Library(
            rules = db.query("rules", null, null, null, null, null, "position, id").use { rows ->
                rows.map {
                    Rule(
                        id = text("id"), trigger = text("shortcut"), replacement = text("replacement"),
                        groupId = textOrNull("group_id"), enabled = flag("enabled"),
                        caseSensitive = flag("case_sensitive"), keepSpace = flag("keep_space"),
                        apps = textOrNull("apps")?.split('\n')?.toSet(), note = text("note"),
                        createdAt = number("created_at"), modifiedAt = number("modified_at"),
                        position = number("position").toInt(),
                    )
                }
            },
            groups = db.query("groups", null, null, null, null, null, "position, id").use { rows ->
                rows.map { Group(text("id"), text("name"), number("position").toInt()) }
            },
        )
    }

    private fun write(old: Library, new: Library) {
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            val ruleIds = new.rules.mapTo(HashSet(), Rule::id)
            val groupIds = new.groups.mapTo(HashSet(), Group::id)
            old.rules.filter { it.id !in ruleIds }.forEach { db.delete("rules", "id = ?", arrayOf(it.id)) }
            val oldGroups = old.groups.associateBy(Group::id)
            new.groups.filter { it != oldGroups[it.id] }.forEach {
                db.upsert("groups", it.id, it.id in oldGroups, it.toValues())
            }
            val oldRules = old.rules.associateBy(Rule::id)
            new.rules.filter { it != oldRules[it.id] }.forEach {
                db.upsert("rules", it.id, it.id in oldRules, it.toValues())
            }
            old.groups.filter { it.id !in groupIds }.forEach { db.delete("groups", "id = ?", arrayOf(it.id)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun firstRule(): Rule {
        val now = System.currentTimeMillis()
        return Rule(FIRST_TRIGGER, "Met vriendelijke groet", id = UUID.randomUUID().toString(), createdAt = now, modifiedAt = now)
    }

    private fun legacyRule(): Rule? {
        val old = context.getSharedPreferences("poc_rule", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        return Rule(
            id = UUID.randomUUID().toString(),
            trigger = old.getString("trigger", null) ?: return null,
            replacement = old.getString("replacement", null).orEmpty().toSingleLine(),
            caseSensitive = old.getBoolean("case_sensitive", false),
            keepSpace = old.getBoolean("keep_space", false),
            createdAt = now,
            modifiedAt = now,
        ).takeIf { it.problems().isEmpty() }
    }
}

private fun Rule.toValues() = ContentValues().apply {
    put("id", id)
    put("shortcut", trigger)
    put("replacement", replacement)
    put("group_id", groupId)
    put("enabled", enabled)
    put("case_sensitive", caseSensitive)
    put("keep_space", keepSpace)
    put("apps", apps?.sorted()?.joinToString("\n"))
    put("note", note)
    put("created_at", createdAt)
    put("modified_at", modifiedAt)
    put("position", position)
}

private fun Group.toValues() = ContentValues().apply {
    put("id", id)
    put("name", name)
    put("position", position)
}

private fun SQLiteDatabase.upsert(table: String, id: String, exists: Boolean, values: ContentValues) {
    if (exists) update(table, values, "id = ?", arrayOf(id)) else insertOrThrow(table, null, values)
}

private fun <T> Cursor.map(row: Cursor.() -> T): List<T> = buildList { while (moveToNext()) add(row()) }
private fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column))
private fun Cursor.textOrNull(column: String): String? = getString(getColumnIndexOrThrow(column))
private fun Cursor.number(column: String): Long = getLong(getColumnIndexOrThrow(column))
private fun Cursor.flag(column: String): Boolean = number(column) != 0L
