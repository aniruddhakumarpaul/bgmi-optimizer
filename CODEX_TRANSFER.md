# Codex Transfer

This file is the portable handoff for the Codex task that produced this repository.

## Task identity

- Codex task title: `Detect my phone`
- Codex task ID: `019fb87b-6c94-71f0-946a-40554e683171`
- Codex URI: `codex://threads/019fb87b-6c94-71f0-946a-40554e683171`
- Original workspace: `C:\Users\aniruddha.paul\Documents\Codex\2026-07-31\ca`
- GitHub repository: <https://github.com/aniruddhakumarpaul/bgmi-optimizer>
- Baseline source commit: `946e54d261e2c6c2d6e5ab973ff91f881f796cab`
- Release: <https://github.com/aniruddhakumarpaul/bgmi-optimizer/releases/tag/v1.7.0>

The Codex URI opens the original task only when that task is available to the signed-in Codex account and host. If it is unavailable on the destination laptop, clone this repository and start a new Codex task using the continuation prompt below.

## Restore on another laptop

1. Install Git, Android platform tools (`adb`), JDK 17, and the Android SDK build tools.
2. Clone the repository:

   ```powershell
   git clone https://github.com/aniruddhakumarpaul/bgmi-optimizer.git
   Set-Location bgmi-optimizer
   ```

3. Install Codex and sign in with the same account.
4. Try opening `codex://threads/019fb87b-6c94-71f0-946a-40554e683171`.
5. If the original task is unavailable, open the cloned repository as a Codex project and paste the continuation prompt below.
6. Enable USB debugging on the phone, connect it, accept its RSA prompt, and verify it with `adb devices -l` before running the installer.

## Continuation prompt

```text
Continue the BGMI 90 Hardcore Optimizer v1.7.0 from this repository.
Read docs/architecture.md first, then docs/decisions.md and the exact source files needed.
Re-detect the Android device with adb before making device-specific claims.
Preserve thermal protection and rollback behavior. Do not add root, game-process
injection, anti-cheat bypasses, hidden privileged-HAL claims, or direct BGMI-file
modification. Do not open BGMI unless I explicitly ask. Keep secrets, signing keys,
SDKs, build caches, pulled APKs, and decompiler output out of Git.
```

## Project state at handoff

- Target device during development: POCO F5 (`marblein`).
- BGMI package: `com.pubg.imobile`.
- Launcher package: `com.codex.bgmi90`.
- Persistent Android Game Mode profile: 90 FPS with 0.8 render scale.
- Launcher requests the native 120 Hz display preference and sends PowerKeeper's package-scoped 90 FPS override.
- The foreground service uses 50 ms debounced settings-drift repair and a one-second PowerKeeper/thermal watchdog.
- The launch action primes Performance Mode and Game Turbo for 800 ms before opening BGMI.
- BGMI ART/Dex compilation uses Android's `speed` mode and should be repeated after BGMI updates.
- Low-latency Wi-Fi mode, charger-aware cooldown, an explicit stop action, a six-hour cap, and rollback are retained.

Measured during development:

- Active-match presentation reached about 86.5 FPS on the 120 Hz panel after correcting PowerKeeper's stale 60 FPS rule.
- Deliberate HyperOS Performance/Game Turbo setting drift was repaired in about 194 ms.
- The observed 60 FPS cap was written by `com.miui.powerkeeper`, not caused by BGMI's Extreme+ selection or thermal throttling in that test.

These measurements are evidence from the original phone and firmware, not guarantees for another device, BGMI build, or HyperOS update.

## Verification already completed

- Clean source build succeeded.
- Android lint reported no issues.
- APK v3 signature verification passed.
- Package and permission inspection passed.
- Forbidden-capability scans found no root, injection, thermal bypass, or process-killing implementation.
- The published APK SHA-256 is:

  `9a866e570e2f0f97e62adfc477919bf6a32e9b17a24bd2337bd1cb4bd83ef2b9`

Download and checksum files are attached to the v1.7.0 GitHub Release.

## Deliberately excluded

The transfer does not contain `.env` files or secret values, Android signing keystores, locally installed SDK/JDK files, build directories, pulled BGMI/Xiaomi APKs, unpacked game/vendor files, JADX output, device dumps, or the raw Codex transcript. None of those are required to build or continue the maintained source.

Git transfers this project state and handoff context. Codex task history itself remains managed by Codex and is not recreated by cloning the repository.
