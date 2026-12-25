package com.teamfund.manager.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object MoneyFormatter {

    fun format(minorUnits: Long, currencyCode: String = "USD", includeSign: Boolean = false): String {
        val majorAmount = BigDecimal.valueOf(minorUnits).movePointLeft(2)
        val isNegative = minorUnits < 0
        val absAmount = majorAmount.abs().toDouble()

        val formatted = try {
            val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
            format.currency = Currency.getInstance(currencyCode.uppercase())
            format.format(absAmount)
        } catch (e: Exception) {
            val symbol = getCurrencySymbol(currencyCode)
            String.format(Locale.getDefault(), "%s%.2f", symbol, absAmount)
        }

        return when {
            isNegative -> "-$formatted"
            includeSign && minorUnits > 0 -> "+$formatted"
            else -> formatted
        }
    }

    /** For reading on screen: whole amounts lose their ".00". Exports and form fields keep the decimals. */
    fun display(minorUnits: Long, currencyCode: String): String {
        val digits = if (minorUnits % 100 == 0L) 0 else 2
        return try {
            val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
            format.currency = Currency.getInstance(currencyCode.uppercase())
            format.minimumFractionDigits = digits
            format.maximumFractionDigits = digits
            (if (minorUnits < 0) "−" else "") + format.format(BigDecimal.valueOf(minorUnits).movePointLeft(2).abs())
        } catch (_: IllegalArgumentException) {
            format(minorUnits, currencyCode)
        }
    }

    /** For an amount field: "45" or "45.50", empty for zero. */
    fun toInput(minorUnits: Long): String = when {
        minorUnits == 0L -> ""
        minorUnits % 100 == 0L -> (minorUnits / 100).toString()
        else -> fromMinorUnits(minorUnits)
    }

    /** Parse major-unit text (e.g. "19.99") to minor units. Invalid → 0. */
    fun toMinorUnits(majorText: String): Long {
        val cleaned = normalizeDecimal(majorText)
        if (cleaned.isBlank()) return 0L
        return try {
            BigDecimal(cleaned)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            0L
        }
    }

    /**
     * Accepts both "." and "," as the decimal separator, because comma-decimal locales
     * (e.g. German, French) show "," on the decimal keyboard.
     * - Both present: the last one is the decimal separator ("1.234,50" and "1,234.50" → "1234.50").
     * - Only ",": decimal when it is the single comma with 1–2 digits after it ("12,5" → "12.5"),
     *   otherwise a thousands separator ("1,000" → "1000").
     */
    internal fun normalizeDecimal(text: String): String {
        val trimmed = text.trim().replace(" ", "").replace(" ", "")
        val lastComma = trimmed.lastIndexOf(',')
        val lastDot = trimmed.lastIndexOf('.')
        return when {
            lastComma >= 0 && lastDot >= 0 -> if (lastComma > lastDot) {
                trimmed.replace(".", "").replace(',', '.')
            } else {
                trimmed.replace(",", "")
            }
            lastComma >= 0 -> {
                val digitsAfter = trimmed.length - lastComma - 1
                if (trimmed.count { it == ',' } == 1 && digitsAfter in 1..2) {
                    trimmed.replace(',', '.')
                } else {
                    trimmed.replace(",", "")
                }
            }
            else -> trimmed
        }
    }

    fun toMinorUnits(major: Double): Long {
        if (!major.isFinite()) return 0L
        return BigDecimal.valueOf(major)
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    /** Plain major string for form fields. */
    fun fromMinorUnits(minorUnits: Long): String {
        return BigDecimal.valueOf(minorUnits)
            .movePointLeft(2)
            .setScale(2, RoundingMode.HALF_UP)
            .toPlainString()
    }

    fun getCurrencySymbol(currencyCode: String): String {
        return try {
            Currency.getInstance(currencyCode.uppercase()).symbol
        } catch (e: Exception) {
            when (currencyCode.uppercase()) {
                "USD" -> "$"
                "EUR" -> "€"
                "GBP" -> "£"
                "PKR" -> "₨"
                "INR" -> "₹"
                "AUD" -> "A$"
                "CAD" -> "C$"
                else -> "$"
            }
        }
    }
}
