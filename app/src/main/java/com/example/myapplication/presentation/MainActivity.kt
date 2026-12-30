package com.example.myapplication.presentation

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// ---------------------------------------------------------------------------
// Data models
// ---------------------------------------------------------------------------

/** An MQTT message sent when an actor row is swiped in one direction. */
data class SwipeAction(
    val topic: String,
    val payload: String,
    val icon: String? = null   // optional Material Icon name (snake_case)
)

/**
 * A single tappable action shown when an actor is expanded.
 * [icon] is an optional Material Icon name in snake_case (e.g. "light_mode").
 * Falls back to [label] text when the icon is not found.
 */
data class ActionConfig(
    val label: String,
    val icon: String?,
    val topic: String,
    val payload: String
)

/**
 * A named actor (device / control group).
 * [swipeLeft] and [swipeRight] are optional – swiping does nothing if absent.
 */
data class ActorConfig(
    val name: String,
    val swipeLeft: SwipeAction?,
    val swipeRight: SwipeAction?,
    val actions: List<ActionConfig>
)

// ---------------------------------------------------------------------------
// Activity
// ---------------------------------------------------------------------------

class MainActivity : ComponentActivity() {

    private lateinit var store: SettingsStore
    private lateinit var settings: MqttSettings
    private var actors by mutableStateOf<List<ActorConfig>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()   // dismiss the splash screen immediately
        super.onCreate(savedInstanceState)

        store = SettingsStore(this)
        settings = store.load()
        showCachedConfig()

        setContent {
            MaterialTheme {
                ActorListScreen(
                    actors = actors,
                    onOpenSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    }
                )
            }
        }

        lifecycleScope.launch {
            MqttManager.config.filterNotNull().collect(::onConfigMessage)
        }
    }

    override fun onResume() {
        super.onResume()
        val current = store.load()
        if (current != settings) {
            settings = current
            showCachedConfig()
        }
        MqttManager.start(this, settings)
    }

    override fun onDestroy() {
        super.onDestroy()
        MqttManager.stop(this)
    }

    /** Shows the last-known config so the UI is usable before MQTT delivers a new one. */
    private fun showCachedConfig() {
        actors = store.cachedConfig(settings)?.let(::parseActorsOrNull).orEmpty()
    }

    private fun onConfigMessage(message: ConfigMessage) {
        if (message.settings != settings) return
        // An invalid config must not replace the one that is currently shown and cached.
        actors = parseActorsOrNull(message.json) ?: return
        store.cacheConfig(message)
    }

    private fun parseActorsOrNull(json: String): List<ActorConfig>? =
        try {
            parseActors(json)
        } catch (e: JSONException) {
            Log.e("MainActivity", "Ignoring invalid config", e)
            null
        }
}

// ---------------------------------------------------------------------------
// JSON helpers
// ---------------------------------------------------------------------------

internal fun parseActors(json: String): List<ActorConfig> {
    val array = JSONArray(json)
    return (0 until array.length()).map { array.getJSONObject(it).toActorConfig() }
}

private fun JSONObject.toSwipeAction(): SwipeAction =
    SwipeAction(
        topic   = getString("topic"),
        payload = getString("payload"),
        icon    = optString("icon").takeIf { it.isNotEmpty() }
    )

private fun JSONObject.toActionConfig(): ActionConfig =
    ActionConfig(
        label  = getString("label"),
        icon   = optString("icon").takeIf { it.isNotEmpty() },
        topic  = getString("topic"),
        payload = getString("payload")
    )

private fun JSONObject.toActorConfig(): ActorConfig {
    val actionsArray = optJSONArray("actions") ?: JSONArray()
    return ActorConfig(
        name       = getString("name"),
        swipeLeft  = optJSONObject("swipeLeft")?.toSwipeAction(),
        swipeRight = optJSONObject("swipeRight")?.toSwipeAction(),
        actions    = (0 until actionsArray.length()).map { actionsArray.getJSONObject(it).toActionConfig() }
    )
}

// ---------------------------------------------------------------------------
// Icon lookup – Material Icons by snake_case name via reflection
// (works in debug; for minified release builds add a keep rule for
//  androidx.compose.material.icons.**)
// ---------------------------------------------------------------------------

private fun getIconByName(name: String): ImageVector? {
    return try {
        val pascal = name.split("_")
            .joinToString("") { it.replaceFirstChar(Char::uppercase) }
        val clazz  = Class.forName("androidx.compose.material.icons.filled.${pascal}Kt")
        val method = clazz.getDeclaredMethod("get$pascal", Icons.Filled::class.java)
        method.invoke(null, Icons.Filled) as? ImageVector
    } catch (_: Throwable) {
        null
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

@Composable
fun ActorListScreen(actors: List<ActorConfig>, onOpenSettings: () -> Unit) {
    var expandedActorName by remember { mutableStateOf<String?>(null) }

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
                    text  = "Waiting for\nMQTT config…",
                    textAlign = TextAlign.Center,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.size(8.dp))
                SettingsChip(onClick = onOpenSettings)
            }
        }
        return
    }

    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp, start = 8.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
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
                    text  = if (MqttManager.isConnected) "Connected" else "Reconnecting…",
                    fontSize = 10.sp,
                    color = Color.Gray
                )
            }
        }

        items(actors) { actor ->
            ActorItem(
                actor      = actor,
                isExpanded = expandedActorName == actor.name,
                onToggle   = {
                    expandedActorName =
                        if (expandedActorName == actor.name) null else actor.name
                }
            )
        }

        item { SettingsChip(onClick = onOpenSettings) }
    }
}

