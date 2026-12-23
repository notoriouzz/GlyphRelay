package com.tartaruzz.glyphrelay

import android.database.sqlite.SQLiteDatabase
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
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

/** These tests replace the rules of the installed app, so they refuse to run on a real phone. */
@RunWith(AndroidJUnit4::class)
class RulesUiTest {
    @get:TestRule
    val compose = createEmptyComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as GlyphRelayApplication
    private lateinit var activity: ActivityScenario<MainActivity>
    private val library get() = app.library.state.value!!

    private fun text(id: Int, vararg args: Any) = app.getString(id, *args)
    private fun click(label: String) = compose.onNodeWithText(label).performClick()
    private fun click(id: Int) = click(text(id))
    private fun options(trigger: String) =
        compose.onNodeWithContentDescription(text(R.string.options_for, trigger)).performClick()

    @Before
    fun start() {
        check(Build.HARDWARE == "ranchu") { "Emulator only: this test deletes rules" }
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
        runBlocking { app.library.update { Library() } }
    }

    @Test
    fun createEditAndBlockAConflict() {
        click(R.string.new_rule)
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        compose.onNode(hasText(text(R.string.trigger)) and hasClickAction()).performTextInput("AA")
        compose.onNode(hasText(text(R.string.replacement)) and hasClickAction()).performTextInput("one\ntwo")
        compose.onNodeWithText(text(R.string.conflict, "aa", "first text")).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        compose.onNodeWithText("AA").performTextReplacement("cc")
        compose.onNodeWithText(text(R.string.save)).assertIsEnabled().performClick()
        compose.waitUntil(5_000) { library.rules.size == 3 }
        assertEquals("one two", library.rules.first { it.trigger == "cc" }.replacement)
        compose.onNodeWithText("one two").performClick()
        compose.onNodeWithText("one two").performTextReplacement("changed")
        // Rotation must not lose an unsaved edit.
        activity.recreate()
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.any { it.replacement == "changed" } }
    }

    @Test
    fun insertButtonAddsACodeAndABrokenCodeCannotBeSaved() {
        compose.onNodeWithText("first text").performClick()
        compose.onNodeWithText("first text").performTextReplacement("due ")
        click(R.string.insert_tomorrow)
        val tomorrow = LocalDate.now().plusDays(1).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        compose.onNodeWithText(text(R.string.preview, "due $tomorrow")).assertIsDisplayed()
        compose.onNodeWithText("due {date+1}").performTextReplacement("{date:QQQQQQQ}")
        compose.onNodeWithText(text(R.string.template_error)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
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
        compose.onNode(hasText(text(R.string.search)) and hasClickAction()).performTextInput("second")
        compose.onNodeWithText("second text").assertIsDisplayed()
        compose.onNodeWithText("first text").assertDoesNotExist()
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
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        compose.onNodeWithText(text(R.string.show_intro)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.intro_what)).assertIsDisplayed()
        // Wording depends on whether the service is switched on in this emulator.
        compose.onNode(hasText(text(R.string.intro_done)) or hasText(text(R.string.intro_later))).performClick()
        compose.waitUntil(5_000) { app.settings.state.value.introduced }
        compose.onNodeWithText(text(R.string.intro_what)).assertDoesNotExist()
    }

    @Test
    fun duplicateNeedsItsOwnShortcut() {
        options("aa")
        click(R.string.duplicate)
        compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        compose.onNodeWithText("aa").performTextReplacement("aa2")
        click(R.string.save)
        compose.waitUntil(5_000) { library.rules.size == 3 }
        assertTrue(library.rules.map(Rule::id).toSet().size == 3)
    }
}
