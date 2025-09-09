import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import kotlinx.coroutines.*

object MqttManager {
    private const val broker = "tcp://192.168.2.64:1883"
    private const val topic = "wearos/buttons"
    private val clientId = MqttClient.generateClientId()
    private val persistence = MemoryPersistence()
    private lateinit var client: MqttClient

    fun init() {
        client = MqttClient(broker, clientId, persistence)
        GlobalScope.launch(Dispatchers.IO) {
            try {
                client.connect()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun publish(message: String) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                if (!client.isConnected) client.connect()
                client.publish(topic, MqttMessage(message.toByteArray()))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
