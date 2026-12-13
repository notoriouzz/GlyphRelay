package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZonedDateTime
import java.util.Locale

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
}
