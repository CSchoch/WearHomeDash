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
import kotlin.math.ceil

// Datenklasse für Button-Konfiguration
data class ButtonConfig(
    val label: String,
    val topic: String,
    val payload: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val buttons = remember {    mutableStateListOf<ButtonConfig>()}

            MaterialTheme {
                ButtonPager(buttons)
            }


            // MQTT starten
            MqttManager.init()

            // Callback setzen
            MqttManager.onConfigMessage = { json ->
                try {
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

        }
    }

    override fun onDestroy() {
        super.onDestroy()
        MqttManager.disconnect()
    }
}

@Composable
fun ButtonPager(buttons: List<ButtonConfig>) {
    if (buttons.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Warte auf MQTT Config…")
        }
        return
    }

    val buttonsPerPage = 2
    val pageCount = ceil(buttons.size / buttonsPerPage.toFloat()).toInt().coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            val start = page * buttonsPerPage
            val end = (start + buttonsPerPage).coerceAtMost(buttons.size)
            val pageButtons = buttons.subList(start, end)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                pageButtons.forEach { config ->
                    RoundButton(config)
                }
            }
        }

        // Seitenindikatoren
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(pageCount) { index ->
                val color = if (index == pagerState.currentPage) Color.White else Color.Gray
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .padding(2.dp)
                        .background(color, RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

@Composable
fun RoundButton(config: ButtonConfig) {
    Card(
        onClick = {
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
