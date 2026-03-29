package com.example.myapplication.presentation

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray

/** A single action that can be triggered by publishing an MQTT message. */
data class ActionConfig(
    val label: String,
    val topic: String,
    val payload: String
)

/** A named actor (device / control group) that owns one or more actions. */
data class ActorConfig(
    val name: String,
    val actions: List<ActionConfig>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Connect to the broker on an IO thread so the main thread is never blocked.
        lifecycleScope.launch(Dispatchers.IO) {
            MqttManager.init()
        }

        setContent {
            val actors = remember { mutableStateListOf<ActorConfig>() }

            MaterialTheme {
                ActorListScreen(actors = actors)
            }

            // The MQTT callback arrives on a background thread – post updates to main.
            MqttManager.onConfigMessage = { json ->
                Handler(Looper.getMainLooper()).post {
                    try {
                        val parsed = JSONArray(json)
                        actors.clear()
                        for (i in 0 until parsed.length()) {
                            val obj = parsed.getJSONObject(i)
                            val actionsArray = obj.getJSONArray("actions")
                            val actionList = mutableListOf<ActionConfig>()
                            for (j in 0 until actionsArray.length()) {
                                val a = actionsArray.getJSONObject(j)
                                actionList.add(
                                    ActionConfig(
                                        label = a.getString("label"),
                                        topic = a.getString("topic"),
                                        payload = a.getString("payload")
                                    )
                                )
                            }
                            actors.add(
                                ActorConfig(
                                    name = obj.getString("name"),
                                    actions = actionList
                                )
                            )
                        }
                    } catch (e: Exception) {
                        Log.e("MainActivity", "JSON parse error", e)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Trigger a manual reconnect attempt every time the screen becomes active.
        lifecycleScope.launch(Dispatchers.IO) {
            MqttManager.reconnectIfNeeded()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        MqttManager.disconnect()
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

@Composable
fun ActorListScreen(actors: List<ActorConfig>) {
    var expandedActorName by remember { mutableStateOf<String?>(null) }

    // Auto-collapse the expanded actor after 10 seconds of inactivity.
    LaunchedEffect(expandedActorName) {
        if (expandedActorName != null) {
            delay(10_000)
            expandedActorName = null
        }
    }

    if (actors.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ConnectionStatusDot()
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Waiting for\nMQTT config…",
                    textAlign = TextAlign.Center,
                    color = Color.Gray
                )
            }
        }
        return
    }

    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(
            top = 24.dp,
            bottom = 24.dp,
            start = 8.dp,
            end = 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Connection status header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectionStatusDot()
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (MqttManager.isConnected) "Connected" else "Reconnecting…",
                    fontSize = 10.sp,
                    color = Color.Gray
                )
            }
        }

        items(actors) { actor ->
            ActorItem(
                actor = actor,
                isExpanded = expandedActorName == actor.name,
                onToggle = {
                    expandedActorName =
                        if (expandedActorName == actor.name) null else actor.name
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Components
// ---------------------------------------------------------------------------

@Composable
fun ConnectionStatusDot() {
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(
                color = if (MqttManager.isConnected) Color(0xFF4CAF50) else Color(0xFFF44336),
                shape = CircleShape
            )
    )
}

@Composable
fun ActorItem(
    actor: ActorConfig,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Actor row – tap to expand / collapse actions
        Chip(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth(),
            colors = ChipDefaults.chipColors(
                backgroundColor = if (isExpanded) Color(0xFF1E3A5F) else Color(0xFF2C2C2E)
            ),
            label = {
                Text(
                    text = actor.name,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        )

        // Action rows – animated expand / collapse
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                actor.actions.forEach { action ->
                    ActionItem(action = action)
                }
            }
        }
    }
}

@Composable
fun ActionItem(action: ActionConfig) {
    var swipeOffset by remember { mutableStateOf(0f) }
    var flashSuccess by remember { mutableStateOf<Boolean?>(null) }
    val swipeThreshold = 100f // pixels

    // Reset the flash colour after a short delay.
    LaunchedEffect(flashSuccess) {
        if (flashSuccess != null) {
            delay(600)
            flashSuccess = null
        }
    }

    fun triggerAction() {
        flashSuccess = MqttManager.publish(action.topic, action.payload)
    }

    val swipeProgress = (kotlin.math.abs(swipeOffset) / swipeThreshold).coerceIn(0f, 1f)
    val bgColor = when {
        flashSuccess == true  -> Color(0xFF4CAF50)                    // green – success
        flashSuccess == false -> Color(0xFFF44336)                    // red   – not connected
        swipeOffset > 40f     -> Color(0xFF4CAF50).copy(alpha = 0.15f + swipeProgress * 0.65f)
        swipeOffset < -40f    -> Color(0xFFF44336).copy(alpha = 0.15f + swipeProgress * 0.65f)
        else                  -> Color(0xFF3A3A3C)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(action.label) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(swipeOffset) >= swipeThreshold) {
                            triggerAction()
                        }
                        swipeOffset = 0f
                    },
                    onDragCancel = { swipeOffset = 0f }
                ) { _, dragAmount ->
                    swipeOffset += dragAmount
                }
            }
    ) {
        Chip(
            onClick = { triggerAction() },
            modifier = Modifier.fillMaxWidth(),
            colors = ChipDefaults.chipColors(backgroundColor = bgColor),
            label = {
                Text(
                    text = action.label,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        )
    }
}
