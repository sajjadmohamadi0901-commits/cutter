package com.mdfcut.app

internal data class SpokenPartDimension(
    val length: String,
    val width: String,
    val quantity: Int
)

/** Converts spoken Persian measurements into Length, Width and Quantity table values. */
internal object SpokenPartInputParser {
    private val tokenizer = Regex("""\d+(?:[.,٫]\d+)?|[\p{L}]+|×""")
    private val numberWords = mapOf(
        "صفر" to 0, "یک" to 1, "یه" to 1, "اول" to 1,
        "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
        "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9,
        "ده" to 10, "یازده" to 11, "دوازده" to 12, "سیزده" to 13,
        "چهارده" to 14, "پانزده" to 15, "شانزده" to 16, "هفده" to 17,
        "هجده" to 18, "نوزده" to 19,
        "بیست" to 20, "سی" to 30, "چهل" to 40, "پنجاه" to 50,
        "شصت" to 60, "هفتاد" to 70, "هشتاد" to 80, "نود" to 90,
        "صد" to 100, "یکصد" to 100, "دویست" to 200, "سیصد" to 300,
        "چهارصد" to 400, "پانصد" to 500, "ششصد" to 600,
        "هفتصد" to 700, "هشتصد" to 800, "نهصد" to 900,
        "هزار" to 1000
    )
    private val dimensionSeparators = setOf("در", "ضربدر", "به", "x", "×", "روی", "by", "times")
    private val fillerWords = setOf(
        "طول", "عرض", "اندازه", "ابعاد", "سانتی", "سانت", "سانتیمتر",
        "میلی", "میلیمتر", "میلی‌متر", "تعداد", "عدد", "تا", "قطعه", "قطعه‌ها"
    )

    fun parse(spokenText: String): List<SpokenPartDimension> {
        val normalized = normalizeDigits(spokenText)
            .lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
        val segments = normalized.split(Regex("[,،;؛\\n]+|\\s+بعدی\\s+"))
        return segments.mapNotNull(::parseSegment).take(500)
    }

    private fun parseSegment(segment: String): SpokenPartDimension? {
        val tokens = tokenizer.findAll(segment).map { it.value }.toList()
        if (tokens.isEmpty()) return null

        val separatorIndex = tokens.indexOfFirst { it in dimensionSeparators }
        if (separatorIndex <= 0 || separatorIndex == tokens.lastIndex) return null

        val lengthResult = parseNumberAt(tokens, 0, separatorIndex) ?: return null
        val widthResult = parseNumberAt(tokens, separatorIndex + 1, tokens.size) ?: return null
        var quantityIndex = widthResult.second
        while (quantityIndex < tokens.size && tokens[quantityIndex] in fillerWords) quantityIndex++

        val quantityResult = parseNumberAt(tokens, quantityIndex, tokens.size)
        val quantity = quantityResult?.first?.toIntOrNull() ?: 1
        val lengthValue = lengthResult.first
        val widthValue = widthResult.first

        if (quantity !in 1..5000) return null
        if ((lengthValue.toDoubleOrNull() ?: 0.0) <= 0.0) return null
        if ((widthValue.toDoubleOrNull() ?: 0.0) <= 0.0) return null

        return SpokenPartDimension(
            length = lengthValue.replace(',', '.').replace('٫', '.'),
            width = widthValue.replace(',', '.').replace('٫', '.'),
            quantity = quantity
        )
    }

    private fun parseNumberAt(tokens: List<String>, start: Int, endExclusive: Int): Pair<String, Int>? {
        var index = start.coerceAtLeast(0)
        val end = endExclusive.coerceAtMost(tokens.size)
        while (index < end && !isNumberToken(tokens[index])) index++
        if (index >= end) return null

        val firstToken = tokens[index]
        if (firstToken.firstOrNull()?.isDigit() == true) return firstToken to (index + 1)

        var total = 0L
        var current = 0L
        var consumed = false
        var joinedByAnd = false
        while (index < end) {
            val token = tokens[index]
            if (token == "و") {
                if (index + 1 < end && isNumberToken(tokens[index + 1])) {
                    index++
                    joinedByAnd = true
                    continue
                }
                break
            }
            val value = numberWords[token] ?: break
            if (consumed && !joinedByAnd && value !in setOf(100, 1000)) break
            consumed = true
            joinedByAnd = false
            when (value) {
                100 -> current = (if (current == 0L) 1L else current) * 100L
                1000 -> {
                    total += (if (current == 0L) 1L else current) * 1000L
                    current = 0L
                }
                else -> current += value
            }
            index++
        }
        if (!consumed) return null
        val value = total + current
        if (value < 0L || value > Int.MAX_VALUE) return null
        return value.toString() to index
    }

    private fun isNumberToken(token: String): Boolean =
        token.firstOrNull()?.isDigit() == true || token in numberWords

    private fun normalizeDigits(value: String): String = buildString(value.length) {
        value.forEach { character ->
            when (character) {
                in '۰'..'۹' -> append(('0'.code + (character.code - '۰'.code)).toChar())
                in '٠'..'٩' -> append(('0'.code + (character.code - '٠'.code)).toChar())
                '٫' -> append('.')
                else -> append(character)
            }
        }
    }
}
