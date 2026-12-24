package com.shiftsapp.domain

import java.util.Locale

object Format {
    private val symbols = mapOf(
        "RUB" to "₽", "USD" to "\$", "EUR" to "€", "CNY" to "¥", "GBP" to "£"
    )

    fun money(v: Double, currency: String): String {
        val sym = symbols[currency] ?: currency
        return String.format(Locale("ru"), "%,.2f", v) + " " + sym
    }

    fun hours(v: Double): String =
        String.format(Locale("ru"), "%.2f ч", v)

    fun percent(v: Double): String =
        String.format(Locale("ru"), "%,.2f%%", v * 100)

    fun time(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return String.format("%02d:%02d", h % 24, m)
    }
}
