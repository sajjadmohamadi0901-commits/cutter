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

    @Test
    fun parsesArabicDigitsDecimalsAndExplicitPersianQuantity() {
        assertEquals(
            listOf(SpokenPartDimension("100.5", "57.25", 2)),
            SpokenPartInputParser.parse("١٠٠٫٥ در ۵۷٫۲۵ تعداد دو عدد")
        )
    }

    @Test
    fun parsesCompoundHundredsAndThousandsSpokenInPersian() {
        assertEquals(
            listOf(SpokenPartDimension("110", "1250", 3)),
            SpokenPartInputParser.parse("صد و ده در یک هزار و دویست و پنجاه سه عدد")
        )
    }

    @Test
    fun parsesMultiplicationSignAndEnglishByBetweenNumericDimensions() {
        assertEquals(
            listOf(
                SpokenPartDimension("100", "57", 2),
                SpokenPartDimension("120", "60", 1)
            ),
            SpokenPartInputParser.parse("۱۰۰×۵۷ دو عدد؛ 120 by 60")
        )
    }

    @Test
    fun defaultsQuantityToOneAndSplitsNextOnItsOwnLine() {
        assertEquals(
            listOf(
                SpokenPartDimension("100", "57", 1),
                SpokenPartDimension("120", "60", 4)
            ),
            SpokenPartInputParser.parse("100 در 57\n120 در 60 چهار عدد")
        )
    }

}
