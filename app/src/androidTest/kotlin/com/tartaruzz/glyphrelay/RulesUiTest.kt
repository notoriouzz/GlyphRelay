package com.tartaruzz.glyphrelay

import android.database.sqlite.SQLiteDatabase
import android.os.PowerManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.data.ThemeMode
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.SortOrder
import com.tartaruzz.glyphrelay.domain.moveToGroup
import com.tartaruzz.glyphrelay.domain.save
import com.tartaruzz.glyphrelay.domain.saveGroup
import com.tartaruzz.glyphrelay.domain.visibleRules
import com.tartaruzz.glyphrelay.service.ExpansionService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule as TestRule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** These tests replace all rules. The debug build is an app of its own, so the released app on a phone keeps its rules. */
@RunWith(AndroidJUnit4::class)
class RulesUiTest {
    @get:TestRule
    val compose = createEmptyComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as GlyphRelayApplication
    private val connected = ExpansionService.bound.value
    private lateinit var activity: ActivityScenario<MainActivity>
    private val library get() = app.library.state.value!!

    private fun text(id: Int, vararg args: Any) = app.getString(id, *args)
    private fun click(label: String) = compose.onNodeWithText(label).performClick()
    private fun click(id: Int) = click(text(id))
    private fun field(id: Int) = compose.onNode(hasText(text(id)) and hasClickAction())
    private fun options(trigger: String) =
        compose.onNodeWithContentDescription(text(R.string.options_for, trigger)).performClick()

