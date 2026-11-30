# Hourly chime

A small Wear OS companion app that plays the classic digital-watch two-beep
tone at the top of every hour. The Xiaomi Watch 2 firmware has no built-in
hourly chime, so this standalone app adds one without root, a custom ROM, or
the Play Store.

Package: `id.mustofa.app.chime`

## Behavior

- Disabled by default. Enable it from the app to schedule the next top of the
  hour and disable it to cancel the alarm.
- Sound and vibration are separate toggles. Sound plays through the alarm
  stream, so the alarm volume controls its loudness.
- Quiet hours are on by default from 22:00 to 07:00. Both times are editable
  and the window may cross midnight.
- Do Not Disturb and silent mode skip the chime. Vibrate mode still plays the
  sound when it is enabled, because the alarm stream is not muted by vibrate
  mode. Skipped chimes still keep the hourly schedule.
- One `AlarmManager` exact alarm is pending at a time. There is no foreground
  service, polling loop, wakelock, or notification.
- Tap **Test chime** to play the tone immediately. Hold it to schedule a real
  alarm ten seconds out and exercise the receiver and rescheduling path.
- Boot, manual clock changes, timezone changes, and app updates re-arm the
  alarm.

## Build

Install JDK 17 or newer and Android SDK platform 36 with build-tools 37.0.0,
then point Gradle at your SDK in `chime/local.properties`:

```properties
sdk.dir=/path/to/Android/Sdk
```

Run the unit tests and build the debug APK:

```bash
cd chime
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release
signing is not configured; local deployments use the Android debug key.

## Install and verify

With ADB over Wi-Fi, pin the watch's transport if ADB lists more than one:

```bash
adb devices -l
adb -s '<serial>' install -r app/build/outputs/apk/debug/app-debug.apk
adb -s '<serial>' shell am start -n id.mustofa.app.chime/.ChimeActivity
```

Checks that do not require waiting for the hour:

```bash
# Exactly one pending chime alarm
adb shell dumpsys alarm | grep -A 4 id.mustofa.app.chime

# Immediate sound/vibration
# Tap "Test chime" in the app.

# Full alarm path: schedules the real receiver ten seconds out
# Hold "Test chime" until the toast appears.
```

For a real hourly check, leave the app enabled, lock the watch, and confirm the
tone at the next hour. To test a timezone change, change the watch timezone and
confirm `dumpsys alarm` shows a re-armed alarm.

Battery cost is one short wakeup per hour. The watch face's measured screen-off
idle drain is roughly 5.6 mAh/h; an hourly two-beep chime is well below 1% per
day.

## Design notes

- Java with classic views; no Kotlin plugin, AndroidX, Compose, or background
  dependencies.
- The layout keeps generous top and bottom padding and a centered header so
  rows stay clear of the round bezel; the list intentionally scrolls.
- The chime follows the classic digital-watch hourly pattern: two 126 ms
  beeps at 4097 Hz separated by a 124 ms gap. The 624 ms long gap only
  separates repeats, so a single hourly chime ends after the second beep. If
  AudioTrack cannot start, it falls back to the system acknowledgement beep.
- `USE_EXACT_ALARM` is declared for a clock-style alarm. If exact scheduling is
  unavailable, the scheduler falls back to `setAndAllowWhileIdle`.
- Quiet-hour and next-hour calculations live in `ChimeTimes` so they can be
  tested on the JVM.
