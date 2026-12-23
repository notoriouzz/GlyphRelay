package com.tartaruzz.glyphrelay

import android.content.Context
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tartaruzz.glyphrelay.data.LibraryStore
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.MAX_IMPORT_RULES
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.delete
import com.tartaruzz.glyphrelay.domain.deleteGroup
import com.tartaruzz.glyphrelay.domain.planFor
import com.tartaruzz.glyphrelay.domain.save
import com.tartaruzz.glyphrelay.domain.saveGroup
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryStoreTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "library-test.db"

    @Before
    @After
    fun clean() {
        context.deleteDatabase(name)
        context.deleteSharedPreferences("poc_rule")
    }

    private fun reopen(store: LibraryStore): Library {
        store.close()
        val again = LibraryStore(context, name)
        return runBlocking { again.load() }.also { again.close() }
    }

    @Test
    fun everyFieldSurvivesAReopen() = runBlocking {
        val store = LibraryStore(context, name)
        val rule = Rule(
            "é😀", "À 'quote' \"x\" %s 👋", caseSensitive = true, keepSpace = true, id = "1", groupId = "g",
            enabled = false, apps = setOf("b.app", "a.app"), note = "line\nline",
        )
        val saved = store.update { it.saveGroup("g", "Groep").save(rule, 5).save(Rule("b", "c", id = "2"), 6) }
        assertEquals(saved, reopen(store))
    }

    @Test
    fun deletingAGroupKeepsRulesAndAFailedChangeLeavesEverythingAsItWas() = runBlocking {
        val store = LibraryStore(context, name)
        store.update { it.saveGroup("g", "G").save(Rule("a", "b", id = "1", groupId = "g"), 1) }
        val expected = store.update { it.deleteGroup("g") }
        assertThrows(IllegalStateException::class.java) {
            runBlocking { store.update { it.delete(setOf("1")); error("stop") } }
        }
        assertEquals(expected, store.state.value)
        assertEquals(expected, reopen(store))
        assertEquals(listOf("mvg", "a"), expected.rules.map(Rule::trigger))
    }

    @Test
    fun aNewInstallationStartsWithOneRuleThatStaysDeleted() = runBlocking {
        val store = LibraryStore(context, name)
        val rule = store.load().rules.single()
        assertEquals(listOf("mvg", "Met vriendelijke groet", true, null), listOf(rule.trigger, rule.replacement, rule.enabled, rule.apps))
        assertEquals(rule, reopen(store).rules.single())
        val again = LibraryStore(context, name)
        again.update { it.delete(setOf(rule.id)) }
        assertEquals(Library(), reopen(again))
    }

    @Test
    fun theRuleFromVersionOneIsCopiedAndPutOnOneLine() = runBlocking {
        context.getSharedPreferences("poc_rule", Context.MODE_PRIVATE).edit()
            .putString("trigger", "mail1").putString("replacement", "a\nb").putBoolean("keep_space", true).commit()
        val store = LibraryStore(context, name)
        val rule = store.load().rules.single()
        assertEquals(listOf("mail1", "a b", true), listOf(rule.trigger, rule.replacement, rule.keepSpace))
        assertEquals(rule, reopen(store).rules.single())
    }

    @Test
    fun rulesThatCannotBeOpenedGiveAMessageAndLoadLater() = runBlocking {
        val file = context.getDatabasePath(name)
        assertTrue(file.mkdirs())
        val store = LibraryStore(context, name)
        assertNull(store.tryLoad())
        assertTrue(store.failed.value)
        assertNull(store.state.value)
        assertTrue(file.delete())
        assertEquals(listOf("mvg"), store.tryLoad()?.rules?.map(Rule::trigger))
        store.close()
    }

    @Test
    fun aSpaceStaysFastWithTheMaximumNumberOfRules() {
        val rules = List(MAX_IMPORT_RULES) { Rule("shortcut$it", "text $it") }
        val context = Settings().templateContext()
        fun type() = rules.planFor("app", "x shortcut7", "x shortcut7 ", 11, 12, context)
        assertEquals("x text 7", type()?.text)
        val millis = measureTimeMillis { repeat(50) { type() } } / 50
        assertTrue("$millis ms", millis < 30)
        Log.i("GlyphRelayTest", "Planning with ${rules.size} rules takes $millis ms")
    }
}
