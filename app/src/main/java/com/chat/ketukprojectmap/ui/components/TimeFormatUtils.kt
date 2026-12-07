package com.chat.ketukprojectmap.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formatter waktu lokal Bahasa Indonesia yang aman untuk minSdk 26 (java.time.*).
 */
object TimeFormatUtils {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("id-ID"))
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))

    fun formatTimestamp(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Belum pernah"
        val nowMillis = System.currentTimeMillis()
        val diffMinutes = (nowMillis - epochMillis) / 60_000L
        if (diffMinutes in 0..1) return "Baru saja"

        val zone = ZoneId.systemDefault()
        val dateTime = Instant.ofEpochMilli(epochMillis).atZone(zone)
        val today = LocalDate.now(zone)
        val targetDate = dateTime.toLocalDate()

        return when (targetDate) {
            today -> "Hari ini, ${dateTime.format(timeFormatter)}"
            today.minusDays(1) -> "Kemarin, ${dateTime.format(timeFormatter)}"
            else -> dateTime.format(dateTimeFormatter)
        }
    }
}
