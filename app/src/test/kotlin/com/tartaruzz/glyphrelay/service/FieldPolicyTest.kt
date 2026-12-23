package com.tartaruzz.glyphrelay.service

import android.text.InputType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldPolicyTest {
    @Test
    fun allowsPlainEmailAndMultiline() {
        val text = InputType.TYPE_CLASS_TEXT
        assertTrue(allowsTextInput(text))
        assertTrue(allowsTextInput(text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertTrue(allowsTextInput(text or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT))
        assertTrue(allowsTextInput(text or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS))
        assertTrue(allowsTextInput(text or InputType.TYPE_TEXT_FLAG_MULTI_LINE))
    }

    @Test
    fun readsTheVariationWhenTheTextClassIsMissing() {
        assertTrue(allowsTextInput(InputType.TYPE_TEXT_VARIATION_PERSON_NAME or InputType.TYPE_TEXT_FLAG_CAP_WORDS))
        assertFalse(allowsTextInput(InputType.TYPE_TEXT_FLAG_CAP_WORDS))
        assertFalse(allowsTextInput(InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertFalse(allowsTextInput(InputType.TYPE_TEXT_VARIATION_PASSWORD))
        assertFalse(allowsTextInput(InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
        assertFalse(allowsTextInput(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD))
    }

    @Test
    fun skipsUnknownNumericAndProtectedVariations() {
        val text = InputType.TYPE_CLASS_TEXT
        assertFalse(allowsTextInput(InputType.TYPE_NULL))
        assertFalse(allowsTextInput(InputType.TYPE_CLASS_NUMBER))
        assertFalse(allowsTextInput(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertFalse(allowsTextInput(text or InputType.TYPE_TEXT_VARIATION_PASSWORD))
        assertFalse(allowsTextInput(text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
        assertFalse(allowsTextInput(text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD))
    }

    @Test
    fun detectsIdentifiableSensitiveHintsAndResourceIds() {
        for (label in listOf(
            "Password", "Test PIN", "demo:id/oneTimeCode", "Credit Card Number", "kaartnummer",
            "Verificatiecode", "CVC", "android:id/password_toggle",
        )) assertTrue(label, isSensitiveLabel(label))
        for (label in listOf("Email", "Username", "Plain text", "opinion", "demo:id/copy")) {
            assertFalse(label, isSensitiveLabel(label))
        }
    }
}
