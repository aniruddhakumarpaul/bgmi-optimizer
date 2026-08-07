# BGMI 90 Hardcore Launcher Architecture

## Purpose

The project provides a reversible, device-specific competitive profile for BGMI on the connected POCO F5 (`marblein`). It coordinates four layers:

1. A one-time ADB profile configures Android Game Mode for `com.pubg.imobile` with a 90 FPS cap and 0.8 backbuffer scale.
2. The installer runs ART full `speed` compilation for BGMI's Java/Dex path without opening the game.
3. The offline launcher primes HyperOS Performance/Game Turbo state for 0.8 seconds before launching BGMI and maintains the phone's native 120 Hz preference.
4. Its foreground service combines 50 ms debounced setting observers with a one-second PowerKeeper watchdog, holds Android low-latency Wi-Fi mode, reports RAM/charger/thermal status, and exposes an explicit stop control.

## Components

- `work/bgmi90-launcher/app`: dependency-free Android Java application.
- `work/bgmi90-launcher/scripts/build.ps1`: deterministic APK build using Android SDK command-line build tools.
- `work/bgmi90-launcher/scripts/install.ps1`: installs the APK, applies the 0.8/90 Game Mode profile, and performs ART speed compilation over ADB.
- `work/bgmi90-launcher/scripts/rollback.ps1`: stops the service, restores PowerKeeper's 60 FPS BGMI rule, and resets Android Game Mode.

## Runtime flow

1. The launch button validates that BGMI is installed.
2. `RefreshProfile.apply` sets the migrated HyperOS Performance/Game Turbo and 120 Hz keys and sends the package-scoped 90 FPS PowerKeeper override.
3. The foreground service starts and acquires `WIFI_MODE_FULL_LOW_LATENCY` when eligible.
4. After an 800 ms prime delay, the launcher opens BGMI.
5. ContentObservers repair secure/global profile drift after a 50 ms debounce. A separate one-second cycle reasserts the PowerKeeper override and checks charger/thermal state.
6. Stop, severe heat, or the six-hour cap releases Wi-Fi, clears `gb_boosting`, restores Balanced mode, and sends the stock 60 FPS rule.

## Boundaries

- The launcher does not edit BGMI files, inject code, hook rendering, or bypass anti-cheat.
- The launcher does not disable Android, Xiaomi, Qualcomm, or battery thermal protection.
- The app is offline and has no INTERNET permission. Wi-Fi state/lock permissions only request Android's low-latency radio mode.
- A 0.8 scale renders approximately 864 x 1920 on the 1080 x 2400 panel. This is 64% of native pixel count and about 21% fewer pixels than the previous 0.9 profile; sharpness is traded for GPU headroom.
- ART speed compilation covers managed Dex code, not Unreal native code, GPU shaders, downloaded assets, or server/network work. It must be rerun after BGMI updates.
- Xiaomi PowerKeeper's real Qualcomm perflock/scheduler path remains owned by the system package. The launcher activates its supported Performance Mode and `gb_boosting` gates rather than calling privileged HALs.
- Android 14+ blocks third-party apps from killing other apps, and cache deletion requires a signature/privileged permission. The launcher reports real available RAM instead of claiming unsupported cleanup.
- The app cannot electrically disconnect a charger. While plugged in, moderate Android thermal status or 42 C battery temperature enters cooldown; boosting resumes only at or below 39.5 C with light-or-lower thermal status.
- Android's FPS intervention cannot make BGMI render above its configured or achievable frame rate.

## Verification

Build verification consists of compilation, Android lint, APK signature validation, package/permission inspection, and forbidden-capability scanning. Device verification includes PowerKeeper JADX inspection, ART dexopt-state checks, Android Game Mode configuration, immediate drift-repair timing, stable watchdog cadence, foreground-service lifecycle, Wi-Fi-lock ownership, thermal/cooldown behavior, and confirmation that BGMI remains closed during tests.