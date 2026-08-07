param(
    [Parameter(Mandatory = $true)]
    [string]$SdkRoot,
    [Parameter(Mandatory = $true)]
    [string]$JavaHome
)

$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = (Resolve-Path -LiteralPath $JavaHome).Path
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$buildRoot = Join-Path $projectRoot 'build'
$sourceRoot = Join-Path $projectRoot 'app\src\main'
$buildTools = Get-ChildItem -LiteralPath (Join-Path $SdkRoot 'build-tools') -Directory |
    Sort-Object Name -Descending |
    Select-Object -First 1
if (-not $buildTools) { throw 'Android build-tools are not installed.' }

$androidJar = Join-Path $SdkRoot 'platforms\android-35\android.jar'
$aapt2 = Join-Path $buildTools.FullName 'aapt2.exe'
$aapt = Join-Path $buildTools.FullName 'aapt.exe'
$d8 = Join-Path $buildTools.FullName 'd8.bat'
$zipalign = Join-Path $buildTools.FullName 'zipalign.exe'
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$javac = Join-Path $JavaHome 'bin\javac.exe'
$keytool = Join-Path $JavaHome 'bin\keytool.exe'

foreach ($required in @($androidJar, $aapt2, $aapt, $d8, $zipalign, $apksigner, $javac, $keytool)) {
    if (-not (Test-Path -LiteralPath $required)) { throw "Required build dependency missing: $required" }
}

if (Test-Path -LiteralPath $buildRoot) {
    $resolvedProject = (Resolve-Path -LiteralPath $projectRoot).Path
    $resolvedBuild = (Resolve-Path -LiteralPath $buildRoot).Path
    if (-not $resolvedBuild.StartsWith($resolvedProject)) { throw "Refusing to clean outside project: $resolvedBuild" }
    Remove-Item -LiteralPath $resolvedBuild -Recurse -Force
}
New-Item -ItemType Directory -Path $buildRoot | Out-Null
$classes = New-Item -ItemType Directory -Path (Join-Path $buildRoot 'classes')
$dex = New-Item -ItemType Directory -Path (Join-Path $buildRoot 'dex')

$compiledResources = Join-Path $buildRoot 'resources.zip'
& $aapt2 compile --dir (Join-Path $sourceRoot 'res') -o $compiledResources
if ($LASTEXITCODE -ne 0) { throw 'aapt2 resource compilation failed.' }

$javaSources = Get-ChildItem -LiteralPath (Join-Path $sourceRoot 'java') -Recurse -Filter '*.java' |
    Select-Object -ExpandProperty FullName
& $javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $androidJar -d $classes.FullName $javaSources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }

$classFiles = Get-ChildItem -LiteralPath $classes.FullName -Recurse -Filter '*.class' |
    Select-Object -ExpandProperty FullName
& $d8 --lib $androidJar --min-api 29 --output $dex.FullName $classFiles
if ($LASTEXITCODE -ne 0) { throw 'D8 dex compilation failed.' }

$unsigned = Join-Path $buildRoot 'bgmi90-unsigned.apk'
& $aapt2 link -o $unsigned -I $androidJar --manifest (Join-Path $sourceRoot 'AndroidManifest.xml') `
    --min-sdk-version 29 --target-sdk-version 35 --version-code 9 --version-name '1.7.0' `
    $compiledResources
if ($LASTEXITCODE -ne 0) { throw 'aapt2 APK linking failed.' }

Copy-Item -LiteralPath (Join-Path $dex.FullName 'classes.dex') -Destination (Join-Path $buildRoot 'classes.dex')
Push-Location $buildRoot
try {
    & $aapt add $unsigned 'classes.dex'
    if ($LASTEXITCODE -ne 0) { throw 'Adding classes.dex to APK failed.' }
} finally {
    Pop-Location
}

$aligned = Join-Path $buildRoot 'bgmi90-aligned.apk'
& $zipalign -f -p 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed.' }

$keystore = Join-Path $projectRoot 'bgmi90-release.keystore'
if (-not (Test-Path -LiteralPath $keystore)) {
    & $keytool -genkeypair -keystore $keystore -storepass 'bgmi90-local' -keypass 'bgmi90-local' `
        -alias 'bgmi90' -keyalg RSA -keysize 2048 -validity 10000 `
        -dname 'CN=BGMI 90 Local, OU=Codex, O=Local, C=IN'
    if ($LASTEXITCODE -ne 0) { throw 'Signing key generation failed.' }
}

$signed = Join-Path $buildRoot 'BGMI-90-Launcher.apk'
& $apksigner sign --ks $keystore --ks-key-alias 'bgmi90' --ks-pass 'pass:bgmi90-local' `
    --key-pass 'pass:bgmi90-local' --out $signed $aligned
if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }
& $apksigner verify --verbose --print-certs $signed
if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed.' }

Write-Output $signed
