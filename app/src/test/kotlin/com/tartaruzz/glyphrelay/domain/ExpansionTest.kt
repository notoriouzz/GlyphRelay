package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpansionTest {
    private val sample = Rule("mail1", "mail1@hotmail.com")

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
        val replacement = "hello\n🙌"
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
    fun ruleValidationAllowsPlainUnicodeAndRejectsWhitespaceInTrigger() {
        assertTrue(Rule("é😀", "À\n\t😀").isValid())
        assertFalse(Rule("", "A").isValid())
        assertFalse(Rule("a b", "A").isValid())
        assertFalse(Rule("a", " \t ").isValid())
    }
}