// ---------------------------------------------------------------------------
// Components
// ---------------------------------------------------------------------------

@Composable
private fun SettingsChip(onClick: () -> Unit) {
    CompactChip(
        onClick = onClick,
        colors  = ChipDefaults.secondaryChipColors(),
        label   = { Text("Settings", maxLines = 1) }
    )
}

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

/**
 * Actor row.
 *  • Tap  → expand / collapse action chips
 *  • Swipe right → publish [ActorConfig.swipeRight] (if configured)
 *  • Swipe left  → publish [ActorConfig.swipeLeft]  (if configured)
 */
@Composable
fun ActorItem(
    actor: ActorConfig,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    var swipeOffset   by remember { mutableStateOf(0f) }
    var flashSuccess  by remember { mutableStateOf<Boolean?>(null) }
    val swipeThreshold = 100f
    val scope = rememberCoroutineScope()
    // The gesture handler outlives recompositions, so it must not capture [actor] directly:
    // after a config update it would keep publishing the old topic and payload.
    val currentActor by rememberUpdatedState(actor)

    LaunchedEffect(flashSuccess) {
        if (flashSuccess != null) {
            delay(500)
            flashSuccess = null
        }
    }

    val hasLeft  = actor.swipeLeft  != null
    val hasRight = actor.swipeRight != null
    val swipeProgress = (kotlin.math.abs(swipeOffset) / swipeThreshold).coerceIn(0f, 1f)

    val leftIcon  = remember(actor.swipeLeft?.icon)  { actor.swipeLeft?.icon?.let  { getIconByName(it) } }
    val rightIcon = remember(actor.swipeRight?.icon) { actor.swipeRight?.icon?.let { getIconByName(it) } }

    val bgColor = when {
        flashSuccess == true  -> Color(0xFF4CAF50)
        flashSuccess == false -> Color(0xFFF44336)
        swipeOffset >  40f && hasRight -> Color(0xFF2E7D32).copy(alpha = 0.25f + swipeProgress * 0.55f)
        swipeOffset < -40f && hasLeft  -> Color(0xFF1565C0).copy(alpha = 0.25f + swipeProgress * 0.55f)
        isExpanded -> Color(0xFF1E3A5F)
        else       -> Color(0xFF2C2C2E)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // ── Actor chip ──────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val swipe = when {
                                swipeOffset >=  swipeThreshold -> currentActor.swipeRight
                                swipeOffset <= -swipeThreshold -> currentActor.swipeLeft
                                else -> null
                            }
                            if (swipe != null) {
                                scope.launch {
                                    flashSuccess = MqttManager.publish(swipe.topic, swipe.payload)
                                }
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
                onClick  = onToggle,
                modifier = Modifier.fillMaxWidth(),
                colors   = ChipDefaults.chipColors(backgroundColor = bgColor),
                label    = {
                    // left swipe indicator: custom icon or fallback chevron
                    if (hasLeft) {
                        Icon(
                            imageVector        = leftIcon ?: Icons.Filled.ChevronLeft,
                            contentDescription = "swipe left",
                            tint               = Color.Gray.copy(alpha = 0.6f),
                            modifier           = Modifier.size(14.dp)
                        )
                    } else {
                        Spacer(Modifier.width(14.dp))
                    }
                    Text(
                        text       = actor.name,
                        fontWeight = FontWeight.Bold,
                        maxLines   = 1,
                        modifier   = Modifier.weight(1f),
                        textAlign  = TextAlign.Center
                    )
                    // right swipe indicator: custom icon or fallback chevron
                    if (hasRight) {
                        Icon(
                            imageVector        = rightIcon ?: Icons.Filled.ChevronRight,
                            contentDescription = "swipe right",
                            tint               = Color.Gray.copy(alpha = 0.6f),
                            modifier           = Modifier.size(14.dp)
                        )
                    } else {
                        Spacer(Modifier.width(14.dp))
                    }
                }
            )
        }

        // ── Action chips (animated expand) ──────────────────────────────────
        AnimatedVisibility(
            visible = isExpanded,
            enter   = expandVertically(),
            exit    = shrinkVertically()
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

/**
 * Action chip – tap only.
 * Shows a Material Icon when [ActionConfig.icon] resolves, otherwise the label text.
 * Flashes green once the broker has acknowledged the message, red otherwise.
 */
@Composable
fun ActionItem(action: ActionConfig) {
    val scope = rememberCoroutineScope()
    var flashSuccess by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(flashSuccess) {
        if (flashSuccess != null) {
            delay(500)
            flashSuccess = null
        }
    }

    val iconVector = remember(action.icon) { action.icon?.let { getIconByName(it) } }

    val bgColor = when (flashSuccess) {
        true  -> Color(0xFF4CAF50)
        false -> Color(0xFFF44336)
        null  -> Color(0xFF3A3A3C)
    }

    Chip(
        onClick  = {
            scope.launch { flashSuccess = MqttManager.publish(action.topic, action.payload) }
        },
        modifier = Modifier.fillMaxWidth(),
        colors   = ChipDefaults.chipColors(backgroundColor = bgColor),
        icon     = if (iconVector != null) {
            {
                Icon(
                    imageVector      = iconVector,
                    contentDescription = action.label,
                    tint             = Color.White,
                    modifier         = Modifier.size(20.dp)
                )
            }
        } else null,
        label = {
            Text(
                text     = action.label,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    )
}
