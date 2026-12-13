package com.tartaruzz.glyphrelay.domain

/** Thrown for a file that cannot be read. [line] is known for CSV only. */
internal class BadFile(val line: Int? = null) : Exception()

private val columns = listOf("shortcut", "replacement", "group", "enabled", "match_capitals", "keep_space", "apps", "note")
private val packageName = Regex("[A-Za-z0-9_.]{1,255}")

// Spreadsheets run a cell that starts with one of these as a formula. An apostrophe in front prevents that.
// Import removes exactly one apostrophe again, so every text survives the round trip.
private val formula = Regex("^'*[=+\\-@\t\r]")
private val guarded = Regex("^'+[=+\\-@\t\r]")

internal fun TransferFile.toCsv(): String = buildString {
    // The byte order mark makes spreadsheets read the file as UTF-8.
    append('\uFEFF').append(columns.joinToString(",")).append("\r\n")
    for ((rule, group) in rules) {
        listOf(
            rule.trigger, rule.replacement, group.orEmpty(), yesNo(rule.enabled), yesNo(rule.caseSensitive),
            yesNo(rule.keepSpace), rule.apps?.sorted()?.joinToString(" ").orEmpty(), rule.note,
        ).joinTo(this, ",") { cell ->
            val safe = if (formula.containsMatchIn(cell)) "'$cell" else cell
            if (safe.any { it in ",;\"\r\n\t" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
        }
        append("\r\n")
    }
}

/** Accepts a comma, semicolon or tab as separator, and any order of columns. Only the first two are required. */
internal fun readCsv(text: String): TransferFile {
    val content = text.removePrefix("\uFEFF")
    val header = content.lineSequence().first()
    val separator = ",;\t".maxBy { mark -> header.count { it == mark } }
    val rows = csvRows(content, separator)
    val names = rows.firstOrNull()?.second?.map { it.trim().lowercase() } ?: throw BadFile(1)
    if ("shortcut" !in names || "replacement" !in names) throw BadFile(1)
    val rules = rows.drop(1).filter { (_, cells) -> cells.any(String::isNotBlank) }.map { (line, cells) ->
        if (cells.size > names.size) throw BadFile(line)
        fun cell(name: String) = cells.getOrNull(names.indexOf(name)).orEmpty()
            .let { if (guarded.containsMatchIn(it)) it.drop(1) else it }
        fun flag(name: String, default: Boolean) = when (cell(name).trim().lowercase()) {
            "" -> default
            "yes", "true", "1" -> true
            "no", "false", "0" -> false
            else -> throw BadFile(line)
        }
        PortableRule(
            Rule(
                cell("shortcut"), cell("replacement").toSingleLine(), flag("match_capitals", false), flag("keep_space", false),
                enabled = flag("enabled", true), note = cell("note"),
                apps = cell("apps").split(' ').filter(String::isNotEmpty).toSet().ifEmpty { null }
                    ?.also { if (!it.arePackageNames()) throw BadFile(line) },
            ),
            cell("group").ifBlank { null },
        )
    }
    if (rules.size > MAX_IMPORT_RULES) throw BadFile()
    return TransferFile(rules, rules.mapNotNull { it.group }.distinct())
}

internal fun Set<String>.arePackageNames() = all(packageName::matches)

private fun yesNo(value: Boolean) = if (value) "yes" else "no"

/** Rows with the line they start on. Quoted cells may contain separators, quotes and line breaks. */
private fun csvRows(text: String, separator: Char): List<Pair<Int, List<String>>> {
    val rows = mutableListOf<Pair<Int, List<String>>>()
    var cells = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var line = 1
    var start = 1
    var index = 0
    fun endRow() {
        cells += cell.toString()
        cell.clear()
        rows += start to cells
        cells = mutableListOf()
    }
    while (index < text.length) {
        val char = text[index++]
        if (char == '\n') line++
        when {
            quoted && char == '"' && text.getOrNull(index) == '"' -> { cell.append('"'); index++ }
            quoted && char == '"' -> quoted = false
            quoted -> cell.append(char)
            char == '"' && cell.isEmpty() -> quoted = true
            char == separator -> { cells += cell.toString(); cell.clear() }
            char == '\r' && text.getOrNull(index) == '\n' -> Unit
            char == '\n' || char == '\r' -> { endRow(); start = line }
            else -> cell.append(char)
        }
    }
    if (quoted) throw BadFile(start)
    if (cell.isNotEmpty() || cells.isNotEmpty()) endRow()
    return rows
}
