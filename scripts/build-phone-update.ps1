param(
    [Parameter(Mandatory=$true)][string]$OutputDirectory,
    [Parameter(Mandatory=$true)][string]$ReferenceApkPath,
    [string]$AndroidSdk = "$env:LOCALAPPDATA\Android\Sdk",
    [string]$BuildToolsVersion = '35.0.0'
)
# Build-only release entry. Shared tests/device operations still require the project FIFO.
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$output = [IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Path $output -Force | Out-Null
$env:CARGO_TARGET_DIR = Join-Path $output 'cargo-target'
$env:ANDROID_HOME = $AndroidSdk
$jdk = Get-ChildItem -LiteralPath (Join-Path $repo '.tools\java') -Directory | Select-Object -First 1
$env:JAVA_HOME = $jdk.FullName
& (Join-Path $PSScriptRoot 'dev.ps1') -Task android-build
if (-not $?) { throw 'Android build failed' }
$env:LINKOS_PHONE_UPDATE_PACKAGE = Join-Path $output 'phone-package'
& (Join-Path $PSScriptRoot 'package-phone-update.ps1') -ApkPath (Join-Path $repo 'android\app\build\outputs\apk\debug\app-debug.apk') -ReferenceApkPath $ReferenceApkPath -PlatformToolsPath (Join-Path $AndroidSdk 'platform-tools') -BuildToolsPath (Join-Path $AndroidSdk ('build-tools\'+$BuildToolsVersion)) -OutputDirectory $env:LINKOS_PHONE_UPDATE_PACKAGE
& (Join-Path $PSScriptRoot 'dev.ps1') -Task windows-build -BuildOnly
if (-not $?) { throw 'Windows build failed' }
Write-Output "Complete USB-update release: $env:CARGO_TARGET_DIR\release\linkos.exe"
