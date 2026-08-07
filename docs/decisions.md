# Decisions

## 2026-07-31: Use supported Android interventions instead of modifying BGMI files

BGMI 4.5.0 is installed as `com.pubg.imobile` on a non-rooted POCO F5 running Android 15/HyperOS 3. Directly changing protected game render files is unavailable without root and could violate game integrity or anti-cheat expectations. The implementation uses Android's supported Game Mode intervention (`fps=90`, `downscale=0.9`) and the phone's native 90 Hz display mode.

## 2026-07-31: Preserve thermal protection

The requested outcome is stable frame pacing under load, not removal of hardware safety limits. Thermal bypasses are intentionally excluded because they can accelerate battery degradation, force shutdowns, and damage the device. The launcher exposes Android thermal status and lets the native panel use 120 Hz when a 90 FPS match needs it while preserving adaptive downshift in lower-frame-rate scenes.

## 2026-07-31: Keep changes reversible

The pre-change display settings were `peak_refresh_rate=120`, `min_refresh_rate=120`, and `user_refresh_rate=120`. No prior `game_overlay` device config existed. The rollback script restores 120 Hz and Android performance game mode and removes the custom intervention.

## 2026-07-31: Do not launch or automate BGMI

The user confirmed BGMI is already configured at its maximum in-game settings and explicitly requested that it not be opened during this work. Installation and verification therefore inspect only OS/package state.
## 2026-07-31: Align HyperOS refresh namespaces

Runtime verification showed that writing Android system refresh keys alone left SurfaceFlinger at 120 Hz because HyperOS retained 120 in its secure/global namespaces. The ADB installer therefore aligns the system, secure, and global refresh keys together. The app itself does not receive `WRITE_SECURE_SETTINGS`; normal Display settings or the included ADB rollback restores 120 Hz.
## 2026-07-31: Remove all runtime settings writes after HyperOS crash

Launcher 1.1 crashed when its launch button wrote `peak_refresh_rate` through `Settings.System`; HyperOS had migrated that key to secure settings and threw `IllegalArgumentException`. Version 1.2 removes `WRITE_SETTINGS`, all `Settings.*.put*` calls, and the permission prompt. The ADB installer owns the persistent device profile, while the app only reads status and launches BGMI. This eliminates the failing provider call rather than catching a device-specific exception.
## 2026-07-31: Reassert HyperOS secure refresh keys on every launch

Runtime reproduction showed BGMI/HyperOS changing the active display to 60 Hz even while Android's Game Mode intervention remained configured for 90 FPS. Version 1.3 declares the ADB-grantable `WRITE_SECURE_SETTINGS` permission and writes only the migrated secure refresh keys, avoiding the invalid `Settings.System` path that crashed version 1.1. The launcher applies the keys before launch and retries after 1.5 and 4 seconds because HyperOS changes them during game startup.
## 2026-07-31: Rectify PowerKeeper through its scoped game-refresh policy

Settings history proves `com.miui.powerkeeper` writes `miui_refresh_rate=60` when BGMI enters the foreground. A prior live match reached 86.5 presented FPS with the physical panel at 120 Hz, confirming BGMI Extreme+ works and that the cap is outside the game.

Inspection of the installed PowerKeeper bytecode identified its supported `com.xiaomi.joyose.OVERRIDE_GAME_FRESHRATE` action and exact extras: `override_pkg_name` and `override_freshrate`. Sending `override_freshrate=90` for `com.pubg.imobile` moved the physical display from mode 1 (60 Hz) to mode 2 (120 Hz); using 120 as the override value did not. Version 1.4.1 therefore sends the scoped 90 FPS policy every two seconds from a thermal-aware foreground service and keeps Android's Game Mode intervention at 90 FPS with 0.9 scaling.

