package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenPartInputParserTest {
    @Test
    fun parsesNumericPersianSpeechExactlyIntoLengthWidthAndQuantity() {
        assertEquals(
            listOf(SpokenPartDimension("100", "57", 1)),
            SpokenPartInputParser.parse("100 در 57 یک عدد")
        )
    }

    @Test
    fun parsesPersianNumberWordsAndCompoundTens() {
        assertEquals(
            listOf(SpokenPartDimension("100", "57", 1)),
            SpokenPartInputParser.parse("صد در پنجاه و هفت یک عدد")
        )
    }

    @Test
    fun parsesExplicitQuantityAndPersianDigits() {
        assertEquals(
            listOf(SpokenPartDimension("100", "57", 3)),
            SpokenPartInputParser.parse("۱۰۰ در ۵۷ تعداد سه عدد")
        )
    }

    @Test
    fun parsesSeveralDimensionsSeparatedByComma() {
        assertEquals(
            listOf(
                SpokenPartDimension("100", "57", 1),
                SpokenPartDimension("120", "60", 2)
            ),
            SpokenPartInputParser.parse("100 در 57 یک عدد، 120 در 60 دو عدد")
        )
    }

    @Test
    fun ignoresPhrasesWithoutBothDimensionsAndRejectsInvalidCounts() {
        assertTrue(SpokenPartInputParser.parse("فقط یک عدد").isEmpty())
        assertTrue(SpokenPartInputParser.parse("100 در 57 شش هزار عدد").isEmpty())
    }
}
