package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.random.Random

class ExpansionTest {
    private val sample = Rule("mail1", "mail1@hotmail.com")
    private val context = TemplateContext(ZonedDateTime.parse("2026-12-31T23:30:00+01:00[Europe/Amsterdam]"), Locale.ENGLISH)

    private fun planExpansion(rule: Rule, before: CharSequence, after: String, spaceIndex: Int, cursor: Int) =
        planExpansion(rule, before, after, spaceIndex, cursor, context)

    @Test
    fun consumesLiteralSpaceAndDefaultsToCaseInsensitive() {
        assertEquals(Expansion("mail1@hotmail.com", 17), planExpansion(sample, "MAIL1", "MAIL1 ", 5, 6))
        assertNull(planExpansion(sample.copy(caseSensitive = true), "MAIL1", "MAIL1 ", 5, 6))
        assertNull(planExpansion(sample, "mail1", "mail1\t", 5, 6))
        assertNull(planExpansion(sample, "mail1", "mail1\n", 5, 6))
        assertNull(planExpansion(sample, "mail1", "mail1\u00A0", 5, 6))
    }

    @Test
    fun preservesUnicodeSurroundingsAndUsesUtf16Cursor() {
        val prefix = "👍\n"
        val suffix = "\tZoë 👋"
        val replacement = "hello 🙌"
        val index = prefix.length + sample.trigger.length
        assertEquals(
            Expansion(prefix + replacement + " " + suffix, prefix.length + replacement.length + 1),
            planExpansion(
                sample.copy(replacement = replacement, keepSpace = true),
                prefix + "mail1" + suffix, prefix + "mail1 " + suffix, index, index + 1,
            ),
        )
        val emojiRule = Rule("😀", "Smiling")
        assertEquals(Expansion("Smiling", 7), planExpansion(emojiRule, "😀", "😀 ", 2, 3))
    }

    @Test
    fun wordBoundaryRejectsLettersNumbersMarksConnectorsAndSupplementaryLetters() {
        for (prefix in listOf("x", "é", "4", "_", "e\u0301", "𐐷", "\u200D")) {
            val text = prefix + "mail1"
            assertNull(planExpansion(sample, text, text + " ", text.length, text.length + 1))
        }
        assertEquals(
            Expansion("(mail1@hotmail.com)", 18),
            planExpansion(sample, "(mail1)", "(mail1 )", 6, 7),
        )
    }

    @Test
    fun rejectsOtherEditsAndInvalidCursors() {
        assertNull(planExpansion(sample, "xmail1", " mail1 ", 6, 7))
        assertNull(planExpansion(sample, "mai", "mail1 ", 5, 6))
        assertNull(planExpansion(sample, "mail1", "mail1 ", 5, 5))
        assertNull(planExpansion(sample, "mail1", "mail1 ", Int.MAX_VALUE, Int.MIN_VALUE))
        assertNull(planExpansion(sample, "mail1 ", "mail1 ", 5, 6))
        assertNull(planExpansion(sample, "none", "none ", 4, 5))
    }

    @Test
    fun rejectsServiceEditsAndAnIdenticalReplacement() {
        val original = "mail1 "
        val result = planExpansion(sample, "mail1", original, 5, 6)!!
        assertNull(planExpansion(sample, original, result.text, 5, result.cursor))
        assertNull(planExpansion(sample.copy(replacement = "mail1", keepSpace = true), "mail1", original, 5, 6))
    }

    @Test
    fun longestMatchingRuleForTheAppWins() {
        val rules = listOf(
            Rule("m1", "short"), Rule("@m1", "long"), Rule("chat", "only here", apps = setOf("a")),
            Rule("off", "never", enabled = false),
        )
        fun type(text: String, app: String = "a") =
            rules.planFor(app, text, "$text ", text.length, text.length + 1, context)?.text
        assertEquals("long", type("@m1"))
        assertEquals("short", type("m1"))
        assertEquals("only here", type("chat"))
        assertNull(type("chat", app = "b"))
        assertNull(type("off"))
    }

    @Test
    fun ruleValidationKeepsTheReplacementOnOneLine() {
        assertEquals(emptySet<RuleProblem>(), Rule("é😀", "À 😀 b").problems())
        assertEquals(setOf(RuleProblem.TRIGGER_EMPTY), Rule("", "A").problems())
        assertEquals(setOf(RuleProblem.TRIGGER_WHITESPACE), Rule("a b", "A").problems())
        assertEquals(setOf(RuleProblem.REPLACEMENT_EMPTY), Rule("a", "  ").problems())
        for (text in listOf("a\nb", "a\r\nb", "a\tb", "a\u2028b", "a\u0085b")) {
            assertEquals(setOf(RuleProblem.REPLACEMENT_LINE_BREAK), Rule("a", text).problems())
            assertEquals("a b", text.toSingleLine())
        }
        assertEquals(setOf(RuleProblem.NO_APPS), Rule("a", "b", apps = emptySet()).problems())
        assertEquals(
            setOf(RuleProblem.TRIGGER_TOO_LONG, RuleProblem.REPLACEMENT_TOO_LONG, RuleProblem.NOTE_TOO_LONG),
            Rule("a".repeat(65), "b".repeat(1001), note = "c".repeat(501)).problems(),
        )
    }