The installed app was verified to reach PowerKeeper without privileged reflection: Settings history attributed repeated 90 writes to `com.miui.powerkeeper`. In the observed lobby/static scene BGMI presented 29.9 FPS and HyperOS adaptively returned the panel to 60 Hz; this is not treated as an in-match cap. The service does not disable PowerKeeper or thermal protection and restores the observed stock 60 FPS BGMI rule when stopped, after six hours, or at severe heat.
## 2026-07-31: Activate HyperOS Performance Mode from the runtime service

Version 1.4.1's installer enabled Performance Mode, but the launch button did not own or maintain that state. Live Settings-history inspection showed SecurityCenter returning POWER_PERFORMANCE_MODE_OPEN to 0, leaving the launcher UI active while the phone remained in Balanced mode.

SecurityCenter's internal provider route is protected by the signature permission com.miui.powercenter.permission.POWER_COMMAND, so the launcher does not impersonate or bypass it. On this HyperOS 3 firmware, the relevant POWER_* and speed_mode keys are migrated to Settings.Secure; attempting to write them through Settings.System is invalid. Version 1.5 therefore uses only its ADB-granted WRITE_SECURE_SETTINGS permission to set Performance Mode on every service cycle and restores Balanced mode when the service stops.

Device verification started from an explicit off/balanced baseline. Pressing Launch produced POWER_PERFORMANCE_MODE_OPEN=1, POWER_PERFORMANCE_MODE_FROMUSER=1, POWER_BALANCED_MODE_OPEN=0, and speed_mode=1, which remained stable across repeated service cycles and were attributed to com.codex.bgmi90 in Settings history. Pressing Stop terminated the service and restored 0, 0, 1, and 0 respectively.
## 2026-08-03: Use a drift-aware one-second watchdog and low-latency Wi-Fi

Version 1.6 reduces the enforcement interval from two seconds to one second, but avoids doubling SettingsProvider load by reading each secure/global value first and writing only when it differs. PowerKeeper's scoped 90 FPS broadcast remains periodic because HyperOS can replace that policy during game transitions. Runtime verification recorded approximately one successful service cycle per second with zero repeated Performance/Game Turbo SettingsProvider writes in the stable sample.

The service also sets HyperOS's observed gb_boosting secure flag and holds Android's public WIFI_MODE_FULL_LOW_LATENCY lock. The lock is tagged to the launcher UID, is effective only when Wi-Fi and platform eligibility permit it, and is released on Stop, charger cooldown, severe heat, or the six-hour limit. It can reduce local Wi-Fi packet latency/jitter, but it cannot change the BGMI server route, server tick rate, mobile-data latency, or game netcode.

Android 14 and newer restrict killBackgroundProcesses to the caller's own app. HyperOS's true clear-memory broadcast and cleaner permissions are protected by system signatures. Its exported low-memory cleaner activity was tested without opening BGMI: it opened a visible cleaner screen and increased reported free/reclaimable RAM by only about 15 MB while the phone already had roughly 4.1 GB available. The launcher therefore does not fake cross-app killing or clear caches, which could create cold-start and asset-loading stutter. It displays Android's real available-memory signal instead.

The service is exported only behind android.permission.WRITE_SECURE_SETTINGS, allowing the ADB shell and the granted launcher to start it for verification while keeping ordinary third-party apps out. Device tests kept BGMI closed, proved 1.6-second recovery after deliberately changing Performance and gb_boosting to off, and proved Stop restored Balanced mode, cleared gb_boosting, and removed the tagged Wi-Fi lock.

## 2026-08-03: Add a charger-aware thermal cooldown instead of fake unplugging

The Xiaomi charge HAL and relevant power-supply sysfs controls are blocked from both the launcher UID and ADB shell by SELinux. Android's battery unplug command changes only the reported test state and does not stop electrical charging, so it is excluded from runtime behavior.

