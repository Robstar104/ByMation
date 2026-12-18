package com.bymation.engine

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Platzhalter, die in Texten von Aktionen ersetzt werden. */
object Variables {

    data class Variable(val token: String, val label: String, val messageOnly: Boolean = false)

    val all = listOf(
        Variable("{name}", "Absender", messageOnly = true),
        Variable("{nachricht}", "Nachricht", messageOnly = true),
        Variable("{app}", "App", messageOnly = true),
        Variable("{uhrzeit}", "Uhrzeit"),
        Variable("{datum}", "Datum"),
        Variable("{akku}", "Akku %"),
    )

    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY)

    fun apply(
        text: String,
        message: IncomingMessage?,
        batteryPercent: Int? = null,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        if ('{' !in text) return text
        val values = mapOf(
            "name" to (message?.sender ?: ""),
            "absender" to (message?.sender ?: ""),
            "nachricht" to (message?.text ?: ""),
            "app" to (message?.appName ?: ""),
            "uhrzeit" to now.format(timeFormat),
            "datum" to now.format(dateFormat),
            "akku" to (batteryPercent?.toString() ?: ""),
        )
        return Regex("\\{([a-zA-ZäöüÄÖÜ]+)}").replace(text) { match ->
            values[match.groupValues[1].lowercase()] ?: match.value
        }
    }
}
