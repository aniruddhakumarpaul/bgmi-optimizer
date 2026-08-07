param(
    [Parameter(Mandatory = $true)]
    [string]$AdbPath,
    [switch]$UninstallLauncher
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $AdbPath)) { throw "ADB not found: $AdbPath" }

& $AdbPath get-state
if ($LASTEXITCODE -ne 0) { throw 'No authorized Android device is connected.' }

& $AdbPath shell settings put system peak_refresh_rate 120.0
& $AdbPath shell settings put system min_refresh_rate 120.0
& $AdbPath shell settings put system user_refresh_rate 120
& $AdbPath shell settings put system miui_refresh_rate 120
& $AdbPath shell settings put secure miui_refresh_rate 120
& $AdbPath shell settings put secure user_refresh_rate 120
& $AdbPath shell settings put global min_refresh_rate 120.0
& $AdbPath shell settings put secure POWER_PERFORMANCE_MODE_OPEN 0
& $AdbPath shell settings put secure POWER_PERFORMANCE_MODE_FROMUSER 0
& $AdbPath shell settings put secure POWER_BALANCED_MODE_OPEN 1
& $AdbPath shell settings put secure speed_mode 0
& $AdbPath shell settings put secure gb_boosting 0
& $AdbPath shell am stopservice -n com.codex.bgmi90/.RefreshEnforcerService
& $AdbPath shell am broadcast --receiver-include-background -a com.xiaomi.joyose.OVERRIDE_GAME_FRESHRATE -p com.miui.powerkeeper --es override_pkg_name com.pubg.imobile --ei override_freshrate 60
& $AdbPath shell cmd display clear-user-preferred-display-mode 0
& $AdbPath shell cmd game reset com.pubg.imobile
& $AdbPath shell cmd game mode performance com.pubg.imobile
if ($UninstallLauncher) {
    & $AdbPath uninstall com.codex.bgmi90
}
Write-Output 'Restored the pre-change 120 Hz display and Android performance game mode.'
