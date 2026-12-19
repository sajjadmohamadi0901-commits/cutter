package com.mdfcut.app

import java.util.Locale
import kotlin.math.roundToInt

/** Geometry is stored canonically in millimetres; this class converts only display/input values. */
object MeasurementUnits {
    const val GENERIC = "GENERIC"
    const val MM = "MM"
    const val CM = "CM"
    const val INCHES = "INCHES"
    const val INCHES_FRAC = "INCHES_FRAC"
    const val FEET_INCHES = "FEET_INCHES"
    const val FEET_INCHES_FRAC = "FEET_INCHES_FRAC"

    data class UnitOption(val id: String, val titleFa: String, val titleEn: String)

    val options = listOf(
        UnitOption(GENERIC, "عمومی", "Generic"),
        UnitOption(MM, "میلی‌متر", "Millimetres (mm)"),
        UnitOption(CM, "سانتی‌متر", "Centimetres (cm)")
    )

    fun supportedUnit(unit: String): String =
        if (unit == GENERIC || unit == MM || unit == CM) unit else MM

    fun toMillimetres(input: String, unit: String, fractionDenominator: Int = 16, allowZero: Boolean = false): Int? {
        val value = if (unit == FEET_INCHES || unit == FEET_INCHES_FRAC) {
            parseFeetAndInches(input, fractionDenominator)
        } else parseNumberOrFraction(input)
        value ?: return null
        val mm = when (unit) {
            CM -> value * 10.0
            INCHES, INCHES_FRAC, FEET_INCHES, FEET_INCHES_FRAC -> value * 25.4
            else -> value
        }
        if (!mm.isFinite() || mm < 0.0 || (mm == 0.0 && !allowZero) || mm > Int.MAX_VALUE) return null
        return mm.roundToInt()
    }

    fun fromMillimetres(
        mm: Int,
        unit: String,
        decimalPlaces: Int = 2,
        fractionDenominator: Int = 16,
        trimTrailingZeros: Boolean = true
    ): String = fromMillimetres(mm.toDouble(), unit, decimalPlaces, fractionDenominator, trimTrailingZeros)

    fun fromMillimetres(
        mm: Double,
        unit: String,
        decimalPlaces: Int = 2,
        fractionDenominator: Int = 16,
        trimTrailingZeros: Boolean = true
    ): String {
        val places = decimalPlaces.coerceIn(0, 10)
        val denominator = normalizeDenominator(fractionDenominator)
        return when (unit) {
            CM -> decimal(mm / 10.0, places, trimTrailingZeros)
            INCHES -> decimal(mm / 25.4, places, trimTrailingZeros)
            INCHES_FRAC -> formatFraction(mm / 25.4, denominator)
            FEET_INCHES -> formatFeetInches(mm / 25.4, places)
            FEET_INCHES_FRAC -> formatFeetInchesFraction(mm / 25.4, denominator)
            else -> decimal(mm, places, trimTrailingZeros)
        }
    }

    /** Formats dimensions printed inside sheet diagrams as centimetres, with at most one decimal place. */
    @Suppress("UNUSED_PARAMETER")
    fun fromMillimetresForSheetLabel(mm: Int, unit: String, decimalPlaces: Int = 2, fractionDenominator: Int = 16): String {
        val centimetres = decimal(mm / 10.0, 1)
        return centimetres.removeSuffix(".0")
    }

    /** Separate CutList-style width and height labels for panel diagrams, in centimetres. */
    fun panelDimensionLabels(widthMm: Int, heightMm: Int): Pair<String, String> =
        fromMillimetresForSheetLabel(widthMm, CM) to fromMillimetresForSheetLabel(heightMm, CM)

    /** Legacy combined form retained for compatibility with older exports. */
    fun panelDimensionsLabel(widthMm: Int, heightMm: Int): String {
        val (width, height) = panelDimensionLabels(widthMm, heightMm)
        return "$width×$height"
    }

    fun formatAreaFromSquareMillimetres(areaMm2: Long, unit: String, decimalPlaces: Int = 2): String {
        val places = decimalPlaces.coerceIn(0, 10)
        return when (unit) {
            CM -> decimal(areaMm2 / 100.0, places) + " cm²"
            INCHES, INCHES_FRAC -> decimal(areaMm2 / 645.16, places) + " in²"
            FEET_INCHES, FEET_INCHES_FRAC -> decimal(areaMm2 / 92903.04, places) + " ft²"
            MM -> decimal(areaMm2.toDouble(), places) + " mm²"
            else -> decimal(areaMm2.toDouble(), places)
        }
    }

