# Compile l'appli (debug) et l'installe sur le téléphone Android branché en USB, puis la lance.
# Usage (PowerShell, depuis ce dossier) :  .\installer-sur-telephone.ps1
# Option -Tests : lance aussi les tests du moteur avant.
param([switch]$Tests)

$ErrorActionPreference = "Stop"
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
# Contourne « Unable to establish loopback connection » de Java sur ce PC.
New-Item -ItemType Directory -Force C:\gtmp | Out-Null
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=C:\gtmp -Djava.io.tmpdir=C:\gtmp"

$proj = $PSScriptRoot
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
[Environment]::CurrentDirectory = $proj

$tasks = @(":app:assembleDebug")
if ($Tests) { $tasks = @(":domain:test") + $tasks }
& "$proj\gradlew.bat" -p $proj @tasks --console=plain
if ($LASTEXITCODE -ne 0) { throw "La compilation a échoué." }

$devices = & $adb devices | Select-String "\tdevice$"
if (-not $devices) { throw "Aucun téléphone détecté : branchez-le et acceptez le débogage USB." }

& $adb install -r "$proj\app\build\outputs\apk\debug\app-debug.apk"
& $adb shell am start -n com.coinche.app/.MainActivity
Write-Host "Coinche est lancé sur le téléphone." -ForegroundColor Green
