# chargepulse

Original, offline-only Android battery charging meter built with Kotlin, Jetpack Compose, Room, and DataStore.

- **Package:** `com.nitinindore99.chargepulse`
- **Version:** `1.0.0` (`versionCode 1`), `minSdk 29`, `targetSdk 36`
- **Privacy:** Zero ads, zero analytics, and no `INTERNET` permission. All data stays on the phone.
- **Developer:** Nithin Rajput ([github.com/nitinindore99](https://github.com/nitinindore99))

## Features
- **Live Multimeter:** Estimated W, mA, V, %, °C, charger type, health, and cycle count (where exposed by device API). Automatic µA/mA and brand sign normalisation, plus dual-cell (`×2`) and calibration multiplier settings.
- **Status Bar Service:** Android 14+ `specialUse` foreground service drawing live wattage as the notification small icon, with expanded %, temperature, ETA, and session average.
- **Auto Sessions & Graphs:** Records start/end %, actual vs estimated time, average/peak W, mAh and Wh added, max temp, Watt/% Canvas curves, Week/Month history, and range-matched speed comparisons.
- **Smart Alarms & Tools:** Charge-limit alarm (default 80%, rings until unplugged — never claims to stop charging itself), high-temp alarm, slow-charger warning, charger/cable profile ranking, gated capacity health trend (>= 5 wide sessions), idle drain report, home-screen widget, SAF CSV export, JSON backup/restore, and FileProvider Share APK.

## Signed Release Build (GitHub Actions Secrets)
Keystores and passwords are never committed. Configure these 4 GitHub repository secrets and trigger the **Signed Release APK** workflow (or push tag `v1.0.0`) to produce `chargepulse-1.0.0.apk`:
1. `KEYSTORE_BASE64` — base64-encoded `.jks` keystore file
2. `KEYSTORE_PASSWORD` — keystore password
3. `KEY_ALIAS` — key alias
4. `KEY_PASSWORD` — key password

Keep an offline backup of your `.jks` keystore and passwords in at least two safe places.
