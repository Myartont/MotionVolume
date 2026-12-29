# MotionVolume

A lightweight, responsive Android app that automatically increases your headphone volume while you're in motion and lowers it when you slow down or stop — built for driving noisy warehouse equipment like an electric pallet mover.

## Features

- **Motion-Driven Volume Control**: Uses Android's fused `TYPE_LINEAR_ACCELERATION` sensor (with automatic gravity-filtered `TYPE_ACCELEROMETER` fallback) at 25 Hz to measure dynamic motion and rolling vibration energy — avoiding velocity integration drift.
- **Responsive Attack, Smooth Release**: Ramps volume up quickly when you start moving, holds briefly over smooth concrete patches so volume doesn't pump, and glides smoothly back down when you stop.
- **Auto-Start on Bluetooth**: Automatically starts MotionVolume when any Bluetooth headphones (or specific paired headsets you choose) connect, and optionally stops when they disconnect.
- **Headphone-Only Safety**: Event-driven `AudioDeviceCallback` detects Bluetooth, LE Audio, Wired, and USB-C headphones. Automatically pauses accelerometer monitoring and releases the wake lock when headphones disconnect.
- **Pocket-Ready Foreground Service**: Runs reliably with the screen off, with a silent persistent notification (Pause / Resume / Stop) and a **Quick Settings Tile** (`Motion Vol`) for one-tap toggling.
- **Ultra-Lightweight**: Under 1 MB minified release APK with zero location, microphone, internet, or storage permissions.

## Installing on Android

1. Download the signed `MotionVolume-v1.1.0-release.apk` from the **Releases** tab on GitHub directly on your Android phone.
2. Tap the downloaded APK and allow **"Install unknown apps"** for your browser/Files app if prompted.
3. Open **MotionVolume**, pick a preset (`Pocket`, `Mounted`, or `Smooth Floor`), set your **Stopped → Moving** volume range, and tap **Start Motion Volume** (or enable **Auto-Start on Bluetooth**).

> **Tip for Bluetooth Auto-Start (Android 12+)**: Tap **Settings** in the Auto-Start card and set MotionVolume's battery usage to **Unrestricted** so Android lets it launch silently in the background when your headphones connect.

## Building from Source

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build signed release APK
export MOTIONVOL_KEYSTORE_PATH=/path/to/release.jks
export MOTIONVOL_KEYSTORE_PASS=your_store_password
export MOTIONVOL_KEY_ALIAS=motionvolume
export MOTIONVOL_KEY_PASS=your_key_password
./gradlew assembleRelease
```
