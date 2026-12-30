package com.example.myapplication.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MqttSettingsTest {

    @Test
    fun `defaults are valid`() {
        val defaults = MqttSettings()
        assertEquals(defaults.brokerUrl, MqttSettings.normalizeBrokerUrl(defaults.brokerUrl))
        assertEquals("wearos/buttons/config", MqttSettings.normalizeTopic(defaults.configTopic))
    }

    @Test
    fun `broker scheme and port are optional`() {
        assertEquals("tcp://192.168.1.5:1883", MqttSettings.normalizeBrokerUrl("192.168.1.5"))
        assertEquals("tcp://broker.lan:1884", MqttSettings.normalizeBrokerUrl("broker.lan:1884"))
        assertEquals("ssl://broker.lan:8883", MqttSettings.normalizeBrokerUrl("ssl://broker.lan"))
    }

    @Test
    fun `broker input is cleaned up`() {
        assertEquals("tcp://192.168.1.5:1883", MqttSettings.normalizeBrokerUrl(" 192.168. 1.5 "))
        assertEquals("tcp://broker:1883", MqttSettings.normalizeBrokerUrl("MQTT://broker/"))
        assertEquals("ssl://broker:8883", MqttSettings.normalizeBrokerUrl("mqtts://broker"))
    }

    @Test
    fun `invalid brokers are rejected`() {
        listOf(
            "", "  ", "http://broker", "tcp://", "broker:0", "broker:99999", "broker:abc",
            "broker/path", "user:pw@broker", "://broker"
        ).forEach { assertNull(it, MqttSettings.normalizeBrokerUrl(it)) }
    }

    @Test
    fun `topics are trimmed and must not be empty or contain wildcards`() {
        assertEquals("home/watch", MqttSettings.normalizeTopic(" home/watch "))
        listOf("", "  ", "home/#", "home/+/config").forEach {
            assertNull(it, MqttSettings.normalizeTopic(it))
        }
    }
}
