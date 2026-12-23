package com.tartaruzz.glyphrelay.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.tartaruzz.glyphrelay.GlyphRelayApplication
import com.tartaruzz.glyphrelay.domain.Expansion
import com.tartaruzz.glyphrelay.domain.NO_BREAK_SPACE
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.afterBackspace
import com.tartaruzz.glyphrelay.domain.changeFrom
import com.tartaruzz.glyphrelay.domain.insertedAt
import com.tartaruzz.glyphrelay.domain.planFor
import com.tartaruzz.glyphrelay.domain.plus
import com.tartaruzz.glyphrelay.domain.recover
import com.tartaruzz.glyphrelay.domain.testable
import com.tartaruzz.glyphrelay.domain.textBeforeSpace
import com.tartaruzz.glyphrelay.domain.withLateKeys
import kotlinx.coroutines.flow.MutableStateFlow

class ExpansionService : AccessibilityService() {
    private val app by lazy { application as GlyphRelayApplication }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())

    /**
     * The last change this service made, kept in memory for a moment. It lets backspace bring the shortcut back,
     * and it shows which keys were typed while the change was on its way. [typed] is the old field with those keys.
     * Only a change that [overwrites] the whole field can lose keys.
     */
    private class Change(
        val node: AccessibilityNodeInfo,
        val original: Expansion,
        val written: Expansion,
        val undoable: Boolean,
        val overwrites: Boolean,
        var typed: String = original.text,
    )

    private var last: Change? = null

    override fun onServiceConnected() {
        bound.value = true
    }

    override fun onDestroy() {
        forget()
        bound.value = false
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            if (last != null && event.source != last?.node) forget()
            wakeWebContent(event)
            return
        }
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED || event.isPassword ||
            event.packageName == null || keyguard.isKeyguardLocked
        ) return
        val target = event.packageName.toString()
        val rules = activeRules(target) ?: return
        val eventText = event.text.singleOrNull() ?: return

        last?.let { change ->
            // The change reports itself too, sometimes more than once.
            if (change.written.text.replace(NO_BREAK_SPACE, ' ') == eventText.toString().replace(NO_BREAK_SPACE, ' ')) return
            if (change.overwrites && event.beforeText?.contentEquals(change.typed) == true) {
                // Typed before the change arrived, so the change has overwritten it. More keys may follow.
                change.typed = eventText.toString()
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed(::recover, RECOVER_MILLIS)
                return
            }
            if (change.typed != change.original.text) return
            forget()
            if (change.undoable && change.written.afterBackspace()?.text?.contentEquals(eventText) == true) {
                takeBack(event, change)
                return
            }
        }

        // Only a typed space can trigger a rule, so every other edit stops here without reading the field.
        if (event.action == AccessibilityNodeInfo.ACTION_SET_TEXT) return
        val beforeText = event.beforeText?.toString() ?: return
        val beforeSpace = textBeforeSpace(
            eventText.toString(), beforeText, event.fromIndex, event.addedCount, event.removedCount,
        ) ?: return

        val node = event.source ?: return
        if (eventText.length > MAX_FIELD_LENGTH || !node.refresh() || !eligible(node)) return
        val text = node.plain(eventText)
        val before = node.plain(beforeSpace)
        // Next to another space the event can name the wrong one, so the field has to say where the cursor is.
        // The next keys can already be in the field.
        val now = if (node.textSelectionStart < 0) keyboardField(node) ?: return
        else Expansion(node.text?.toString().orEmpty(), node.textSelectionStart)
        val cursor = now.cursor - (now.text.length - text.length).coerceAtLeast(0)
        val settings = app.settings.state.value
        val edit = rules.planFor(target, before, text, cursor - 1, cursor, settings.templateContext()) ?: return
        node.change(Expansion(text, cursor), edit, settings.backspaceUndo)
    }

    /** Runs when the first edit after an expansion was a backspace directly behind it. */
    private fun takeBack(event: AccessibilityEvent, change: Change) {
        val node = event.source ?: return
        val now = change.written.afterBackspace() ?: return
        if (node == change.node && node.shows(now)) node.change(now, change.original)
    }

    private fun recover() {
        val change = last ?: return
        forget()
        val node = change.node
        if (!node.refresh() || !eligible(node) || !node.canBeSet() || node.textSelectionStart != node.textSelectionEnd) return
        val now = Expansion(node.text?.toString() ?: return, node.textSelectionStart)
        node.change(now, change.written.recover(change.original, change.typed, now) ?: return)
    }

    private fun forget() {
        handler.removeCallbacksAndMessages(null)
        last = null
    }

    /**
     * Android 13 lets the service act like a keyboard. It then selects exactly the shortcut and types over it, so the
     * rest of the field, its formatting and keys typed meanwhile stay. Other fields get their whole text set again.
     */
    private fun AccessibilityNodeInfo.change(from: Expansion, to: Expansion, undoable: Boolean = false) {
        if (maxTextLength >= 0 && to.text.length > maxTextLength) return
        val typed = typeOver(from, to)
        if (typed == null && !(shows(from) && write(to))) return
        last = Change(this, from, typed ?: to, undoable && canBeSet() && (typed ?: to) == to, overwrites = typed == null)
        handler.postDelayed(::forget, if (undoable) UNDO_MILLIS else RACE_MILLIS)
    }

    /** The field as it is now. Null when it is not open to a keyboard, has no safe type or no longer holds [from]. */
    private fun AccessibilityNodeInfo.typeOver(from: Expansion, to: Expansion): Expansion? {
        val before = keyboardField(this) ?: return null
        val late = before.text.insertedAt(from) ?: return null
        if (before != from.plus(late)) return null
        replaceBeforeCursor(from, to, late.length)
        // Selecting and typing are separate steps, and a key can arrive before, between or after them.
        // It is never lost, but it has to end up where typing continues.
        val now = keyboardField(this) ?: return to
        val wanted = to.withLateKeys(from, now.text, late) ?: return to
        val behind = from.text.length - from.cursor
        if (wanted.text != now.text) replaceBeforeCursor(Expansion(now.text, now.text.length - behind), wanted)
        val cursor = if (wanted.text != now.text) wanted.text.length - behind else now.cursor
        if (Build.VERSION.SDK_INT >= 33 && wanted.cursor != cursor) {
            inputMethod?.currentInputConnection?.setSelection(wanted.cursor, wanted.cursor)
        }
        return wanted
    }

    /** Typing continues behind the replacement and the [late] characters after it. */
    private fun replaceBeforeCursor(from: Expansion, to: Expansion, late: Int = 0) {
        if (Build.VERSION.SDK_INT < 33) return
        val connection = inputMethod?.currentInputConnection ?: return
        val (start, replacement) = to.changeFrom(from.text, from.cursor)
        connection.setSelection(start, from.cursor)
        // The field moves the cursor in the same step. A position after the last character becomes the end of the field.
        val atEnd = from.cursor == from.text.length
        connection.commitText(replacement, if (atEnd) MAX_FIELD_LENGTH else 1 + late, null)
    }

    /**
     * The focused field as a keyboard sees it. Firefox tells its cursor and accepts changes only this way.
     * Firefox sometimes describes a field as empty after a switch to or from private tabs. Those stay as typed.
     */
    private fun keyboardField(node: AccessibilityNodeInfo): Expansion? {
        if (Build.VERSION.SDK_INT < 33 || !allowsTextInput(keyboardType(node))) return null
        val field = inputMethod?.currentInputConnection?.getSurroundingText(MAX_FIELD_LENGTH, MAX_FIELD_LENGTH, 0)
        return field?.takeIf { it.selectionStart == it.selectionEnd }?.let { Expansion(node.plain(it.text), it.selectionStart) }
    }

    /**
     * A web editor stores a typed space at the end of a line as a no-break space. Chromium names its nodes and
     * Firefox is the one that cannot be set. Elsewhere such a space is a choice of the user.
     */
    private fun AccessibilityNodeInfo.plain(text: CharSequence): String =
        if (extras.containsKey(WEB_ROLE) || !canBeSet()) text.toString().replace(NO_BREAK_SPACE, ' ') else text.toString()

    /** True only when the field may be edited and still holds exactly this text and cursor. */
    private fun AccessibilityNodeInfo.shows(expected: Expansion): Boolean =
        refresh() && eligible(this) && canBeSet() && textSelectionStart == expected.cursor &&
            textSelectionEnd == expected.cursor && text != null && text.contentEquals(expected.text)

    private fun AccessibilityNodeInfo.write(edit: Expansion): Boolean {
        val didSetText = performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, edit.text)
            },
        )
        // Set text and selection are separate platform actions. Skip selection if anything raced.
        if (didSetText && edit.cursor != edit.text.length && shows(Expansion(edit.text, edit.text.length))) {
            performAction(
                AccessibilityNodeInfo.ACTION_SET_SELECTION,
                Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, edit.cursor)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, edit.cursor)
                },
            )
        }
        return didSetText
    }

    // Chromium sends no text events until a service asks for a node. The node is never read here.
    private fun wakeWebContent(event: AccessibilityEvent) {
        if (event.isPassword || event.packageName == null || keyguard.isKeyguardLocked) return
        if (activeRules(event.packageName.toString()) != null) event.source
    }

    private fun activeRules(target: String): List<Rule>? {
        val settings = app.settings.state.value
        if (!settings.enabled || target in settings.blockedApps) return null
        val rules = app.library.state.value?.rules ?: return null
        return (if (target == packageName) rules.testable() + DEMO_RULE else rules).ifEmpty { null }
    }

    private fun eligible(node: AccessibilityNodeInfo): Boolean =
        node.isFocused && node.isVisibleToUser && node.isEnabled && node.isEditable &&
            !node.isPassword && (Build.VERSION.SDK_INT < 34 || !node.isAccessibilityDataSensitive) &&
            acceptsText(node) &&
            !listOf(node.hintText, node.viewIdResourceName, node.contentDescription).any(::isSensitiveLabel)

    private fun AccessibilityNodeInfo.canBeSet(): Boolean =
        actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT } &&
            actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_SELECTION }

    private fun acceptsText(node: AccessibilityNodeInfo): Boolean = when {
        // In this app only the test field may expand, never the rule editor.
        node.packageName?.toString() == packageName -> node.viewIdResourceName == TEST_FIELD
        node.inputType != InputType.TYPE_NULL -> allowsTextInput(node.inputType)
        // Compose and some web fields report no type at all, not even for a password that is shown.
        // The labels inside the field are then checked as well.
        childLabels(node).any(::isSensitiveLabel) -> false
        else -> when (val type = keyboardType(node)) {
            InputType.TYPE_NULL -> app.settings.state.value.untypedFields
            else -> allowsTextInput(type)
        }
    }

    /** What the app told the keyboard about the focused field. Android 13 and later share this with the service. */
    private fun keyboardType(node: AccessibilityNodeInfo): Int {
        if (Build.VERSION.SDK_INT < 33) return InputType.TYPE_NULL
        val editor = inputMethod?.currentInputEditorInfo ?: return InputType.TYPE_NULL
        return if (editor.packageName == node.packageName?.toString()) editor.inputType else InputType.TYPE_NULL
    }

    private fun childLabels(node: AccessibilityNodeInfo): List<CharSequence?> =
        (0 until node.childCount).mapNotNull(node::getChild).flatMap { listOf(it.text, it.contentDescription) }

    companion object {
        internal val bound = MutableStateFlow(false)
        internal const val TEST_FIELD = "glyphrelay_test_field"
        internal val DEMO_RULE = Rule("demo1", "demo1@example.com")
        private const val WEB_ROLE = "AccessibilityNodeInfo.chromeRole"
        private const val MAX_FIELD_LENGTH = 32_768
        private const val UNDO_MILLIS = 10_000L
        private const val RACE_MILLIS = 1_000L
        private const val RECOVER_MILLIS = 50L
    }
}

