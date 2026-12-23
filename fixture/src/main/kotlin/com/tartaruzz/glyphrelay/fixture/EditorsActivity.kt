package com.tartaruzz.glyphrelay.fixture

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.StyleSpan
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Fields that hold more than plain text, and a postal address. The last lines show what is really in the editors.
 * Start it with `adb shell am start -n <package>/.EditorsActivity`.
 */
class EditorsActivity : Activity() {
    /** Stands for a mention in a chat app: a mark that only that app knows. */
    private class Mention

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isFocusableInTouchMode = true
            fitsSystemWindows = true
        }
        setContentView(form)
        val richState = TextView(this).apply { id = R.id.rich_state }
        val webState = TextView(this).apply { id = R.id.web_state }
        form.addView(EditText(this).apply {
            id = R.id.rich_field
            hint = "Formatted"
            isSaveEnabled = false
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(text: CharSequence, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(text: CharSequence, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(text: Editable) {
                    val bold = text.getSpans(0, text.length, StyleSpan::class.java).size
                    val mentions = text.getSpans(0, text.length, Mention::class.java).size
                    richState.text = "$text|bold=$bold|mentions=$mentions"
                }
            })
            setText(
                SpannableStringBuilder("Hi ").append("@Sam", Mention(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE).append(" ")
                    .append("bold", StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE).append(" "),
            )
        })
        form.addView(EditText(this).apply {
            id = R.id.postal_field
            hint = "Street"
            isSaveEnabled = false
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS
        })
        form.addView(
            WebView(this).apply {
                id = R.id.web_editor
                settings.javaScriptEnabled = true
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                        webState.text = message.message()
                        return true
                    }
                }
                loadDataWithBaseURL(null, EDITOR, "text/html", "utf-8", null)
            },
            LinearLayout.LayoutParams(MATCH_PARENT, (120 * resources.displayMetrics.density).toInt()),
        )
        form.addView(richState)
        form.addView(webState)
        form.requestFocus()
    }

    private companion object {
        const val EDITOR = """<!doctype html><meta name="viewport" content="width=device-width">
            <div id="editor" contenteditable style="font-size:20px;padding:12px">Hi <b>bold</b> end</div>
            <script>new MutationObserver(() => console.log(editor.innerHTML))
              .observe(editor, { childList: true, subtree: true, characterData: true })</script>"""
    }
}
