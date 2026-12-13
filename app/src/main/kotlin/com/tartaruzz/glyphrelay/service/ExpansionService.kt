package com.tartaruzz.glyphrelay.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.tartaruzz.glyphrelay.GlyphRelayApplication
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.planFor
import kotlinx.coroutines.flow.MutableStateFlow

class ExpansionService : AccessibilityService() {
    private val app by lazy { application as GlyphRelayApplication }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }

    override fun onServiceConnected() {
        bound.value = true
    }

    override fun onDestroy() {
        bound.value = false
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            wakeWebContent(event)
            return
        }
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
            event.isPassword || event.addedCount != 1 || event.removedCount != 0 ||
            event.action == AccessibilityNodeInfo.ACTION_SET_TEXT ||
            event.packageName == null || keyguard.isKeyguardLocked
        ) return

        val target = event.packageName.toString()
        val rules = activeRules(target) ?: return
        // Only a typed space can trigger a rule, so every other edit stops here without reading the field.
        val eventText = event.text.singleOrNull() ?: return
        if (eventText.getOrNull(event.fromIndex) != ' ') return

        val node = event.source ?: return
        try {
            if (!node.refresh() || !eligible(node)) return
            val cursor = node.textSelectionEnd
            if (node.textSelectionStart != cursor || cursor != event.fromIndex + 1) return
            val text = node.text?.toString() ?: return
            if (text.length > MAX_FIELD_LENGTH) return
            if (!text.contentEquals(eventText)) return

            val before = event.beforeText ?: return
            val edit = rules.planFor(target, before, text, event.fromIndex, cursor) ?: return
            if (node.maxTextLength >= 0 && edit.text.length > node.maxTextLength) return
            if (!node.refresh() || !eligible(node) || node.textSelectionStart != cursor ||
                node.textSelectionEnd != cursor || !text.contentEquals(node.text)
            ) return

            val didSetText = node.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, edit.text)
                },
            )
            if (!didSetText || edit.cursor == edit.text.length) return

            // Set text and selection are separate platform actions. Skip selection if anything raced.
            if (!node.refresh() || !eligible(node) || !edit.text.contentEquals(node.text) ||
                node.textSelectionStart != edit.text.length || node.textSelectionEnd != edit.text.length
            ) return
            node.performAction(
                AccessibilityNodeInfo.ACTION_SET_SELECTION,
                Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, edit.cursor)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, edit.cursor)
                },
            )
        } finally {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 33) node.recycle()
        }
    }

    // Chromium sends no text events until a service asks for a node. The node is never read here.
    private fun wakeWebContent(event: AccessibilityEvent) {
        if (event.isPassword || event.packageName == null ||
            event.packageName.toString() == packageName || keyguard.isKeyguardLocked
        ) return
        if (activeRules(event.packageName.toString()) == null) return
        val node = event.source ?: return
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 33) node.recycle()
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
            !listOf(node.hintText, node.viewIdResourceName, node.contentDescription).any(::isSensitiveLabel) &&
            node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT } &&
            node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_SELECTION }

    private fun acceptsText(node: AccessibilityNodeInfo): Boolean = when {
        // In this app only the test field may expand, never the rule editor.
        node.packageName?.toString() == packageName -> node.viewIdResourceName == TEST_FIELD
        // Compose and some web fields report no type at all, not even for a password that is shown.
        // The user has to allow those. The labels inside the field are then checked as well.
        node.inputType == InputType.TYPE_NULL ->
            app.settings.state.value.untypedFields && childLabels(node).none(::isSensitiveLabel)
        else -> allowsTextInput(node.inputType)
    }

    @Suppress("DEPRECATION")
    private fun childLabels(node: AccessibilityNodeInfo): List<CharSequence?> =
        (0 until node.childCount).flatMap { index ->
            val child = node.getChild(index) ?: return@flatMap emptyList()
            listOf(child.text, child.contentDescription).also { if (Build.VERSION.SDK_INT < 33) child.recycle() }
        }

    companion object {
        internal val bound = MutableStateFlow(false)
        internal const val TEST_FIELD = "glyphrelay_test_field"
        internal val DEMO_RULE = Rule("demo1", "demo1@example.com")
        private const val MAX_FIELD_LENGTH = 32_768
    }
}

internal fun allowsTextInput(inputType: Int): Boolean {
    if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
    return when (inputType and InputType.TYPE_MASK_VARIATION) {
        InputType.TYPE_TEXT_VARIATION_NORMAL,
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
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
