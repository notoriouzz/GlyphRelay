package com.tartaruzz.glyphrelay.domain

internal data class Group(val id: String, val name: String, val position: Int = 0)

/** Every rule and group. All changes are pure functions so the store can save a result atomically. */
internal data class Library(
    val rules: List<Rule> = emptyList(),
    val groups: List<Group> = emptyList(),
)

internal enum class SortOrder { ALPHABETICAL, MODIFIED, MANUAL }

internal enum class GroupProblem { EMPTY, TOO_LONG, RESERVED, DUPLICATE }

internal const val MAX_GROUP_NAME = 30
private val reservedGroupNames = setOf("all", "alles")

/** Two enabled rules conflict when the same typed text in the same app could trigger both. */
internal fun Rule.conflictsWith(other: Rule): Boolean =
    id != other.id && enabled && other.enabled &&
        trigger.equals(other.trigger, ignoreCase = !(caseSensitive && other.caseSensitive)) &&
        (apps == null || other.apps == null || apps.any(other.apps::contains))

internal fun Library.conflictFor(rule: Rule): Rule? = rules.firstOrNull(rule::conflictsWith)

internal fun Library.save(rule: Rule, now: Long): Library {
    require(rule.problems().isEmpty() && conflictFor(rule) == null)
    val checked = rule.copy(
        groupId = rule.groupId?.takeIf { id -> groups.any { it.id == id } },
        modifiedAt = now,
    )
    return if (rules.any { it.id == rule.id }) {
        copy(rules = rules.map { if (it.id == rule.id) checked else it })
    } else {
        copy(
            rules = rules + checked.copy(
                createdAt = now,
                position = (rules.maxOfOrNull(Rule::position) ?: -1) + 1,
            ),
        )
    }
}

internal fun Library.delete(ids: Set<String>): Library = copy(rules = rules.filterNot { it.id in ids })

/** Puts deleted rules back. A rule that conflicts by now returns disabled, so nothing is lost. */
internal fun Library.restore(deleted: List<Rule>): Library = deleted.fold(this) { library, rule ->
    if (library.rules.any { it.id == rule.id }) return@fold library
    val safe = rule.copy(
        enabled = rule.enabled && library.conflictFor(rule) == null,
        groupId = rule.groupId?.takeIf { id -> library.groups.any { it.id == id } },
    )
    library.copy(rules = library.rules + safe)
}

/** Enabling skips rules that would conflict. Compare the result to find out which ones. */
internal fun Library.setEnabled(ids: Set<String>, enabled: Boolean): Library =
    ids.fold(this) { library, id ->
        val rule = library.rules.firstOrNull { it.id == id } ?: return@fold library
        val changed = rule.copy(enabled = enabled)
        if (enabled && library.conflictFor(changed) != null) return@fold library
        library.copy(rules = library.rules.map { if (it.id == id) changed else it })
    }

internal fun Library.moveToGroup(ids: Set<String>, groupId: String?): Library {
    require(groupId == null || groups.any { it.id == groupId })
    return copy(rules = rules.map { if (it.id in ids) it.copy(groupId = groupId) else it })
}

/** Applies a new order to the given rules only. Rules outside the list keep their place. */
internal fun Library.reorder(orderedIds: List<String>): Library {
    val all = visibleRules(null, "", SortOrder.MANUAL).map(Rule::id)
    val moving = orderedIds.toSet()
    require(moving.size == orderedIds.size && all.containsAll(moving))
    val next = orderedIds.iterator()
    val positions = all.map { if (it in moving) next.next() else it }.withIndex().associate { it.value to it.index }
    return copy(rules = rules.map { it.copy(position = positions.getValue(it.id)) })
}

internal fun Library.groupProblem(name: String, ownId: String? = null): GroupProblem? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> GroupProblem.EMPTY
        trimmed.length > MAX_GROUP_NAME || trimmed.any(Char::isISOControl) -> GroupProblem.TOO_LONG
        trimmed.lowercase() in reservedGroupNames -> GroupProblem.RESERVED
        groups.any { it.id != ownId && it.name.equals(trimmed, ignoreCase = true) } -> GroupProblem.DUPLICATE
        else -> null
    }
}

internal fun Library.saveGroup(id: String, name: String): Library {
    require(groupProblem(name, id) == null)
    val trimmed = name.trim()
    return if (groups.any { it.id == id }) {
        copy(groups = groups.map { if (it.id == id) it.copy(name = trimmed) else it })
    } else {
        copy(groups = groups + Group(id, trimmed, (groups.maxOfOrNull(Group::position) ?: -1) + 1))
    }
}

/** Deleting a group keeps its rules. They stay visible under All. */
internal fun Library.deleteGroup(id: String): Library = copy(
    rules = rules.map { if (it.groupId == id) it.copy(groupId = null) else it },
    groups = groups.filterNot { it.id == id },
)

internal fun Library.shiftGroup(id: String, by: Int): Library {
    val ordered = groups.sortedBy(Group::position).toMutableList()
    val from = ordered.indexOfFirst { it.id == id }
    val to = from + by
    if (from < 0 || to !in ordered.indices) return this
    ordered.add(to, ordered.removeAt(from))
    return copy(groups = ordered.mapIndexed { index, group -> group.copy(position = index) })
}

internal fun Library.visibleRules(groupId: String?, query: String, sort: SortOrder): List<Rule> {
    val needle = query.trim()
    val byTrigger = compareBy<Rule, String>(String.CASE_INSENSITIVE_ORDER) { it.trigger }.thenBy { it.id }
    return rules.filter { rule ->
        (groupId == null || rule.groupId == groupId) &&
            (needle.isEmpty() || rule.trigger.contains(needle, ignoreCase = true) ||
                rule.replacement.contains(needle, ignoreCase = true))
    }.sortedWith(
        when (sort) {
            SortOrder.ALPHABETICAL -> byTrigger
            SortOrder.MODIFIED -> compareByDescending(Rule::modifiedAt).then(byTrigger)
            SortOrder.MANUAL -> compareBy(Rule::position).then(byTrigger)
        },
    )
}
