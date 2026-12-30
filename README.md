# WearHomeDash

A Wear OS smartwatch dashboard for controlling smart-home devices via MQTT.

## Features

| Feature | Description |
|---|---|
| Single-page actor list | All actors displayed in a scrollable list |
| Tap to expand actions | Tap an actor to reveal its action chips (auto-collapses after 10 s) |
| Tap action to trigger | Each action chip publishes its own MQTT message |
| Swipe actor left / right | Each direction publishes its own separately configured MQTT message |
| Material Icon support | Actions can show a Material Icon by name instead of plain text |
| Directional hints | `‹` / `›` chevrons appear on actors that have swipe actions configured |
| Visual feedback | Chip flashes **green** when the broker has acknowledged the message, **red** otherwise |
| Configurable broker | Broker address and config topic can be changed on the watch |
| Connection indicator | Dot at top of list – green = connected, red = reconnecting |
| Auto-reconnect | Reconnects automatically on network drops and when the watch wakes |

---

## Configuration

### 1 – Set the MQTT broker and config topic

On the watch, scroll to the end of the list (or open the app before any config
has arrived) and tap **Settings**. Tap an entry to change it, then swipe back;
the app reconnects with the new settings.

| Setting | Default | Accepted values |
|---|---|---|
| Broker | `tcp://192.168.2.64:1883` | `tcp://` or `ssl://` address. Scheme and port are optional: `192.168.1.5` means `tcp://192.168.1.5:1883` |
| Config topic | `wearos/buttons/config` | Any topic without wildcards (`+`, `#`) |

> The app does not support brokers that require a username and password.

---

### 2 – Publish the actor / action config

The app subscribes to the config topic (`wearos/buttons/config` by default) at startup and after every
reconnect. Send a **retained** JSON message to that topic.

#### Message format

```json
[
  {
    "name": "Actor display name",
    "swipeLeft":  { "topic": "mqtt/topic", "payload": "value" },
    "swipeRight": { "topic": "mqtt/topic", "payload": "value" },
    "actions": [
      {
        "label": "Short label",
        "icon":  "material_icon_name",
        "topic": "mqtt/topic/to/publish",
        "payload": "value"
      }
    ]
  }
]
```

| Field | Type | Required | Description |
|---|---|---|---|
| `name` | string | yes | Actor display name |
| `swipeLeft` | object | no | MQTT message sent when the actor row is swiped left |
| `swipeLeft.topic` | string | yes (if swipeLeft set) | Topic to publish |
| `swipeLeft.payload` | string | yes (if swipeLeft set) | Payload to send |
| `swipeLeft.icon` | string | no | Material Icon shown as left-side hint; falls back to `‹` chevron |
| `swipeRight` | object | no | MQTT message sent when the actor row is swiped right |
| `swipeRight.icon` | string | no | Material Icon shown as right-side hint; falls back to `›` chevron |
| `actions` | array | yes | One or more tappable action chips |
| `actions[].label` | string | yes | Label shown on the chip (also used as icon description) |
| `actions[].icon` | string | no | Material Icon name in **snake_case** – see list below |
| `actions[].topic` | string | yes | Topic to publish on tap |
| `actions[].payload` | string | yes | Payload to send on tap |

> **swipeLeft / swipeRight are optional.** If omitted for a direction, swiping
> that way does nothing and no chevron indicator is shown.

---

### 3 – Full example

```bash
mosquitto_pub -h 192.168.2.64 -t wearos/buttons/config -r -m '[
  {
    "name": "Living Room Light",
    "swipeLeft":  { "topic": "home/light/living", "payload": "OFF", "icon": "nightlight"  },
    "swipeRight": { "topic": "home/light/living", "payload": "ON",  "icon": "light_mode"  },
    "actions": [
      { "label": "On",   "icon": "light_mode",      "topic": "home/light/living",            "payload": "ON"  },
      { "label": "Off",  "icon": "nightlight",       "topic": "home/light/living",            "payload": "OFF" },
      { "label": "50%",  "icon": "brightness_medium","topic": "home/light/living/brightness", "payload": "50"  },
      { "label": "100%", "icon": "brightness_high",  "topic": "home/light/living/brightness", "payload": "100" }
    ]
  },
  {
    "name": "Thermostat",
    "swipeLeft":  { "topic": "home/thermostat/mode", "payload": "off",  "icon": "ac_unit" },
    "swipeRight": { "topic": "home/thermostat/mode", "payload": "heat", "icon": "heat"    },
    "actions": [
      { "label": "20°C", "icon": "thermostat", "topic": "home/thermostat/setpoint", "payload": "20" },
      { "label": "22°C", "icon": "thermostat", "topic": "home/thermostat/setpoint", "payload": "22" },
      { "label": "Off",  "icon": "power_settings_new", "topic": "home/thermostat/mode", "payload": "off" }
    ]
  },
  {
    "name": "Front Door",
    "actions": [
      { "label": "Unlock", "icon": "lock_open", "topic": "home/door/front/lock", "payload": "UNLOCK" },
      { "label": "Lock",   "icon": "lock",      "topic": "home/door/front/lock", "payload": "LOCK"   }
    ]
  },
  {
    "name": "Music",
    "swipeLeft":  { "topic": "home/music/control", "payload": "previous", "icon": "skip_previous" },
    "swipeRight": { "topic": "home/music/control", "payload": "next",     "icon": "skip_next"     },
    "actions": [
      { "label": "Play",  "icon": "play_arrow", "topic": "home/music/control", "payload": "play"  },
      { "label": "Pause", "icon": "pause",      "topic": "home/music/control", "payload": "pause" },
      { "label": "Stop",  "icon": "stop",       "topic": "home/music/control", "payload": "stop"  }
    ]
  }
]'
```

