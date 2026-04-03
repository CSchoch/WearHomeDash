package com.example.myapplication.presentation

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

object MqttManager {
    private const val TAG = "MqttManager"
    private const val BROKER_URL = "tcp://192.168.2.64:1883"
    private const val CONFIG_TOPIC = "wearos/buttons/config"
    private val clientId = MqttClient.generateClientId()

    private var client: MqttClient? = null

    /** Compose-observable connection state – reads in UI are automatically updated. */
    var isConnected by mutableStateOf(false)
        private set

    /** Last config payload received, buffered in case the handler isn't set yet. */
    private var bufferedConfigJson: String? = null

    /** Called on the MQTT callback thread when a config message arrives. */
    var onConfigMessage: ((String) -> Unit)? = null
        set(value) {
            field = value
            // Replay any message that arrived before the handler was registered.
            val buffered = bufferedConfigJson
            if (value != null && buffered != null) {
                bufferedConfigJson = null
                value(buffered)
            }
        }

    fun init() {
        try {
            client = MqttClient(BROKER_URL, clientId, MemoryPersistence())

            val options = MqttConnectOptions().apply {
                isCleanSession = true
                isAutomaticReconnect = true   // reconnects automatically on drop
                connectionTimeout = 10
                keepAliveInterval = 30
            }

            client?.setCallback(object : MqttCallbackExtended {
                override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                    Log.i(TAG, "Connected to MQTT broker (reconnect=$reconnect)")
                    isConnected = true
                    // Re-subscribe every time – required because isCleanSession=true drops
                    // subscriptions on disconnect.
                    try {
                        client?.subscribe(CONFIG_TOPIC, 1)
                        Log.i(TAG, "Subscribed to $CONFIG_TOPIC")
                    } catch (e: Exception) {
                        Log.e(TAG, "Subscribe error", e)
                    }
                }

                override fun connectionLost(cause: Throwable?) {
                    Log.w(TAG, "Connection lost: ${cause?.message}")
                    isConnected = false
                    // isAutomaticReconnect will attempt to reconnect in the background.
                }

                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    val msg = message.toString()
                    Log.i(TAG, "Message arrived: $topic -> $msg")
                    if (topic == CONFIG_TOPIC) {
                        val handler = onConfigMessage
                        if (handler != null) {
                            handler(msg)
                        } else {
                            bufferedConfigJson = msg
                        }
                    }
                }

                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })

            client?.connect(options)

        } catch (e: Exception) {
            Log.e(TAG, "Error connecting to MQTT broker", e)
        }
    }

    /**
     * Publishes [payload] to [topic] with QoS 1.
     * @return true if the message was accepted for delivery, false if not connected or on error.
     */
    fun publish(topic: String, payload: String): Boolean {
        return try {
            if (client?.isConnected == true) {
                val message = MqttMessage(payload.toByteArray())
                message.qos = 1
                client?.publish(topic, message)
                Log.i(TAG, "Published [$payload] to $topic")
                true
            } else {
                Log.w(TAG, "Cannot publish to $topic – not connected")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Publish error", e)
            false
        }
    }

    /** Call from onResume to force a reconnect attempt when the screen comes back. */
    fun reconnectIfNeeded() {
        if (client?.isConnected == false) {
            try {
                Log.i(TAG, "Manual reconnect triggered")
                client?.reconnect()
            } catch (e: Exception) {
                Log.e(TAG, "Reconnect error", e)
            }
        }
    }

    fun disconnect() {
        try {
            client?.disconnect()
            isConnected = false
        } catch (e: Exception) {
            Log.e(TAG, "Disconnect error", e)
        }
    }
}
