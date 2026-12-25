package com.monitor.app.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun parsesBrazilianUserInputs() {
        assertEquals(4990L, CurrencyFormatter.parseUserInputToCents("49,90"))
        assertEquals(120050L, CurrencyFormatter.parseUserInputToCents("1.200,50"))
        assertEquals(10000L, CurrencyFormatter.parseUserInputToCents("R$ 100"))
        assertEquals(3550L, CurrencyFormatter.parseUserInputToCents("35,5"))
        assertNull(CurrencyFormatter.parseUserInputToCents("abc"))
        assertNull(CurrencyFormatter.parseUserInputToCents(""))
    }
}
