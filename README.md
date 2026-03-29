# WearHomeDash

A Wear OS smartwatch dashboard for controlling smart-home devices via MQTT.

## Features

| Feature | Description |
|---|---|
| Single-page actor list | All actors displayed in a scrollable list |
| Expandable actions | Tap an actor to reveal its actions (auto-collapses after 10 s) |
| Tap to trigger | Tap an action chip to publish its MQTT message |
| Swipe left / right to trigger | Swipe any action chip in either direction to publish |
| Visual feedback | Chip flashes **green** on success, **red** if not connected |
| Connection indicator | Small dot at the top of the list – green = connected, red = reconnecting |
| Auto-reconnect | Reconnects automatically on network drops and when the watch wakes |

---

## Configuration

### 1 – Set the MQTT broker address

Open `app/src/main/java/com/example/myapplication/presentation/MqttManager.kt`
and change the broker URL:

```kotlin
private const val BROKER_URL = "tcp://YOUR_BROKER_IP:1883"
```

Default: `tcp://192.168.2.64:1883`

---

### 2 – Publish the actor / action config

The app subscribes to the topic `wearos/actors/config` at startup and after
every reconnect. Send a **retained** JSON message to that topic and the watch
will update its list automatically.

#### Message format

```json
[
  {
    "name": "Actor display name",
    "actions": [
      {
        "label": "Short button label",
        "topic": "mqtt/topic/to/publish",
        "payload": "value to send"
      }
    ]
  }
]
```

| Field | Type | Required | Description |
|---|---|---|---|
| `name` | string | yes | Actor display name shown in the list |
| `actions` | array | yes | One or more actions for this actor |
| `actions[].label` | string | yes | Short label shown on the action chip |
| `actions[].topic` | string | yes | MQTT topic to publish to when triggered |
| `actions[].payload` | string | yes | MQTT payload value |

#### Example – mosquitto_pub

```bash
mosquitto_pub -h 192.168.2.64 -t wearos/actors/config -r -m '[
  {
    "name": "Living Room Light",
    "actions": [
      { "label": "On",  "topic": "home/light/living", "payload": "ON"  },
      { "label": "Off", "topic": "home/light/living", "payload": "OFF" },
      { "label": "50%", "topic": "home/light/living/brightness", "payload": "50" }
    ]
  },
  {
    "name": "Thermostat",
    "actions": [
      { "label": "20°C", "topic": "home/thermostat/setpoint", "payload": "20" },
      { "label": "22°C", "topic": "home/thermostat/setpoint", "payload": "22" },
      { "label": "Off",  "topic": "home/thermostat/mode",     "payload": "off" }
    ]
  },
  {
    "name": "Front Door",
    "actions": [
      { "label": "Unlock", "topic": "home/door/front/lock", "payload": "UNLOCK" },
      { "label": "Lock",   "topic": "home/door/front/lock", "payload": "LOCK"   }
    ]
  }
]'
```

> **Important:** Use `-r` (retain) so the broker re-delivers the config to the
> watch on every reconnect. Without retain, the watch will show an empty list
> after a connection drop.

---

## Usage

1. **Browse actors** – Scroll the list to find the device you want to control.
2. **Expand actions** – Tap an actor row. Its action chips appear below.
   The row collapses automatically after 10 seconds, or tap it again to close.
3. **Trigger an action** – Choose one of the two methods:
   - **Tap** the action chip.
   - **Swipe left or right** across the action chip.
4. **Read feedback** – The chip flashes:
   - Green = message delivered to broker
   - Red = failed (check connection indicator)

---

## Troubleshooting

### Connection indicator stays red

- Verify Wi-Fi / network on the watch.
- Check `BROKER_URL` in `MqttManager.kt`.
- The app retries automatically; navigating away and back also forces a
  reconnect attempt.

### Actor list is empty after reconnect

- Make sure the config message was published with the **retain** flag (`-r`).
- Without retain, the broker does not replay the message on re-subscribe.

### Actions not triggering

- Check the connection indicator – the app silently drops publishes when
  offline to avoid queueing stale commands.
- Confirm the topic and payload in the config JSON are correct.

---

## Build

Requires Android Studio with Wear OS support. Min SDK 29 (Wear OS 2+).

```bash
./gradlew assembleDebug
```

Install on a paired watch or AVD:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## MQTT topic reference

| Topic | Direction | Description |
|---|---|---|
| `wearos/actors/config` | Subscribe (watch reads) | JSON actor/action config – send with retain |
| *(per action)* | Publish (watch writes) | Configurable per action in the JSON |
