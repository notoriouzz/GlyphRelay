package com.tartaruzz.glyphrelay

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.save
import com.tartaruzz.glyphrelay.service.ExpansionService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The real service in the separate fixture app, typed by its keyboard. Emulator only: it replaces rules and settings. */
@RunWith(AndroidJUnit4::class)
class ExpansionServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as GlyphRelayApplication
    private val automation: UiAutomation =
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private var keyboard = ""
    private val service = "${app.packageName}/${ExpansionService::class.java.name}"

    @Before
    fun start() {
        check(Build.HARDWARE == "ranchu") { "Emulator only: this test deletes rules" }
        automation.serviceInfo = automation.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        app.settings.update { Settings(introduced = true) }
        runBlocking {
            app.library.load()
            app.library.update {
                Library().save(Rule("aa", "text a", id = "1"), 1).save(Rule("bb", "text b", keepSpace = true, id = "2"), 2)
                    .save(Rule("cc", "({cursor})", id = "3"), 3)
            }
        }
        // Starting a test stops the app. Android connects again only after a real change of this setting.
        if (!ExpansionService.bound.value) shell("settings delete secure enabled_accessibility_services")
        shell("settings put secure enabled_accessibility_services $service")
        shell("settings put secure accessibility_enabled 1")
        waitFor("service") { ExpansionService.bound.value }
        keyboard = shell("settings get secure default_input_method").trim()
        shell("ime enable $FIXTURE/.TestKeyboard")
        shell("ime set $FIXTURE/.TestKeyboard")
    }

    @After
    fun stop() {
        shell("ime set $keyboard")
        runBlocking { app.library.update { Library() } }
    }

    @Test
    fun plainEmailAndPostalFieldsExpandAndAPasswordDoesNot() {
        open("FixtureActivity")
        for ((field, expected) in listOf("normal_field" to "text a", "email_field" to "text a", "password_field" to null)) {
            focus(field)
            type("aa ")
            if (expected != null) waitForText(expected) { text(field) }
            else SystemClock.sleep(500).also { assertEquals(3, node(field).text.length) }
        }
        open("EditorsActivity")
        focus("postal_field")
        type("aa ")
        waitForText("text a") { text("postal_field") }
    }

    @Test
    fun typingOnExpandsEveryShortcut() {
        open("FixtureActivity")
        for (behind in listOf("", " tail")) for (delay in listOf(70L, 85L, 100L)) {
            assertEquals("$delay ms", TYPED.replace("bb", "text b") + behind, typeInFront(behind, delay))
        }
    }

    /**
     * Faster than people type, so a shortcut may stay as it is. A letter may never disappear or move.
     * Two keys within one replacement can still change places. At the end of a field that takes less than 25 ms per key.
     * In front of other text it was seen up to 53 ms, so that is tested from 70 ms.
     */
    @Test
    fun veryFastTypingLosesNoLetters() {
        open("FixtureActivity")
        val wrong = (25L..61L step 4).mapNotNull { delay ->
            typeInFront("", delay).takeIf { it.replace("text b", "bb") != TYPED }?.let { "$delay ms: $it" }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    private fun typeInFront(behind: String, delay: Long): String {
        setText(node("normal_field"), behind)
        focus("normal_field")
        press(KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_CTRL_ON)
        type(TYPED, delay)
        SystemClock.sleep(400)
        return text("normal_field")
    }

    @Test
    fun formattingAroundTheShortcutStays() {
        open("EditorsActivity")
        focus("rich_field")
        type("aa ")
        waitForText("Hi @Sam bold text a|bold=1|mentions=1") { text("rich_state") }
    }

    @Test
    fun aWebEditorKeepsItsFormatting() {
        open("EditorsActivity")
        focusWebEditor()
        press(KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_CTRL_ON)
        type("bb ")
        waitForText("text b Hi <b>bold</b> end") { text("web_state") }
    }

    @Test
    fun aWebEditorExpandsAtTheEnd() {
        open("EditorsActivity")
        focusWebEditor()
        press(KeyEvent.KEYCODE_MOVE_END, KeyEvent.META_CTRL_ON)
        type(" aa ")
        waitForText("Hi <b>bold</b> end text a") { text("web_state") }
    }

    @Test
    fun aShortcutBeforeAnExistingSpaceExpandsInCompose() {
        open("ComposeFixtureActivity")
        waitFor("compose") { composeField() != null }
        composeField()!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        waitFor("compose focus") { composeField()!!.isFocused }
        SystemClock.sleep(300)
        setText(composeField()!!, "x y")
        waitForText("x y") { composeField()?.text.toString() }
        SystemClock.sleep(300)
        composeField()!!.performAction(
            AccessibilityNodeInfo.ACTION_SET_SELECTION,
            Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 1)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, 1)
            },
        )
        waitFor("cursor") { composeField()?.textSelectionStart == 1 }
        SystemClock.sleep(300)
        type(" aa ")
        waitForText("x text a y") { composeField()?.text.toString() }
        type("!")
        waitForText("x text a! y") { composeField()?.text.toString() }
    }

    @Test
    fun theCursorMarkerWorks() {
        open("FixtureActivity")
        focus("normal_field")
        type("cc ")
        waitForText("()") { text("normal_field") }
        type("x")
        waitForText("(x)") { text("normal_field") }
    }

    @Test
    fun backspaceBringsTheShortcutBack() {
        app.settings.update { it.copy(backspaceUndo = true) }
        open("EditorsActivity")
        focus("rich_field")
        type("aa ")
        waitForText("Hi @Sam bold text a|bold=1|mentions=1") { text("rich_state") }
        press(KeyEvent.KEYCODE_DEL)
        waitForText("Hi @Sam bold aa |bold=1|mentions=1") { text("rich_state") }
        type("z")
        waitForText("Hi @Sam bold aa z|bold=1|mentions=1") { text("rich_state") }
    }

    private fun setText(node: AccessibilityNodeInfo, text: String) = node.performAction(
        AccessibilityNodeInfo.ACTION_SET_TEXT,
        Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) },
    )

    private fun open(activity: String) {
        shell("am start -W --activity-clear-task -n $FIXTURE/.$activity")
        waitFor(activity) { automation.rootInActiveWindow?.packageName == FIXTURE }
        SystemClock.sleep(500)
    }

    private fun focus(field: String) {
        waitFor(field) { find(field) != null }
        node(field).performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        waitFor("focus $field") { node(field).isFocused }
        press(KeyEvent.KEYCODE_MOVE_END, KeyEvent.META_CTRL_ON)
        SystemClock.sleep(300)
    }

    private fun focusWebEditor() {
        waitFor("web editor") { webEditor() != null }
        webEditor()!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        webEditor()!!.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        waitFor("web focus") { webEditor()!!.isFocused }
        SystemClock.sleep(300)
    }

    private fun webEditor() = find("web_editor")?.let { web -> all(web).firstOrNull { it.isEditable } }
    private fun composeField() = automation.rootInActiveWindow?.let { root -> all(root).firstOrNull { it.isEditable } }
    private fun all(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> =
        sequenceOf(node) + (0 until node.childCount).asSequence().mapNotNull(node::getChild).flatMap(::all)

    private fun find(id: String) =
        automation.rootInActiveWindow?.findAccessibilityNodeInfosByViewId("$FIXTURE:id/$id")?.firstOrNull()
    private fun node(id: String) = checkNotNull(find(id)) { "$id is not on the screen" }
    private fun text(id: String) = node(id).text?.toString().orEmpty()

    /** Returns when the last key has been sent. */
    private fun type(text: String, delay: Long = 60) {
        app.sendBroadcast(Intent("$FIXTURE.TYPE").setPackage(FIXTURE).putExtra("text", text).putExtra("delay", delay))
        SystemClock.sleep(text.length * delay + 100)
    }

    private fun press(code: Int, meta: Int = 0) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            automation.injectInputEvent(KeyEvent(now, now, action, code, 0, meta), true)
        }
        SystemClock.sleep(60)
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).bufferedReader().readText()

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 5_000
        while (!condition()) {
            assertTrue("Waiting for $what", SystemClock.uptimeMillis() < end)
            SystemClock.sleep(50)
        }
    }

    private fun waitForText(expected: String, actual: () -> String) {
        val end = SystemClock.uptimeMillis() + 5_000
        while (actual() != expected && SystemClock.uptimeMillis() < end) SystemClock.sleep(50)
        assertEquals(expected, actual())
    }

    private companion object {
        const val TYPED = "bb xy bb bb end bb bb zq bb bb bb un bb od bb z"
        const val FIXTURE = "com.tartaruzz.glyphrelay.fixture"
    }
}
