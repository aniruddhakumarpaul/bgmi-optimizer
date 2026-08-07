param(
    [Parameter(Mandatory = $true)]
    [string]$AdbPath,
    [Parameter(Mandatory = $true)]
    [string]$ApkPath
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $AdbPath)) { throw "ADB not found: $AdbPath" }
if (-not (Test-Path -LiteralPath $ApkPath)) { throw "APK not found: $ApkPath" }

& $AdbPath get-state
if ($LASTEXITCODE -ne 0) { throw 'No authorized Android device is connected.' }

& $AdbPath install -r $ApkPath
if ($LASTEXITCODE -ne 0) { throw 'APK installation failed.' }

& $AdbPath shell pm grant com.codex.bgmi90 android.permission.WRITE_SECURE_SETTINGS
if ($LASTEXITCODE -ne 0) { throw 'Could not grant the launcher secure-settings permission.' }


& $AdbPath shell settings put system peak_refresh_rate 120.0
& $AdbPath shell settings put system min_refresh_rate 120.0
& $AdbPath shell settings put system user_refresh_rate 120
& $AdbPath shell settings put system miui_refresh_rate 120
& $AdbPath shell settings put system is_smart_fps 0
& $AdbPath shell settings put secure miui_refresh_rate 120
& $AdbPath shell settings put secure peak_refresh_rate 120.0
& $AdbPath shell settings put secure min_refresh_rate 120.0
& $AdbPath shell settings put secure POWER_PERFORMANCE_MODE_OPEN 1
& $AdbPath shell settings put secure POWER_PERFORMANCE_MODE_FROMUSER 1
& $AdbPath shell settings put secure POWER_BALANCED_MODE_OPEN 0
& $AdbPath shell settings put secure POWER_SAVE_MODE_OPEN 0
& $AdbPath shell settings put secure speed_mode 1
& $AdbPath shell settings put secure gb_boosting 0
& $AdbPath shell settings put secure user_refresh_rate 120
& $AdbPath shell settings put global min_refresh_rate 120.0
& $AdbPath shell cmd display set-user-preferred-display-mode 1080 2400 120 0
& $AdbPath shell cmd game set --downscale 0.8 --fps 90 com.pubg.imobile
& $AdbPath shell cmd game mode custom com.pubg.imobile
& $AdbPath shell cmd package compile -m speed -p PRIORITY_INTERACTIVE -f com.pubg.imobile
if ($LASTEXITCODE -ne 0) { throw 'BGMI ART speed compilation failed.' }
& $AdbPath shell am broadcast --receiver-include-background -a com.xiaomi.joyose.OVERRIDE_GAME_FRESHRATE -p com.miui.powerkeeper --es override_pkg_name com.pubg.imobile --ei override_freshrate 90

& $AdbPath shell pm list packages com.codex.bgmi90
& $AdbPath shell cmd game list-modes com.pubg.imobile
& $AdbPath shell cmd game list-configs com.pubg.imobile
Write-Output 'Installed BGMI 90 Hardcore Launcher with 0.8 scale and ART speed compilation, without opening BGMI.'
