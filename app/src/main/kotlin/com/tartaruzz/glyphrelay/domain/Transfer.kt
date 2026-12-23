package com.tartaruzz.glyphrelay.domain

/** A rule outside the library. Its group is a name, because ids mean nothing in another installation. */
internal data class PortableRule(val rule: Rule, val group: String? = null)

/** What an export or backup contains. Only a backup has [settings]. */
internal data class TransferFile(
    val rules: List<PortableRule>,
    val groups: List<String> = emptyList(),
    val settings: Map<String, Any>? = null,
)

internal data class Merge(val library: Library, val added: Int, val replaced: Int, val skipped: Int, val invalid: Int)

internal const val MAX_IMPORT_RULES = 5_000

/** The given rules, or everything including empty groups. */
internal fun Library.toFile(ids: Set<String>? = null, settings: Map<String, Any>? = null): TransferFile {
    val chosen = visibleRules(null, "", SortOrder.MANUAL).filter { ids == null || it.id in ids }
    val names = groups.associate { it.id to it.name }
    return TransferFile(
        rules = chosen.map { PortableRule(it, names[it.groupId]) },
        groups = groups.sortedBy(Group::position)
            .filter { group -> ids == null || chosen.any { it.groupId == group.id } }.map(Group::name),
        settings = settings,
    )
}

/**
 * Adds the rules of a file. A rule that answers to the same shortcut in the same app as an existing rule is skipped,
 * or takes its place when [replace] is set. Duplicates inside the file are all kept, but only the first stays on.
 */
internal fun Library.merge(file: TransferFile, replace: Boolean, now: Long, newId: () -> String): Merge {
    var library = this
    val originals = rules.toMutableList()
    var position = (rules.maxOfOrNull(Rule::position) ?: -1) + 1
    var added = 0
    var replaced = 0
    var skipped = 0
    var invalid = 0
    for ((incoming, groupName) in file.rules) {
        if (incoming.problems().isNotEmpty()) {
            invalid++
            continue
        }
        val same = originals.filter {
            incoming.copy(id = "", enabled = true).conflictsWith(it.copy(enabled = true))
        }
        if (same.isNotEmpty() && !replace) {
            skipped++
            continue
        }
        val name = groupName?.trim().orEmpty()
        if (library.groupProblem(name) == null) library = library.saveGroup(newId(), name)
        val old = same.firstOrNull()
        originals.removeAll(same)
        library = library.delete(same.mapTo(HashSet(), Rule::id)).restore(
            listOf(
                incoming.copy(
                    id = old?.id ?: newId(),
                    groupId = library.groups.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id,
                    position = old?.position ?: position++,
                    createdAt = incoming.createdAt.takeIf { it > 0 } ?: now,
                    modifiedAt = incoming.modifiedAt.takeIf { it > 0 } ?: now,
                ),
            ),
        )
        if (old == null) added++ else replaced += same.size
    }
    return Merge(library, added, replaced, skipped, invalid)
}

/** The library as it was when the backup was made, with new ids. */
internal fun TransferFile.restored(now: Long, newId: () -> String): Merge =
    groups.fold(Library()) { library, name ->
        if (library.groupProblem(name) == null) library.saveGroup(newId(), name) else library
    }.merge(this, replace = false, now, newId)

/** For reading and printing. It cannot be imported. */
internal fun TransferFile.toText(noGroup: String): String = rules.groupBy { it.group }.entries
    .sortedBy { (group) -> if (group == null) -1 else groups.indexOf(group) }
    .joinToString("\n") { (group, rules) ->
        "${group ?: noGroup}\n" + rules.joinToString("") { "  ${it.rule.trigger} \u2192 ${it.rule.replacement}\n" }
    }
