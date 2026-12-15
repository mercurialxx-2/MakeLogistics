package com.maketicket.logistics.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object EmailValidator {
    private val emailRegex = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    fun isValid(email: String): Boolean = emailRegex.matches(email.trim())

    fun extractDisplayNameFromEmail(email: String): String {
        val localPart = email.trim().substringBefore("@")
        return localPart
            .split(".", "_", "-")
            .filter { it.isNotBlank() }
            .joinToString(".") { part ->
                part.replaceFirstChar { ch -> ch.uppercase() }
            }
            .ifBlank { email.trim() }
    }
}

object DateUtils {
    private val apiFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val displayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun todayIso(): String = LocalDate.now().format(apiFormatter)

    fun isoToDisplay(isoDate: String): String {
        return runCatching {
            LocalDate.parse(isoDate.take(10), apiFormatter).format(displayFormatter)
        }.getOrDefault(isoDate)
    }

    fun millisToIso(millis: Long): String {
        val localDate = Instant.ofEpochMilli(millis)
            .atZone(ZoneId.of("UTC"))
            .toLocalDate()
        return localDate.format(apiFormatter)
    }

    fun isoToUtcMillis(isoDate: String): Long {
        return runCatching {
            LocalDate.parse(isoDate.take(10), apiFormatter)
                .atStartOfDay(ZoneId.of("UTC"))
                .toInstant()
                .toEpochMilli()
        }.getOrElse {
            LocalDate.now()
                .atStartOfDay(ZoneId.of("UTC"))
                .toInstant()
                .toEpochMilli()
        }
    }
}
