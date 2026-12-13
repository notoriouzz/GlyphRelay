package com.tartaruzz.glyphrelay.domain

internal data class Rule(
    val trigger: String,
    val replacement: String,
    val caseSensitive: Boolean = false,
    val keepSpace: Boolean = false,
) {
    fun isValid(): Boolean = trigger.isNotEmpty() &&
        trigger.none { it.isWhitespace() || it.isISOControl() } &&
        replacement.isNotBlank()
}

internal data class Expansion(val text: String, val cursor: Int)

internal fun planExpansion(
    rule: Rule,
    before: CharSequence,
    after: String,
    spaceIndex: Int,
    cursor: Int,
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

    val insertion = if (rule.keepSpace) rule.replacement + " " else rule.replacement
    val result = after.replaceRange(start, cursor, insertion)
    if (result == after) return null
    return Expansion(result, start + insertion.length)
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
