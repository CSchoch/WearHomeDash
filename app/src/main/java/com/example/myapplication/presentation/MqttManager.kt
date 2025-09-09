package com.example.myapplication.presentation

import android.util.Log
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

object MqttManager {
    private const val TAG = "MqttManager"
    private const val BROKER_URL = "tcp://192.168.2.64:1883"
    private val clientId = MqttClient.generateClientId()

    private var client: MqttClient? = null

    // Ein Listener, den die UI setzen kann
    var onConfigMessage: ((String) -> Unit)? = null

    fun init() {
        try {
            client = MqttClient(BROKER_URL, clientId, MemoryPersistence())
            val options = MqttConnectOptions().apply {
                isCleanSession = true
            }

            client?.setCallback(object : MqttCallback {
                override fun connectionLost(cause: Throwable?) {
                    Log.w(TAG, "Connection lost: ${cause?.message}")
                }

                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    val msg = message.toString()
                    Log.i(TAG, "Message arrived: $topic -> $msg")

                    if (topic == "wearos/buttons/config") {
                        onConfigMessage?.invoke(msg)
                    }
                }

                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })

            client?.connect(options)
            Log.i(TAG, "Connected to MQTT broker")

            // direkt auf das Config-Topic subscriben
            client?.subscribe("wearos/buttons/config", 1)

        } catch (e: Exception) {
            Log.e(TAG, "Error connecting to broker", e)
        }
    }

    fun publish(topic: String, payload: String) {
        try {
            val message = MqttMessage(payload.toByteArray())
            message.qos = 1
            client?.publish(topic, message)
        } catch (e: Exception) {
            Log.e(TAG, "Publish error", e)
        }
    }

    fun disconnect() {
        try {
            client?.disconnect()
        } catch (e: Exception) {
            Log.e(TAG, "Disconnect error", e)
        }
    }
}

