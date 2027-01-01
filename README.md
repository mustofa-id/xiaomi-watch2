# Xiaomi Watch 2 toolkit

Utilities and a custom Watch Face Format project for the Xiaomi Watch 2.

<p align="center">
  <img src="watchface/face/src/main/res/drawable/preview.png" width="360" alt="Black watch face preview">
</p>

## Projects

| Directory | Description |
|---|---|
| [`watchface/`](watchface/) | **Black**, a minimal WFF v1 analog watch face with a pure-black background, white primary elements, and pale-mint accents. |
| [`chime/`](chime/) | A battery-friendly Wear OS hourly chime: one exact alarm per hour, sound and vibration, quiet hours, and Do Not Disturb support. |
| [`qrtile/`](qrtile/) | A Wear OS tile showing one configurable QR code, with an optional center logo and a tap-to-open scanning view. Values and logo are editable in the app or over ADB. |
| [`debloat/`](debloat/) | Reversible ADB debloating and a standalone Wi-Fi control repair for a Xiaomi Watch 2, without root. |

The projects were tested on a Xiaomi Watch 2 (`axolotlaxie`) running Wear OS 5
/ Android 14. Firmware and package names can differ by region and update.

## Quick start

### Watch face

Install JDK 17 or newer and Android SDK platform 36 with build-tools 37.0.0,
then configure your SDK in `watchface/local.properties`:

```properties
sdk.dir=/path/to/Android/Sdk
```

Validate, build, and install over ADB:

```bash
cd watchface
./tools/validate.sh
./tools/deploy.sh <watch-ip>:5555
```

See [`watchface/README.md`](watchface/README.md) for design, build, asset, and
release-signing details.

### Hourly chime

The chime is a separate Wear OS app with no service, polling, or wakelock:

```bash
cd chime
./gradlew :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

See [`chime/README.md`](chime/README.md) for quiet hours, Do Not Disturb
behavior, and verification. It is installed by sideload because the debloat
list disables the Play Store.

### QR tile

The QR tile stores one value and an optional logo, and renders the code offline:

```bash
cd qrtile
./gradlew :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
./tools/push-config.py --value 'https://example.com'
```

Pass `--logo logo.png` to optimize and push a logo too. Add **QR code** from
the watch's tile picker. See [`qrtile/README.md`](qrtile/README.md) for logo
pushing, the scanning view, and QR readability limits.

### Debloat scripts

> [!WARNING]
> The debloat list includes the Play Store, keyboard, TalkBack, Wallet/NFC,
> weather, and cell-broadcast packages. Disabling these can remove features,
> accessibility services, or emergency-alert functionality. Review the list
> before applying it.

```bash
cd debloat
./apply.sh --dry-run
./apply.sh
```

Every scripted change has a corresponding rollback command. Read
[`debloat/README.md`](debloat/README.md) before running the scripts. For Wi-Fi
that stays active despite being switched off, see the separate
[`fix-wifi.sh`](debloat/fix-wifi.sh) repair utility; it does not run the debloat list.

## Releases

Generated APKs and signing keys are intentionally not stored in Git. Properly
signed installable builds can be attached to GitHub Releases. Local development
deployments use Android's debug signing key.

## Contributing

Repository conventions and verification commands are documented in
[`AGENTS.md`](AGENTS.md). Please keep debloat changes reversible and validate
the WFF document before submitting watch-face changes.

## License

The project source and scripts are licensed under the
[Apache License 2.0](LICENSE). Cascadia Code is bundled under the SIL Open Font
License 1.1; see
[`watchface/licenses/CascadiaCode-OFL.txt`](watchface/licenses/CascadiaCode-OFL.txt).
