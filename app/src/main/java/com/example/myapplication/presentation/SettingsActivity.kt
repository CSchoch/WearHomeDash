package com.example.myapplication.presentation

import android.app.RemoteInput
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.input.RemoteInputIntentHelper
import androidx.wear.input.wearableExtender

/**
 * Edits the MQTT settings. This is a separate activity so that the system swipe-to-dismiss gesture
 * returns to [MainActivity], which picks up changed settings when it resumes.
 */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(this)

        setContent {
            var settings by remember { mutableStateOf(store.load()) }
            MaterialTheme {
                SettingsScreen(settings) {
                    settings = it
                    store.save(it)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(settings: MqttSettings, onChange: (MqttSettings) -> Unit) {
    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp, start = 8.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item { Text("MQTT settings", color = Color.Gray) }
        item {
            TextSettingChip(
                label = "Broker",
                value = settings.brokerUrl,
                invalidMessage = "Invalid broker address",
                normalize = MqttSettings::normalizeBrokerUrl,
                onChange = { onChange(settings.copy(brokerUrl = it)) }
            )
        }
        item {
            TextSettingChip(
                label = "Config topic",
                value = settings.configTopic,
                invalidMessage = "Invalid topic",
                normalize = MqttSettings::normalizeTopic,
                onChange = { onChange(settings.copy(configTopic = it)) }
            )
        }
        item {
            Chip(
                onClick = { onChange(MqttSettings()) },
                modifier = Modifier.fillMaxWidth(),
                colors = ChipDefaults.secondaryChipColors(),
                label = { Text("Reset to defaults", maxLines = 1) }
            )
        }
    }
}

private const val INPUT_KEY = "value"

/** Shows a setting and opens the system text input (keyboard or dictation) when tapped. */
@Composable
private fun TextSettingChip(
    label: String,
    value: String,
    invalidMessage: String,
    normalize: (String) -> String?,
    onChange: (String) -> Unit
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // No data means that the input was cancelled.
        val input = result.data
            ?.let { RemoteInput.getResultsFromIntent(it) }
            ?.getCharSequence(INPUT_KEY)
        if (input != null) {
            val normalized = normalize(input.toString())
            if (normalized != null) {
                onChange(normalized)
            } else {
                Toast.makeText(context, invalidMessage, Toast.LENGTH_LONG).show()
            }
        }
    }

    Chip(
        onClick = {
            val remoteInput = RemoteInput.Builder(INPUT_KEY)
                .setLabel(label)
                .wearableExtender {
                    setEmojisAllowed(false)
                    setInputActionType(EditorInfo.IME_ACTION_DONE)
                }
                .build()
            val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
            RemoteInputIntentHelper.putRemoteInputsExtra(intent, listOf(remoteInput))
            launcher.launch(intent)
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ChipDefaults.secondaryChipColors(),
        label = { Text(label, maxLines = 1) },
        secondaryLabel = { Text(value, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    )
}
