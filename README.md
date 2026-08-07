# BGMI 90 Hardcore Launcher

An offline, reversible POCO F5 profile for steadier BGMI 90 FPS without root, injection, thermal bypasses, or game-file modification.

[Download the signed v1.7.0 APK](https://github.com/aniruddhakumarpaul/bgmi-optimizer/releases/download/v1.7.0/BGMI-90-Launcher.apk)

![BGMI 90 Hardcore Launcher](docs/images/preview.png)

## Version 1.7.0 profile

- BGMI package: `com.pubg.imobile`
- Display: native 120 Hz panel with a package-scoped 90 FPS PowerKeeper target
- Android Game Mode: custom 90 FPS intervention
- Competitive render scale: 0.8, producing roughly 864 x 1920 from the 1080 x 2400 panel
- GPU workload: about 21% fewer rendered pixels than the prior 0.9 profile
- ART: full `speed` compilation of BGMI's Java/Dex path after installation
- HyperOS: Performance Mode plus the real `gb_boosting` Game Turbo state
- Drift repair: 50 ms debounced ContentObservers for immediate setting repair, plus a one-second PowerKeeper watchdog
- Launch prime: waits 0.8 seconds after enabling Performance/Game Turbo before opening BGMI
- Network: Android `WIFI_MODE_FULL_LOW_LATENCY` lock while the optimizer is active
- Charger guard: pauses boosting at 42 C while plugged in and resumes at 39.5 C
- Severe heat: stops the optimizer and restores Balanced mode
- Runtime limit: six hours

The 0.8 render scale is the largest safe performance change available through this phone's supported Android Game Mode controls. Relative to 0.9, pixel workload drops from 81% to 64% of native resolution, a reduction of about 21%. Image sharpness is lower, but GPU load, heat generation, and frame-time spikes should improve when BGMI is GPU-bound.

JADX inspection of this phone's PowerKeeper confirms that Performance Mode gates Xiaomi's Qualcomm scheduler/perflock path and `gb_boosting` enables its additional Game Turbo commands. The launcher maintains those supported triggers; direct Qualcomm HAL calls are privileged and are not duplicated or bypassed.

ART `speed` compilation can reduce Java/Dex startup and JIT work, but BGMI is largely native Unreal code, so it cannot eliminate every in-match shader, asset-streaming, network, or engine stall. Rerun the installer after each BGMI update because an update replaces its compiled artifacts.

## Why there is no RAM-clean button

Android 14+ does not let an ordinary APK kill other apps. HyperOS protects its real process/cache controls with system permissions. This phone already had about 4 GB available during inspection, so forced cache clearing would mainly create cold asset loads and notification restarts. Android and HyperOS retain process-reclamation ownership.

## Network and charger limits

The low-latency lock affects the local Wi-Fi radio only. It cannot change BGMI server tick rate, Internet routing, mobile-data latency, or game netcode.

A third-party APK cannot electrically disconnect this phone's USB charger. The optimizer instead enters a tested cooldown while plugged in at moderate thermal status or 42 C, restores Balanced/60, and resumes only below 39.5 C. Xiaomi's discovered stop-charge HAL is private, privileged, and not a normal USB control API.

## Build

Run `scripts/build.ps1` with Android SDK API 35/build-tools and JDK 17. It creates and verifies `build/BGMI-90-Launcher.apk`.

## Install

Run `scripts/install.ps1` with the ADB and APK paths. It:

1. Installs the offline launcher and grants `WRITE_SECURE_SETTINGS`.
2. Aligns the phone's 120 Hz settings.
3. Applies Game Mode `fps=90, downscale=0.8`.
4. Fully compiles BGMI's Dex path using ART `speed` mode.
5. Sends the initial package-scoped PowerKeeper 90 FPS override.

The installer never opens BGMI. The APK has no INTERNET permission.

## Use

Tap **Launch BGMI: Hardcore 120 Hz / 90 FPS**. The launcher primes the performance profile for 0.8 seconds, opens BGMI, and keeps the foreground optimizer notification active. Tap **Stop BGMI Optimizer** in the launcher or notification after playing.

## Rollback

Run `scripts/rollback.ps1`. It stops the optimizer, restores PowerKeeper's stock 60 FPS rule, restores Balanced mode, removes the custom 0.8/90 Game Mode intervention, and leaves the phone at its original 120 Hz preference. Add `-UninstallLauncher` to remove the APK.
