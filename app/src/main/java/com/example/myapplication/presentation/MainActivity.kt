package com.example.myapplication.presentation

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Card
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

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
            val buttons = remember { mutableStateListOf<ButtonConfig>() }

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

    val buttonsPerPage = 6 // Maximal 6 Buttons pro Seite für kreisförmige Anordnung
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

            CircularButtonLayout(pageButtons)
        }

        // Seitenindikatoren (nur anzeigen wenn mehr als eine Seite)
        if (pageCount > 1) {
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
}

@Composable
fun CircularButtonLayout(buttons: List<ButtonConfig>) {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp

    // Berechne Radius basierend auf Bildschirmgröße
    val radius = minOf(screenWidth.value, screenHeight.value) * 0.3f

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        buttons.forEachIndexed { index, config ->
            // Berechne Position für kreisförmige Anordnung
            val angle = (2 * PI * index / buttons.size) - PI / 2 // Start oben
            val x = (radius * cos(angle)).dp
            val y = (radius * sin(angle)).dp

            Box(
                modifier = Modifier.offset(x = x, y = y)
            ) {
                CircularButton(config)
            }
        }

        // Zentraler Punkt/Indikator (optional)
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(Color.Gray, CircleShape)
        )
    }
}

@Composable
fun CircularButton(config: ButtonConfig) {
    Card(
        onClick = {
            MqttManager.publish(config.topic, config.payload)
        },
        shape = CircleShape,
        modifier = Modifier.size(60.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = config.label,
                fontSize = 12.sp,
                color = Color.White,
                maxLines = 2
            )
        }
    }
}