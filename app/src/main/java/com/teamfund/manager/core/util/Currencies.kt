package com.teamfund.manager.core.util

import java.util.Currency
import java.util.Locale

object Currencies {
    private val common = listOf("USD", "EUR", "GBP", "PKR", "INR", "AUD", "CAD", "NZD", "AED")

    /** Currency of the phone's region; US dollar when the region has none. */
    fun phoneDefault(): String = try {
        Currency.getInstance(Locale.getDefault())?.currencyCode ?: "USD"
    } catch (_: IllegalArgumentException) {
        "USD"
    }

    /** Codes to choose from, with the phone's own currency and the one in use first. */
    fun choices(current: String): List<Pair<String, String>> =
        (listOf(current, phoneDefault()) + common).distinct().map { it to label(it) }

    fun label(code: String): String = try {
        "$code, ${Currency.getInstance(code).displayName}"
    } catch (_: IllegalArgumentException) {
        code
    }
}
