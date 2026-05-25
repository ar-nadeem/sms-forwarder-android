# SMS Forwarder (Android)

Lightweight Android app that forwards every incoming SMS to:

1. **Another phone number** (via the device's SIM, `SmsManager`), and/or
2. **A [ntfy](https://ntfy.sh) topic** (HTTP POST — works with `ntfy.sh` or self-hosted).

Designed for the "OTPs on a phone whose SIM is in another phone" use case.

## Design choices

- **Native Kotlin** — smallest APK, direct access to SMS broadcasts and `BOOT_COMPLETED`.
- **No HTTP library** — uses `HttpURLConnection` for ntfy to keep the dependency footprint tiny.
- **Foreground service** with a minimum-importance notification — required on modern Android to stay alive reliably, and gives the user a visible "forwarding is on" signal.
- **`BootReceiver`** auto-starts the service after reboot when forwarding is enabled.
- **min SDK 24** (Android 7.0) covers ~98% of active devices while letting us use modern APIs.

## Project layout

```
app/
  src/main/
    AndroidManifest.xml
    java/com/texagon/smsforwarder/
      App.kt                          # Application + notification channels
      data/SettingsStore.kt           # SharedPreferences wrapper
      forward/Forwarder.kt            # SMS + ntfy sinks
      receiver/SmsReceiver.kt         # listens for SMS_RECEIVED
      receiver/BootReceiver.kt        # restarts service on boot
      service/ForwardingService.kt    # foreground service
      ui/MainActivity.kt              # settings UI
    res/                              # layout, strings, theme, icon
```

## Build

Requires **JDK 17** and the Android SDK (`platforms;android-34`, `build-tools;34.0.0`).
The repo currently doesn't have the gradle-wrapper jar checked in — easiest path is to open
the project in Android Studio once (it'll generate the wrapper) or run `gradle wrapper`
with a local Gradle 8.7+ install. After that:

```
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Runtime setup on the device

1. Open the app, tap **Grant SMS permissions** — accept RECEIVE/READ/SEND_SMS and POST_NOTIFICATIONS.
2. Tap **Disable battery optimization** so the OS doesn't kill the service.
3. Fill in destination number and/or ntfy URL, toggle the matching sinks.
4. Flip **Enable forwarding** — the persistent notification appears.
5. Reboot once to confirm the `BootReceiver` brings the service back up.
