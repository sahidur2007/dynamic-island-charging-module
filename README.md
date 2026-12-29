# Dynamic Island — Charging Info Module

A compact, always-on charging module for [Dynamic Island for Android (`ajitpal/dynamic-island-android`)](https://github.com/ajitpal/dynamic-island-android).

## Features
- **Compact always-on pill while charging** (automatically hides when unplugged)
  - Default: `78% 34° 22.4W`
  - Switchable in settings: `78% 34.2° 22.4W` or `78% · 22W`
- **Real-time wattage & temperature** using `ACTION_BATTERY_CHANGED` and `BatteryManager` (zero extra permissions, 100% offline)
  - Automatically normalizes µA vs mA and positive/negative current sign quirks across Android OEMs
  - Optional **2× dual-cell calibration** toggle for fast-charging phones (OnePlus, OPPO, realme, Xiaomi)
- **Dynamic accent colors:** green (normal/fast), amber (`≥ 38°C`), red (`≥ 42°C`), blue (full)
- **Expanded progress card:** percentage, watts, temperature, voltage, current (mA), plug type, and ETA to full
- **Live dashboard & settings:** pill preview, **Preview in Island (8s)** button, °C/°F toggle, refresh interval (1s / 2s / 5s)

## Download the APK
Go to the **Actions** tab of this repository → open the latest **Build Charging Module APK** run → download **`charging-debug-apk`**.

## Install with Dynamic Island
1. Install the APK on your Android 12+ phone (alongside [Dynamic Island for Android](https://github.com/ajitpal/dynamic-island-android/releases)).
2. Open **Dynamic Island → Modules**, enable **Developer mode** (required for self-signed/unverified modules), and approve **Charging Info**.
3. Plug in your charger — the compact charging pill appears automatically!

## Build locally
```bash
./gradlew :modules:charging:testDebugUnitTest :modules:charging:assembleDebug
```
APK output: `modules/charging/build/outputs/apk/debug/charging-debug.apk`
