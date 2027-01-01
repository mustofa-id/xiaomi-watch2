# AGENTS.md

Guidance for coding agents and contributors working in this repository.

## Repository layout

- `watchface/`: Android resource-only Watch Face Format project.
- `chime/`: standalone Wear OS hourly chime app.
- `qrtile/`: standalone Wear OS QR tile app with ADB configuration.
- `debloat/`: reversible ADB package-management scripts and Wi-Fi control repair.
- `.github/workflows/ci.yml`: public CI checks.

## General rules

- Keep changes scoped and preserve user-authored design decisions.
- Do not commit `local.properties`, build output, raw screenshots (the normalized
  `preview.png` asset is intentional), APK/AAB files, keystores, signing
  properties, credentials, or private device addresses.
- Never place release signing secrets in Gradle files. Use the ignored
  `watchface/keystore.properties` file described by its `.example` template.
- Run the relevant checks before reporting completion.
- Keep documentation and commands usable from the directory that contains the
  corresponding README.
- Document current behavior, commands, and design only. Do not record
  development history, superseded values, or “previously/now” comparisons in
  Markdown; keep that in commit messages.

## Watch face

- Maintain Watch Face Format **v1** compatibility unless explicitly requested.
- The app identity is `id.mustofa.wf.black`; retain it unless requested.
- Preserve the “Khawlah Zahra Fasihah” dedication unless requested.
- Do not add weather, third-party providers, or complication slots without an
  explicit request.
- Preserve the pure-black background and system-controlled notification dot.
- Moon and date-rule bitmaps belong in `res/drawable-nodpi`; WFF `PartImage`
  does not render VectorDrawables on the tested runtime.
- Keep the moon `Condition` before `AnalogClock` so hands render above it.
- Regenerate moon assets after changing their geometry or colors:

  ```bash
  cd watchface
  python3 tools/make-moon-icons.py
  ```

- `preview.png` is an on-device screenshot. Replace it using:

  ```bash
  ./tools/make-preview.sh path/to/clean-screenshot.png
  ```

- Validate and build:

  ```bash
  cd watchface
  ./tools/validate.sh
  ./gradlew :face:assembleDebug :face:assembleRelease
  ```

## Chime app

- The app identity is `id.mustofa.app.chime`; the module is Java-only with
  classic views. Do not add Kotlin, Compose, AndroidX, or background
  dependencies without an explicit request.
- Keep the scheduling model: one pending `AlarmManager` exact alarm, re-armed
  after boot, clock changes, timezone changes, and app updates. Do not add a
  foreground service, polling loop, wakelock, or notification.
- Defaults are chime off, sound on, vibration on, and quiet hours 22:00–07:00.
  Do Not Disturb and silent mode must skip the chime while preserving the
  hourly schedule. Vibrate mode may still play the alarm-stream sound.
- Keep the hourly pattern: two 126 ms beeps at 4097 Hz separated by a 124 ms
  gap. The 624 ms long gap only separates repeats, so a single chime omits it.
- Keep next-hour and quiet-window math in `ChimeTimes` with JVM unit tests.

- Test and build:

  ```bash
  cd chime
  ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```

## QR tile app

- The app identity is `id.mustofa.app.qrtile`; use Java and classic views, no
  Kotlin plugin, Compose, or Play Services. Dependencies stay limited to Wear
  Tiles and ZXing Core.
- Keep it offline: no internet permission, no background service, no polling.
- Store one QR value in `SharedPreferences` and an optional logo at
  `getExternalFilesDir(null)/logo.png`.
- Render the QR into the round display's safe inscribed square with a 4-module
  quiet zone and integer module pixels. Supply it as an inline RGB_565 tile
  image; never clip QR modules at the bezel.
- The tile is green-on-black (`#84C188`). The fullscreen `QrDisplayActivity`
  starts green-on-black and toggles to standard black-on-white across the whole
  screen when the QR is tapped.
- Use error correction M without a logo and H with a logo. Logo width stays at
  most 10% of the QR width and uses a backing matching the active QR background.
- Keep the tile resource version tied to the value, logo metadata, display size,
  and revision so the host cannot show a stale QR after updates.
- Keep tile taps opening the bright keep-awake `QrDisplayActivity`; a single
  tap toggles its color style, a long-press opens `QrEditorActivity`, and an
  empty or invalid QR opens `QrEditorActivity`.
- Keep the documented ADB `ConfigReceiver` actions working and guard them from
  non-shell callers on Android 14+.
  Commands are documented in `qrtile/README.md`.
- Keep `tools/push-config.py` working for value/logo pushes: send values through
  `SET_VALUE_B64`, support `--value-file`, and optimize logos to the exact
  rendered size from `QrGeometry` (or the display's maximum useful size) before
  pushing. Keep its `--value`, `--logo`, clear, refresh, and `-s` options and
  document them in `qrtile/README.md`.
- Test and build:

  ```bash
  cd qrtile
  ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```

## Debloat scripts

- Every action in `debloat/apply.sh` must remain reversible in
  `debloat/rollback.sh`.
- Keep package lists synchronized between both scripts and the README.
- Retain the device preflight, warning, confirmation prompt, and `--dry-run`
  behavior in `apply.sh`.
- Clearly document changes affecting accessibility, emergency alerts, input,
  payments, connectivity, or app installation.
- Keep `fix-wifi.sh` standalone: restore connectivity mediation without changing
  radio preferences, debugging settings, networks, or packages. Print rollback
  commands before writes and never assume an ADB disconnect proves success.
- Syntax-check every script and run the mocked Wi-Fi tests after edits:

  ```bash
  for script in debloat/*.sh; do
    bash -n "$script"
  done
  python3 -B -m unittest discover -s debloat/tests -v
  ```

## Public release checks

Before publishing, verify that `git status --ignored` shows local SDK files and
build output as ignored, search tracked text for private paths or addresses,
and confirm that no APK or signing material is tracked.
