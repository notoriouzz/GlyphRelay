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
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.afterBackspace
import com.tartaruzz.glyphrelay.domain.changeFrom
import com.tartaruzz.glyphrelay.domain.planFor
import com.tartaruzz.glyphrelay.domain.recover
import kotlinx.coroutines.flow.MutableStateFlow

class ExpansionService : AccessibilityService() {
    private val app by lazy { application as GlyphRelayApplication }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())

    /**
     * The last change this service made, kept in memory for a moment. It lets backspace bring the shortcut back,
     * and it shows which keys were typed while the change was on its way. [typed] is the old field with those keys.
     */
    private class Change(
        val node: AccessibilityNodeInfo,
        val original: Expansion,
        val written: Expansion,
        val undoable: Boolean,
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
            if (change.written.text.contentEquals(eventText)) return
            if (event.beforeText?.contentEquals(change.typed) == true) {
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
        if (event.addedCount != 1 || event.removedCount != 0 ||
            event.action == AccessibilityNodeInfo.ACTION_SET_TEXT || eventText.getOrNull(event.fromIndex) != ' '
        ) return

        val node = event.source ?: return
        val cursor = event.fromIndex + 1
        if (eventText.length > MAX_FIELD_LENGTH || !node.refresh() || !eligible(node)) return
        val direct = node.canBeSet()
        if (if (direct) !node.shows(eventText, cursor) else !keyboardShows(node, eventText, cursor)) return
        val text = eventText.toString()
        val before = event.beforeText ?: return
        val settings = app.settings.state.value
        val edit = rules.planFor(target, before, text, event.fromIndex, cursor, settings.templateContext()) ?: return
        if (!direct) typeInstead(node, text, cursor, edit)
        else if (node.shows(text, cursor)) node.write(Expansion(text, cursor), edit, settings.backspaceUndo)
    }

    /** Runs when the first edit after an expansion was a backspace directly behind it. */
    private fun takeBack(event: AccessibilityEvent, change: Change) {
        val node = event.source ?: return
        val now = change.written.afterBackspace() ?: return
        if (node == change.node && node.shows(now.text, now.cursor)) node.write(now, change.original)
    }

    private fun recover() {
        val change = last ?: return
        forget()
        val node = change.node
        if (!node.refresh() || !eligible(node) || !node.canBeSet() || node.textSelectionStart != node.textSelectionEnd) return
        val now = Expansion(node.text?.toString() ?: return, node.textSelectionStart)
        node.write(now, change.written.recover(change.original, change.typed, now) ?: return)
    }

    private fun forget() {
        handler.removeCallbacksAndMessages(null)
        last = null
    }

    /**
     * Firefox gives no cursor position and no way to set the text. Android 13 lets the service act like a keyboard there.
     * It selects exactly the shortcut and types over it. This needs a field type that is known and safe.
     * Firefox sometimes describes a field as empty after a switch to or from private tabs. Those stay as typed.
     */
    private fun keyboardShows(node: AccessibilityNodeInfo, expected: CharSequence, cursor: Int): Boolean {
        if (Build.VERSION.SDK_INT < 33 || !allowsTextInput(keyboardType(node))) return false
        val field = inputMethod?.currentInputConnection?.getSurroundingText(MAX_FIELD_LENGTH, MAX_FIELD_LENGTH, 0)
        return field != null && field.offset == 0 && field.selectionStart == cursor && field.selectionEnd == cursor &&
            field.text.contentEquals(expected)
    }

    private fun typeInstead(node: AccessibilityNodeInfo, text: String, cursor: Int, edit: Expansion) {
        if (!keyboardShows(node, text, cursor) || Build.VERSION.SDK_INT < 33) return
        val connection = inputMethod?.currentInputConnection ?: return
        val (start, replacement) = edit.changeFrom(text, cursor)
        connection.setSelection(start, cursor)
        connection.commitText(replacement, 1, null)
        if (edit.cursor != start + replacement.length) connection.setSelection(edit.cursor, edit.cursor)
    }

    /** True only when the field may be edited and still holds exactly this text and cursor. */
    private fun AccessibilityNodeInfo.shows(expected: CharSequence, cursor: Int): Boolean =
        refresh() && eligible(this) && canBeSet() && textSelectionStart == cursor && textSelectionEnd == cursor &&
            text != null && text.contentEquals(expected)

    private fun AccessibilityNodeInfo.write(original: Expansion, edit: Expansion, undoable: Boolean = false) {
        if (maxTextLength >= 0 && edit.text.length > maxTextLength) return
        val didSetText = performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, edit.text)
            },
        )
        // Set text and selection are separate platform actions. Skip selection if anything raced.
        if (didSetText && edit.cursor != edit.text.length && shows(edit.text, edit.text.length)) {
            performAction(
                AccessibilityNodeInfo.ACTION_SET_SELECTION,
                Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, edit.cursor)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, edit.cursor)
                },
            )
        }
        if (!didSetText) return
        last = Change(this, original, edit, undoable)
        handler.postDelayed(::forget, if (undoable) UNDO_MILLIS else RACE_MILLIS)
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
        return (if (target == packageName) rules + DEMO_RULE else rules).ifEmpty { null }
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
        InputType.TYPE_TEXT_VARIATION_PERSON_NAME -> true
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
