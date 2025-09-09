package com.example.myapplication.presentation

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material.*
import org.json.JSONArray

// Neue Datenklasse für Button-Konfiguration
data class ButtonConfig(
    val label: String,
    val topic: String,
    val payload: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val buttons = remember { mutableStateListOf<ButtonConfig>() }

            // MQTT starten
            MqttManager.init()

            // Callback setzen
            MqttManager.onConfigMessage = { json ->
                try {
                    // Erwartet JSON-Array mit Objekten
                    // [{"label":"Licht an","topic":"home/light","payload":"on"}, ...]
                    val parsed = JSONArray(json)
                    buttons.clear()
                    for (i in 0 until parsed.length()) {
                        val obj = parsed.getJSONObject(i)
                        buttons.add(
                            ButtonConfig(
                                label = obj.getString("label"),
                                topic = obj.getString("topic"),
                                payload = obj.getString("payload")
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "JSON parse error", e)
                }
            }

            MaterialTheme {
                ButtonPager(buttons)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        MqttManager.disconnect()
    }
}

@Composable
fun ButtonPager(buttons: List<ButtonConfig>) {
    val pagerState = rememberPagerState(pageCount = { 3 })

    HorizontalPager(state = pagerState) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            buttons.forEach { config ->
                RoundButton(config)
            }
        }
    }
}

@Composable
fun RoundButton(config: ButtonConfig) {
    Card(
        onClick = {
            // Nachricht an MQTT Broker senden
            MqttManager.publish(config.topic, config.payload)
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth(0.8f)
            .height(60.dp)
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = config.label,
                fontSize = 18.sp,
                color = Color.White
            )
        }
    }
}
