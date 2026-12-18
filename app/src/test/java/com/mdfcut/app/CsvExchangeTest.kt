package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CsvExchangeTest {
    @Test
    fun roundTripPreservesQuotedCommasQuotesAndLineBreaks() {
        val rows = listOf(
            listOf("width", "label", "quantity"),
            listOf("1200", "Door, upper", "2"),
            listOf("500", "Panel \"A\"", "1"),
            listOf("400", "line 1\nline 2", "3")
        )
        assertEquals(rows, CsvExchange.decode(CsvExchange.encode(rows)))
    }

    @Test
    fun decodesWindowsLineEndingsAndEmptyCells() {
        assertEquals(
            listOf(listOf("a", "b", "c"), listOf("1", "", "3")),
            CsvExchange.decode("a,b,c\r\n1,,3\r\n")
        )
    }

    @Test
    fun rejectsUnclosedQuotedCell() {
        assertThrows(IllegalArgumentException::class.java) {
            CsvExchange.decode("width,label\n1200,\"unfinished")
        }
    }
}
