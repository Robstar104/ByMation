package com.bymation

import com.bymation.data.TimeTrigger
import com.bymation.engine.IncomingMessage
import com.bymation.engine.MessageChannel
import com.bymation.engine.Scheduler
import com.bymation.engine.Variables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SchedulerAndVariablesTest {

    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun nextOccurrenceLaterToday() {
        val now = ZonedDateTime.of(2026, 12, 18, 6, 30, 0, 0, zone) // Freitag
        val next = Scheduler.nextOccurrence(TimeTrigger(7, 0), now)!!
        assertEquals(ZonedDateTime.of(2026, 12, 18, 7, 0, 0, 0, zone), next)
    }

    @Test
    fun nextOccurrenceSkipsToNextAllowedDay() {
        val friday = ZonedDateTime.of(2026, 12, 18, 8, 0, 0, 0, zone)
        val next = Scheduler.nextOccurrence(TimeTrigger(7, 0, listOf(1, 2, 3, 4, 5)), friday)!!
        assertEquals(DayOfWeek.MONDAY, next.dayOfWeek)
        assertEquals(7, next.hour)
    }

    @Test
    fun exactlyNowSchedulesNextDay() {
        val now = ZonedDateTime.of(2026, 12, 18, 7, 0, 0, 0, zone)
        val next = Scheduler.nextOccurrence(TimeTrigger(7, 0), now)!!
        assertEquals(19, next.dayOfMonth)
    }

    @Test
    fun noDaysMeansNever() {
        assertNull(Scheduler.nextOccurrence(TimeTrigger(7, 0, emptyList()), ZonedDateTime.now(zone)))
    }

    @Test
    fun variablesAreReplaced() {
        val message = IncomingMessage(
            channel = MessageChannel.APP,
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            sender = "Mia",
            text = "Kommst du?",
        )
        val result = Variables.apply(
            "Hi {name}! Du schriebst „{nachricht}“ um {uhrzeit} am {Datum} via {app}. {unbekannt}",
            message,
            batteryPercent = 42,
            now = LocalDateTime.of(2026, 12, 18, 9, 5),
        )
        assertEquals("Hi Mia! Du schriebst „Kommst du?“ um 09:05 am 18.12.2026 via WhatsApp. {unbekannt}", result)
        assertEquals("Akku 42 %", Variables.apply("Akku {akku} %", null, 42))
    }
}
