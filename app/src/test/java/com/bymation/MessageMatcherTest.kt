package com.bymation

import com.bymation.data.MatchMode
import com.bymation.data.MessageTrigger
import com.bymation.data.SenderFilter
import com.bymation.data.SenderMode
import com.bymation.data.TextMatch
import com.bymation.data.TimeWindow
import com.bymation.engine.IncomingMessage
import com.bymation.engine.MessageChannel
import com.bymation.engine.MessageMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageMatcherTest {

    private fun sms(text: String, sender: String = "Anna", address: String = "+49 151 23456789") = IncomingMessage(
        channel = MessageChannel.SMS,
        packageName = null,
        appName = "SMS",
        sender = sender,
        address = address,
        text = text,
    )

    private fun whatsapp(text: String, sender: String = "Ben", group: Boolean = false) = IncomingMessage(
        channel = MessageChannel.APP,
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        sender = sender,
        text = text,
        isGroup = group,
    )

    @Test
    fun anyTextMatchesEverything() {
        val trigger = MessageTrigger()
        assertTrue(MessageMatcher.matches(trigger, sms("Hallo"), 600))
    }

    @Test
    fun containsIsCaseInsensitiveAndMatchesAnyKeyword() {
        val match = TextMatch(MatchMode.CONTAINS, listOf("wo bist du", "wann kommst"))
        assertTrue(MessageMatcher.textMatches(match, "Hey, WO BIST DU gerade?"))
        assertTrue(MessageMatcher.textMatches(match, "wann kommst du heim"))
        assertFalse(MessageMatcher.textMatches(match, "Guten Morgen"))
    }

    @Test
    fun caseSensitiveWhenRequested() {
        val match = TextMatch(MatchMode.CONTAINS, listOf("OK"), ignoreCase = false)
        assertTrue(MessageMatcher.textMatches(match, "Alles OK"))
        assertFalse(MessageMatcher.textMatches(match, "alles ok"))
    }

    @Test
    fun equalsIgnoresTrailingPunctuation() {
        val match = TextMatch(MatchMode.EQUALS, listOf("Hallo"))
        assertTrue(MessageMatcher.textMatches(match, "hallo!"))
        assertTrue(MessageMatcher.textMatches(match, "  Hallo  "))
        assertFalse(MessageMatcher.textMatches(match, "Hallo du"))
    }

    @Test
    fun startsWithAndRegex() {
        assertTrue(MessageMatcher.textMatches(TextMatch(MatchMode.STARTS_WITH, listOf("code")), "Code 1234"))
        assertFalse(MessageMatcher.textMatches(TextMatch(MatchMode.STARTS_WITH, listOf("code")), "Mein Code"))
        val regex = TextMatch(MatchMode.REGEX, listOf("\\b\\d{4}\\b"))
        assertTrue(MessageMatcher.textMatches(regex, "Dein Code ist 4711"))
        assertFalse(MessageMatcher.textMatches(regex, "Kein Code"))
        // Ungültige Muster dürfen nie abstürzen.
        assertFalse(MessageMatcher.textMatches(TextMatch(MatchMode.REGEX, listOf("(")), "("))
    }

    @Test
    fun sourceFiltering() {
        val smsOnly = MessageTrigger(sms = true, apps = emptyList())
        assertTrue(MessageMatcher.sourceMatches(smsOnly, sms("x")))
        assertFalse(MessageMatcher.sourceMatches(smsOnly, whatsapp("x")))

        val whatsappOnly = MessageTrigger(sms = false, apps = listOf("com.whatsapp"))
        assertFalse(MessageMatcher.sourceMatches(whatsappOnly, sms("x")))
        assertTrue(MessageMatcher.sourceMatches(whatsappOnly, whatsapp("x")))

        val allApps = MessageTrigger(sms = false, anyApp = true)
        assertTrue(MessageMatcher.sourceMatches(allApps, whatsapp("x")))
    }

    @Test
    fun groupsAreIgnoredByDefault() {
        val trigger = MessageTrigger(sms = false, apps = listOf("com.whatsapp"))
        assertFalse(MessageMatcher.matches(trigger, whatsapp("Hi", group = true), 600))
        assertTrue(MessageMatcher.matches(trigger.copy(includeGroups = true), whatsapp("Hi", group = true), 600))
    }

    @Test
    fun senderFilterMatchesNamesAndNumbersInAnyFormat() {
        val only = SenderFilter(SenderMode.ONLY, listOf("0151 23456789"))
        assertTrue(MessageMatcher.senderMatches(only, sms("x", address = "+4915123456789")))
        assertFalse(MessageMatcher.senderMatches(only, sms("x", address = "+4917099999999")))

        val byName = SenderFilter(SenderMode.ONLY, listOf("anna"))
        assertTrue(MessageMatcher.senderMatches(byName, sms("x", sender = "Anna Schmidt")))

        val except = SenderFilter(SenderMode.EXCEPT, listOf("Chef"))
        assertFalse(MessageMatcher.senderMatches(except, whatsapp("x", sender = "Chef")))
        assertTrue(MessageMatcher.senderMatches(except, whatsapp("x", sender = "Mama")))
    }

    @Test
    fun timeWindowAcrossMidnight() {
        val night = TimeWindow(22 * 60, 7 * 60)
        assertTrue(MessageMatcher.inWindow(night, 23 * 60))
        assertTrue(MessageMatcher.inWindow(night, 3 * 60))
        assertFalse(MessageMatcher.inWindow(night, 12 * 60))

        val office = TimeWindow(9 * 60, 17 * 60)
        assertTrue(MessageMatcher.inWindow(office, 9 * 60))
        assertFalse(MessageMatcher.inWindow(office, 17 * 60))
        assertTrue(MessageMatcher.inWindow(null, 0))
    }
}
