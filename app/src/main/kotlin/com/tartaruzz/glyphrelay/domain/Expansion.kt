package com.tartaruzz.glyphrelay.domain

internal data class Rule(
    val trigger: String,
    val replacement: String,
    val caseSensitive: Boolean = false,
    val keepSpace: Boolean = false,
    val id: String = "",
    val groupId: String? = null,
    val enabled: Boolean = true,
    /** Packages this rule is limited to. Null means every app. */
    val apps: Set<String>? = null,
    val note: String = "",
    val createdAt: Long = 0,
    val modifiedAt: Long = 0,
    val position: Int = 0,
) {
    /** A shortcut becomes a word or short text on one line. Line breaks are never allowed. */
    fun problems(): Set<RuleProblem> = buildSet {
        if (trigger.isEmpty()) add(RuleProblem.TRIGGER_EMPTY)
        if (trigger.any { it.isWhitespace() || it.isISOControl() }) add(RuleProblem.TRIGGER_WHITESPACE)
        if (trigger.length > MAX_TRIGGER) add(RuleProblem.TRIGGER_TOO_LONG)
        if (replacement.replace("{cursor}", "").isBlank()) add(RuleProblem.REPLACEMENT_EMPTY)
        if (replacement.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) {
            add(RuleProblem.REPLACEMENT_LINE_BREAK)
        }
        if (replacement.length > MAX_REPLACEMENT) add(RuleProblem.REPLACEMENT_TOO_LONG)
        if (replacement.hasTemplateError()) add(RuleProblem.TEMPLATE)
        if (note.length > MAX_NOTE) add(RuleProblem.NOTE_TOO_LONG)
        if (apps != null && apps.isEmpty()) add(RuleProblem.NO_APPS)
    }
}

internal enum class RuleProblem {
    TRIGGER_EMPTY, TRIGGER_WHITESPACE, TRIGGER_TOO_LONG, REPLACEMENT_EMPTY, REPLACEMENT_LINE_BREAK,
    REPLACEMENT_TOO_LONG, TEMPLATE, NOTE_TOO_LONG, NO_APPS,
}

internal const val MAX_TRIGGER = 64
internal const val MAX_REPLACEMENT = 1000
internal const val MAX_NOTE = 500

private val lineBreaks = Regex("[\\p{Cc}\u2028\u2029]+")

/** Pasted or older text can contain line breaks. They become single spaces. */
internal fun String.toSingleLine(): String = replace(lineBreaks, " ")

internal data class Expansion(val text: String, val cursor: Int)

/** The smallest change that turns [text] into this expansion: replace start until [oldCursor] with the string. */
internal fun Expansion.changeFrom(text: String, oldCursor: Int): Pair<Int, String> {
    val end = this.text.length - (text.length - oldCursor)
    val start = text.commonPrefixWith(this.text).length.coerceAtMost(minOf(oldCursor, end))
    return start to this.text.substring(start, end)
}

/**
 * How the field should look when [now] shows this expansion of [from] plus keys that were typed at the same time.
 * Such a key can be behind the replacement, or in front of it when it replaced the selected shortcut first.
 * The keys in [late] were there before the change, so they come first.
 * Null when [now] shows something else.
 */
internal fun Expansion.withLateKeys(from: Expansion, now: String, late: String = ""): Expansion? {
    val (start, replacement) = changeFrom(from.text, from.cursor)
    val changed = now.insertedAt(Expansion(from.text.removeRange(start, from.cursor), start)) ?: return null
    val at = changed.indexOf(replacement)
    if (at < 0) return null
    val behind = changed.substring(at + replacement.length)
    if (!behind.startsWith(late)) return null
    return plus(late + changed.take(at) + behind.removePrefix(late))
}

/** This expansion with [keys] typed at its cursor. */
internal fun Expansion.plus(keys: String) = Expansion(text.replaceRange(cursor, cursor, keys), cursor + keys.length)

/** The field after one press of backspace, right after this expansion. Null if nothing can be deleted. */
internal fun Expansion.afterBackspace(): Expansion? {
    if (cursor == 0) return null
    val start = text.offsetByCodePoints(cursor, -1)
    return Expansion(text.removeRange(start, cursor), start)
}

/**
 * Puts back keys that were typed while this expansion was being written, and were overwritten by it.
 * [original] is the field the expansion was based on, [typed] the same field with those keys, [now] the field as it is.
 * Null when the field no longer looks like that.
 */
internal fun Expansion.recover(original: Expansion, typed: String, now: Expansion): Expansion? {
    val lost = typed.insertedAt(original) ?: return null
    val later = now.text.insertedAt(this) ?: return null
    if (lost.isEmpty() || now.cursor - cursor !in 0..later.length) return null
    return Expansion(now.text.replaceRange(cursor, cursor, lost), now.cursor + lost.length)
}

