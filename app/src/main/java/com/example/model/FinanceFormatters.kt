package com.example.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

object FinanceFormatters {
    private const val MILLIS_PER_DAY = 86_400_000L

    private val spanishMonths = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    private val spanishShortMonths = listOf(
        "ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"
    )

    fun currentEpochDay(): Long {
        val local = Calendar.getInstance()
        return toEpochDay(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH) + 1,
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentYearMonth(): YearMonthKey {
        val local = Calendar.getInstance()
        return YearMonthKey(
            year = local.get(Calendar.YEAR),
            month = local.get(Calendar.MONTH) + 1
        )
    }

    fun toEpochDay(year: Int, month: Int, dayOfMonth: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, dayOfMonth, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun yearMonthOfEpochDay(epochDay: Long): YearMonthKey {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return YearMonthKey(
            year = utc.get(Calendar.YEAR),
            month = utc.get(Calendar.MONTH) + 1
        )
    }

    fun formatYearMonth(ym: YearMonthKey): String {
        val monthName = spanishMonths.getOrElse(ym.month - 1) { "Mes" }
        return "$monthName ${ym.year}"
    }

    fun formatEpochDayRelative(epochDay: Long): String {
        val today = currentEpochDay()
        return when (epochDay) {
            today -> "Hoy"
            today - 1L -> "Ayer"
            else -> {
                val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    timeInMillis = epochDay * MILLIS_PER_DAY
                }
                val day = utc.get(Calendar.DAY_OF_MONTH)
                val shortMonth = spanishShortMonths.getOrElse(utc.get(Calendar.MONTH)) { "" }
                val year = utc.get(Calendar.YEAR)
                val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                if (year == currentYear) "$day $shortMonth" else "$day $shortMonth $year"
            }
        }
    }

    fun formatCurrency(
        amountCents: Long,
        currency: CurrencyOption,
        showPlusSign: Boolean = false
    ): String {
        val isNegative = amountCents < 0
        val absoluteUnits = abs(amountCents) / 100.0
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
            decimalSeparator = '.'
        }
        val showDecimals = (abs(amountCents) % 100L) != 0L || abs(amountCents) < 100_000_00L
        val pattern = if (showDecimals) "#,##0.00" else "#,##0"
        val formatted = DecimalFormat(pattern, symbols).format(absoluteUnits)
        val sign = when {
            isNegative -> "-"
            showPlusSign && amountCents > 0 -> "+"
            else -> ""
        }
        return "$sign${currency.symbol}$formatted"
    }

    fun parseAmountToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value > 999_999_999.99) return null
        return (value * 100.0).roundToLong().takeIf { it > 0L }
    }

    fun centsToEditableString(amountCents: Long): String {
        val units = amountCents / 100.0
        return if (amountCents % 100L == 0L) {
            (amountCents / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", units)
        }
    }
}
