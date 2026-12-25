package com.monitor.app.ui.format

import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CurrencyFormatter {
    private val ptBrLocale = Locale("pt", "BR")

    fun formatBrl(amountCents: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(ptBrLocale)
        return formatter.format(amountCents / 100.0)
    }

    fun formatMonthYear(yearMonth: YearMonth): String {
        val formatter = DateTimeFormatter.ofPattern("MMMM yyyy", ptBrLocale)
        return yearMonth.format(formatter).replaceFirstChar { it.titlecase(ptBrLocale) }
    }

    fun formatDayTime(timestampMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
        val formatter = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm", ptBrLocale)
        return dateTime.format(formatter)
    }

    /**
     * Parses user-entered Brazilian currency input (e.g. "49,90", "1.200,50", "35") into centavos.
     */
    fun parseUserInputToCents(input: String): Long? {
        val cleaned = input.trim()
            .replace("R$", "", ignoreCase = true)
            .replace(" ", "")
        if (cleaned.isEmpty()) return null

        return when {
            cleaned.contains(',') -> {
                val parts = cleaned.split(',')
                if (parts.size != 2) return null
                val reais = parts[0].replace(".", "").toLongOrNull() ?: return null
                val cents = parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: return null
                reais * 100L + cents
            }
            cleaned.contains('.') -> {
                val parts = cleaned.split('.')
                if (parts.size == 2 && parts[1].length <= 2) {
                    val reais = parts[0].toLongOrNull() ?: return null
                    val cents = parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: return null
                    reais * 100L + cents
                } else {
                    val reais = cleaned.replace(".", "").toLongOrNull() ?: return null
                    reais * 100L
                }
            }
            else -> {
                val reais = cleaned.toLongOrNull() ?: return null
                reais * 100L
            }
        }
    }
}
