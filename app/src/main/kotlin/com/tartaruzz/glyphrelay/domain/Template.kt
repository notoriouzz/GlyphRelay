package com.tartaruzz.glyphrelay.domain

import java.time.DateTimeException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

internal const val DEFAULT_DATE = "dd-MM-yyyy"
internal const val DEFAULT_TIME = "HH:mm"

/** Everything a replacement may depend on, so the same input always gives the same text. */
internal data class TemplateContext(
    val now: ZonedDateTime,
    val locale: Locale,
    val datePattern: String = DEFAULT_DATE,
    val timePattern: String = DEFAULT_TIME,
)

/** [cursor] is the position of `{cursor}`, or the end of the text. */
internal data class Rendered(val text: String, val cursor: Int)

// {date} {date+7} {date-1:d MMMM} {time} {time:HH.mm} {week} {cursor}. An extra { in front keeps the token as text.
// Other text in braces is never touched.
private val token = Regex("""(\{?)\{(date|time|week|cursor)(|[+:-][^{}]*)\}""")
private val dateArgument = Regex("""([+-]\d{1,4})?(?::(.+))?""")

internal fun String.render(context: TemplateContext): Rendered {
    val out = StringBuilder()
    var cursor = -1
    var copied = 0
    for (match in token.findAll(this)) {
        out.append(this, copied, match.range.first)
        copied = match.range.last + 1
        val (escape, name, argument) = match.destructured
        when {
            escape.isNotEmpty() -> out.append(match.value, 1, match.value.length)
            name == "cursor" && argument.isEmpty() -> if (cursor < 0) cursor = out.length
            else -> out.append(value(name, argument, context) ?: match.value)
        }
    }
    out.append(this, copied, length)
    return Rendered(out.toString(), if (cursor < 0) out.length else cursor)
}

/** True when a token is recognized but cannot work, or when there is more than one `{cursor}`. */
internal fun String.hasTemplateError(): Boolean {
    val sample = TemplateContext(ZonedDateTime.parse("2026-01-31T12:00:00Z"), Locale.ENGLISH)
    val tokens = token.findAll(this).map { it.destructured }.filter { (escape) -> escape.isEmpty() }.toList()
    val (cursors, others) = tokens.partition { (_, name, argument) -> name == "cursor" && argument.isEmpty() }
    return cursors.size > 1 || others.any { (_, name, argument) -> value(name, argument, sample) == null }
}

internal fun String.hasTemplate(): Boolean = token.containsMatchIn(this)

private fun value(name: String, argument: String, context: TemplateContext): String? = when (name) {
    "date" -> dateArgument.matchEntire(argument)?.destructured?.let { (days, pattern) ->
        context.now.plusDays(days.ifEmpty { "0" }.toLong()).text(pattern.ifEmpty { context.datePattern }, context.locale)
    }
    "time" -> when {
        argument.isEmpty() -> context.now.text(context.timePattern, context.locale)
        argument.length > 1 && argument[0] == ':' -> context.now.text(argument.drop(1), context.locale)
        else -> null
    }
    "week" -> if (argument.isEmpty()) context.now.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString() else null
    else -> null
}

private fun ZonedDateTime.text(pattern: String, locale: Locale): String? = try {
    format(DateTimeFormatter.ofPattern(pattern, locale))
} catch (_: IllegalArgumentException) {
    null
} catch (_: DateTimeException) {
    null
}
