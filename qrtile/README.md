# QR tile

A standalone Wear OS app that shows one configurable QR code as a tile. It
renders the QR offline, supports an optional custom center logo, and opens a
bright keep-awake scanning view when the tile is tapped.

Package: `id.mustofa.app.qrtile`

## Behavior

- The tile fills the screen with black and draws the QR in green
  (`#84C188`) as large as possible inside the round display's safe square.
  The 4-module quiet zone matches the background; no QR module is clipped by
  the bezel.
- With no value set, the tile shows a prompt. A value that cannot be encoded
  shows an error. Tapping either opens the editor.
- Tapping the QR tile opens a fullscreen scanning view with maximum window
  brightness and the screen kept awake. It starts green-on-black; tapping the
  QR toggles the whole view to standard black-on-white and back. Long-press the
  QR to open the editor; Back leaves the view.
- The editor saves one value and updates the tile immediately. It shows the QR
  module count and pixels per module, and warns when the value is dense enough
  that scanning may be unreliable.
- **Choose logo** imports a PNG or JPEG through the system document picker when
  one is available. The logo is scaled down, stored as PNG, and centered with a
  backing matching the active QR background. Logo mode uses error correction
  **H**; without a logo, error correction **M** is used. A logo is limited to
  10% of the QR width.
- No internet permission, account, camera access, background service, or Play
  Services dependency. The QR is encoded locally with ZXing Core.

## Push configuration from the computer

Use `tools/push-config.py` to set the value, optimize and push a logo, or
refresh the tile without typing the raw broadcast commands. It accepts values
with spaces safely.

```bash
./tools/push-config.py --value 'https://example.com/ticket/12345'
./tools/push-config.py --value-file qris.txt --logo logo.png
./tools/push-config.py --logo logo.png
./tools/push-config.py --clear-logo
./tools/push-config.py --clear-value
./tools/push-config.py --refresh
```

If more than one device is attached, pass `-s <serial>`. A value file is read
as UTF-8; one trailing line ending is ignored.

Logo optimization requires [Pillow](https://python-pillow.org/)
(`python3-pil` on Debian/Ubuntu or `pip install Pillow`) and `adb` in `PATH`.
Before pushing, the script:

- Computes the logo size the watch will actually draw: the symbol's module
  count with error correction H, the device's display size, and the 10%
  logo-width limit.
- Crops a fully transparent outer border and scales the logo's longest side to
  that exact rendered pixel size with Lanczos resampling, so the watch draws it
  at 1:1 pixel scale.
- Saves an optimized PNG with EXIF metadata removed and RGB instead of RGBA
  when fully opaque.

Use `--no-trim` to keep transparent padding or `--logo-size N` to override the
computed pixel size. When pushing only a logo, the script reads the current
value from a debug build to compute the exact size; if unavailable, it uses the
largest useful logo size for the display. Pass `--value` or `--value-file`
together with `--logo` for an exact size with a release build.

The script sends values through the `SET_VALUE_B64` receiver action, so values
containing spaces or shell characters (such as QRIS payloads) arrive intact
without manual quoting. On Android 14 and newer, `ConfigReceiver` only accepts
calls from ADB shell, root, or the app itself. The receiver actions remain
`SET_VALUE`, `SET_VALUE_B64`, `CLEAR_VALUE`, `REFRESH`, and `CLEAR_LOGO` for
custom tooling; `push-config.py` is the supported day-to-day interface.

> **Length limit:** a QR symbol can hold much more data than a 466×466 watch
> display can render legibly. The editor reports the resulting pixels per
> module and warns below 4 px/module. Keep values short, especially with a logo
> (error correction H uses more of the symbol). The tile and editor refuse
> values that exceed QR capacity.

## Build

Install JDK 17 or newer and Android SDK platform 36 with build-tools 37.0.0,
then point Gradle at your SDK in `qrtile/local.properties`:

```properties
sdk.dir=/path/to/Android/Sdk
```

Run the unit tests and build the debug APK:

```bash
cd qrtile
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release
signing is not configured; local deployments use the Android debug key.

## Install and verify

With ADB over Wi-Fi, pin the watch's transport if ADB lists more than one
device:

```bash
adb -s '<serial>' install -r app/build/outputs/apk/debug/app-debug.apk
adb -s '<serial>' shell am start -n id.mustofa.app.qrtile/.QrEditorActivity
```

Set a value with `./tools/push-config.py --value ...` (or `--value-file`),
then add **QR code** from the watch's tile picker. The tile shows the rendered
QR; tapping it opens the fullscreen scanning view. Tap the fullscreen QR to
toggle between green-on-black and standard black-on-white. Scan the code with a
phone camera to verify the decoded text matches. Long-press the fullscreen QR
to reach the editor.

## Design notes

- Java with classic views; dependencies are `androidx.wear.tiles:tiles` and
  `com.google.zxing:core`.
- `QrEncoder` chooses error correction M or H and selects UTF-8 only for
  non-ASCII values, preserving compact alphanumeric modes for ASCII URLs.
- `QrRenderer` supports the green-on-black accent style and the standard
  black-on-white style with matching quiet-zone and logo-backing colors.
- `QrGeometry` keeps the symbol and its 4-module quiet zone inside the largest
  axis-aligned square that fits in the round display, with a small safety
  margin, using an integer pixel size per module.
- The tile supplies the QR as an inline RGB_565 image. Its resource version
  hashes the value, logo metadata, display size, and a revision counter, so the
  host invalidates cached content after every change.
- `QrConfig` stores the value in `SharedPreferences`; the logo lives at
  `getExternalFilesDir(null)/logo.png`.
- `ConfigReceiver` handles the documented ADB actions and calls
  `TileService.getUpdater` to refresh the tile.
- `tools/push-config.py` sends values through the Base64 action and optimizes
  logos to the exact on-device render size before pushing them.
- `QrEncoderTest` and `QrGeometryTest` cover QR encoding/decoding, Unicode,
  logo error correction, capacity failure, module alignment, safe-circle bounds,
  and logo sizing.