    @Before
    fun start() {
        check(app.packageName.endsWith(".debug")) { "Never on the released app: this test deletes rules" }
        app.settings.update { Settings(introduced = true) }
        runBlocking {
            app.library.load()
            app.library.update {
                Library().save(Rule("aa", "first text", id = "1"), 1).save(Rule("bb", "second text", id = "2"), 2)
            }
        }
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun stop() {
        if (!::activity.isInitialized) return
        activity.close()
        ExpansionService.bound.value = connected
        runBlocking { app.library.update { Library() } }
    }

    @Test
    fun createEditAndBlockAConflict() {
        click(R.string.new_rule)
        field(R.string.trigger).assertIsFocused().performTextInput("AA")
        field(R.string.replacement).performTextInput("one\ntwo")
        compose.onNodeWithText(text(R.string.conflict, "aa", "first text")).assertIsDisplayed()
        click(R.string.save)
        compose.onNodeWithText("AA").assertIsFocused().performTextReplacement("cc")
        assertEquals(2, library.rules.size)
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.size == 3 }
        compose.onNodeWithText(text(R.string.rule_saved)).assertIsDisplayed()
        assertEquals("one two", library.rules.first { it.trigger == "cc" }.replacement)
        compose.onNodeWithText("one two").performClick()
        compose.onNodeWithText("one two").performTextReplacement("changed")
        // Rotation must not lose an unsaved edit.
        activity.recreate()
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.any { it.replacement == "changed" } }
    }

    @Test
    fun saveSaysWhatIsMissing() {
        click(R.string.new_rule)
        compose.onNodeWithText(text(R.string.trigger_empty)).assertDoesNotExist()
        click(R.string.save)
        compose.onNodeWithText(text(R.string.trigger_empty)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.replacement_empty)).assertIsDisplayed()
        field(R.string.trigger).performTextInput("cc")
        click(R.string.save)
        field(R.string.replacement).assertIsFocused()
        assertEquals(2, library.rules.size)
    }

    @Test
    fun saveScrollsToMissingApps() {
        compose.onNodeWithText("first text").performClick()
        compose.onNodeWithText(text(R.string.selected_apps)).performScrollTo().performClick()
        compose.onNodeWithText("aa").performScrollTo()
        click(R.string.save)
        compose.onNodeWithText(text(R.string.no_apps)).assertIsDisplayed()
        assertEquals(null, library.rules.first { it.id == "1" }.apps)
    }

    @Test
    fun aLongReplacementWraps() {
        compose.onNodeWithText("first text").performClick()
        fun height(value: String) = compose.onNodeWithText(value).fetchSemanticsNode().size.height
        val short = height("first text")
        val long = "a longer text ".repeat(12)
        compose.onNodeWithText("first text").performTextReplacement(long)
        assertTrue(height(long) > short)
    }

    @Test
    fun anExampleStartsTheFirstRule() {
        runBlocking { app.library.update { Library() } }
        click(R.string.start_mail_text)
        compose.onNodeWithText(text(R.string.start_mail)).assertIsDisplayed()
        field(R.string.replacement).assertIsFocused().performTextInput("alex@example.com")
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.singleOrNull()?.replacement == "alex@example.com" }
    }

    @Test
    fun theTestScreenShowsWhichShortcutsWorked() {
        runBlocking {
            app.library.update { it.save(Rule("cc", "chosen app", id = "3", apps = setOf("com.example")), 3) }
            app.library.update { it.save(Rule("dd", "never", id = "4", enabled = false), 4) }
        }
        ExpansionService.bound.value = true
        compose.onNodeWithContentDescription(text(R.string.test_title)).performClick()
        compose.onNodeWithText("chosen app").assertIsDisplayed()
        compose.onNodeWithText("never").assertDoesNotExist()
        val works = hasContentDescription(text(R.string.intro_try_works))
        val testField = hasText(text(R.string.intro_try_field)) and hasClickAction()
        compose.onNode(testField).assertIsFocused().performTextInput("bb ")
        compose.onNode(works).assertDoesNotExist()
        // The service is not connected in this test, so the test makes the change it would make.
        compose.onNode(testField).performTextReplacement("second text")
        compose.onNode(works and hasText("bb")).assertIsDisplayed()
        compose.onNode(testField).performTextReplacement("")
        activity.recreate()
        compose.onNode(works and hasText("bb")).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithText(text(R.string.new_rule)).assertIsDisplayed()
    }

    @Test
    fun theMainScreenHasATestField() {
        runBlocking { app.library.update { it.save(Rule("mvg", "met groet", id = "3"), 3) } }
        val hint = hasText(text(R.string.try_hint, "mvg"))
        if (!connected) compose.onNode(hint).assertDoesNotExist()
        ExpansionService.bound.value = true
        compose.onNode(hint).performTextInput("Mvg ")
        compose.onNodeWithText(text(R.string.try_works, "mvg")).assertDoesNotExist()
        // The service is not connected in this test, so the test makes the change it would make.
        compose.onNode(hasText("Mvg ") and hasClickAction()).performTextReplacement("Met groet")
        compose.onNodeWithText(text(R.string.try_works, "mvg")).assertIsDisplayed()
    }

    /** The test app has no battery exemption, unless someone gave it one. Then the introduction leaves the step out. */
    private fun skipBattery() {
        val exempt = app.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName)
        if (!exempt) click(R.string.intro_battery_skip)
    }

    @Test
    fun theIntroductionShowsOneStepAtATime() {
        ExpansionService.bound.value = false
        app.settings.update { it.copy(introduced = false) }
        compose.onNodeWithText(text(R.string.intro_access_button)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.intro_try_field)).assertDoesNotExist()
        ExpansionService.bound.value = true
        compose.onNodeWithText(text(R.string.intro_access_button)).assertDoesNotExist()
        skipBattery()
        activity.recreate()
        compose.onNodeWithText(text(R.string.intro_battery_button)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.intro_try_field)).assertIsDisplayed()
        click(R.string.intro_done)
        compose.waitUntil(5_000) { app.settings.state.value.introduced }
    }

    @Test
    fun theIntroductionUsesTheFirstRule() {
        runBlocking { app.library.update { it.save(Rule("mvg", "met groet", id = "3"), 3) } }
        ExpansionService.bound.value = true
        app.settings.update { it.copy(introduced = false) }
        skipBattery()
        compose.onNodeWithText(text(R.string.intro_try_help, "mvg", "met groet")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aWideShortcutLeavesRoomForItsText() {
        val wide = "a-very-long-shortcut-" + "x".repeat(40)
        runBlocking { app.library.update { it.save(Rule(wide, "third text", id = "3"), 3) } }
        val short = compose.onNodeWithText("first text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val below = compose.onNodeWithText("third text", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val key = compose.onNodeWithText(wide, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(below.top >= key.bottom && below.left < short.left)
    }

    @Test
    fun aRuleOpensTheTestScreen() {
        options("bb")
        compose.onNode(hasText(text(R.string.test)) and hasAnyAncestor(isPopup())).performClick()
        compose.onNode(hasText("second text") and hasText("bb")).assertIsDisplayed()
        if (ExpansionService.bound.value) return
        compose.onNodeWithText(text(R.string.open_settings)).assertIsDisplayed()
    }

    @Test
    fun theSwitchHidesWhileAccessIsMissing() {
        if (ExpansionService.bound.value) return
        compose.onNodeWithText(text(R.string.open_settings)).assertIsDisplayed()
        compose.onNode(isToggleable()).assertDoesNotExist()
    }

    @Test
    fun insertButtonAddsACodeAndABrokenCodeCannotBeSaved() {
        compose.onNodeWithText("first text").performClick()
        compose.onNodeWithText("first text").performTextReplacement("due ")
        click(R.string.insert_tomorrow)
        val tomorrow = LocalDate.now().plusDays(1).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        compose.onNodeWithText(text(R.string.preview, "due $tomorrow")).assertIsDisplayed()
        compose.onNodeWithText("due {date+1}").performTextReplacement("{date:QQQQQQQ}")
        click(R.string.save)
        compose.onNodeWithText(text(R.string.template_error)).assertIsDisplayed()
        assertEquals("first text", library.rules.first { it.id == "1" }.replacement)
    }

    @Test
    fun leavingWithChangesAsksFirst() {
        compose.onNodeWithText("first text").performClick()
        compose.onNodeWithText("first text").performTextReplacement("lost")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithText(text(R.string.discard_title)).assertIsDisplayed()
        click(R.string.cancel)
        compose.onNodeWithText("lost").assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        click(R.string.discard)
        compose.onNodeWithText("first text").assertIsDisplayed()
        assertEquals("first text", library.rules.first { it.id == "1" }.replacement)
    }

    @Test
    fun deleteAndUndo() {
        options("aa")
        click(R.string.delete)
        compose.waitUntil(5_000) { library.rules.size == 1 }
        click(R.string.undo)
        compose.waitUntil(5_000) { library.rules.size == 2 }
        compose.onNodeWithText("first text").assertIsDisplayed()
    }

    @Test
    fun undoBringsBackTheLastDeletedRule() {
        options("aa")
        click(R.string.delete)
        compose.waitUntil(5_000) { library.rules.size == 1 }
        options("bb")
        click(R.string.delete)
        compose.waitUntil(5_000) { library.rules.isEmpty() }
        click(R.string.undo)
        compose.waitUntil(5_000) { library.rules.isNotEmpty() }
        assertEquals(listOf("bb"), library.rules.map(Rule::trigger))
        compose.onNodeWithText(text(R.string.undo)).assertDoesNotExist()
    }

    @Test
    fun undoSurvivesRotationAndAnotherScreen() {
        options("aa")
        click(R.string.delete)
        compose.waitUntil(5_000) { library.rules.size == 1 }
        activity.recreate()
        compose.onNodeWithText("second text").performClick()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        click(R.string.undo)
        compose.waitUntil(5_000) { library.rules.size == 2 }
    }

    @Test
    fun aRuleCanBeDraggedAgainAndAgain() {
        runBlocking { app.library.update { it.save(Rule("cc", "third text", id = "3"), 3) } }
        app.settings.update { it.copy(sort = SortOrder.MANUAL) }
        for (expected in listOf("213", "231")) {
            val menu = compose.onNodeWithContentDescription(text(R.string.options_for, "aa")).fetchSemanticsNode().boundsInRoot
            val dp = app.resources.displayMetrics.density
            compose.onRoot().performTouchInput {
                // The handle is the 48 dp in front of the menu button. One row is a little over 48 dp high.
                down(Offset(menu.left - 24 * dp, menu.center.y))
                repeat(20) { moveBy(Offset(0f, 3 * dp)) }
                up()
            }
            compose.waitUntil(5_000) { library.visibleRules(null, "", SortOrder.MANUAL).joinToString("") { it.id } == expected }
        }
    }

    @Test
    fun aFailedSaveKeepsTheTextAndSaysSo() {
        val database = SQLiteDatabase.openDatabase(app.getDatabasePath("library.db").path, null, SQLiteDatabase.OPEN_READWRITE)
        database.execSQL("CREATE TRIGGER full BEFORE UPDATE ON rules BEGIN SELECT RAISE(ABORT, 'full'); END")
        try {
            compose.onNodeWithText("first text").performClick()
            compose.onNodeWithText("first text").performTextReplacement("typed with care")
            click(R.string.save)
            compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.save_failed)).fetchSemanticsNodes().isNotEmpty() }
        } finally {
            database.execSQL("DROP TRIGGER full")
            database.close()
        }
        click(R.string.ok)
        compose.onNodeWithText("typed with care").assertIsDisplayed()
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.any { it.replacement == "typed with care" } }
    }

    @Test
    fun groupsSelectionAndSearch() {
        compose.onNodeWithContentDescription(text(R.string.add_group)).performClick()
        compose.onNode(hasText(text(R.string.group_name)) and hasClickAction()).performTextInput("Werk")
        click(R.string.save)
        compose.waitUntil(5_000) { library.groups.size == 1 }
        compose.onNodeWithText(text(R.string.empty_list)).assertIsDisplayed()
        click(R.string.all)
        compose.onNodeWithText("first text").performTouchInput { longClick() }
        compose.onNodeWithText("second text").performClick()
        compose.onNodeWithContentDescription(text(R.string.move)).performClick()
        compose.onNode(hasText("Werk") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(5_000) { library.rules.all { it.groupId == library.groups.single().id } }
        compose.onNodeWithContentDescription(text(R.string.search_sort)).performClick()
        compose.onNode(hasText(text(R.string.search)) and hasClickAction()).assertIsFocused().performTextInput("second")
        compose.onNodeWithText("second text").assertIsDisplayed()
        compose.onNodeWithText("first text").assertDoesNotExist()
        compose.onNodeWithContentDescription(text(R.string.close_search)).performClick()
        compose.onNodeWithText("first text").assertIsDisplayed()
    }

    @Test
    fun theChosenGroupIsStillOpenAfterEditing() {
        runBlocking { app.library.update { it.saveGroup("g", "Werk").moveToGroup(setOf("1"), "g") } }
        click("Werk")
        compose.onNodeWithText("second text").assertDoesNotExist()
        click("first text")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithText("first text").assertIsDisplayed()
        compose.onNodeWithText("second text").assertDoesNotExist()
    }

    @Test
    fun settingsApplyToNewRulesAndChangeTheLanguage() {
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        click(R.string.keep_space)
        click(R.string.theme)
        click(R.string.theme_dark)
        click(R.string.language)
        click("Nederlands")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Uiterlijk").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(Settings(introduced = true, keepSpace = true, theme = ThemeMode.DARK, language = "nl"), app.settings.state.value)
        click("Taal")
        click("English")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Appearance").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Manual").performScrollTo().performClick()
        click("Shortcuts")
        compose.onNodeWithText("xmail1", substring = true).assertIsDisplayed()
    }

    @Test
    fun theIntroductionShowsOnceAndCanBeReopened() {
        ExpansionService.bound.value = false
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        compose.onNodeWithText(text(R.string.show_intro)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.intro_what)).assertIsDisplayed()
        click(R.string.intro_later)
        compose.waitUntil(5_000) { app.settings.state.value.introduced }
        compose.onNodeWithText(text(R.string.intro_what)).assertDoesNotExist()
    }

    @Test
    fun duplicateNeedsItsOwnShortcut() {
        options("aa")
        click(R.string.duplicate)
        click(R.string.save)
        assertEquals(2, library.rules.size)
        compose.onNodeWithText("aa").performTextReplacement("aa2")
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.size == 3 }
        assertTrue(library.rules.map(Rule::id).toSet().size == 3)
    }
}
