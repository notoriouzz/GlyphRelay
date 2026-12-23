package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferTest {
    private var next = 0
    private val newId = { "new${next++}" }
    private val library = Library()
        .saveGroup("g", "Work")
        .save(Rule("mail1", "old@example.com", id = "1", groupId = "g"), 1)
        .save(Rule("tel", "+31 6 12345678", id = "2"), 2)

    private fun file(vararg rules: Rule, group: String? = null) = TransferFile(rules.map { PortableRule(it, group) })

    @Test
    fun csvKeepsEveryValue() {
        val texts = listOf(
            "plain", "a,b;c", "say \"hi\"", "=1+1", "'=1+1", "''quoted", "+31 6", "-5", "@name", "é 😀 \u2192", " spaced ", "'", "\"",
        )
        val rules = texts.mapIndexed { index, text ->
            Rule("t$index", text, caseSensitive = index % 2 == 0, keepSpace = index % 3 == 0, enabled = index % 5 != 0,
                apps = if (index % 4 == 0) setOf("com.b", "com.a") else null, note = "$text\nsecond line")
        }
        val source = TransferFile(rules.mapIndexed { index, rule -> PortableRule(rule, "Group, \"A\"".takeIf { index < 2 }) })
        assertEquals(source.rules, readCsv(source.toCsv()).rules)
        assertTrue(source.toCsv().startsWith("\uFEFFshortcut,replacement,"))
        // No cell may start a formula in a spreadsheet.
        assertTrue(Regex("(^|,)\"?[=+@-]", RegexOption.MULTILINE).findAll(TransferFile(rules.map { PortableRule(it.copy(note = "")) }).toCsv()).none())
    }

    @Test
    fun csvFromASpreadsheet() {
        val rules = readCsv("Replacement;Shortcut;enabled\r\nHello there;hi;NO\r\n;;\r\n\"two\nlines\";tw;").rules.map { it.rule }
        assertEquals(listOf(Rule("hi", "Hello there", enabled = false), Rule("tw", "two lines")), rules)
    }

    @Test
    fun brokenCsvIsRefusedWithItsLine() {
        fun line(text: String) = assertThrows(BadFile::class.java) { readCsv(text) }.line
        assertEquals(1, line(""))
        assertEquals(1, line("a,b\nc,d"))
        assertEquals(2, line("shortcut,replacement\na,b,c"))
        assertEquals(3, line("shortcut,replacement\na,b\nc,\"open"))
        assertEquals(2, line("shortcut,replacement,enabled\na,b,maybe"))
        assertEquals(2, line("shortcut,replacement,apps\na,b,../etc"))
    }

    @Test
    fun mergeSkipsOrReplacesTheSameShortcut() {
        val incoming = file(Rule("MAIL1", "new@example.com"), Rule("x", "y"), Rule("b d", "y"), group = "work")
        val skip = library.merge(incoming, replace = false, 9, newId)
        assertEquals(listOf(1, 0, 1, 1), listOf(skip.added, skip.replaced, skip.skipped, skip.invalid))
        assertEquals("old@example.com", skip.library.rules.first { it.id == "1" }.replacement)
        assertEquals(library.groups, skip.library.groups)
        assertEquals("g", skip.library.rules.last().groupId)

        val replace = library.merge(incoming, replace = true, 9, newId)
        assertEquals(listOf(1, 1, 0, 1), listOf(replace.added, replace.replaced, replace.skipped, replace.invalid))
        assertEquals("new@example.com", replace.library.rules.first { it.id == "1" }.replacement)
        assertEquals(3, replace.library.rules.size)
    }

    @Test
    fun replacingCountsEveryRuleThatDisappears() {
        val scoped = Library().save(Rule("sig", "work", id = "1", apps = setOf("com.a")), 1)
            .save(Rule("sig", "home", id = "2", apps = setOf("com.b")), 2)
        val merge = scoped.merge(file(Rule("sig", "everywhere")), replace = true, 9, newId)
        assertEquals(listOf("everywhere"), merge.library.rules.map { it.replacement })
        assertEquals(listOf(0, 2), listOf(merge.added, merge.replaced))
    }

    @Test
    fun rulesForOtherAppsAndDuplicatesInTheFileSurvive() {
        val scoped = library.save(Rule("only", "a", id = "3", apps = setOf("com.a")), 3)
        assertEquals(1, scoped.merge(file(Rule("only", "b", apps = setOf("com.b"))), false, 9, newId).added)

        val twice = library.merge(file(Rule("dup", "first"), Rule("dup", "second")), false, 9, newId).library
        assertEquals(listOf(true, false), twice.rules.filter { it.trigger == "dup" }.map { it.enabled })
    }

    @Test
    fun backupRestoresTheSameLibrary() {
        val full = library.saveGroup("empty", "Empty").save(Rule("tel", "other", id = "3", enabled = false), 3)
        val restored = full.toFile().restored(9, newId)
        assertEquals(0, restored.invalid + restored.skipped + restored.replaced)
        fun Library.content() = toFile().copy(
            rules = toFile().rules.map { it.copy(rule = it.rule.copy(id = "", groupId = null, position = 0)) },
        )
        assertEquals(full.content(), restored.library.content())
    }

    @Test
    fun selectionOnlyContainsItsOwnGroups() {
        assertEquals(emptyList<String>(), library.toFile(setOf("2")).groups)
        assertEquals("None\n  tel \u2192 +31 6 12345678\n\nWork\n  mail1 \u2192 old@example.com\n", library.toFile().toText("None"))
    }
}
