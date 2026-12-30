package com.example.myapplication.presentation

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.net.URI
import java.net.URISyntaxException

/** Broker connection settings, editable on the watch in [SettingsActivity]. */
data class MqttSettings(
    val brokerUrl: String = DEFAULT_BROKER_URL,
    val configTopic: String = DEFAULT_CONFIG_TOPIC
) {
    companion object {
        const val DEFAULT_BROKER_URL = "tcp://192.168.2.64:1883"
        const val DEFAULT_CONFIG_TOPIC = "wearos/buttons/config"

        private val DEFAULT_PORTS = mapOf("tcp" to 1883, "ssl" to 8883)
        private val SCHEME_ALIASES = mapOf("mqtt" to "tcp", "mqtts" to "ssl")

        /**
         * Turns user input into a broker URL the MQTT client accepts, or returns null if it is
         * not a valid address. Scheme and port are optional because typing on a watch is tedious:
         * "192.168.1.5" becomes "tcp://192.168.1.5:1883".
         */
        fun normalizeBrokerUrl(input: String): String? {
            // Watch keyboards and dictation like to insert spaces; a URL never contains any.
            val compact = input.filterNot(Char::isWhitespace)
            val uri = try {
                URI(if ("://" in compact) compact else "tcp://$compact")
            } catch (_: URISyntaxException) {
                return null
            }
            val scheme = uri.scheme.lowercase().let { SCHEME_ALIASES[it] ?: it }
            val defaultPort = DEFAULT_PORTS[scheme] ?: return null
            val host = uri.host ?: return null
            val port = if (uri.port == -1) defaultPort else uri.port
            if (port !in 1..65535) return null
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
            if (uri.path.orEmpty().trimEnd('/').isNotEmpty()) return null
            return "$scheme://$host:$port"
        }

        /** Returns the trimmed topic, or null if it is empty or contains MQTT wildcards. */
        fun normalizeTopic(input: String): String? =
            input.trim().takeIf { topic -> topic.isNotEmpty() && topic.none { it in "+#\u0000" } }
    }
}

/** Persists [MqttSettings] and the last valid actor config received with them. */
class SettingsStore(context: Context) {

    private companion object {
        const val PREFS_NAME = "mqtt_config"
        const val KEY_BROKER_URL = "broker_url"
        const val KEY_CONFIG_TOPIC = "config_topic"
        const val KEY_CACHED_CONFIG = "last_config_json"
        const val KEY_CACHED_BROKER_URL = "last_config_broker_url"
        const val KEY_CACHED_TOPIC = "last_config_topic"
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): MqttSettings = MqttSettings(
        brokerUrl = prefs.getString(KEY_BROKER_URL, null) ?: MqttSettings.DEFAULT_BROKER_URL,
        configTopic = prefs.getString(KEY_CONFIG_TOPIC, null) ?: MqttSettings.DEFAULT_CONFIG_TOPIC
    )

    fun save(settings: MqttSettings) = prefs.edit {
        putString(KEY_BROKER_URL, settings.brokerUrl)
        putString(KEY_CONFIG_TOPIC, settings.configTopic)
    }

    fun cacheConfig(message: ConfigMessage) = prefs.edit {
        putString(KEY_CACHED_CONFIG, message.json)
        putString(KEY_CACHED_BROKER_URL, message.settings.brokerUrl)
        putString(KEY_CACHED_TOPIC, message.settings.configTopic)
    }

    /** The cached config, but only if it came from the broker and topic in [settings]. */
    fun cachedConfig(settings: MqttSettings): String? =
        prefs.getString(KEY_CACHED_CONFIG, null)?.takeIf {
            prefs.getString(KEY_CACHED_BROKER_URL, null) == settings.brokerUrl &&
                prefs.getString(KEY_CACHED_TOPIC, null) == settings.configTopic
        }
}