/** What was typed at the cursor of [base] to get this text. Null when something else changed too. */
internal fun String.insertedAt(base: Expansion): String? {
    val head = base.text.take(base.cursor)
    val tail = base.text.drop(base.cursor)
    return if (length >= base.text.length && startsWith(head) && endsWith(tail)) substring(head.length, length - tail.length) else null
}

internal const val NO_BREAK_SPACE = '\u00A0'

/**
 * The field before this edit when the edit is one typed space. A keyboard can correct the capitals of the last word
 * in the same edit. The corrected word then counts as typed. Null for every other edit.
 */
internal fun textBeforeSpace(text: String, before: String, from: Int, added: Int, removed: Int): String? {
    fun isSpace(index: Int) = text.getOrNull(index).let { it == ' ' || it == NO_BREAK_SPACE }
    if (removed != 0) {
        val space = from + added - 1
        if (from < 0 || added != removed + 1 || before.length + 1 != text.length || !isSpace(space)) return null
        val corrected = text.removeRange(space, space + 1)
        return corrected.takeIf { it.equals(before, ignoreCase = true) && it.substring(from, space).none(Char::isWhitespace) }
    }
    if (before.length + added == text.length) return before.takeIf { added == 1 && isSpace(from) }
    // Chromium ignores a space at the end of a web editor and repeats the edit before it: the last letter,
    // together with the space in front of a word of one letter.
    return text.dropLast(1).takeIf { added in 1..2 && before.length + added == it.length && isSpace(text.lastIndex) }
}

/** Finds the rule for this app. The longest matching shortcut wins, so the result never depends on order. */
internal fun List<Rule>.planFor(
    app: String,
    before: CharSequence,
    after: String,
    spaceIndex: Int,
    cursor: Int,
    context: TemplateContext,
): Expansion? = filter { it.enabled && (it.apps == null || app in it.apps) }
    .sortedByDescending { it.trigger.length }
    .firstNotNullOfOrNull { planExpansion(it, before, after, spaceIndex, cursor, context) }

/**
 * The rules as they work in the test field of GlyphRelay. Rules for chosen apps work there too. Chosen apps can give
 * one shortcut two meanings, and then the first one counts.
 */
internal fun List<Rule>.testable(): List<Rule> =
    filter(Rule::enabled).distinctBy { if (it.caseSensitive) it.trigger else it.trigger.lowercase() }
        .map { it.copy(apps = null) }

/** The same text with a capital as first letter. A text that starts with something else stays as it is. */
internal fun String.capitalized(): String {
    if (isEmpty()) return this
    val first = codePointAt(0)
    return String(Character.toChars(Character.toTitleCase(first))) + drop(Character.charCount(first))
}

/** True when this field shows the [result] of a rule, with or without the capital that typing can give it. */
internal fun String.shows(result: String): Boolean = result in this || result.capitalized() in this

/** True when this edit of the test field turned the shortcut into the [result]. Typing the result itself does not count. */
internal fun Rule.worked(old: String, new: String, result: () -> String): Boolean =
    old.contains(trigger, ignoreCase = !caseSensitive) && result().let { !old.shows(it) && new.shows(it) }

internal fun planExpansion(
    rule: Rule,
    before: CharSequence,
    after: String,
    spaceIndex: Int,
    cursor: Int,
    context: TemplateContext,
): Expansion? {
    if (spaceIndex !in after.indices || cursor != spaceIndex + 1 ||
        after[spaceIndex] != ' ' || after.length - 1 != before.length
    ) return null

    val start = spaceIndex - rule.trigger.length
    if (start < 0 || !after.regionMatches(
            start, rule.trigger, 0, rule.trigger.length, ignoreCase = !rule.caseSensitive,
        )
    ) return null
    if (start > 0) {
        if (Character.isLowSurrogate(after[start]) && Character.isHighSurrogate(after[start - 1])) {
            return null
        }
        if (isWordCharacter(after.codePointBefore(start))) return null
    }

    for (index in before.indices) {
        val afterIndex = if (index < spaceIndex) index else index + 1
        if (before[index] != after[afterIndex]) return null
    }

    val rendered = rule.replacement.render(context).let {
        // An exact shortcut can have a rule of its own for each spelling, so its text stays exactly as saved.
        if (!rule.caseSensitive && Character.isUpperCase(after.codePointAt(start))) it.copy(text = it.text.capitalized()) else it
    }
    val insertion = if (rule.keepSpace) rendered.text + " " else rendered.text
    val result = after.replaceRange(start, cursor, insertion)
    if (result == after) return null
    // Without `{cursor}` the caret goes behind the kept space.
    val caret = if (rendered.cursor == rendered.text.length) insertion.length else rendered.cursor
    return Expansion(result, start + caret)
}

private fun isWordCharacter(codePoint: Int): Boolean =
    Character.isLetterOrDigit(codePoint) || when (Character.getType(codePoint)) {
        Character.NON_SPACING_MARK.toInt(),
        Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(),
        Character.CONNECTOR_PUNCTUATION.toInt(),
        Character.FORMAT.toInt() -> true
        else -> false
    }
