package com.example.myapplication.presentation

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** A raw actor config together with the settings it was received under. */
data class ConfigMessage(val settings: MqttSettings, val json: String)

/**
 * Owns the single MQTT connection.
 *
 * Everything that changes the connection runs on [executor], so starting, stopping and retrying
 * can never overlap and never block the UI thread.
 */
object MqttManager {
    private const val TAG = "MqttManager"
    private const val INITIAL_RETRY_DELAY_S = 1L
    private const val MAX_RETRY_DELAY_S = 60L
    private const val CONNECT_TIMEOUT_S = 20L
    private const val PUBLISH_TIMEOUT_MS = 5_000L
    private const val DISCONNECT_TIMEOUT_MS = 1_000L

    private val executor = Executors.newSingleThreadScheduledExecutor()

    @Volatile
    private var client: MqttAsyncClient? = null

    // Only touched on [executor].
    private var owner: Any? = null
    private var settings: MqttSettings? = null
    private var pending: ScheduledFuture<*>? = null   // next retry or connect timeout
    private var retryDelayS = INITIAL_RETRY_DELAY_S

    /** Compose-observable connection state – reads in UI are automatically updated. */
    var isConnected by mutableStateOf(false)
        private set

    private val _config = MutableStateFlow<ConfigMessage?>(null)

    /** The most recent config message; late collectors still receive it. */
    val config: StateFlow<ConfigMessage?> = _config.asStateFlow()

    /**
     * Connects with [newSettings], replacing any connection that uses different ones. If the
     * connection is already set up but down, it is retried immediately.
     *
     * [newOwner] must be passed to [stop]. When an activity is recreated the old instance may be
     * destroyed after the new one has started, and must not tear down the new one's connection.
     */
    fun start(newOwner: Any, newSettings: MqttSettings) = executor.execute {
        owner = newOwner
        if (client == null || settings != newSettings) {
            shutdownClient()
            settings = newSettings
            try {
                client = createClient(newSettings)
            } catch (e: Exception) {
                Log.e(TAG, "Cannot create MQTT client for ${newSettings.brokerUrl}", e)
            }
        }
        retryDelayS = INITIAL_RETRY_DELAY_S
        client?.let(::connect)
    }

    /** Disconnects, unless another owner has called [start] in the meantime. */
    fun stop(oldOwner: Any) = executor.execute {
        if (owner === oldOwner) {
            owner = null
            shutdownClient()
        }
    }

    /**
     * Publishes [payload] to [topic] with QoS 1.
     * @return true once the broker has acknowledged the message, false if not connected, on error
     * or if there is no acknowledgement in time.
     */
    suspend fun publish(topic: String, payload: String): Boolean {
        val current = client
        if (current?.isConnected != true) {
            Log.w(TAG, "Cannot publish to $topic – not connected")
            return false
        }
        val acknowledged = withTimeoutOrNull(PUBLISH_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val listener = listener(
                    onSuccess = { continuation.resume(true) },
                    onFailure = { e ->
                        Log.e(TAG, "Publish to $topic failed", e)
                        continuation.resume(false)
                    }
                )
                try {
                    current.publish(topic, payload.toByteArray(), 1, false, null, listener)
                } catch (e: Exception) {
                    Log.e(TAG, "Publish to $topic failed", e)
                    continuation.resume(false)
                }
            }
        }
        return acknowledged ?: false
    }

    // --- Everything below runs on [executor] unless noted otherwise. ---

    private fun createClient(settings: MqttSettings): MqttAsyncClient {
        val newClient = MqttAsyncClient(
            settings.brokerUrl, MqttAsyncClient.generateClientId(), MemoryPersistence()
        )
        // Called on MQTT threads. Events of a client that has been replaced are ignored.
        newClient.setCallback(object : MqttCallback {
            override fun connectionLost(cause: Throwable?) {
                Log.w(TAG, "Connection lost: ${cause?.message}")
                executor.execute { onDisconnected(newClient) }
            }

            override fun messageArrived(topic: String, message: MqttMessage) {
                val json = message.toString()
                executor.execute {
                    if (newClient === client) _config.value = ConfigMessage(settings, json)
                }
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) {}
        })
        return newClient
    }

    private fun connect(target: MqttAsyncClient) {
        if (target !== client) return
        pending?.cancel(false)
        pending = executor.schedule({ abortConnect(target) }, CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        val options = MqttConnectOptions().apply {
            isCleanSession = true
            connectionTimeout = 10
            keepAliveInterval = 30
        }
        try {
            target.connect(options, null, listener(
                onSuccess = { executor.execute { onConnected(target) } },
                onFailure = { e ->
                    Log.w(TAG, "Connecting failed: ${e?.message}")
                    executor.execute { onDisconnected(target) }
                }
            ))
        } catch (e: Exception) {
            // Already connected or connecting: that attempt reports its own result.
            Log.d(TAG, "Not connecting: ${e.message}")
        }
    }

    /**
     * Replaces a client whose connection attempt got stuck. Paho's connection timeout only covers
     * the TCP connect; it waits forever for a broker that accepts but never answers.
     */
    private fun abortConnect(target: MqttAsyncClient) {
        val current = settings
        if (target !== client || current == null || target.isConnected) return
        Log.w(TAG, "Connecting timed out")
        shutdownClient()
        settings = current
        val replacement = createClient(current)
        client = replacement
        onDisconnected(replacement)
    }

    private fun onConnected(target: MqttAsyncClient) {
        val topic = settings?.configTopic
        if (target !== client || topic == null) return
        Log.i(TAG, "Connected to MQTT broker")
        isConnected = true
        pending?.cancel(false)
        retryDelayS = INITIAL_RETRY_DELAY_S
        // Needed after every connect because a clean session drops subscriptions.
        try {
            target.subscribe(topic, 1, null, listener(
                onSuccess = { Log.i(TAG, "Subscribed to $topic") },
                onFailure = { e -> Log.e(TAG, "Subscribing to $topic failed", e) }
            ))
        } catch (e: Exception) {
            Log.e(TAG, "Subscribing to $topic failed", e)
        }
    }

    /**
     * Schedules a reconnect with exponential backoff. Paho's own automatic reconnect is not used
     * because it only starts once a first connection has succeeded.
     */
    private fun onDisconnected(target: MqttAsyncClient) {
        if (target !== client) return
        isConnected = false
        pending?.cancel(false)
        pending = executor.schedule({ connect(target) }, retryDelayS, TimeUnit.SECONDS)
        retryDelayS = (retryDelayS * 2).coerceAtMost(MAX_RETRY_DELAY_S)
    }

    private fun shutdownClient() {
        val old = client ?: return
        client = null
        settings = null
        pending?.cancel(false)
        isConnected = false
        _config.value = null
        try {
            // Also aborts a connection attempt that is still in progress.
            old.disconnectForcibly(DISCONNECT_TIMEOUT_MS, DISCONNECT_TIMEOUT_MS)
            old.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing MQTT client", e)
        }
    }

    private fun listener(
        onSuccess: () -> Unit,
        onFailure: (Throwable?) -> Unit
    ) = object : IMqttActionListener {
        override fun onSuccess(asyncActionToken: IMqttToken?) = onSuccess()
        override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) =
            onFailure(exception)
    }
}