While the device is plugged in, version 1.6 enters cooldown at Android moderate thermal status or 42.0 C battery temperature. Cooldown restores Balanced mode and PowerKeeper's stock 60 target, clears gb_boosting, releases low-latency Wi-Fi, and continues monitoring once per second. It resumes the optimized profile only at 39.5 C or lower with light-or-lower Android thermal status, providing hysteresis rather than rapid cycling. Severe thermal status retains the existing full stop.

A controlled BatteryService test, with BGMI closed, proved the state machine: simulated 43.0 C produced Performance=0, Balanced=1, gb_boosting=0, and no tagged Wi-Fi lock; simulated 39.0 C restored Performance=1, Balanced=0, gb_boosting=1, and the Wi-Fi lock. The test state was reset to the real 32.0 C reading afterward.

## 2026-08-03: Use JADX for vendor bytecode inspection, not privilege bypass

JADX 1.5.5 from the official `skylot/jadx` GitHub release was used offline against the already-pulled HyperOS SecurityCenter and PowerKeeper APKs. Recovered PowerKeeper source confirms that `gb_boosting` is read as Game Booster state and that `com.xiaomi.joyose.OVERRIDE_GAME_FRESHRATE` consumes `override_pkg_name` plus `override_freshrate`, validating the launcher’s existing scoped implementation.

Recovered SecurityCenter source confirms that `com.miui.securitycenter.action.START_LOW_MEMORY_CLEAN` dispatches to Xiaomi’s cleaner service/UI rather than granting arbitrary process control. It also reveals a real `handle_stop_charging` vendor call, but that path uses Xiaomi private APIs/vendor nodes from a privileged system package and is wired to a camera-handle accessory flow, not a third-party USB-charger control API. The launcher therefore retains its reversible Performance/Balanced cooldown and does not attempt hidden HAL calls, root, bootloader unlocking, or anti-cheat-sensitive modification. JADX expands readable bytecode coverage; it does not bypass `/data/user/0` access controls.

## 2026-08-03: Adopt a 0.8 competitive profile and event-driven repair

Pre-change measurement showed about 4.0 GB available/reclaimable RAM, normal thermal status, and a 5 GHz Wi-Fi 6 link above 1 Gbps. BGMI was already ART-compiled with the `speed` filter. These results rule out RAM pressure and local Wi-Fi bandwidth as the main idle-state bottlenecks and make GPU workload the largest supported remaining lever.

Version 1.7 changes Android Game Mode from 0.9 to 0.8 while retaining the verified 90 FPS target. Pixel workload falls from 0.9 squared (81% of native) to 0.8 squared (64% of native), approximately 21% fewer rendered pixels relative to version 1.6. The installer also force-refreshes ART `speed` compilation so the managed-code optimization is restored after each BGMI update. This does not compile Unreal native code or shaders.

JADX inspection of PowerKeeper's `PeGameController` shows that Performance Mode gates Xiaomi's Qualcomm scheduler/perflock work and `gb_boosting` adds the Game Turbo command set. Direct boost calls use privileged Qualcomm/Xiaomi HALs, so version 1.7 continues to activate the verified system-owned gates rather than duplicating private calls. Fixed-performance benchmarking mode, thermal overrides, arbitrary process killing, cache clearing, and hidden touch/HAL writes remain excluded.

The service now observes its secure/global profile keys and schedules a 50 ms debounced repair when HyperOS changes one. PowerKeeper's package-scoped broadcast remains on a one-second cadence to avoid a permanent 0.5-second wakeup loop. On-device testing deliberately changed Performance Mode and `gb_boosting` to off; both were observed restored in 194 ms. A subsequent stable 3.3-second sample produced exactly three watchdog cycles, proving the observer did not form a busy loop. Stop restored Performance=0, Balanced=1, `gb_boosting=0`, and released the tagged low-latency Wi-Fi lock.

The launch button also primes Performance/Game Turbo and PowerKeeper for 800 ms before opening BGMI. Verification did not press the button or open the game; it validated the delay through code/build inspection and tested the service independently.