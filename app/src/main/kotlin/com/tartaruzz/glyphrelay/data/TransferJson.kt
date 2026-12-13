package com.tartaruzz.glyphrelay.data

import com.tartaruzz.glyphrelay.domain.BadFile
import com.tartaruzz.glyphrelay.domain.MAX_IMPORT_RULES
import com.tartaruzz.glyphrelay.domain.PortableRule
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.TransferFile
import com.tartaruzz.glyphrelay.domain.arePackageNames
import com.tartaruzz.glyphrelay.domain.readCsv
import com.tartaruzz.glyphrelay.domain.toSingleLine
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val VERSION = 1

/** Thrown for a file made by a later GlyphRelay. */
internal class NewerFile : Exception()

internal fun TransferFile.toJson(): String = JSONObject()
    .put("format", "glyphrelay")
    .put("version", VERSION)
    .put("groups", JSONArray(groups))
    .put(
        "rules",
        JSONArray(
            rules.map { (rule, group) ->
                JSONObject()
                    .put("shortcut", rule.trigger).put("replacement", rule.replacement)
                    .put("group", group ?: JSONObject.NULL).put("enabled", rule.enabled)
                    .put("matchCapitals", rule.caseSensitive).put("keepSpace", rule.keepSpace)
                    .put("apps", rule.apps?.sorted()?.let(::JSONArray) ?: JSONObject.NULL).put("note", rule.note)
                    .put("created", rule.createdAt).put("modified", rule.modifiedAt)
            },
        ),
    )
    .apply {
        settings?.let { map ->
            put("settings", JSONObject(map.mapValues { (_, value) -> if (value is Set<*>) JSONArray(value) else value }))
        }
    }
    .toString(2)

/** Reads JSON or CSV. Throws [BadFile] or [NewerFile] and never returns half a file. */
internal fun readTransfer(bytes: ByteArray): TransferFile {
    val text = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    } catch (_: CharacterCodingException) {
        throw BadFile()
    }
    if (!text.trimStart().startsWith("{")) return readCsv(text)
    return try {
        JSONObject(text).toTransferFile()
    } catch (_: JSONException) {
        throw BadFile()
    } catch (_: StackOverflowError) {
        // The platform parser calls itself for every nested bracket.
        throw BadFile()
    }
}

private fun JSONObject.toTransferFile(): TransferFile {
    if (optString("format") != "glyphrelay") throw BadFile()
    if (getInt("version") > VERSION) throw NewerFile()
    val rules = getJSONArray("rules")
    if (rules.length() > MAX_IMPORT_RULES) throw BadFile()
    return TransferFile(
        rules = List(rules.length()) { index ->
            rules.getJSONObject(index).run {
                PortableRule(
                    Rule(
                        getString("shortcut"), getString("replacement").toSingleLine(),
                        caseSensitive = optBoolean("matchCapitals"), keepSpace = optBoolean("keepSpace"),
                        enabled = optBoolean("enabled", true),
                        apps = if (isNull("apps")) null else getJSONArray("apps").strings().toSet()
                            .also { if (!it.arePackageNames()) throw BadFile() },
                        note = optString("note"), createdAt = optLong("created"), modifiedAt = optLong("modified"),
                    ),
                    if (isNull("group")) null else getString("group"),
                )
            }
        },
        groups = optJSONArray("groups")?.strings().orEmpty().take(MAX_IMPORT_RULES),
        settings = optJSONObject("settings")?.run {
            keys().asSequence().associateWith { key -> get(key).let { if (it is JSONArray) it.strings().toSet() else it } }
        },
    )
}

private fun JSONArray.strings() = List(length(), ::getString)
