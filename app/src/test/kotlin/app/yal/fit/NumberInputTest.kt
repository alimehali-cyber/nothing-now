package app.yal.fit

import app.yal.fit.ui.components.NumberInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberInputTest {

    @Test
    fun parsesLatinAndPersianDigitsAndBothDecimalMarks() {
        assertEquals("75.5", NumberInput.clean("۷۵٫۵"))
        assertEquals(75.5f, NumberInput.parse(NumberInput.clean("۷۵٫۵"))!!, 0f)
        assertEquals(75.5f, NumberInput.parse("75,5")!!, 0f)
        assertEquals(175f, NumberInput.parse(NumberInput.clean("١٧٥"))!!, 0f)
    }

    @Test
    fun dropsLettersAndSpaces() {
        assertEquals("175", NumberInput.clean(" 1a7-5 "))
    }

    @Test
    fun incompleteEntriesDoNotParse() {
        assertNull(NumberInput.parse(""))
        assertNull(NumberInput.parse("."))
        assertNull(NumberInput.parse(NumberInput.clean("")))
    }

    @Test
    fun trailingDecimalMarkIsAcceptedWhileTyping() {
        assertEquals(75f, NumberInput.parse("75.")!!, 0f)
        assertTrue(NumberInput.decimalsOk("75.", 1))
    }

    @Test
    fun decimalPlacesAreLimited() {
        assertTrue(NumberInput.decimalsOk("75.5", 1))
        assertFalse(NumberInput.decimalsOk("75.55", 1))
        assertFalse(NumberInput.decimalsOk("175.5", 0))
    }

    @Test
    fun roundingKeepsHalfKgSteps() {
        assertEquals(75.3f, NumberInput.roundTo(75.3f, 1), 0.0001f)
        assertEquals(175f, NumberInput.roundTo(174.6f, 0), 0f)
    }
}
