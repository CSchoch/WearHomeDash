package com.example.myapplication.presentation

import android.os.Bundle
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MqttManager.init()
        setContent {
            MaterialTheme {
                ButtonPager()
            }
        }
    }
}

@Composable
fun ButtonPager() {
    val pagerState = rememberPagerState { 3 }

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            when (page) {
                0 -> ButtonPage(listOf("Button 1" to "MSG_1", "Button 2" to "MSG_2"))
                1 -> ButtonPage(listOf("Button 3" to "MSG_3", "Button 4" to "MSG_4"))
                2 -> ButtonPage(listOf("Button 5" to "MSG_5", "Button 6" to "MSG_6"))
            }
        }

        // Seitenindikatoren
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(3) { index ->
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
fun ButtonPage(buttonLabels: List<Pair<String, String>>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        buttonLabels.forEach { (label, message) -> RoundButton(label, message) }
    }
}

@Composable
fun RoundButton(label: String, message: String) {
    Card(
        onClick = {
            // Nachricht an MQTT Broker senden
            MqttManager.publish(message)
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


