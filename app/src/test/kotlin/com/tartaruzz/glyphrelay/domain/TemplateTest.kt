package com.tartaruzz.glyphrelay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime
import java.util.Locale

class TemplateTest {
    private fun at(moment: String, locale: Locale = Locale.ENGLISH) = TemplateContext(ZonedDateTime.parse(moment), locale)
    private val newYear = at("2026-12-31T23:30:00+01:00[Europe/Amsterdam]")

    private fun String.text(context: TemplateContext = newYear) = render(context).text

    @Test
    fun datesRollOverAndFollowTheLocale() {
        assertEquals("31-12-2026", "{date}".text())
        assertEquals("01-01-2027", "{date+1}".text())
        assertEquals("2026-12-24", "{date-7:yyyy-MM-dd}".text())
        assertEquals("29-02-2028", "{date+1}".text(at("2028-02-28T08:00:00Z")))
        assertEquals("donderdag 31 december", "{date:EEEE d MMMM}".text(newYear.copy(locale = Locale.forLanguageTag("nl"))))
        assertEquals("Thursday 31 December", "{date:EEEE d MMMM}".text())
        assertEquals("12/31/2026", "{date}".text(newYear.copy(datePattern = "MM/dd/yyyy")))
    }

    @Test
    fun timeWeekAndClockChanges() {
        assertEquals("23:30 23.30", "{time} {time:HH.mm}".text())
        assertEquals("53", "{week}".text())
        assertEquals("53", "{week}".text(at("2027-01-03T12:00:00Z")))
        assertEquals("1", "{week}".text(at("2027-01-04T12:00:00Z")))
        // The clock moves forward at 02:00 on 29 March 2026. A day later is still the next calendar day.
        assertEquals("29-03-2026", "{date+1}".text(at("2026-03-28T23:30:00+01:00[Europe/Amsterdam]")))
        assertEquals("30-03-2026", "{date+1}".text(at("2026-03-29T00:30:00+01:00[Europe/Amsterdam]")))
    }

    @Test
    fun cursorEscapeAndOrdinaryBraces() {
        assertEquals(Rendered("Dear , thanks", 5), "Dear {cursor}, thanks".render(newYear))
        assertEquals("{date} {cursor}", "{{date} {{cursor}".text())
        for (plain in listOf("{", "}", "{}", "{name}", "{ date }", "a{b}c", "{dates}")) {
            assertEquals(plain, plain.text())
            assertFalse(plain, plain.hasTemplateError())
        }
    }

    @Test
    fun recognizesBrokenTokens() {
        for (bad in listOf("{date:QQQQQQQQ}", "{date+}", "{date+12345}", "{date:}", "{time+1}", "{time:}", "{week:w}", "{cursor}{cursor}")) {
            assertTrue(bad, bad.hasTemplateError())
            assertEquals(setOf(RuleProblem.TEMPLATE), Rule("a", "x $bad").problems())
        }
        assertFalse("{date:d MMMM} {time} {week} {cursor} {{cursor}".hasTemplateError())
        assertEquals(setOf(RuleProblem.REPLACEMENT_EMPTY), Rule("a", " {cursor}").problems())
    }

    @Test
    fun cursorMarkerMovesTheCaretAndBackspaceIsRecognizedThere() {
        val edit = planExpansion(Rule("hi", "Hi {cursor}!", keepSpace = true), "hi", "hi ", 2, 3, newYear)!!
        assertEquals(Expansion("Hi ! ", 3), edit)
        assertEquals(Expansion("Hi! ", 2), edit.afterBackspace())
        assertEquals(Expansion("a", 1), Expansion("a😀", 3).afterBackspace())
        assertNull(Expansion("a", 0).afterBackspace())
    }
}
