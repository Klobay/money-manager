package app.moneymanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcTests {
    private fun type(keys: String) = keys.fold("") { s, k -> Calc.press(s, k) }
    private fun result(keys: String) = Calc.value(type(keys))?.stripTrailingZeros()?.toPlainString()

    @Test fun plainAmountsStillWork() {
        assertEquals("1250", result("1250"))
        assertEquals("12.5", result("12.5"))
        assertEquals("0.75", result(".75"))
        assertEquals("5", result("05"))
        assertNull(result(""))
        assertNull(result("0"))
        assertFalse(Calc.isMath(type("1250")))
    }

    @Test fun adds() {
        assertEquals("1550", result("1200+350"))
        assertEquals("1200", result("1200+"))
        assertEquals("0.3", result(".1+.2"))
        assertTrue(Calc.isMath(type("1200+")))
    }

    @Test fun multipliesBeforeAdding() {
        assertEquals("450", result("150+3*100"))
        assertEquals("90", result("100-20/2"))
        assertEquals("40", result("10*8/2"))
    }

    @Test fun roundsToTwoDecimals() = assertEquals("33.33", result("100/3"))

    @Test fun nothingToSaveWhenZeroNegativeOrImpossible() {
        assertNull(result("5-5"))
        assertNull(result("5-9"))
        assertNull(result("5/0"))
    }

    @Test fun lastSignWins() {
        assertEquals("12*", type("12+-*"))
        assertEquals("", type("+"))
        assertEquals("12+", type("12.+"))
    }

    @Test fun eachNumberHasItsOwnLimits() {
        assertEquals("1.25+3.5", type("1.259+3.5"))
        assertEquals("123456789+9", type("1234567890+9"))
        assertEquals("1.2+0.", type("1.2.+."))
    }

    @Test fun deleteStepsBack() = assertEquals("12+3", type("12+34<"))

    @Test fun readsNicely() {
        assertEquals("1,200 + 350", Calc.shown(type("1200+350")))
        assertEquals("10,000 × 2 −", Calc.shown(type("10000*2-")))
        assertEquals("1,234.5", Calc.shown(type("1234.5")))
        assertEquals("0", Calc.shown(""))
    }
}