    @Test
    fun keysOverwrittenByAnExpansionComeBack() {
        val original = Expansion("(mail1 )", 7)
        val written = planExpansion(sample, "(mail1)", "(mail1 )", 6, 7)!!
        // "xy" was typed too early and overwritten, "z" came after the expansion.
        assertEquals(
            Expansion("(mail1@hotmail.comxyz)", 21),
            written.recover(original, "(mail1 xy)", Expansion("(mail1@hotmail.comz)", 19)),
        )
        assertEquals(Expansion("(mail1@hotmail.comx)", 19), written.recover(original, "(mail1 x)", written))
        assertNull(written.recover(original, "(mail1 )", written))
        assertNull(written.recover(original, "(mail1 x)", Expansion("something else", 3)))
        assertNull(written.recover(original, "(mail1 x)", Expansion(written.text, 2)))
        assertNull(written.recover(original, "(mail1", written))
    }

    @Test
    fun smallestChangeGivesTheSameResult() {
        for ((trigger, replacement) in listOf("mail1" to "mail1@hotmail.com", "xx" to "x", "abc" to "ab", "a" to "b", "\uD83D\uDE00" to "\uD83D\uDE01")) {
            for ((head, tail) in listOf("" to "", "x " to "x", "a\n" to "xx b")) {
                val text = "$head$trigger $tail"
                val cursor = text.length - tail.length
                val edit = planExpansion(Rule(trigger, replacement), head + trigger + tail, text, cursor - 1, cursor)!!
                val (start, typed) = edit.changeFrom(text, cursor)
                assertEquals(edit.text, text.replaceRange(start, cursor, typed))
            }
        }
    }

    /** Random edits must never throw, and may only change the shortcut itself. */
    @Test
    fun randomEditsOnlyReplaceTheShortcut() {
        val random = Random(42)
        val pieces = listOf("mail1", "MAIL1", " ", "a", "_", "é", "😀", "\n", "\uD83D", "\uDE00", "{date}", "(", "\u200D")
        var expanded = 0
        repeat(50_000) {
            fun text() = List(random.nextInt(5)) { pieces.random(random) }.joinToString("")
            val prefix = text() + listOf("", "mail1").random(random)
            val suffix = text()
            val before = if (random.nextInt(4) == 0) text() else prefix + suffix
            val index = if (random.nextInt(4) == 0) random.nextInt(-2, 12) else prefix.length
            val typed = "$prefix $suffix"
            val plan = planExpansion(sample, before, typed, index, index + 1) ?: return@repeat
            expanded++
            val kept = typed.take(index - sample.trigger.length)
            assertEquals(kept + sample.replacement + typed.drop(index + 1), plan.text)
            assertEquals(kept.length + sample.replacement.length, plan.cursor)
        }
        assertTrue(expanded > 1_000)
    }

    @Test
    fun keysTypedDuringAChangeEndUpWhereTypingContinues() {
        val from = Expansion("x bb y", 5)
        val to = Expansion("x text b y", 9)
        fun settled(text: String) = to.withLateKeys(from, text)
        assertEquals(to, settled("x text b y"))
        assertEquals(Expansion("x text b dey", 11), settled("x text b dey"))
        // This key replaced the selected shortcut, just before the replacement arrived.
        assertEquals(Expansion("x text b dy", 10), settled("x dtext b y"))
        assertEquals(Expansion("x text b dey", 11), settled("x dtext b ey"))
        // "be" was already there when "n" replaced the shortcut, and "d" came last.
        assertEquals(Expansion("x text b bendy", 13), to.withLateKeys(from, "x ntext b bedy", late = "be"))
        // Something else changed the field, or the change has not arrived.
        assertNull(settled("x bb y"))
        assertNull(settled("text b "))

        val marker = Expansion("()", 1)
        assertEquals(Expansion("(d)", 2), marker.withLateKeys(Expansion("cc ", 3), "()d"))
        assertEquals(Expansion("(d)", 2), marker.withLateKeys(Expansion("cc ", 3), "d()"))
    }

    @Test
    fun onlyATypedSpaceCounts() {
        assertEquals("x aa", textBeforeSpace("x aa ", "x aa", from = 4, added = 1, removed = 0))
        assertEquals("aax", textBeforeSpace("aa x", "aax", from = 2, added = 1, removed = 0))
        assertNull(textBeforeSpace("x aa", "x a", from = 3, added = 1, removed = 0))
        assertNull(textBeforeSpace("aa ", "aa x", from = 3, added = 0, removed = 1))
        assertNull(textBeforeSpace("aa ", "", from = 0, added = 3, removed = 0))

        // Recorded from Android WebView 158. It ignores a space at the end and repeats the edit before it.
        assertEquals("end mail1", textBeforeSpace("end mail1\u00A0", "end mail", from = 8, added = 1, removed = 0))
        assertEquals("end m", textBeforeSpace("end m\u00A0", "end", from = 3, added = 2, removed = 0))
        assertNull(textBeforeSpace("end\u00A0", "", from = 0, added = 3, removed = 0))
        assertNull(textBeforeSpace("end mail1\u00A0", "end mail1 x", from = 9, added = 0, removed = 2))
    }
}
