package com.example.myapplication.presentation

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // MutableState für die Buttonliste
        val buttonLabels = mutableStateListOf("Loading...")

        // MQTT starten
        MqttManager.init()

        // Callback setzen
        MqttManager.onConfigMessage = { json ->
            try {
                // Erwartet: ["Licht an", "Licht aus", "Garage"]
                val parsed = JSONArray(json)
                buttonLabels.clear()
                for (i in 0 until parsed.length()) {
                    buttonLabels.add(parsed.getString(i))
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "JSON parse error", e)
            }
        }

        setContent {
            MaterialTheme {
                ButtonPager(buttonLabels)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        MqttManager.disconnect()
    }
}


@Composable
fun ButtonPager(buttonLabels: List<String>) {
    val pagerState = rememberPagerState(pageCount = { 3 })

    HorizontalPager(state = pagerState) { page ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            buttonLabels.forEach { label ->
                RoundButton(label, label);
            }
        }
    }
}

@Composable
fun RoundButton(label: String, message: String) {
    Card(
        onClick = {
            // Nachricht an MQTT Broker senden
            MqttManager.publish("wearos/buttons/cmd" ,message)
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
                text = label,
                fontSize = 18.sp,
                color = Color.White
            )
        }
    }
}


