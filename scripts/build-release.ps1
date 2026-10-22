param(
    [Parameter(Mandatory=$true)][string]$ApkPath,
    [Parameter(Mandatory=$true)][string]$ReferenceApkPath,
    [Parameter(Mandatory=$true)][string]$NativeDirectory,
    [Parameter(Mandatory=$true)][string]$OutputDirectory,
    [string]$SigningKeyPath=(Join-Path $env:USERPROFILE '.codex/secrets/linkos-updates/signing.key')
)
$ErrorActionPreference='Stop'
$repo=Split-Path $PSScriptRoot -Parent
$output=[IO.Path]::GetFullPath($OutputDirectory)
if(Test-Path -LiteralPath $output){throw 'Release output must be a new directory'}
if(-not $env:CARGO_TARGET_DIR){throw 'Use an isolated CARGO_TARGET_DIR'}
if(-not(Test-Path -LiteralPath $SigningKeyPath)){throw 'Release signing key is unavailable'}
New-Item -ItemType Directory -Path $output | Out-Null
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android/Sdk'}
$buildTools=Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory | Sort-Object Name -Descending | Select-Object -First 1
$phonePackage=Join-Path $output 'phone-package'
& (Join-Path $PSScriptRoot 'package-phone-update.ps1') -ApkPath $ApkPath -ReferenceApkPath $ReferenceApkPath -PlatformToolsPath (Join-Path $sdk 'platform-tools') -BuildToolsPath $buildTools.FullName -OutputDirectory $phonePackage
if(-not $?){throw 'Phone payload validation failed'}
$payload=Join-Path $repo 'windows/src-tauri/target/release-payload'
New-Item -ItemType Directory -Path $payload -Force | Out-Null
$config=[ordered]@{build=@{beforeBuildCommand=''};bundle=@{active=$true;targets=@('nsis');resources=@{};windows=@{nsis=@{installMode='currentUser';installerHooks='target/release-payload/installer-hooks.nsh'}}}}
foreach($name in @('linkos-media-bridge.exe','LinkOSCameraSource.dll')){
    $source=(Resolve-Path -LiteralPath (Join-Path $NativeDirectory $name)).Path
    Copy-Item -LiteralPath $source -Destination (Join-Path $payload $name) -Force
    $config.bundle.resources['target/release-payload/'+$name]=$name
}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'install-camera.ps1'),(Join-Path $PSScriptRoot 'installer-hooks.nsh') -Destination $payload -Force
$config.bundle.resources['target/release-payload/install-camera.ps1']='install-camera.ps1'
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'check-audio-driver.ps1') -Destination $payload -Force
$config.bundle.resources['target/release-payload/check-audio-driver.ps1']='check-audio-driver.ps1'
$configPath=Join-Path $output 'tauri-release.json'
[IO.File]::WriteAllText($configPath,($config|ConvertTo-Json -Depth 8),[Text.UTF8Encoding]::new($false))
$env:LINKOS_PHONE_UPDATE_PACKAGE=$phonePackage
$env:TAURI_SIGNING_PRIVATE_KEY=(Resolve-Path -LiteralPath $SigningKeyPath).Path
$env:TAURI_SIGNING_PRIVATE_KEY_PASSWORD=''
Push-Location (Join-Path $repo 'windows')
try{
    rtk proxy npm.cmd run build
    if($LASTEXITCODE -ne 0){throw 'Frontend build failed'}
    # Avoid Windows PowerShell 5 treating normal native build progress as an exception.
    $ErrorActionPreference='Continue'
    try{rtk proxy node node_modules/@tauri-apps/cli/tauri.js build --bundles nsis --config $configPath}finally{$ErrorActionPreference='Stop'}
    if($LASTEXITCODE -ne 0){throw 'Signed installer build failed'}
}finally{Pop-Location;Remove-Item Env:TAURI_SIGNING_PRIVATE_KEY -ErrorAction SilentlyContinue;Remove-Item Env:TAURI_SIGNING_PRIVATE_KEY_PASSWORD -ErrorAction SilentlyContinue}
$bundle=@(Get-ChildItem -Path (Join-Path $env:CARGO_TARGET_DIR 'release/bundle/nsis/*-setup.exe') -File)
if($bundle.Count -ne 1 -or -not(Test-Path -LiteralPath ($bundle[0].FullName+'.sig'))){throw 'Expected exactly one signed installer'}
$delivery=Join-Path $output 'delivery';New-Item -ItemType Directory -Path $delivery | Out-Null
Copy-Item -LiteralPath (Join-Path $env:CARGO_TARGET_DIR 'release/linkos.exe') -Destination $delivery
foreach($name in @('linkos-media-bridge.exe','LinkOSCameraSource.dll')){Copy-Item -LiteralPath (Join-Path $NativeDirectory $name) -Destination $delivery}
Copy-Item -LiteralPath $bundle[0].FullName,($bundle[0].FullName+'.sig') -Destination $output
Write-Output "Signed release candidate: $output"
