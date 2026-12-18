package com.bymation

import com.bymation.data.AppJson
import com.bymation.data.Automation
import com.bymation.data.Templates
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SerializationTest {

    @Test
    fun allTemplatesSurviveRoundTrip() {
        val automations = Templates.map { it.build() }
        val serializer = ListSerializer(Automation.serializer())
        val json = AppJson.encodeToString(serializer, automations)
        val decoded = AppJson.decodeFromString(serializer, json)
        assertEquals(automations, decoded)
        assertTrue(json.contains("\"type\":\"message\""))
        assertTrue(json.contains("\"type\":\"reply\""))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val json = """[{"id":"1","name":"Alt","futureField":true,"actions":[{"type":"wait","seconds":3}]}]"""
        val decoded = AppJson.decodeFromString(ListSerializer(Automation.serializer()), json)
        assertEquals("Alt", decoded.single().name)
    }
}
