package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {
    private fun rule(id: String, trigger: String = id, apps: Set<String>? = null) =
        Rule(trigger, "text $id", id = id, apps = apps)

    private fun library(vararg rules: Rule) = rules.fold(Library()) { library, rule -> library.save(rule, 1) }

    private fun Library.ids(sort: SortOrder = SortOrder.MANUAL, group: String? = null, query: String = "") =
        visibleRules(group, query, sort).map(Rule::id)

    @Test
    fun conflictsFollowCaseModesAndScopes() {
        val global = rule("1", "Mail")
        assertTrue(global.conflictsWith(rule("2", "mail")))
        assertTrue(global.conflictsWith(rule("2", "mail", setOf("a"))))
        assertFalse(global.conflictsWith(rule("1", "mail")))
        assertFalse(global.conflictsWith(rule("2", "mail").copy(enabled = false)))
        assertFalse(rule("1", "mail", setOf("a")).conflictsWith(rule("2", "mail", setOf("b"))))
        assertTrue(rule("1", "mail", setOf("a", "b")).conflictsWith(rule("2", "mail", setOf("b"))))
        val exact = global.copy(caseSensitive = true)
        assertFalse(exact.conflictsWith(rule("2", "mail").copy(caseSensitive = true)))
        assertTrue(exact.conflictsWith(rule("2", "mail")))
        assertThrows(IllegalArgumentException::class.java) { library(global, rule("2", "mail")) }
    }

    @Test
    fun savingKeepsIdentityPositionAndCreationTime() {
        val saved = library(rule("a"), rule("b")).save(rule("a").copy(trigger = "z", position = 0, createdAt = 1), 9)
        val changed = saved.rules.first { it.id == "a" }
        assertEquals("z", changed.trigger)
        assertEquals(1, changed.createdAt)
        assertEquals(9, changed.modifiedAt)
        assertEquals(listOf("a", "b"), saved.ids())
        assertEquals(listOf("a", "b"), saved.ids(SortOrder.MODIFIED))
        assertEquals(listOf("b", "a"), saved.ids(SortOrder.ALPHABETICAL))
        assertNull(library(rule("a").copy(groupId = "missing")).rules.single().groupId)
    }

    @Test
    fun restoreBringsRulesBackAndDisablesNewConflicts() {
        val start = library(rule("a"), rule("b"))
        val without = start.delete(setOf("a"))
        assertEquals(listOf("b"), without.ids())
        assertEquals(start.rules.toSet(), without.restore(start.rules.filter { it.id == "a" }).rules.toSet())
        val taken = without.save(rule("new", "A"), 2).restore(start.rules)
        assertEquals(3, taken.rules.size)
        assertFalse(taken.rules.first { it.id == "a" }.enabled)
    }

    @Test
    fun enablingSkipsConflictsIncludingThoseInsideTheSelection() {
        val off = library(rule("a", "x").copy(enabled = false), rule("b", "X").copy(enabled = false), rule("c"))
        val on = off.setEnabled(setOf("a", "b", "c"), true)
        assertEquals(listOf(true, false, true), on.rules.map(Rule::enabled))
        assertTrue(on.setEnabled(setOf("a", "b", "c"), false).rules.none(Rule::enabled))
    }

    @Test
    fun deletingAGroupKeepsItsRules() {
        val grouped = Library().saveGroup("g", " Work ").save(rule("a").copy(groupId = "g"), 1).save(rule("b"), 1)
        assertEquals("Work", grouped.groups.single().name)
        assertEquals(listOf("a"), grouped.ids(group = "g"))
        val after = grouped.deleteGroup("g")
        assertEquals(listOf("a", "b"), after.ids())
        assertTrue(after.groups.isEmpty() && after.rules.all { it.groupId == null })
        assertEquals(listOf("a", "b"), grouped.moveToGroup(setOf("b"), "g").ids(group = "g"))
        assertThrows(IllegalArgumentException::class.java) { grouped.moveToGroup(setOf("a"), "missing") }
    }

    @Test
    fun groupNamesAreCheckedAndOrdered() {
        val groups = Library().saveGroup("1", "Een").saveGroup("2", "Twee").saveGroup("3", "Drie")
        assertEquals(GroupProblem.EMPTY, groups.groupProblem("  "))
        assertEquals(GroupProblem.RESERVED, groups.groupProblem("ALLES"))
        assertEquals(GroupProblem.DUPLICATE, groups.groupProblem("een "))
        assertNull(groups.groupProblem("een", "1"))
        assertEquals(GroupProblem.TOO_LONG, groups.groupProblem("x".repeat(31)))
        fun Library.order() = this.groups.sortedBy(Group::position).map(Group::id)
        assertEquals(listOf("3", "1", "2"), groups.shiftGroup("3", -1).shiftGroup("3", -1).order())
        assertEquals(listOf("1", "2", "3"), groups.shiftGroup("1", -1).order())
    }

    @Test
    fun reorderingAGroupLeavesOtherRulesInPlace() {
        val start = library(rule("a"), rule("b"), rule("c"), rule("d"))
        assertEquals(listOf("c", "b", "a", "d"), start.reorder(listOf("c", "a")).ids())
        // Undo can give two rules the same position. Reordering must still produce one clear order.
        val tied = start.copy(rules = start.rules.map { it.copy(position = 5) })
        assertEquals(listOf("d", "b", "c", "a"), tied.reorder(listOf("d", "a")).ids())
    }

    @Test
    fun searchLooksInBothColumnsWithinTheGroup() {
        val start = Library().saveGroup("g", "G").save(rule("a", "Mail").copy(groupId = "g"), 1).save(rule("b", "tel"), 1)
        assertEquals(listOf("a"), start.ids(query = " mail "))
        assertEquals(listOf("a", "b"), start.ids(query = "TEXT"))
        assertEquals(listOf("a"), start.ids(query = "text", group = "g"))
    }
}