> **Important:** Always use `-r` (retain) so the broker replays the config on
> every reconnect. Without retain the watch shows an empty list after a
> connection drop.

---

## Material Icon names (smart home reference)

Icon names are **snake_case** Material Icon identifiers.
Browse the full set at https://fonts.google.com/icons – use the icon name
in lowercase with spaces replaced by underscores.

### Lighting
| Name | Description |
|---|---|
| `light_mode` | Sun / bright light |
| `nightlight` | Moon / night mode |
| `brightness_low` | Low brightness |
| `brightness_medium` | Medium brightness |
| `brightness_high` | High brightness |
| `wb_incandescent` | Bulb |
| `flashlight_on` | Flashlight on |
| `flashlight_off` | Flashlight off |

### Climate
| Name | Description |
|---|---|
| `thermostat` | Thermostat dial |
| `ac_unit` | Air conditioning |
| `heat` | Heating flame |
| `mode_fan_off` | Fan off |
| `air` | Fan / air flow |
| `water_drop` | Humidity |

### Security / Access
| Name | Description |
|---|---|
| `lock` | Locked |
| `lock_open` | Unlocked |
| `door_front` | Front door |
| `garage` | Garage door |
| `videocam` | Camera |
| `alarm` | Alarm bell |
| `security` | Shield |

### Media
| Name | Description |
|---|---|
| `play_arrow` | Play |
| `pause` | Pause |
| `stop` | Stop |
| `skip_next` | Skip next |
| `skip_previous` | Skip previous |
| `volume_up` | Volume up |
| `volume_down` | Volume down |
| `volume_off` | Mute |

### Power & General
| Name | Description |
|---|---|
| `power_settings_new` | Power on/off |
| `toggle_on` | Toggle on |
| `toggle_off` | Toggle off |
| `refresh` | Restart / reload |
| `home` | Home |
| `settings` | Settings gear |
| `notifications` | Bell / notify |

> If an icon name is not found at runtime the chip falls back to the `label`
> text. In minified release builds add the ProGuard rule:
> `-keep class androidx.compose.material.icons.** { *; }`

---

## Usage

1. **Browse actors** – Scroll the list to find the device you want to control.
2. **Swipe the actor row** to trigger the configured swipe action instantly:
   - Swipe **right** → `swipeRight` payload
   - Swipe **left**  → `swipeLeft` payload
   - Small `‹` / `›` chevrons on the chip indicate which directions are active.
3. **Tap the actor row** to reveal its action chips.
4. **Tap an action chip** to trigger that specific action.
5. Actions collapse automatically after 10 seconds; tap the actor again to close early.

---

## Troubleshooting

### Connection indicator stays red
- Check Wi-Fi / network on the watch.
- Verify the broker address in **Settings**.
- The app retries automatically, at most 60 s apart; switching watch faces and back forces a
  reconnect attempt.

### Actor list is empty after reconnect
- Publish the config message with the **retain** flag (`-r`).
- Check that it is published to the topic shown in **Settings**.
- Check that it is valid. An invalid config is ignored and the previous one stays.

### Actions / swipes not working
- Messages are discarded when offline (the chip flashes red).
- Confirm the topic and payload in the JSON are correct.

### Icon not showing – only label text visible
- Check the icon name is valid snake_case from the Material Icons set.
- For minified release builds add the ProGuard keep rule listed above.

---

## Build

Requires Android Studio with Wear OS support. Min SDK 29 (Wear OS 2+).

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## Releases

Pushing a version tag builds, signs and publishes an APK as a GitHub release
(`.github/workflows/release.yml`):

```bash
git tag V1.0.1
git push origin V1.0.1
```

The tag sets the version name and version code. Every push to a branch runs the
tests and an unsigned build.

### Signing key (one-time setup)

Create a key and **keep a backup**: updates can only be installed over an
existing version if they are signed with the same key.

```bash
keytool -genkeypair -keystore release.keystore -storetype PKCS12 \
  -alias wearhomedash -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=WearHomeDash"
base64 < release.keystore | tr -d '\n'
```

Then add these repository secrets under
*Settings → Secrets and variables → Actions*:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | Output of the `base64` command |
| `KEYSTORE_PASSWORD` | Password chosen in `keytool` |
| `KEY_ALIAS` | `wearhomedash` |
| `KEY_PASSWORD` | Same as `KEYSTORE_PASSWORD` |

### Installing

A signed release cannot be installed over a debug build; uninstall that first
with `adb uninstall de.schoch.wearhomedash`. Builds from before V1.0.0 used the
ID `com.example.myapplication` and stay installed as a separate app until you
uninstall them.

```bash
adb install WearHomeDash-1.0.0.apk
```

---

## MQTT topic reference

| Topic                   | Direction | Description |
|-------------------------|---|---|
| `wearos/buttons/config` *(configurable)* | Subscribe (watch reads) | JSON config – publish with retain flag |
| *(per action / swipe)*  | Publish (watch writes) | Configured per entry in the JSON |