internal fun allowsTextInput(inputType: Int): Boolean {
    val kind = inputType and InputType.TYPE_MASK_CLASS
    // Some apps, such as Google Contacts, name the variation but forget the text class.
    if (kind != InputType.TYPE_CLASS_TEXT && kind != InputType.TYPE_NULL) return false
    return when (inputType and InputType.TYPE_MASK_VARIATION) {
        InputType.TYPE_TEXT_VARIATION_NORMAL -> kind == InputType.TYPE_CLASS_TEXT
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT,
        InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT,
        InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE,
        InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE,
        InputType.TYPE_TEXT_VARIATION_PERSON_NAME,
        InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS -> true
        else -> false
    }
}

private val sensitiveField = Regex(
    """(?i)(?:^|[^\p{L}\p{N}])(?:otp|pin(?:code)?|cv[cv]|cvc2|ssn|iban|bsn|""" +
        """(?:one[ _-]?time|auth(?:entication)?|security|verification|verificatie)[ _-]?(?:code|number|nummer)|""" +
        """(?:credit|debit|payment|bank|creditcard|kaart|card)[ _-]?(?:number|nummer|code|pin|card|expiry|expiration)|""" +
        """p(?:ass)?w(?:or)?d|password|passcode|wachtwoord|beveiligingscode|verificatiecode|betaalkaart|kaartnummer)""" +
        """(?:$|[^\p{L}\p{N}])""",
)
private val camelCase = Regex("([a-z])([A-Z])")

internal fun isSensitiveLabel(label: CharSequence?): Boolean {
    if (label == null) return false
    return sensitiveField.containsMatchIn(camelCase.replace(label, "$1 $2"))
}
