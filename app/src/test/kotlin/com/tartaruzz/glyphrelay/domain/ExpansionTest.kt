package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(Expansion("Mail1@hotmail.com", 17), planExpansion(sample, "MAIL1", "MAIL1 ", 5, 6))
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
    fun aShortcutWithACapitalStartsTheTextWithACapital() {
        fun type(text: String, rule: Rule) = planExpansion(rule, text, "$text ", text.length, text.length + 1)?.text
        val nav = Rule("nav", "naar aanleiding van NS en {week}")
        assertEquals("naar aanleiding van NS en 53", type("nav", nav))
        assertEquals("Naar aanleiding van NS en 53", type("Nav", nav))
        assertEquals("Naar aanleiding van NS en 53", type("NAV", nav))
        assertEquals("naar aanleiding van NS en 53", type("nAV", nav))
        assertEquals("Goed. Naar aanleiding van NS en 53", type("Goed. Nav", nav))
        // A capital further on is a slip, so the text stays as saved.
        for (slip in listOf("bIjv", "biJv", "bijV", "bIJV")) assertEquals("bijvoorbeeld", type(slip, Rule("bijv", "bijvoorbeeld")))
        assertEquals("Één", type("Een1", Rule("een1", "één")))
        // Only a letter at the very start changes, and an exact shortcut keeps its text exactly.
        assertEquals("2 dagen", type("Dg", Rule("dg", "2 dagen")))
        assertEquals("iPhone", type("Ip", Rule("Ip", "iPhone", caseSensitive = true)))
        // The place of the cursor stays the same.
        assertEquals(Expansion("Beste ,", 6), planExpansion(Rule("bst", "beste {cursor},"), "Bst", "Bst ", 3, 4))
    }

    @Test
    fun aKeyboardThatCorrectsTheCapitalsWithTheSpaceStillCounts() {
        fun type(before: String, text: String, from: Int, added: Int, removed: Int, rule: Rule = Rule("bijv", "bijvoorbeeld")) =
            textBeforeSpace(text, before, from, added, removed)
                ?.let { planExpansion(rule, it, text, from + added - 1, from + added, context)?.text }
        // Measured on a Galaxy S22+ in Compose and in a web editor.
        assertEquals("al bijvoorbeeld", type("al bIjv", "al bijv ", 4, 4, 3))
        // The whole word, a new capital at the start, and text behind the cursor.
        assertEquals("al bijvoorbeeld", type("al bIjv", "al bijv ", 3, 5, 4))
        assertEquals("Bijvoorbeeld", type("bijv", "Bijv ", 0, 5, 4))
        assertEquals("bijvoorbeeld x", type("bIjv x", "bijv  x", 1, 4, 3))
        // Another word, several words, or no space at the end is not a corrected shortcut.
        assertEquals(null, type("al bijn", "al bijv ", 6, 2, 1))
        assertEquals(null, type("AL BIJV", "al bijv ", 0, 8, 7))
        assertEquals(null, type("al bIjv", "al bijvx", 4, 4, 3))
    }

    @Test
    fun theTestFieldKnowsEveryRuleThatIsOn() {
        val rules = listOf(
            Rule("all", "1", id = "1"), Rule("chat", "2", id = "2", apps = setOf("a")),
            Rule("Chat", "3", id = "3", apps = setOf("b")), Rule("off", "4", id = "4", enabled = false),
        )
        assertEquals(listOf("1", "2"), rules.testable().map(Rule::id))
        assertEquals("2", rules.testable().planFor("test", "chat", "chat ", 4, 5, context)?.text)
    }

    @Test
    fun onlyAReplacedShortcutCountsAsWorked() {
        val rule = Rule("teh", "the")
        assertTrue(rule.worked("say Teh ", "say the") { "the" })
        assertFalse(rule.worked("say th", "say the") { "the" })
        assertFalse(rule.worked("the teh", "the teh ") { "the" })
        assertFalse(rule.copy(caseSensitive = true).worked("Teh ", "the") { "the" })
        assertTrue(rule.worked("Teh ", "The") { "the" })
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
            val expected = if (typed[kept.length] == 'M') "Mail1@hotmail.com" else sample.replacement
            assertEquals(kept + expected + typed.drop(index + 1), plan.text)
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
