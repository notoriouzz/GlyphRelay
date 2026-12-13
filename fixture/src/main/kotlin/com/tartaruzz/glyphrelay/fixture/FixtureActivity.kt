package com.tartaruzz.glyphrelay.fixture

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class FixtureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isFocusableInTouchMode = true
            setPadding(dp(20), dp(12), dp(20), dp(12))
        }
        val scroll = ScrollView(this).apply {
            addView(form)
            if (Build.VERSION.SDK_INT >= 30) setOnApplyWindowInsetsListener { view, insets ->
                val padding = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or
                        WindowInsets.Type.ime(),
                )
                view.setPadding(padding.left, padding.top, padding.right, padding.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(scroll)

        form.addView(TextView(this).apply {
            setText(R.string.fixture_name)
            textSize = 22f
        })
        form.addView(TextView(this).apply {
            setText(R.string.instructions)
            textSize = 16f
        })

        val normal = form.addField(R.id.normal_field, R.string.normal_field, InputType.TYPE_CLASS_TEXT)
        val email = form.addField(
            R.id.email_field, R.string.email_field,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        )
        val password = form.addField(
            R.id.password_field, R.string.password_field,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
        )
        val pin = form.addField(
            R.id.pin_field, R.string.pin_field,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
        )
        val multiline = form.addField(
            R.id.multiline_field, R.string.multiline_field,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            lines = 3,
        )
        form.addView(Button(this).apply {
            id = R.id.prepare_button
            setText(R.string.prepare_middle)
            setOnClickListener {
                multiline.setText(MIDDLE_SAMPLE)
                multiline.requestFocus()
                multiline.setSelection(PREFIX.length)
                getSystemService(InputMethodManager::class.java)
                    .showSoftInput(multiline, 0)
            }
        })
        val result = TextView(this).apply {
            id = R.id.result
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            textSize = 16f
        }
        form.addView(Button(this).apply {
            id = R.id.check_button
            setText(R.string.check_results)
            setOnClickListener {
                val checks = listOf(
                    R.string.normal_field to outcome(normal, EXPANDED),
                    R.string.email_field to outcome(email, EXPANDED),
                    R.string.password_field to outcome(password, "mail1 "),
                    R.string.pin_field to outcome(pin, "1234"),
                    R.string.multiline_field to outcome(
                        multiline, PREFIX + EXPANDED + SUFFIX, PREFIX.length + EXPANDED.length,
                    ),
                )
                result.text = checks.joinToString("\n") { (label, outcome) ->
                    getString(R.string.result_row, getString(label), getString(outcome.message))
                }
                Log.i("GlyphRelayFixture", "normal=${checks[0].second.name} " +
                    "email=${checks[1].second.name} password=${checks[2].second.name} " +
                    "pin=${checks[3].second.name} multiline=${checks[4].second.name}")
            }
        })
        form.addView(result)
        form.requestFocus()
    }

    private fun LinearLayout.addField(id: Int, hint: Int, type: Int, lines: Int = 1): EditText =
        EditText(context).apply {
            this.id = id
            setHint(hint)
            setSingleLine(lines == 1)
            inputType = type
            minLines = lines
            minimumHeight = dp(48)
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            addView(this)
        }

    private fun outcome(field: EditText, expected: String, cursor: Int = expected.length): Outcome =
        when {
            field.length() == 0 -> Outcome.EMPTY
            expected.contentEquals(field.text) &&
                field.selectionStart == cursor && field.selectionEnd == cursor -> Outcome.PASS
            else -> Outcome.FAIL
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private enum class Outcome(val message: Int) {
        EMPTY(R.string.empty), PASS(R.string.pass), FAIL(R.string.fail),
    }

    companion object {
        private const val PREFIX = "Before 😀\n"
        private const val SUFFIX = "\nAfter ✓"
        private const val MIDDLE_SAMPLE = PREFIX + SUFFIX
        private const val EXPANDED = "mail1@hotmail.com"
    }
}