    fun parseKerfToMillimetres(input: String, unit: String, fractionDenominator: Int): Int? {
        if (input.isBlank()) return null
        val value = if (unit == FEET_INCHES || unit == FEET_INCHES_FRAC) {
            parseFeetAndInches(input, fractionDenominator)
        } else parseNumberOrFraction(input)
        value ?: return null
        val mm = when (unit) {
            CM -> value * 10.0
            INCHES, INCHES_FRAC, FEET_INCHES, FEET_INCHES_FRAC -> value * 25.4
            else -> value
        }
        return if (mm.isFinite() && mm >= 0.0 && mm < 100.0) mm.roundToInt() else null
    }

    private fun decimal(value: Double, places: Int, trimTrailingZeros: Boolean = true): String {
        val formatted = String.format(Locale.US, "%." + places + "f", value)
        if (!formatted.contains('.') || !trimTrailingZeros) return formatted
        val trimmed = formatted.trimEnd('0').trimEnd('.')
        return if (trimmed == "-0") "0" else trimmed
    }

    private fun normalizeDenominator(value: Int): Int =
        if (value in listOf(2, 4, 8, 16, 32, 64)) value else 16

    private fun normalizeNumericCharacters(raw: String): String = buildString(raw.length) {
        raw.forEach { ch ->
            when (ch) {
                in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                '٫' -> append('.')
                '٬', '\u00A0' -> Unit
                '−' -> append('-')
                else -> append(ch)
            }
        }
    }

    private fun parseNumberOrFraction(raw: String): Double? {
        val normalizedRaw = normalizeNumericCharacters(raw).trim().replace("\"", "")
        if (normalizedRaw.isEmpty() || normalizedRaw.startsWith("-") ||
            Regex("\\s-\\s*\\d").containsMatchIn(normalizedRaw)) return null
        val s = normalizedRaw.replace("′", "'").replace("″", "\"")
        val normalized = s.replace('-', ' ').trim()
        val parts = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        return try {
            val parsed = when (parts.size) {
                1 -> {
                    val one = parts[0]
                    if (one.contains('/')) {
                        val f = one.split('/')
                        if (f.size != 2) null else f[0].toDouble() / f[1].toDouble()
                    } else one.toDouble()
                }
                2 -> {
                    val whole = parts[0].toDouble()
                    val f = parts[1].split('/')
                    if (f.size != 2) null else whole + f[0].toDouble() / f[1].toDouble()
                }
                else -> null
            }
            parsed?.takeIf { it.isFinite() && it >= 0.0 }
        } catch (_: Exception) { null }
    }

    private fun parseFeetAndInches(raw: String, denominator: Int): Double? {
        val text = normalizeNumericCharacters(raw).trim().replace("′", "'").replace("″", "\"")
        if (!text.contains("'")) return null
        val pieces = text.split("'", limit = 2)
        return try {
            val feet = pieces[0].trim().toDouble()
            val inchesText = pieces.getOrNull(1).orEmpty().replace("\"", "").trim()
            val inches = if (inchesText.isBlank()) 0.0 else parseNumberOrFraction(inchesText) ?: return null
            if (feet < 0.0 || inches < 0.0) return null
            feet * 12.0 + inches
        } catch (_: Exception) { null }
    }

    private fun formatFraction(totalInches: Double, denominator: Int): String {
        val den = normalizeDenominator(denominator)
        val whole = kotlin.math.floor(totalInches).toInt()
        var numerator = ((totalInches - whole) * den).roundToInt()
        var wholeAdjusted = whole
        if (numerator >= den) { wholeAdjusted++; numerator = 0 }
        if (numerator == 0) return wholeAdjusted.toString()
        val divisor = gcd(numerator, den)
        val fraction = (numerator / divisor).toString() + "/" + (den / divisor)
        return if (wholeAdjusted == 0) fraction else wholeAdjusted.toString() + " " + fraction
    }

    private fun formatFeetInches(totalInches: Double, places: Int): String {
        var feet = kotlin.math.floor(totalInches / 12.0).toInt()
        var inches = totalInches - feet * 12.0
        val rounded = String.format(Locale.US, "%." + places + "f", inches).toDouble()
        if (rounded >= 12.0) { feet++; inches = 0.0 } else inches = rounded
        return feet.toString() + "' " + decimal(inches, places) + "\""
    }

    private fun formatFeetInchesFraction(totalInches: Double, denominator: Int): String {
        var feet = kotlin.math.floor(totalInches / 12.0).toInt()
        val inches = totalInches - feet * 12.0
        val den = normalizeDenominator(denominator)
        var whole = kotlin.math.floor(inches).toInt()
        var numerator = ((inches - whole) * den).roundToInt()
        if (numerator >= den) { whole++; numerator = 0 }
        if (whole >= 12) { feet++; whole = 0; numerator = 0 }
        val fraction = if (numerator == 0) "" else {
            val divisor = gcd(numerator, den)
            " " + (numerator / divisor) + "/" + (den / divisor)
        }
        return feet.toString() + "' " + whole + fraction + "\""
    }

    private fun gcd(a: Int, b: Int): Int =
        if (b == 0) a.coerceAtLeast(1) else gcd(b, a % b)
}
